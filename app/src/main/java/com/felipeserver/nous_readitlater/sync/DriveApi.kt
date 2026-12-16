package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Callback
import okhttp3.Call
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.net.URLEncoder

data class DriveFileRef(
    val id: String,
    val name: String,
    val mimeType: String? = null,
    val modifiedTime: String? = null,
    val removed: Boolean = false,
)

data class DriveFilePage(val files: List<DriveFileRef>, val nextPage: String?)
data class DriveChangeRef(val id: String, val name: String, val removed: Boolean)
data class DriveChangePage(
    val files: List<DriveChangeRef>,
    val nextPage: String?,
    val newStartCursor: String?,
)

open class DriveApiException(val statusCode: Int, message: String, val reason: String? = null) : Exception(message)
class InvalidDriveCursorException : DriveApiException(410, "Drive change cursor expired")
class DriveAuthorizationException(statusCode: Int, message: String, reason: String? = null) : DriveApiException(statusCode, message, reason)

interface DriveSyncTransport {
    suspend fun generateId(): String
    suspend fun generateIds(count: Int): List<String> = List(count) { generateId() }
    suspend fun create(id: String, name: String, mime: String, bytes: ByteArray)
    suspend fun get(id: String): ByteArray
    suspend fun startCursor(): String
    suspend fun listFiles(page: String? = null): DriveFilePage
    suspend fun findFile(name: String): DriveFileRef?
    /** Bounded exact-name alternatives; older transports may return one. */
    suspend fun findFiles(name: String, limit: Int): List<DriveFileRef> {
        require(limit in 1..32)
        return listOfNotNull(findFile(name))
    }
    suspend fun changes(cursor: String): DriveChangePage
}

/** Thin Drive v3 REST transport restricted to the appDataFolder collection. */
class DriveApi(private val token: String) : DriveSyncTransport {
    override suspend fun generateId(): String = generateIds(1).single()
    override suspend fun generateIds(count: Int): List<String> {
        require(count in 1..1000)
        val ids = requestJson("GET", "files/generateIds?count=$count&space=appDataFolder").getJSONArray("ids")
        return (0 until ids.length()).map { ids.getString(it) }.also { require(it.size == count) }
    }

    override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        val metadata = JSONObject().put("id", id).put("name", name)
            .put("mimeType", mime).put("parents", JSONArray().put("appDataFolder"))
            .toString()
        val body = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody("application/json; charset=UTF-8".toMediaType()))
            .addPart(bytes.toRequestBody(mime.toMediaType())).build()
        request("POST", "files?uploadType=multipart&fields=id", body, upload = true)
    }

    override suspend fun get(id: String): ByteArray = request("GET", "files/${enc(id)}?alt=media")

    override suspend fun startCursor(): String = requestJson("GET", "changes/startPageToken")
        .getString("startPageToken")

    override suspend fun listFiles(page: String?): DriveFilePage {
        val query = buildString {
            append("files?q=").append(enc("'appDataFolder' in parents and trashed = false"))
            append("&spaces=appDataFolder&fields=nextPageToken,files(id,name,mimeType,modifiedTime)&pageSize=1000")
            if (page != null) append("&pageToken=").append(enc(page))
        }
        val json = requestJson("GET", query)
        return DriveFilePage(readFiles(json.optJSONArray("files")), json.optString("nextPageToken").takeIf(String::isNotEmpty))
    }

    override suspend fun findFile(name: String): DriveFileRef? = findFiles(name, 1).firstOrNull()

    override suspend fun findFiles(name: String, limit: Int): List<DriveFileRef> {
        require(limit in 1..32)
        val escaped = name.replace("\\", "\\\\").replace("'", "\\'")
        val query = "files?q=" + enc("'appDataFolder' in parents and trashed = false and name = '" + escaped + "'") +
            "&spaces=appDataFolder&fields=files(id,name,mimeType,modifiedTime)&pageSize=" + limit
        return readFiles(requestJson("GET", query).optJSONArray("files")).take(limit)
    }

    override suspend fun changes(cursor: String): DriveChangePage {
        val json = try {
            requestJson("GET", "changes?pageToken=${enc(cursor)}&spaces=appDataFolder&includeRemoved=true&fields=nextPageToken,newStartPageToken,changes(fileId,removed,file(id,name,mimeType,modifiedTime))&pageSize=1000")
        } catch (e: DriveApiException) {
            if (e.statusCode == 410) throw InvalidDriveCursorException()
            throw e
        }
        val changes = json.optJSONArray("changes") ?: JSONArray()
        val refs = (0 until changes.length()).mapNotNull { i ->
            val item = changes.optJSONObject(i) ?: return@mapNotNull null
            val fileId = item.optString("fileId").takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val file = item.optJSONObject("file")
            DriveChangeRef(fileId, file?.optString("name").orEmpty(), item.optBoolean("removed"))
        }
        return DriveChangePage(refs, json.optString("nextPageToken").takeIf(String::isNotEmpty),
            json.optString("newStartPageToken").takeIf(String::isNotEmpty))
    }

    private suspend fun readFiles(array: JSONArray?): List<DriveFileRef> = withContext(Dispatchers.IO) {
        val values = array ?: JSONArray()
        (0 until values.length()).mapNotNull { i ->
            values.optJSONObject(i)?.let { f ->
                f.optString("id").takeIf(String::isNotEmpty)?.let { id ->
                    DriveFileRef(id, f.optString("name"), f.optString("mimeType").takeIf(String::isNotEmpty),
                        f.optString("modifiedTime").takeIf(String::isNotEmpty))
                }
            }
        }
    }

    private suspend fun requestJson(method: String, path: String): JSONObject =
        JSONObject(String(request(method, path), Charsets.UTF_8))

    private suspend fun request(
        method: String,
        path: String,
        body: okhttp3.RequestBody? = null,
        upload: Boolean = false,
    ): ByteArray {
        val apiPath = if (upload) "upload/drive/v3" else "drive/v3"
        val req = Request.Builder().url("https://www.googleapis.com/$apiPath/$path")
            .header("Authorization", "Bearer $token").method(method, body).build()
        repeat(4) { attempt ->
            try { return execute(req) } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val retryable = e is IOException || e is DriveApiException &&
                    (e.statusCode == 429 || e.statusCode in 500..599 ||
                        e.reason in setOf("rateLimitExceeded", "userRateLimitExceeded"))
                if (!retryable || attempt == 3) throw e
                delay(250L * (1L shl attempt) + kotlin.random.Random.nextLong(250L))
            }
        }
        error("Unreachable")
    }

    private suspend fun execute(request: Request): ByteArray = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }
            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        val limit = if (it.isSuccessful) DriveV2Codec.LIMIT else 64 * 1024
                        val bytes = it.body?.byteStream()?.use { stream -> DriveV2Codec.readBounded(stream, limit) } ?: ByteArray(0)
                        if (!it.isSuccessful) {
                            val error = runCatching { JSONObject(bytes.decodeToString()).optJSONObject("error") }.getOrNull()
                            val reason = error?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason")
                            val message = "Drive HTTP " + it.code
                            throw if (it.code == 401 || it.code == 403) DriveAuthorizationException(it.code, message, reason)
                                else DriveApiException(it.code, message, reason)
                        }
                        if (continuation.isActive) continuation.resume(bytes)
                    }
                } catch (e: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            }
        })
    }

    companion object {
        // Shared pool with HTTP/2 multiplexing, transparent gzip and cancellation.
        private val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS).build()
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
