package com.felipeserver.nous_readitlater.sync

import android.content.Context
import com.felipeserver.nous_readitlater.ReaderApplication
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SyncChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

internal class DriveSyncEngine(
    context: Context,
    private val accountId: String,
    private val drive: DriveSyncTransport,
    private val repository: ArticleRepository = (context.applicationContext as ReaderApplication).articleRepository,
    private val onDownloadProgress: (DriveDownloadProgress) -> Unit = {},
) {
    private val app = context.applicationContext
    private val media = SyncMediaStore(app)
    private val state = app.getSharedPreferences("drive_sync_${digest(accountId.encodeToByteArray())}", Context.MODE_PRIVATE)

    private val plannedDownloads = linkedSetOf<String>()
    private val completedDownloads = linkedSetOf<String>()
    private val preparedFileIds = java.util.Collections.synchronizedSet(linkedSetOf<String>())
    private val downloadSlots = Semaphore(MAX_PARALLEL_DOWNLOADS)
    suspend fun sync() {
        ensureActiveAccount()
        reportProgress(null)
        pull()
        publishPendingChanges(repository.readPendingSync(accountId))
        pull()
        check(state.edit().putLong(KEY_SUCCESS, System.currentTimeMillis()).commit())
    }

    private suspend fun pull() {
        val checkpoint = state.getString(KEY_CURSOR, null)
        if (checkpoint != null) {
            try {
                drainChanges(checkpoint)
                return
            } catch (_: InvalidDriveCursorException) {
                // The change log can no longer cover this device's checkpoint.
            }
        }
        val startingCursor = drive.startCursor()
        var page: String? = null
        val files = mutableListOf<DriveFileRef>()
        do {
            coroutineContext.ensureActive()
            val batch = drive.listFiles(page)
            files += batch.files
            page = batch.nextPage
        } while (page != null)
        val prepared = prepareFiles(files.map { SyncFile(it.id, it.name, it.removed) })
        planDownloads(prepared)
        reportProgress(plannedDownloads.size)
        applyPreparedInWaves(prepared)
        drainChanges(startingCursor)
    }

    private suspend fun drainChanges(startingCursor: String) {
        var page = startingCursor
        val pages = mutableListOf<DriveChangePage>()
        while (true) {
            coroutineContext.ensureActive()
            val batch = drive.changes(page)
            pages += batch
            val next = batch.nextPage
            if (next == null) break
            page = next
        }
        val preparedPages = pages.map { batch -> prepareFiles(batch.files.map { SyncFile(it.id, it.name, it.removed) }) }
        planDownloads(preparedPages.flatten())
        reportProgress(plannedDownloads.size)
        preparedPages.forEachIndexed { index, prepared ->
            applyPreparedInWaves(prepared)
            val batch = pages[index]
            check(state.edit().putString(KEY_CURSOR, batch.nextPage ?: requireNotNull(batch.newStartCursor)).commit())
        }
    }

    private data class SyncFile(val id: String, val name: String, val removed: Boolean)
    private data class PreparedFile(
        val articleId: String,
        val operationId: String,
        val revision: Long,
        val fields: MutableMap<String, String?>,
        val body: JSONObject?,
        var restoresBody: Boolean = false,
    )
    private data class RestoredImage(val ref: String, val mime: String, val bytes: ByteArray)
    private data class RestoredContent(val markdown: ByteArray, val images: List<RestoredImage>)
    private suspend fun prepareFiles(files: List<SyncFile>): List<PreparedFile> {
        val candidates = files
            .filter { !it.removed && it.name.endsWith(OP_SUFFIX) }
            .distinctBy { it.id }
            .filter { it.id !in preparedFileIds }
        candidates.forEach { preparedFileIds.add(it.id) }
        return try {
            candidates.chunked(MAX_PARALLEL_DOWNLOADS).flatMap { wave ->
                coroutineScope {
                    wave.map { file -> async {
                        val record = JSONObject(download(file.id).decodeToString())
                        val articleId = record.getString("articleId")
                        val operationId = record.getString("operationId")
                        requireRevision(record, file.name, articleId, operationId)
                        val fields = record.getJSONObject("fields").let { values ->
                            values.keys().asSequence().associateWith { key -> if (values.isNull(key)) null else values.getString(key) }
                        }.toMutableMap()
                        PreparedFile(articleId, operationId, record.getLong("revision"), fields, record.optJSONObject("body"))
                    } }.awaitAll()
                }
            }
        } catch (error: Throwable) {
            // None of this call's records will be applied if one wave fails; allow the entire batch to be retried.
            candidates.forEach { preparedFileIds.remove(it.id) }
            throw error
        }
    }
    private suspend fun planDownloads(files: List<PreparedFile>) {
        files.groupBy { it.articleId }.forEach { (articleId, operations) ->
            val latest = operations.filter { it.body != null }
                .maxWithOrNull(compareBy<PreparedFile> { it.revision }.thenBy { it.operationId })
                ?: return@forEach
            val isTombstoned = operations.any { it.fields["deleted"] == "true" }
            if (!isTombstoned && latest.body != null && repository.needsSyncContent(
                    accountId, articleId, latest.revision, latest.operationId,
                )
            ) {
                latest.restoresBody = true
                plannedDownloads += articleId
            }
        }
    }
    private suspend fun applyPreparedInWaves(files: List<PreparedFile>) {
        files.chunked(MAX_PARALLEL_DOWNLOADS).forEach { wave ->
            val restored = coroutineScope {
                wave.map { file -> async {
                    if (file.restoresBody && repository.needsSyncContent(accountId, file.articleId, file.revision, file.operationId)) {
                        file to fetchRestoreContent(requireNotNull(file.body))
                    } else file to null
                } }.awaitAll()
            }
            restored.forEach { (file, content) -> applyPrepared(file, content) }
        }
    }

    private suspend fun fetchRestoreContent(body: JSONObject): RestoredContent = coroutineScope {
        val markdown = async { downloadVerified(body) }
        val refs = body.optJSONArray("images") ?: JSONArray()
        val images = (0 until refs.length()).map { refs.getJSONObject(it) }
        val downloadedImages = images.chunked(MAX_PARALLEL_DOWNLOADS).flatMap { wave ->
            wave.map { image -> async {
                RestoredImage(image.getString("ref"), image.getString("mime"), downloadVerified(image))
            } }.awaitAll()
        }
        RestoredContent(markdown.await(), downloadedImages)
    }

    private suspend fun applyPrepared(file: PreparedFile, restored: RestoredContent?) {
        coroutineContext.ensureActive()
        val shouldRestoreBody = file.restoresBody && repository.needsSyncContent(
            accountId, file.articleId, file.revision, file.operationId,
        )
        if (file.restoresBody && !shouldRestoreBody && file.articleId !in completedDownloads) {
            if (plannedDownloads.remove(file.articleId)) reportProgress(plannedDownloads.size)
        }
        if (shouldRestoreBody) {
            val content = requireNotNull(restored) { "Restore content was not downloaded" }
            content.images.forEach { image -> media.saveRestored(file.articleId, image.ref, image.mime, image.bytes) }
            file.fields[MARKDOWN] = content.markdown.decodeToString()
        }
        repository.applyRemoteSync(accountId, listOf(SyncChange(file.articleId, file.operationId, file.revision, file.fields)))
        if (shouldRestoreBody && completedDownloads.add(file.articleId)) reportProgress(plannedDownloads.size)
    }
    private fun reportProgress(total: Int?) {
        onDownloadProgress(DriveDownloadProgress(total, completedDownloads.size))
    }

    private suspend fun publish(change: SyncChange) {
        check(validId(change.articleId) && validId(change.operationId))
        val name = operationName(change.articleId, change.operationId)
        val key = "upload:$name"
        // The descriptor must stay byte-for-byte stable if the app restarts during its upload.
        val serialized = state.getString(key, null) ?: JSONObject().apply {
            put("version", VERSION)
            put("articleId", change.articleId)
            put("operationId", change.operationId)
            put("revision", change.revision)
            put("fields", JSONObject().apply {
                change.fields.forEach { (field, value) ->
                    if (field != MARKDOWN) put(field, value ?: JSONObject.NULL)
                }
            })
            change.fields[MARKDOWN]?.let { markdown ->
                val bytes = markdown.encodeToByteArray()
                val body = uploadBlob("${change.articleId}-${digest(bytes)}.md", "text/markdown", bytes)
                val images = media.localImages(change.articleId, markdown)
                val attachments = images.chunked(MAX_PARALLEL_UPLOADS).flatMap { wave ->
                    coroutineScope {
                        wave.map { image -> async {
                            uploadBlob("media-${digest(image.bytes)}", image.mimeType, image.bytes)
                                .put("ref", image.originalRef)
                                .put("mime", image.mimeType)
                        } }.awaitAll()
                    }
                }
                body.put("images", JSONArray().apply { attachments.forEach { attachment -> put(attachment) } })
                put("body", body)
            }
        }.toString().also { check(state.edit().putString(key, it).commit()) }
        uploadOnce(name, "application/json", serialized.encodeToByteArray())
    }
    private suspend fun publishPendingChanges(changes: List<SyncChange>) {
        // Operations for one article must remain ordered; independent articles can upload together.
        changes.groupBy { it.articleId }.values.chunked(MAX_PARALLEL_ARTICLE_UPLOADS).forEach { wave ->
            coroutineScope {
                wave.map { articleChanges -> async {
                    articleChanges.forEach { change ->
                        ensureActiveAccount()
                        publish(change)
                        repository.acknowledgeSync(accountId, listOf(change.operationId))
                        val filename = operationName(change.articleId, change.operationId)
                        check(state.edit().remove("upload:$filename").remove("id:$filename").commit())
                    }
                } }.awaitAll()
            }
        }
    }

    private suspend fun uploadBlob(name: String, mime: String, bytes: ByteArray): JSONObject {
        val existing = drive.findFile(name)
        val fileId = existing?.id ?: uploadOnce(name, mime, bytes)
        return JSONObject().put("fileId", fileId).put("sha256", digest(bytes))
    }

    private suspend fun uploadOnce(name: String, mime: String, bytes: ByteArray): String {
        ensureActiveAccount()
        val key = "id:$name"
        val id = state.getString(key, null) ?: drive.generateId().also { newId ->
            check(state.edit().putString(key, newId).commit())
        }
        ensureActiveAccount()
        return createOrVerify(drive, id, name, mime, bytes)
    }

    private suspend fun downloadVerified(reference: JSONObject): ByteArray {
        val bytes = download(reference.getString("fileId"))
        check(digest(bytes) == reference.getString("sha256"))
        return bytes
    }

    private suspend fun download(id: String): ByteArray = downloadSlots.withPermit { drive.get(id) }

    private suspend fun ensureActiveAccount() {
        coroutineContext.ensureActive()
        if (repository.currentSyncAccount() != accountId) throw CancellationException("Drive account changed")
    }

    private fun requireRevision(record: JSONObject, filename: String, articleId: String, operationId: String) {
        require(record.getInt("version") == VERSION)
        require(record.getLong("revision") > 0 && validId(articleId) && validId(operationId))
        require(filename == operationName(articleId, operationId))
    }

    companion object {
        const val KEY_SUCCESS = "last_success"
        private const val KEY_CURSOR = "cursor"
        private const val VERSION = 1
        private const val MARKDOWN = "primaryMarkdown"
        private const val OP_SUFFIX = ".json"
        private const val MAX_PARALLEL_DOWNLOADS = 4
        private const val MAX_PARALLEL_UPLOADS = 4
        private const val MAX_PARALLEL_ARTICLE_UPLOADS = 4

        fun lastSuccess(context: Context, accountId: String): Long = context.getSharedPreferences(
            "drive_sync_${digest(accountId.encodeToByteArray())}", Context.MODE_PRIVATE,
        ).getLong(KEY_SUCCESS, 0L)

        private fun operationName(articleId: String, operationId: String) = "$articleId-$operationId$OP_SUFFIX"
        private fun validId(value: String): Boolean = value.length in 1..128 && value.all { it.isLetterOrDigit() || it == '-' || it == '_' }
        private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
