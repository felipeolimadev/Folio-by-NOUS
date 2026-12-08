package com.felipeserver.nous_readitlater.sync

import android.content.Context
import com.felipeserver.nous_readitlater.ReaderApplication
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SyncChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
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
    private val preparedFileIds = linkedSetOf<String>()
    suspend fun sync() {
        ensureActiveAccount()
        reportProgress(null)
        pull()
        for (change in repository.readPendingSync(accountId)) {
            ensureActiveAccount()
            publish(change)
            repository.acknowledgeSync(accountId, listOf(change.operationId))
            val filename = operationName(change.articleId, change.operationId)
            check(state.edit().remove("upload:$filename").remove("id:$filename").commit())
        }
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
        prepared.forEach { applyPrepared(it) }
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
            prepared.forEach { applyPrepared(it) }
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
    private suspend fun prepareFiles(files: List<SyncFile>): List<PreparedFile> {
        val prepared = files
            .filter { !it.removed && it.name.endsWith(OP_SUFFIX) }
            .distinctBy { it.id }
            .filter { it.id !in preparedFileIds }
            .map { file ->
                preparedFileIds += file.id
                val record = JSONObject(drive.get(file.id).decodeToString())
                val articleId = record.getString("articleId")
                val operationId = record.getString("operationId")
                requireRevision(record, file.name, articleId, operationId)
                val fields = record.getJSONObject("fields").let { values ->
                    values.keys().asSequence().associateWith { key -> if (values.isNull(key)) null else values.getString(key) }
                }.toMutableMap()
                val body = record.optJSONObject("body")
                PreparedFile(articleId, operationId, record.getLong("revision"), fields, body)
            }
        return prepared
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
    private suspend fun applyPrepared(file: PreparedFile) {
        coroutineContext.ensureActive()
        val shouldRestoreBody = file.restoresBody && repository.needsSyncContent(
            accountId, file.articleId, file.revision, file.operationId,
        )
        if (file.restoresBody && !shouldRestoreBody && file.articleId !in completedDownloads) {
            if (plannedDownloads.remove(file.articleId)) reportProgress(plannedDownloads.size)
        }
        if (shouldRestoreBody) {
            val body = requireNotNull(file.body)
            val bytes = readVerified(body)
            val images = body.optJSONArray("images") ?: JSONArray()
            for (index in 0 until images.length()) {
                val image = images.getJSONObject(index)
                media.saveRestored(file.articleId, image.getString("ref"), image.getString("mime"), readVerified(image))
            }
            file.fields[MARKDOWN] = bytes.decodeToString()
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
                body.put("images", JSONArray().apply {
                    for (image in media.localImages(change.articleId, markdown)) {
                        val attachment = uploadBlob("media-${digest(image.bytes)}", image.mimeType, image.bytes)
                        put(attachment.put("ref", image.originalRef).put("mime", image.mimeType))
                    }
                })
                put("body", body)
            }
        }.toString().also { check(state.edit().putString(key, it).commit()) }
        uploadOnce(name, "application/json", serialized.encodeToByteArray())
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

    private suspend fun readVerified(reference: JSONObject): ByteArray {
        val bytes = drive.get(reference.getString("fileId"))
        check(digest(bytes) == reference.getString("sha256"))
        return bytes
    }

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

        fun lastSuccess(context: Context, accountId: String): Long = context.getSharedPreferences(
            "drive_sync_${digest(accountId.encodeToByteArray())}", Context.MODE_PRIVATE,
        ).getLong(KEY_SUCCESS, 0L)

        private fun operationName(articleId: String, operationId: String) = "$articleId-$operationId$OP_SUFFIX"
        private fun validId(value: String): Boolean = value.length in 1..128 && value.all { it.isLetterOrDigit() || it == '-' || it == '_' }
        private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
