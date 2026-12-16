package com.felipeserver.nous_readitlater.sync

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.felipeserver.nous_readitlater.data.ArticlePreviewStore
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.parseMarkdown
import com.mikepenz.markdown.utils.resolveImageLink
import com.mikepenz.markdown.utils.resolveImageAlt
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode

/** A locally available image included in a sync snapshot. */
data class SyncLocalImage(
    val originalRef: String,
    val mimeType: String,
    val bytes: ByteArray,
)

/**
 * Stores only image bytes already present on this device. Remote references that have no local
 * original stay as-is, so restoring a snapshot never triggers a download.
 */
class SyncMediaStore(context: Context) {
    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, "sync-media")
    private val offline = OfflineImageStore(File(appContext.filesDir, "offline-images-v1"))
    private val previews = ArticlePreviewStore(File(appContext.filesDir, "article-previews"))
    private val imageLoader: ImageLoader by lazy { SingletonImageLoader.get(appContext) }

    suspend fun localImages(articleId: String, markdown: String): List<SyncLocalImage> = withContext(Dispatchers.IO) {
        val found = LinkedHashMap<String, SyncLocalImage>()
        imageReferences(markdown).forEach { reference ->
            val persisted = offline.resolve(articleId, reference)
            val restored = if (persisted != null) {
                SyncLocalImage(reference, persisted.mimeType, persisted.file.readBytes())
            } else if (!offline.hasReference(articleId, reference)) {
                legacyFile(articleId, reference)?.takeIf { it.length() in 1..MAX_MEDIA_BYTES.toLong() }?.let { file ->
                    val mime = File(file.parentFile, file.name + ".mime").takeIf(File::isFile)?.readText() ?: "image/jpeg"
                    SyncLocalImage(reference, mime, file.readBytes())
                }
            } else null
            val image = restored ?: readLocalImage(reference) ?: return@forEach
            found.putIfAbsent(image.originalRef, image)
        }
        previews.fileFor(articleId)?.let { file ->
            runCatching { if (file.length() in 1..MAX_MEDIA_BYTES.toLong()) file.readBytes() else null }.getOrNull()?.takeIf(ByteArray::isNotEmpty)?.let { bytes ->
                found.putIfAbsent(COVER_REF, SyncLocalImage(COVER_REF, "image/jpeg", bytes))
            }
        }
        found.values.toList()
    }

    suspend fun saveRestored(articleId: String, originalRef: String, mimeType: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        require(articleId.isNotBlank())
        require(originalRef.isNotBlank())
        require(mimeType.startsWith("image/", ignoreCase = true))
        require(bytes.isNotEmpty())
        if (originalRef != COVER_REF) {
            offline.put(articleId, originalRef, mimeType, bytes)
            return@withContext
        }
        // Covers retain the established synchronous preview lookup.
        val directory = articleDirectory(articleId)
        directory.mkdirs()
        val target = File(directory, referenceKey(originalRef))
        val temporary = File(directory, target.name + ".tmp")
        temporary.outputStream().buffered().use { it.write(bytes) }
        try {
            try {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            File(directory, target.name + ".mime").writeText(mimeType)
        } finally {
            temporary.delete()
        }
    }

    /** Rewrites only references with a persisted local copy; unavailable refs remain remote URLs. */
    fun resolveMarkdown(articleId: String, markdown: String): String {
        val images = imageNodes(markdown)
        val edits = images.mapNotNull { (node, reference, alt) ->
            val local = resolvedFile(articleId, reference) ?: return@mapNotNull null
            val escapedAlt = alt.replace("\\", "\\\\").replace("[", "\\[").replace("]", "\\]")
            // Use an encoded bare destination. The renderer must see a
            // LINK_DESTINATION rather than an angle-bracket autolink.
            val destination = Uri.fromFile(local).toString()
                .replace("(", "%28").replace(")", "%29")
            Triple(node.startOffset, node.endOffset, "![$escapedAlt]($destination)")
        }
        val result = StringBuilder(markdown)
        edits.sortedByDescending { it.first }.forEach { (start, end, replacement) ->
            result.replace(start, end, replacement)
        }
        return result.toString()
    }

    fun resolveReference(articleId: String, originalRef: String): String? =
        resolveFile(articleId, originalRef)?.let(Uri::fromFile)?.toString()

    fun resolveFile(articleId: String, originalRef: String): File? =
        resolvedFile(articleId, originalRef)

    private suspend fun readLocalImage(reference: String): SyncLocalImage? {
        if (reference == COVER_REF) return null
        if (reference.startsWith("http://", true) || reference.startsWith("https://", true)) {
            return readCachedRemoteImage(reference)
        }
        if (reference.startsWith("data:image/", ignoreCase = true)) {
            val comma = reference.indexOf(',')
            if (comma < 0) return null
            val metadata = reference.substring(5, comma)
            val mime = metadata.substringBefore(';').ifBlank { "image/*" }
            if (!mime.startsWith("image/", true)) return null
            val payload = reference.substring(comma + 1)
            val decoded = runCatching {
                if (metadata.contains(";base64", true)) Base64.decode(payload, Base64.DEFAULT)
                else URLDecoder.decode(payload, Charsets.UTF_8.name()).toByteArray(Charsets.UTF_8)
            }.getOrNull()?.takeIf(ByteArray::isNotEmpty) ?: return null
            if (decoded.size > MAX_MEDIA_BYTES) return null
            return SyncLocalImage(reference, mime, decoded)
        }
        val uri = runCatching { Uri.parse(reference) }.getOrNull() ?: return null
        val file = when (uri.scheme?.lowercase()) {
            "file" -> uri.path?.let(::File)
            null, "" -> File(reference)
            "content" -> runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    if (bytes.isEmpty() || bytes.size > MAX_MEDIA_BYTES) null else bytes
                }?.let { bytes ->
                    val mime = appContext.contentResolver.getType(uri) ?: "image/*"
                    if (mime.startsWith("image/", true)) return SyncLocalImage(reference, mime, bytes)
                    null
                }
            }.getOrNull()?.let { return it }
            else -> null
        } ?: return null
        if (!file.isFile || file.length() !in 1..MAX_MEDIA_BYTES.toLong()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_MEDIA_BYTES) return null
        val mime = appContext.contentResolver.getType(Uri.fromFile(file))
            ?: when (file.extension.lowercase()) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "svg" -> "image/svg+xml"
                else -> "image/jpeg"
            }
        return SyncLocalImage(reference, mime, bytes)
    }

    /** Reads Coil's existing disk entry only; network and memory cache reads are disabled. */
    private suspend fun readCachedRemoteImage(reference: String): SyncLocalImage? {
        val request = ImageRequest.Builder(appContext)
            .data(reference)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.READ_ONLY)
            .networkCachePolicy(CachePolicy.DISABLED)
            .build()
        val result = runCatching { imageLoader.execute(request) }.getOrNull() as? SuccessResult ?: return null
        val key = result.diskCacheKey ?: return null
        val cacheFile = runCatching {
            imageLoader.diskCache?.openSnapshot(key)?.use { snapshot -> File(snapshot.data.toString()) }
        }.getOrNull() ?: return null
        if (!cacheFile.isFile || cacheFile.length() !in 1..MAX_MEDIA_BYTES.toLong()) return null
        val bytes = runCatching { cacheFile.readBytes() }.getOrNull()?.takeIf(ByteArray::isNotEmpty) ?: return null
        if (bytes.size > MAX_MEDIA_BYTES) return null
        val mime = appContext.contentResolver.getType(Uri.parse(reference))
            ?: when (Uri.parse(reference).lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "svg" -> "image/svg+xml"
                else -> "image/jpeg"
            }
        return SyncLocalImage(reference, mime, bytes)
    }

    private fun resolvedFile(articleId: String, reference: String): File? {
        if (reference != COVER_REF && offline.hasReference(articleId, reference)) {
            return offline.resolve(articleId, reference)?.file
        }
        return legacyFile(articleId, reference)
    }

    private fun legacyFile(articleId: String, reference: String): File? {
        if (reference == COVER_REF) previews.fileFor(articleId)?.let { return it }
        val file = File(articleDirectory(articleId), referenceKey(reference))
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    private fun articleDirectory(articleId: String): File = File(root, sha256(articleId))

    private fun referenceKey(reference: String): String = sha256(reference)

    private fun imageReferences(markdown: String): Sequence<String> =
        imageNodes(markdown).asSequence().map { it.second }.distinct()

    private fun imageNodes(markdown: String): List<Triple<ASTNode, String, String>> {
        if ("![" !in markdown) return emptyList()
        val state = parseMarkdown(markdown) as? State.Success ?: return emptyList()
        val result = mutableListOf<Triple<ASTNode, String, String>>()
        val pending = ArrayDeque<ASTNode>()
        pending.add(state.node)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.type == MarkdownElementTypes.IMAGE) {
                val ref = node.resolveImageLink(state.content, state.referenceLinkHandler)
                    ?.removePrefix("<")?.removeSuffix(">")?.takeIf(String::isNotBlank)
                if (ref != null) result += Triple(node, ref, node.resolveImageAlt(state.content).orEmpty())
            } else node.children.asReversed().forEach(pending::addFirst)
        }
        return result
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        const val COVER_REF = "nous:cover"
        private const val MAX_MEDIA_BYTES = 20 * 1024 * 1024
    }
}
