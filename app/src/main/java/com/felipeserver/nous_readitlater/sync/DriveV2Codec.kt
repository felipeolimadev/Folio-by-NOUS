package com.felipeserver.nous_readitlater.sync

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** V2 compressed immutable segments and content-addressed media packs. */
internal object DriveV2Codec {
    const val PREFIX = "folio-v2-"
    const val LIMIT = 64 * 1024 * 1024
    const val PACK_TARGET = 4 * 1024 * 1024
    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }
    fun validId(id: String) = id.length in 1..128 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    fun array(values: Iterable<JSONObject>) = JSONArray().apply { values.forEach { put(it) } }
    fun objects(array: JSONArray): List<JSONObject> = (0 until array.length()).map { array.getJSONObject(it) }
    fun strings(array: JSONArray): Set<String> = (0 until array.length()).map { array.getString(it) }.toSet()
    fun encode(value: JSONObject): ByteArray {
        val raw = value.toString().encodeToByteArray()
        require(raw.size <= LIMIT) { "V2 document exceeds size limit" }
        return ByteArrayOutputStream().apply { GZIPOutputStream(this).use { it.write(raw) } }.toByteArray()
    }
    fun decode(bytes: ByteArray): JSONObject =
        JSONObject(GZIPInputStream(bytes.inputStream()).use { readBounded(it, LIMIT) }.decodeToString())
    fun readBounded(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(out.size().toLong() + n <= limit) { "V2 object exceeds size limit" }
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
    fun mediaPack(images: List<SyncLocalImage>): ByteArray = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { zip ->
            images.distinctBy { hash(it.bytes) }.sortedBy { hash(it.bytes) }.forEach { image ->
                val entry = ZipEntry(hash(image.bytes)).apply { time = 0L }
                zip.putNextEntry(entry)
                zip.write(image.bytes)
                zip.closeEntry()
            }
        }
    }.toByteArray()
    fun unpack(bytes: ByteArray, maxTotalBytes: Int = LIMIT): Map<String, ByteArray> {
        require(maxTotalBytes in 1..LIMIT)
        val result = linkedMapOf<String, ByteArray>()
        var total = 0
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(entry.name.matches(Regex("[0-9a-f]{64}")) && !entry.isDirectory && entry.name !in result)
                val data = readBounded(zip, minOf(20 * 1024 * 1024, maxTotalBytes - total))
                require(hash(data) == entry.name)
                total += data.size
                result[entry.name] = data
                zip.closeEntry()
            }
        }
        return result
    }
    /** Retain original operation ID and revision for every winning field, never resurrect deletes. */
    fun compact(ops: List<JSONObject>): List<JSONObject> = ops.groupBy { it.getString("articleId") }.values.flatMap { group ->
        val ordered = group.sortedWith(compareBy<JSONObject> { it.getLong("revision") }.thenBy { it.getString("operationId") })
        val tombstone = ordered.lastOrNull { it.getJSONObject("fields").optString("deleted") == "true" }
        if (tombstone != null) listOf(JSONObject().put("articleId", tombstone.getString("articleId"))
            .put("operationId", tombstone.getString("operationId")).put("revision", tombstone.getLong("revision"))
            .put("fields", JSONObject().put("deleted", "true")))
        else {
            val winners = linkedMapOf<String, JSONObject>()
            ordered.forEach { op -> op.getJSONObject("fields").keys().forEach { field -> winners[field] = op } }
            winners.entries.groupBy { it.value.getString("operationId") }.values.map { entries ->
                val op = entries.first().value
                val fields = JSONObject()
                entries.forEach { fields.put(it.key, it.value.getJSONObject("fields").get(it.key)) }
                JSONObject().put("articleId", op.getString("articleId")).put("operationId", op.getString("operationId"))
                    .put("revision", op.getLong("revision")).put("fields", fields).apply {
                        if (fields.has("primaryMarkdown") && op.has("packs")) put("packs", op.getJSONArray("packs"))
                    }
            }
        }
    }
    fun atomicWrite(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        java.io.FileOutputStream(temp).use { it.write(bytes); it.fd.sync() }
        java.nio.file.Files.move(temp.toPath(), file.toPath(),
            java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }
}
