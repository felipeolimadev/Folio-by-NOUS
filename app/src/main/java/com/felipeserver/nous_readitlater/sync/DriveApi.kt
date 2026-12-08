package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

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
    suspend fun create(id: String, name: String, mime: String, bytes: ByteArray)
    suspend fun get(id: String): ByteArray
    suspend fun startCursor(): String
    suspend fun listFiles(page: String? = null): DriveFilePage
    suspend fun findFile(name: String): DriveFileRef?
    suspend fun changes(cursor: String): DriveChangePage
}

/** Thin Drive v3 REST transport restricted to the appDataFolder collection. */
class DriveApi(private val token: String) : DriveSyncTransport {
    override suspend fun generateId(): String = requestJson("GET", "files/generateIds?count=1&space=appDataFolder")
        .getJSONArray("ids").getString(0)

    override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        val boundary = "nous-${UUID.randomUUID()}"
        val metadata = JSONObject().put("id", id).put("name", name)
            .put("mimeType", mime).put("parents", JSONArray().put("appDataFolder"))
            .toString().toByteArray(Charsets.UTF_8)
        val body = ByteArrayOutputStream().apply {
            write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
            write(metadata)
            write("\r\n--$boundary\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            write(bytes)
            write("\r\n--$boundary--".toByteArray())
        }.toByteArray()
        request("POST", "files?uploadType=multipart&fields=id,name,mimeType,modifiedTime", body,
            "multipart/related; boundary=$boundary", upload = true)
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

    override suspend fun findFile(name: String): DriveFileRef? {
        val escaped = name.replace("\\", "\\\\").replace("'", "\\'")
        val query = "files?q=${enc("'appDataFolder' in parents and trashed = false and name = '$escaped'")}" +
            "&spaces=appDataFolder&fields=files(id,name,mimeType,modifiedTime)&pageSize=2"
        return readFiles(requestJson("GET", query).optJSONArray("files")).firstOrNull()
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
        body: ByteArray? = null,
        contentType: String? = null,
        upload: Boolean = false,
    ): ByteArray =
        withContext(Dispatchers.IO) {
            val apiPath = if (upload) "upload/drive/v3" else "drive/v3"
            val connection = (URL("https://www.googleapis.com/$apiPath/$path").openConnection() as HttpURLConnection)
            try {
                connection.requestMethod = method
                connection.connectTimeout = 20_000
                connection.readTimeout = 60_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", contentType ?: "application/octet-stream")
                    connection.outputStream.use { it.write(body) }
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
                if (status !in 200..299) {
                    val apiError = runCatching { JSONObject(String(bytes, Charsets.UTF_8)).optJSONObject("error") }.getOrNull()
                    val message = apiError?.optString("message").orEmpty()
                    val reason = apiError?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason")
                        ?.takeIf(String::isNotBlank)
                    if (status == 401 || status == 403) throw DriveAuthorizationException(status, message, reason)
                    throw DriveApiException(status, message.ifBlank { "Drive request failed ($status)" }, reason)
                }
                bytes
            } finally {
                connection.disconnect()
            }
        }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
