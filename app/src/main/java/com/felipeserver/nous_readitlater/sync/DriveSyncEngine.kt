package com.felipeserver.nous_readitlater.sync

import android.content.Context
import android.util.Log
import com.felipeserver.nous_readitlater.ReaderApplication
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SyncChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * V2: inline compressed text and compacted operations, optional independent media packs,
 * durable outgoing journal, change cursor and immutable covering checkpoints.
 * V1 files are deliberately ignored and never deleted.
 */
internal class DriveSyncEngine(
    context: Context,
    private val accountId: String,
    private val drive: DriveSyncTransport,
    private val repository: ArticleRepository = (context.applicationContext as ReaderApplication).articleRepository,
    private val snapshotInterval: Int = 128,
    private val onDownloadProgress: (DriveDownloadProgress) -> Unit = {},
) {
    private val app = context.applicationContext
    private val media = SyncMediaStore(app)
    private val accountHash = DriveV2Codec.hash(accountId.encodeToByteArray())
    private val state = app.getSharedPreferences("drive_v2_" + accountHash, Context.MODE_PRIVATE)
    private val root = File(app.filesDir, "drive-v2/" + accountHash)
    private val cache = File(root, "documents")
    private val journal = File(root, "outgoing")
    private val mediaQueue = File(root, "media")
    private val lateInbox = DriveLateMediaInbox(File(app.filesDir, "drive-late-inbox"), accountId)
    private val lateOrigins = DriveLateMediaOrigins(File(app.filesDir, "drive-late-origins"), accountId)
    private val lateJournal = DriveLateMediaJournal(File(app.filesDir, "drive-late-outgoing"), accountId)
    private val slots = Semaphore(8)
    private val seen = linkedSetOf<String>()
    private val packIndex = mutableMapOf<String, String>()
    private val verifiedLatePacks = mutableMapOf<String, String>()
    private val reservedIds = ArrayDeque<String>()
    private val requests = AtomicInteger()
    private val bytesIn = AtomicLong()
    private val bytesOut = AtomicLong()
    private var restored = 0

    /** True requests another bounded page, not an assertion of media completeness. */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        active()
        val started = System.nanoTime()
        root.mkdirs()
        requests.set(0); bytesIn.set(0); bytesOut.set(0); restored = 0
        seen.clear()
        packIndex.clear()
        verifiedLatePacks.clear()
        seen.addAll(state.getStringSet("seen", emptySet()).orEmpty())
        onDownloadProgress(DriveDownloadProgress(null, 0))
        pull()
        publishJournal()
        publishPending()
        val morePublication = publishLateMedia()
        maybeSnapshot()
        val rediscoveryFailure = auditLateDiscovery()
        val discovery = fetchLateDiscoveries()
        val legacyAuditFailure = auditV2BodyMedia()
        val legacyFailure = restoreMedia()
        val auditFailure = auditLateReceipts()
        val moreReception = restoreLateMedia()
        val remoteAuditFailure = auditRemoteLatePacks()
        rediscoveryFailure?.let { throw it }
        discovery.second?.let { throw it }
        auditFailure?.let { throw it }
        legacyAuditFailure?.let { throw it }
        legacyFailure?.let { throw it }
        remoteAuditFailure?.let { throw it }
        active()
        onDownloadProgress(DriveDownloadProgress(restored, restored))
        check(state.edit().putLong(KEY_SUCCESS, System.currentTimeMillis()).commit())
        Log.i("FolioSyncV2", "elapsedMs=" + (System.nanoTime() - started) / 1_000_000 +
            " requests=" + requests.get() + " downloadBytes=" + bytesIn.get() + " uploadBytes=" + bytesOut.get())
        morePublication || moreReception || discovery.first
    }

    private suspend fun active() {
        coroutineContext.ensureActive()
        if (repository.currentSyncAccount() != accountId) throw CancellationException("Drive account changed")
    }

    private suspend fun <T> call(block: suspend () -> T): T = slots.withPermit {
        active()
        requests.incrementAndGet()
        block()
    }
    private suspend fun get(id: String): ByteArray = call { drive.get(id) }.also { bytesIn.addAndGet(it.size.toLong()) }
    private suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        call { createOrVerify(drive, id, name, mime, bytes) }
        bytesOut.addAndGet(bytes.size.toLong())
    }
    private fun persist(cursor: String? = null, snapshotCount: Int? = null) {
        val edit = state.edit().putStringSet("seen", seen.toSet())
        if (cursor != null) edit.putString("cursor", cursor)
        if (snapshotCount != null) edit.putInt("snapshot_count", snapshotCount)
        check(edit.commit())
    }
    private fun cacheFile(id: String) = File(cache, DriveV2Codec.hash(id.encodeToByteArray()) + ".gz")
    private fun saveDoc(id: String, doc: JSONObject) {
        DriveV2Codec.atomicWrite(cacheFile(id), DriveV2Codec.encode(JSONObject().put("id", id).put("doc", doc)))
    }

    private suspend fun pull() {
        val cursor = state.getString("cursor", null)
        if (cursor != null && state.getBoolean("late_inbox_discovered", false)) {
            try { drain(cursor); return } catch (_: InvalidDriveCursorException) { /* rescan */ }
        }
        val start = call { drive.startCursor() }
        var page: String? = null
        val refs = mutableListOf<DriveFileRef>()
        do {
            val batch = call { drive.listFiles(page) }
            refs += batch.files.filter { !it.removed && it.name.startsWith(DriveV2Codec.PREFIX) }
            page = batch.nextPage
        } while (page != null)
        refs.filter { it.name.startsWith(PACK) }.forEach { packIndex[it.name] = it.id }
        // Snapshot coverage uses exact segment IDs, not timestamps or a global last-writer pointer.
        val newest = refs.filter { it.name.startsWith(SNAPSHOT) }.maxByOrNull { it.modifiedTime.orEmpty() }
        if (newest != null && !cacheFile(newest.id).isFile) {
            val doc = document(newest.id, newest.name, SNAPSHOT)
            apply(DriveV2Codec.objects(doc.getJSONArray("ops")))
            saveDoc(newest.id, doc)
            seen.addAll(DriveV2Codec.strings(doc.getJSONArray("covered")))
            persist(snapshotCount = seen.size)
        }
        receive(refs.filter { it.name.startsWith(SEGMENT) })
        receiveLateDescriptors(refs)
        drain(start)
        // Existing installations must enumerate previously ignored descriptors
        // once. Mark discovery only after both enumeration and drain succeed.
        check(state.edit().putBoolean("late_inbox_discovered", true)
            .remove("late_rediscovery_page")
            .putLong("late_rediscovery_completed", System.currentTimeMillis())
            .putLong("late_remote_audit_completed", System.currentTimeMillis())
            .remove("late_remote_audit_cursor").commit())
    }

    private suspend fun drain(start: String) {
        var cursor = start
        while (true) {
            val page = call { drive.changes(cursor) }
            page.files.filter { !it.removed && it.name.startsWith(PACK) }.forEach { packIndex[it.name] = it.id }
            receive(page.files.filter { !it.removed && it.name.startsWith(SEGMENT) }.map { DriveFileRef(it.id, it.name) })
            receiveLateDescriptors(page.files.filter { !it.removed }.map { DriveFileRef(it.id, it.name) })
            val next = page.nextPage
            persist(next ?: requireNotNull(page.newStartCursor))
            if (next == null) return
            cursor = next
        }
    }

    /** Acknowledge the text cursor only after durable discovery. Invalid
     * object names are not descriptors; no network or unbounded name storage. */
    private suspend fun receiveLateDescriptors(refs: List<DriveFileRef>) {
        for (ref in refs.filter { it.name.startsWith(DriveLateMediaCodec.PREFIX) }.distinctBy { it.id to it.name }) {
            active()
            if (!DriveV2Codec.validId(ref.id) ||
                !Regex("[a-f0-9]{64}").matches(ref.name.removePrefix(DriveLateMediaCodec.PREFIX))) continue
            lateInbox.discover(ref.name, ref.id)
        }
    }

    /** Revisit the remote inventory periodically, one page per session.
     * A deleted receipt or damaged discovery may otherwise be invisible
     * after the changes cursor has moved past its original object. Do not
     * reapply text or chain workers solely to sweep the inventory. */
    private suspend fun auditLateDiscovery(): Exception? {
        val page = state.getString("late_rediscovery_page", null)
        val completed = state.getLong("late_rediscovery_completed", 0L)
        val now = System.currentTimeMillis()
        if (page == null && completed > 0 && now >= completed &&
            now - completed < LATE_REDISCOVERY_INTERVAL) return null
        return try {
            val batch = call { drive.listFiles(page) }
            receiveLateDescriptors(batch.files.filterNot { it.removed })
            active()
            val edit = state.edit()
            if (batch.nextPage == null) {
                edit.remove("late_rediscovery_page")
                    .putLong("late_rediscovery_completed", System.currentTimeMillis())
            } else edit.putString("late_rediscovery_page", batch.nextPage)
            check(edit.commit())
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // A page token may expire between periodic sessions. Restart
            // next time without touching the independent changes cursor.
            if (page != null && failure is DriveApiException &&
                failure.statusCode in setOf(400, 410)) {
                check(state.edit().remove("late_rediscovery_page")
                    .remove("late_rediscovery_completed").commit())
            }
            failure
        }
    }

    /** Bounded independently checkpointed descriptor downloads. A failed
     * item cannot prevent text cursor advancement or later media downloads. */
    private suspend fun fetchLateDiscoveries(): Pair<Boolean, Exception?> {
        val after = state.getString("late_discovery_cursor", "").orEmpty()
        val keys = lateInbox.discoveryPage(after, 16)
        var firstFailure: Exception? = null
        for (key in keys) {
            active()
            try {
                lateInbox.fetchDiscovered(key) { id -> get(id).also { active() } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (firstFailure == null) firstFailure = failure
            }
            check(state.edit().putString("late_discovery_cursor", key).commit())
        }
        val more = keys.isNotEmpty() && lateInbox.discoveryPage(keys.last(), 1).isNotEmpty()
        if (!more) check(state.edit().putString("late_discovery_cursor", "").commit())
        return more to firstFailure
    }

    private suspend fun recoverLateDescriptor(name: String): ByteArray {
        val ref = call { drive.findFile(name) }
            ?: throw java.io.IOException("Late media descriptor unavailable")
        val bytes = get(ref.id)
        // repairRecord validates the exact name, checksum and descriptor
        // schema before committing any bytes to the local queue.
        active()
        return bytes
    }

    /** Review a bounded number of old receipts per sync. Do not chain
     * workers simply to sweep all historical receipts; periodic sync
     * revisits them. Reopened items use the normal durable inbox/gate. */
    private suspend fun auditLateReceipts(): Exception? {
        val after = state.getString("late_receipt_cursor", "").orEmpty()
        val keys = lateInbox.completedPage(after, 16)
        var firstFailure: Exception? = null
        for (key in keys) {
            active()
            try {
                lateInbox.repairRecord(key, completedRecord = true, fetch = ::recoverLateDescriptor)
                lateInbox.reopenIfNeeded(key) { repository.lateMediaNeedsRepair(accountId, it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (firstFailure == null) firstFailure = failure
            }
            check(state.edit().putString("late_receipt_cursor", key).commit())
        }
        if (keys.isEmpty() || lateInbox.completedPage(keys.last(), 1).isEmpty()) {
            check(state.edit().putString("late_receipt_cursor", "").commit())
        }
        return firstFailure
    }

    /** Immutable descriptors keep the original pack ID. If that object
     * disappeared or has wrong bytes, look for an identical content-addressed
     * copy within this account. Never substitute a different image or hash.
     * Network/auth failures propagate; only 404 or mismatched bytes permit
     * fallback. The inbox still checks the ZIP structure and image digest. */
    private suspend fun findVerifiedPack(
        originalId: String, hash: String, maxBytes: Int, tried: MutableSet<String>,
    ): ByteArray? {
        require(DriveV2Codec.validId(originalId) && Regex("[a-f0-9]{64}").matches(hash))
        suspend fun candidate(id: String): ByteArray? {
            if (!DriveV2Codec.validId(id) || !tried.add(id)) return null
            val bytes = try { get(id) } catch (failure: DriveApiException) {
                if (failure.statusCode == 404) return null else throw failure
            }
            return bytes.takeIf { it.size in 1..maxBytes && DriveV2Codec.hash(it) == hash }
        }
        candidate(originalId)?.let { return it }
        val name = PACK + hash
        val cached = listOfNotNull(packIndex[name], state.getString("pack:" + hash, null))
        for (id in cached.distinct()) candidate(id)?.let { return it }
        for (ref in call { drive.findFiles(name, 16) }.filter { it.name == name }.take(16)) {
            candidate(ref.id)?.let { return it }
        }
        return null
    }

    private suspend fun fetchLatePack(descriptor: DriveLateImage): ByteArray {
        val tried = mutableSetOf<String>()
        findVerifiedPack(descriptor.packId, descriptor.packHash, 21 * 1024 * 1024, tried)?.let { return it }
        val name = PACK + descriptor.packHash
        // No verified remote copy exists among the bounded candidates.
        // Rebuild only from a current, witnessed/published mapping and only
        // if the deterministic ZIP reproduces the descriptor's exact hash.
        val local = repository.readLatePackRepairImage(accountId, descriptor)
        if (local != null) {
            val rebuilt = DriveV2Codec.mediaPack(listOf(local))
            if (rebuilt.size in 1..21 * 1024 * 1024 && DriveV2Codec.hash(rebuilt) == descriptor.packHash) {
                DriveLateMediaCodec.verifiedBytes(descriptor, rebuilt)
                val id = call { drive.generateId() }
                require(DriveV2Codec.validId(id) && id !in tried)
                active()
                if (repository.latePackRepairAllowed(accountId, descriptor)) {
                    // Immutable replacement, never overwrite the bad ID.
                    // If interrupted after create, a later attempt finds the
                    // identical bytes by name. The old descriptor stays valid.
                    create(id, name, "application/zip", rebuilt)
                    packIndex[name] = id
                    verifiedLatePacks[descriptor.packHash] = id
                    check(state.edit().putString("pack:" + descriptor.packHash, id).commit())
                    return rebuilt
                }
            }
        }
        throw java.io.IOException("Verified late media pack unavailable")
    }

    /** Proactive repair is deliberately much slower than ordinary sync.
     * Inspect at most eight receipts and audit at most one eligible pack
     * per session. Verify actual remote bytes, not just filename metadata.
     * Never audit or upload a superseded/unproven local mapping. */
    private suspend fun auditRemoteLatePacks(): Exception? {
        val after = state.getString("late_remote_audit_cursor", "").orEmpty()
        val completed = state.getLong("late_remote_audit_completed", 0L)
        val now = System.currentTimeMillis()
        if (after.isEmpty() && completed > 0 && now >= completed &&
            now - completed < LATE_REMOTE_AUDIT_INTERVAL) return null
        val keys = lateInbox.completedPage(after, 8)
        var last = after
        var failure: Exception? = null
        for (key in keys) {
            active()
            var audited = false
            try {
                val descriptor = lateInbox.completedDescriptor(key)
                if (descriptor != null && repository.latePackRepairAllowed(accountId, descriptor)) {
                    audited = true
                    val bytes = fetchLatePack(descriptor)
                    DriveLateMediaCodec.verifiedBytes(descriptor, bytes)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error
            }
            last = key
            check(state.edit().putString("late_remote_audit_cursor", key).commit())
            if (audited || failure != null) break
        }
        if (keys.isEmpty() || lateInbox.completedPage(last, 1).isEmpty()) {
            check(state.edit().remove("late_remote_audit_cursor")
                .putLong("late_remote_audit_completed", System.currentTimeMillis()).commit())
        }
        return failure
    }

    /** Bounded independent maintenance cursor. Errors retain the descriptor;
     * do not falsely report successful sync when media transfer failed. */
    private suspend fun restoreLateMedia(): Boolean {
        val after = state.getString("late_inbox_cursor", "").orEmpty()
        val keys = lateInbox.page(after, 16)
        var firstFailure: Exception? = null
        for (key in keys) {
            active()
            try {
                lateInbox.repairRecord(key, completedRecord = false, fetch = ::recoverLateDescriptor)
                lateInbox.process(key,
                    association = { repository.lateMediaAssociation(accountId, it) },
                    fetchPack = ::fetchLatePack,
                    restore = { descriptor, bytes -> repository.restoreLateMedia(accountId, descriptor, bytes) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (firstFailure == null) firstFailure = failure
            }
            check(state.edit().putString("late_inbox_cursor", key).commit())
        }
        val more = keys.isNotEmpty() && lateInbox.page(keys.last(), 1).isNotEmpty()
        if (!more) check(state.edit().putString("late_inbox_cursor", "").commit())
        firstFailure?.let { throw it }
        return more
    }

    private suspend fun document(id: String, name: String, prefix: String): JSONObject {
        val bytes = get(id)
        require(name == prefix + DriveV2Codec.hash(bytes)) { "V2 object checksum mismatch" }
        return DriveV2Codec.decode(bytes).also {
            require(it.getInt("version") == 2)
            require(it.getString("kind") == if (prefix == SNAPSHOT) "snapshot" else "segment")
        }
    }

    private suspend fun receive(refs: List<DriveFileRef>) {
        // Bounded batches for memory; requests are scheduled independently inside each batch.
        refs.distinctBy { it.id }.filter { it.id !in seen }.chunked(8).forEach { group ->
            val downloaded = coroutineScope { group.map { ref -> async {
                ref.id to document(ref.id, ref.name, SEGMENT)
            } }.awaitAll() }
            apply(downloaded.flatMap { DriveV2Codec.objects(it.second.getJSONArray("ops")) })
            downloaded.forEach { (id, doc) -> saveDoc(id, doc); seen += id }
            persist()
        }
    }

    private suspend fun apply(ops: List<JSONObject>) {
        active()
        val compacted = DriveV2Codec.compact(ops)
        val changedBodies = mutableSetOf<String>()
        compacted.forEach { op ->
            val id = op.getString("operationId")
            val article = op.getString("articleId")
            require(DriveV2Codec.validId(id) && DriveV2Codec.validId(article) && op.getLong("revision") > 0)
            if (op.getJSONObject("fields").has("primaryMarkdown") &&
                repository.needsSyncContent(accountId, article, op.getLong("revision"), id)) {
                changedBodies += article
                // Queue before text commit. Restart can restore media even if the cursor advanced.
                if (op.has("packs")) {
                    val entry = JSONObject().put("articleId", article).put("operationId", id)
                        .put("revision", op.getLong("revision")).put("packs", op.getJSONArray("packs"))
                    DriveV2Codec.atomicWrite(File(mediaQueue, id + ".gz"), DriveV2Codec.encode(entry))
                }
            }
        }
        if (changedBodies.isNotEmpty()) onDownloadProgress(DriveDownloadProgress(restored + changedBodies.size, restored))
        compacted.map(::toChange).chunked(128).forEach { repository.applyRemoteSync(accountId, it) }
        restored += changedBodies.size
        onDownloadProgress(DriveDownloadProgress(restored, restored))
    }

    private fun toChange(op: JSONObject): SyncChange {
        val fields = op.getJSONObject("fields")
        return SyncChange(op.getString("articleId"), op.getString("operationId"), op.getLong("revision"),
            fields.keys().asSequence().associateWith { if (fields.isNull(it)) null else fields.getString(it) })
    }

    private suspend fun publishPending() {
        // Do not monopolize a Worker indefinitely if new writes arrive while syncing.
        repeat(32) {
            active()
            val pending = repository.readPendingSync(accountId, limit = 64)
            if (pending.isEmpty()) return
            val batch = mutableListOf<SyncChange>()
            var size = 0L
            for (change in pending) {
                val estimated = change.fields.values.sumOf { (it?.length ?: 0).toLong() * 3L } + 512
                if (batch.isNotEmpty() && (batch.size >= 64 || size + estimated > 2L * 1024 * 1024)) break
                batch += change
                size += estimated
            }
            stage(batch)
            publishJournal()
        }
    }

    /** Verify immutable pack content, not merely its claimed filename.
     * Cache verification only within this serialized session. */
    private suspend fun verifyLatePack(id: String, bytes: ByteArray): Boolean {
        val hash = DriveV2Codec.hash(bytes)
        if (verifiedLatePacks[hash] == id) return true
        val matches = try { get(id).contentEquals(bytes) }
        catch (failure: DriveApiException) {
            if (failure.statusCode == 404) false else throw failure
        }
        if (matches) verifiedLatePacks[hash] = id
        else {
            if (packIndex[PACK + hash] == id) packIndex.remove(PACK + hash)
            if (state.getString("pack:" + hash, null) == id) {
                check(state.edit().remove("pack:" + hash).commit())
            }
        }
        return matches
    }

    private suspend fun reusableLatePack(hash: String, bytes: ByteArray): String? {
        val name = PACK + hash
        val candidates = listOfNotNull(verifiedLatePacks[hash], packIndex[name], state.getString("pack:" + hash, null))
            .distinct()
        for (id in candidates) if (verifyLatePack(id, bytes)) return id
        val remote = call { drive.findFile(name) }?.id ?: return null
        return remote.takeIf { it !in candidates && verifyLatePack(it, bytes) }
    }

    /** Resume the exact in-flight bytes first. Only proven, still-current
     * locally acquired images can create new independent descriptors. */
    private suspend fun publishLateMedia(): Boolean {
        suspend fun resume(): LateMediaPublish = lateJournal.publish(drive,
            upload = { id, name, mime, bytes ->
                create(id, name, mime, bytes)
                if (name.startsWith(PACK)) {
                    val hash = name.removePrefix(PACK)
                    verifiedLatePacks[hash] = id
                    packIndex[name] = id
                    check(state.edit().putString("pack:" + hash, id).commit())
                }
            },
            verifyExistingPack = ::verifyLatePack) {
            active()
            repository.lateMediaPublicationAssociation(accountId, it)
        }
        when (resume()) {
            LateMediaPublish.DEFERRED -> return false
            LateMediaPublish.RESELECT -> {
                // A damaged journal is not proof of an acknowledged
                // origin. Revisit the full origin pass; only current,
                // independently verified mappings may stage new work.
                check(state.edit().putString("late_publish_cursor", "").commit())
            }
            else -> Unit
        }
        val after = state.getString("late_publish_cursor", "").orEmpty()
        val keys = lateOrigins.page(after, 8)
        for (key in keys) {
            active()
            val origin = lateOrigins.read(key)
            if (origin != null && !lateJournal.publishedIdentity(origin.identity())) {
                val image = repository.readProvenLateImage(accountId, origin)
                if (image != null) {
                    val pack = DriveV2Codec.mediaPack(listOf(image))
                    val hash = DriveV2Codec.hash(pack)
                    val existing = reusableLatePack(hash, pack)
                    val count = if (existing == null) 2 else 1
                    val ids = call { drive.generateIds(count) }
                    require(ids.size == count && ids.distinct().size == count)
                    val descriptor = DriveLateImage(origin.body, origin.reference, origin.mime, origin.imageHash,
                        hash, existing ?: ids[0])
                    if (lateJournal.stage(descriptor, ids.last(), pack, reusePack = existing != null)) {
                        when (resume()) {
                            LateMediaPublish.DEFERRED, LateMediaPublish.RESELECT -> return false
                            else -> Unit
                        }
                    }
                }
            }
            check(state.edit().putString("late_publish_cursor", key).commit())
        }
        val more = keys.isNotEmpty() && lateOrigins.page(keys.last(), 1).isNotEmpty()
        if (!more) check(state.edit().putString("late_publish_cursor", "").commit())
        return more
    }

    private suspend fun stage(batch: List<SyncChange>) {
        check(!journal.exists())
        val staging = File(root, "outgoing-stage")
        staging.deleteRecursively()
        check(staging.mkdirs())
        val files = mutableListOf<JSONObject>()
        val ops = mutableListOf<JSONObject>()
        val stagedPacks = mutableMapOf<String, String>()
        suspend fun reserve(): String {
            if (reservedIds.isEmpty()) reservedIds.addAll(call { drive.generateIds(64) })
            return reservedIds.removeFirst()
        }
        suspend fun stageFile(name: String, bytes: ByteArray, mime: String): String {
            val id = reserve()
            val local = "object-" + files.size
            DriveV2Codec.atomicWrite(File(staging, local), bytes)
            files += JSONObject().put("id", id).put("name", name).put("mime", mime).put("local", local)
            return id
        }
        val raw = batch.map { change ->
            JSONObject().put("articleId", change.articleId).put("operationId", change.operationId)
                .put("revision", change.revision).put("fields", JSONObject().apply {
                    change.fields.forEach { (field, value) -> put(field, value ?: JSONObject.NULL) }
                })
        }
        for (op in DriveV2Codec.compact(raw)) {
            val article = op.getString("articleId")
            val fields = op.getJSONObject("fields")
            if (fields.has("primaryMarkdown") && !fields.isNull("primaryMarkdown")) {
                val packs = mutableListOf<JSONObject>()
                val images = media.localImages(article, fields.getString("primaryMarkdown"))
                    .filter { it.bytes.isNotEmpty() && it.bytes.size <= 20 * 1024 * 1024 && it.mimeType.startsWith("image/") }
                val groups = mutableListOf<List<SyncLocalImage>>()
                var group = mutableListOf<SyncLocalImage>()
                var total = 0L
                for (image in images) {
                    if (group.isNotEmpty() && total + image.bytes.size > DriveV2Codec.PACK_TARGET) {
                        groups += group; group = mutableListOf(); total = 0
                    }
                    group += image; total += image.bytes.size
                }
                if (group.isNotEmpty()) groups += group
                for (items in groups) {
                    val bytes = DriveV2Codec.mediaPack(items)
                    val hash = DriveV2Codec.hash(bytes)
                    val name = PACK + hash
                    val id = stagedPacks[name] ?: packIndex[name] ?: state.getString("pack:" + hash, null)
                        ?: call { drive.findFile(name) }?.id ?: stageFile(name, bytes, "application/zip")
                    stagedPacks[name] = id
                    packs += JSONObject().put("id", id).put("hash", hash).put("images",
                        DriveV2Codec.array(items.map { image ->
                            JSONObject().put("ref", image.originalRef).put("mime", image.mimeType)
                                .put("hash", DriveV2Codec.hash(image.bytes))
                        }))
                }
                if (packs.isNotEmpty()) op.put("packs", DriveV2Codec.array(packs))
            }
            ops += op
        }
        val doc = JSONObject().put("version", 2).put("kind", "segment").put("ops", DriveV2Codec.array(ops))
        val bytes = DriveV2Codec.encode(doc)
        stageFile(SEGMENT + DriveV2Codec.hash(bytes), bytes, "application/gzip")
        DriveV2Codec.atomicWrite(File(staging, "manifest.json"), JSONObject()
            .put("files", DriveV2Codec.array(files)).put("ack", JSONArray(batch.map { it.operationId }))
            .toString().encodeToByteArray())
        java.nio.file.Files.move(staging.toPath(), journal.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }

    private suspend fun publishJournal() {
        if (!journal.isDirectory) return
        active()
        val manifest = JSONObject(File(journal, "manifest.json").readText())
        val files = DriveV2Codec.objects(manifest.getJSONArray("files"))
        suspend fun upload(file: JSONObject) {
            val id = file.getString("id")
            val name = file.getString("name")
            val bytes = File(journal, file.getString("local")).readBytes()
            require(name.endsWith(DriveV2Codec.hash(bytes)))
            create(id, name, file.getString("mime"), bytes)
        }
        // Limit memory to three packs in flight; publish the descriptor only after all packs exist.
        files.dropLast(1).chunked(3).forEach { batch ->
            coroutineScope { batch.map { async { upload(it) } }.awaitAll() }
        }
        files.dropLast(1).forEach {
            val name = it.getString("name")
            val id = it.getString("id")
            packIndex[name] = id
            check(state.edit().putString("pack:" + name.removePrefix(PACK), id).commit())
        }
        val segment = files.last()
        upload(segment)
        val id = segment.getString("id")
        val doc = DriveV2Codec.decode(File(journal, segment.getString("local")).readBytes())
        saveDoc(id, doc)
        seen += id
        persist()
        active()
        repository.acknowledgeSync(accountId, DriveV2Codec.strings(manifest.getJSONArray("ack")).toList())
        // Atomic rename avoids leaving a half-deleted active journal on process death.
        val completed = File(root, "outgoing-complete")
        completed.deleteRecursively()
        java.nio.file.Files.move(journal.toPath(), completed.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        completed.deleteRecursively()
    }

    private suspend fun maybeSnapshot() {
        if (seen.size - state.getInt("snapshot_count", 0) < snapshotInterval) return
        // Never claim coverage for a missing document. Snapshot is optional; old segments remain safe.
        val coverage = linkedSetOf<String>()
        var ops = emptyList<JSONObject>()
        var estimated = 0L
        for (file in cache.listFiles().orEmpty().filter { it.extension == "gz" }) {
            val wrapper = DriveV2Codec.decode(file.readBytes())
            val doc = wrapper.getJSONObject("doc")
            val id = wrapper.getString("id")
            if (doc.getString("kind") == "snapshot") coverage.addAll(DriveV2Codec.strings(doc.getJSONArray("covered")))
            else if (id in seen) coverage += id else continue
            val incoming = DriveV2Codec.objects(doc.getJSONArray("ops"))
            estimated += incoming.sumOf { it.toString().length.toLong() * 3L }
            if (estimated > 24L * 1024 * 1024) return // bounded checkpoint work, no destructive compaction
            ops = DriveV2Codec.compact(ops + incoming)
        }
        if (coverage != seen) return
        val doc = JSONObject().put("version", 2).put("kind", "snapshot")
            .put("covered", JSONArray(coverage.sorted())).put("ops", DriveV2Codec.array(ops))
        val bytes = DriveV2Codec.encode(doc)
        val name = SNAPSHOT + DriveV2Codec.hash(bytes)
        val existing = call { drive.findFile(name) }
        val id = existing?.id ?: call { drive.generateId() }.also { create(it, name, "application/gzip", bytes) }
        saveDoc(id, doc)
        persist(snapshotCount = seen.size)
        // Local-only removal: the durable covering checkpoint now contains every seen segment.
        cache.listFiles().orEmpty().filter { it.extension == "gz" && it != cacheFile(id) }.forEach { it.delete() }
    }

    /** The validated local segment/snapshot cache already retains the
     * winning body pack metadata. Revisit a bounded number of operations,
     * independently of the text cursor, without applying any fields. */
    private suspend fun auditV2BodyMedia(): Exception? {
        val files = cache.listFiles().orEmpty().filter { it.isFile && it.name.matches(Regex("[a-f0-9]{64}[.]gz")) }
            .sortedBy { it.name }
        val saved = state.getString("v2_media_audit_file", "").orEmpty()
        val file = files.firstOrNull { it.name >= saved }
        if (file == null) {
            check(state.edit().remove("v2_media_audit_file").remove("v2_media_audit_offset").commit())
            return null
        }
        val offset = if (file.name == saved) state.getInt("v2_media_audit_offset", 0).coerceAtLeast(0) else 0
        val nextFile = files.firstOrNull { it.name > file.name }?.name.orEmpty()
        fun checkpoint(name: String, index: Int) {
            check(state.edit().putString("v2_media_audit_file", name)
                .putInt("v2_media_audit_offset", index).commit())
        }
        return try {
            active()
            val wrapper = DriveV2Codec.decode(file.readBytes())
            val id = wrapper.getString("id")
            val doc = wrapper.getJSONObject("doc")
            require(cacheFile(id) == file && doc.getInt("version") == 2)
            require(when (doc.getString("kind")) {
                "segment" -> id in seen
                "snapshot" -> seen.containsAll(DriveV2Codec.strings(doc.getJSONArray("covered")))
                else -> false
            })
            val ops = doc.getJSONArray("ops")
            val end = minOf(ops.length().toLong(), offset.toLong() + 16L).toInt()
            for (index in offset until end) {
                active()
                val op = ops.getJSONObject(index)
                if (op.has("packs") && op.getJSONObject("fields").has("primaryMarkdown")) {
                    val body = DriveBodyStamp(op.getString("articleId"), op.getLong("revision"), op.getString("operationId"))
                    val target = File(mediaQueue, body.operationId + ".gz")
                    if (!target.exists() && repository.isCurrentSyncContent(accountId, body.articleId, body.revision, body.operationId)) {
                        val needed = mutableListOf<JSONObject>()
                        for (pack in DriveV2Codec.objects(op.getJSONArray("packs"))) {
                            val id = pack.getString("id")
                            val hash = pack.getString("hash")
                            val missing = mutableListOf<JSONObject>()
                            for (ref in DriveV2Codec.objects(pack.getJSONArray("images"))) {
                                val reference = ref.getString("ref")
                                if (reference == SyncMediaStore.COVER_REF) continue
                                val descriptor = DriveLateImage(body, reference, ref.getString("mime"), ref.getString("hash"), hash, id)
                                if (repository.lateMediaNeedsRepair(accountId, descriptor)) missing += ref
                            }
                            if (missing.isNotEmpty()) needed += JSONObject().put("id", id).put("hash", hash)
                                .put("images", DriveV2Codec.array(missing))
                        }
                        if (needed.isNotEmpty()) {
                            DriveV2Codec.atomicWrite(target, DriveV2Codec.encode(JSONObject()
                                .put("articleId", body.articleId).put("operationId", body.operationId)
                                .put("revision", body.revision).put("packs", DriveV2Codec.array(needed))))
                        }
                    }
                }
                checkpoint(file.name, index + 1)
            }
            if (end >= ops.length()) checkpoint(nextFile, 0)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // A damaged cache record is not authority to upload or apply
            // text. Visit other documents; retry on a later full pass.
            checkpoint(nextFile, 0)
            failure
        }
    }

    /** Same exact-hash fallback for original V2 packs, including multiple
     * entries. Rebuilding requires every listed image to be independently
     * proven for this body. A partial manifest cannot recreate a different
     * ZIP: the original digest must match byte for byte. Covers have no
     * equivalent provenance and are never used to reconstruct a pack. */
    private suspend fun fetchV2BodyPack(body: DriveBodyStamp, pack: JSONObject): ByteArray {
        val id = pack.getString("id")
        val hash = pack.getString("hash")
        val tried = mutableSetOf<String>()
        findVerifiedPack(id, hash, DriveV2Codec.LIMIT, tried)?.let { return it }
        val refs = DriveV2Codec.objects(pack.getJSONArray("images"))
        if (refs.isNotEmpty() && refs.none { it.getString("ref") == SyncMediaStore.COVER_REF }) {
            val descriptors = refs.map { ref ->
                DriveLateImage(body, ref.getString("ref"), ref.getString("mime"), ref.getString("hash"), hash, id)
            }
            val local = mutableListOf<SyncLocalImage>()
            var total = 0L
            for (descriptor in descriptors) {
                active()
                val image = repository.readLatePackRepairImage(accountId, descriptor) ?: break
                total += image.bytes.size
                if (total > DriveV2Codec.LIMIT) break
                local += image
            }
            if (local.size == descriptors.size) {
                val rebuilt = DriveV2Codec.mediaPack(local)
                if (rebuilt.size in 1..DriveV2Codec.LIMIT && DriveV2Codec.hash(rebuilt) == hash) {
                    val verified = DriveV2Codec.unpack(rebuilt)
                    require(verified.keys == descriptors.map { it.imageHash }.toSet())
                    val replacement = call { drive.generateId() }
                    require(DriveV2Codec.validId(replacement) && replacement !in tried)
                    active()
                    if (descriptors.all { repository.latePackRepairAllowed(accountId, it) }) {
                        create(replacement, PACK + hash, "application/zip", rebuilt)
                        packIndex[PACK + hash] = replacement
                        check(state.edit().putString("pack:" + hash, replacement).commit())
                        return rebuilt
                    }
                }
            }
        }
        throw java.io.IOException("Verified V2 body media pack unavailable")
    }

    private suspend fun restoreMedia(): Exception? {
        // Prioritize text: all Room transactions and the cursor have completed before media I/O.
        var firstFailure: Exception? = null
        for (file in mediaQueue.listFiles().orEmpty().filter { it.extension == "gz" }) {
            active()
            try {
                val entry = DriveV2Codec.decode(file.readBytes())
                val body = DriveBodyStamp(entry.getString("articleId"), entry.getLong("revision"),
                    entry.getString("operationId"))
                var deferred = false
                if (repository.isCurrentSyncContent(accountId, body.articleId, body.revision, body.operationId)) {
                    for (pack in DriveV2Codec.objects(entry.getJSONArray("packs"))) {
                        val id = pack.getString("id")
                        val hash = pack.getString("hash")
                        val bytes = fetchV2BodyPack(body, pack)
                        val images = DriveV2Codec.unpack(bytes)
                        if (!repository.isCurrentSyncContent(accountId, body.articleId, body.revision, body.operationId)) break
                        for (ref in DriveV2Codec.objects(pack.getJSONArray("images"))) {
                            active()
                            val imageHash = ref.getString("hash")
                            val result = repository.restoreV2BodyMedia(accountId, body,
                                ref.getString("ref"), ref.getString("mime"), imageHash, hash, id,
                                requireNotNull(images[imageHash]))
                            if (result in setOf(LateMediaRestore.UNVERIFIED, LateMediaRestore.WAIT_FOR_BODY,
                                    LateMediaRestore.INACTIVE_ACCOUNT, LateMediaRestore.LOCAL_CONFLICT)) deferred = true
                        }
                    }
                }
                if (!deferred) check(file.delete())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (firstFailure == null) firstFailure = failure
            }
        }
        return firstFailure
    }

    companion object {
        const val KEY_SUCCESS = "last_success"
        private const val SEGMENT = "folio-v2-segment-"
        private const val PACK = "folio-v2-pack-"
        private const val SNAPSHOT = "folio-v2-snapshot-"
        private const val LATE_REDISCOVERY_INTERVAL = 24L * 60 * 60 * 1000
        private const val LATE_REMOTE_AUDIT_INTERVAL = 24L * 60 * 60 * 1000
        fun lastSuccess(context: Context, accountId: String): Long = context.getSharedPreferences(
            "drive_v2_" + DriveV2Codec.hash(accountId.encodeToByteArray()), Context.MODE_PRIVATE
        ).getLong(KEY_SUCCESS, 0L)
    }
}
