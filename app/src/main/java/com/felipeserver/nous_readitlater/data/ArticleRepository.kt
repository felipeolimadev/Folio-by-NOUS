package com.felipeserver.nous_readitlater.data

import android.content.Context
import com.felipeserver.nous_readitlater.processing.ArticleProcessor
import com.felipeserver.nous_readitlater.sync.SyncMediaStore
import com.felipeserver.nous_readitlater.sync.SyncLocalImage
import com.felipeserver.nous_readitlater.sync.offlineImageDigest
import com.felipeserver.nous_readitlater.sync.DriveBodyStamp
import com.felipeserver.nous_readitlater.sync.OfflineAcquisitionBinding
import com.felipeserver.nous_readitlater.sync.OfflineAcquiredResult
import com.felipeserver.nous_readitlater.sync.LateMediaOrigin
import com.felipeserver.nous_readitlater.sync.DriveLateMediaOrigins
import com.felipeserver.nous_readitlater.sync.DriveLateMediaWitnesses
import com.felipeserver.nous_readitlater.sync.DriveLateMediaJournal
import com.felipeserver.nous_readitlater.sync.DriveLateImage
import com.felipeserver.nous_readitlater.sync.DriveV2Codec
import com.felipeserver.nous_readitlater.sync.LateMediaAssociation
import com.felipeserver.nous_readitlater.sync.LateMediaRestore
import com.felipeserver.nous_readitlater.sync.lateMediaPrecedes
import com.felipeserver.nous_readitlater.sync.OfflineImageStore
import com.felipeserver.nous_readitlater.sync.retainedImageReferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import org.json.JSONObject
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.io.IOException
import java.net.URI
import java.net.URL
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class FetchedHtml(val html: String, val finalUrl: String)

class ArticleRepository(
    context: Context,
    private val dao: ArticleDao,
    private val processors: List<ArticleProcessor>,
    private val fetcher: HtmlFetcher = HttpHtmlFetcher(),
    private val database: ArticleDatabase = ArticleDatabase.get(context.applicationContext),
    private val syncPreferences: android.content.SharedPreferences = context.applicationContext.getSharedPreferences("account_sync", Context.MODE_PRIVATE),
    private val starterPreferences: android.content.SharedPreferences = context.applicationContext.getSharedPreferences("starter_articles", Context.MODE_PRIVATE),
    private val onArticleCaptured: (SavedArticle) -> Unit = {},
) {
    private val snapshotStore = HtmlSnapshotStore(File(context.applicationContext.filesDir, "capture-snapshots"))
    private val previewStore = ArticlePreviewStore(File(context.applicationContext.filesDir, "article-previews"))
    private val syncMediaStore = SyncMediaStore(context.applicationContext)
    private val offlineImageStore = OfflineImageStore(File(context.applicationContext.filesDir, "offline-images-v1"))
    private val lateMediaOriginsRoot = File(context.applicationContext.filesDir, "drive-late-origins")
    private val lateMediaWitnessesRoot = File(context.applicationContext.filesDir, "drive-late-received")
    private val lateMediaOutgoingRoot = File(context.applicationContext.filesDir, "drive-late-outgoing")
    private val offlineMediaDeletionAudit = com.felipeserver.nous_readitlater.sync.OfflineMediaDeletionAudit(
        File(context.applicationContext.filesDir, "offline-images-v1/deletions"))
    // Best effort: lack of disk space for a maintenance marker must not
    // prevent deletion of the article itself. Missing markers retain media.
    private fun recordMediaDeletion(articleId: String) {
        runCatching { offlineMediaDeletionAudit.record(articleId) }
    }
    private val syncDao = database.syncDao()
    private val annotationDao = database.annotationDao()
    private val legacyNotes = context.applicationContext.getSharedPreferences("folio_reader_notes", Context.MODE_PRIVATE)
    private val migratedNotes = context.applicationContext.getSharedPreferences("folio_reader_notes_migrated", Context.MODE_PRIVATE)
    private val captureMutex = Mutex()
    private val starterMutex = Mutex()

    fun currentSyncAccount(): String? = syncPreferences.getString("active_account", null)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeSyncAccount(): Flow<String?> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "active_account") trySend(currentSyncAccount())
        }
        syncPreferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(currentSyncAccount())
        awaitClose { syncPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()
    fun observePendingSyncCount(accountId: String): Flow<Int> = syncDao.observePendingCount(accountId).distinctUntilChanged()

    fun observeNewestPendingRevision(accountId: String): Flow<Long?> =
        syncDao.observeNewestPendingRevision(accountId).distinctUntilChanged()

    /** Snapshot the existing library into an account-specific outbox and bind it atomically. */
    suspend fun beginSync(accountId: String) = withContext(Dispatchers.IO) {
        require(accountId.isNotBlank())
        database.withTransaction {
            syncPreferences.edit().putString("active_account", accountId).commit()
            dao.allArticles().forEach { article ->
                val states = syncDao.states(accountId, article.id).associateBy { it.field }
                val annotationFields = annotationDao.all(article.id).associate { ANNOTATION_PREFIX + it.id to it.syncValue() }
                val fields = (articleSyncFields(article) + annotationFields).filterKeys { it !in states }
                if (fields.isNotEmpty()) enqueueSync(accountId, article.id, fields)
            }
        }
        // Migrate legacy notes after binding the new account, never to a previous account.
        dao.allArticles().forEach { migrateLegacyNotes(it.id) }
    }

    suspend fun disconnectSync(accountId: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (currentSyncAccount() == accountId) check(syncPreferences.edit().remove("active_account").commit())
        }
    }

    suspend fun readPendingSync(accountId: String, limit: Int = Int.MAX_VALUE): List<SyncChange> = syncDao.pending(accountId, limit).map { row ->
        val json = JSONObject(row.fieldsJson)
        SyncChange(row.articleId, row.operationId, row.revision, json.keys().asSequence().associateWith { key ->
            if (json.isNull(key)) null else json.get(key).toString()
        })
    }

    suspend fun acknowledgeSync(accountId: String, operationIds: List<String>) {
        if (operationIds.isNotEmpty()) syncDao.acknowledge(accountId, operationIds)
    }

    suspend fun needsSyncContent(accountId: String, articleId: String, revision: Long, operationId: String): Boolean {
        val states = syncDao.states(accountId, articleId).associateBy { it.field }
        val currentBody = states["primaryMarkdown"]
        if (currentBody != null && currentBody.revision == revision && currentBody.operationId == operationId) return false
        val current = states.mapValues { (_, row) -> row.toSyncFieldStamp() }
        return syncFieldWins("primaryMarkdown", SyncFieldStamp(revision, operationId, null), current)
    }

    suspend fun isCurrentSyncContent(accountId: String, articleId: String, revision: Long, operationId: String): Boolean {
        if (currentSyncAccount() != accountId) return false
        val states = syncDao.states(accountId, articleId).associateBy { it.field }
        val body = states["primaryMarkdown"]
        return states["deleted"]?.toSyncFieldStamp()?.value != "true" &&
            body?.revision == revision && body.operationId == operationId
    }

    private suspend fun acquisitionBindingLocked(articleId: String, url: String, markdown: String): OfflineAcquisitionBinding? {
        val account = currentSyncAccount() ?: return null
        val article = dao.getArticle(articleId) ?: return null
        if (article.url != url || article.primaryMarkdown != markdown) return null
        val states = syncDao.states(account, articleId).associateBy { it.field }
        if (states["deleted"]?.toSyncFieldStamp()?.value == "true") return null
        val body = states["primaryMarkdown"] ?: return null
        if (body.toSyncFieldStamp().value != markdown) return null
        return OfflineAcquisitionBinding(account, DriveBodyStamp(articleId, body.revision, body.operationId), url)
    }

    internal suspend fun acquisitionBinding(articleId: String, url: String, markdown: String): OfflineAcquisitionBinding? =
        database.withTransaction { acquisitionBindingLocked(articleId, url, markdown) }

    /** No network inside the transaction. Validate the original body/base
     * URL, then publish under the same lock used by restore/prune. Only a
     * newly published mapping can earn an origin proof. Failure to record
     * a proof keeps offline reading available but excludes later upload. */
    internal suspend fun persistAcquiredImage(
        articleId: String, url: String, markdown: String, binding: OfflineAcquisitionBinding?,
        reference: String, mime: String, bytes: ByteArray,
    ): OfflineAcquiredResult = withContext(Dispatchers.IO) {
        database.withTransaction {
            val article = dao.getArticle(articleId)
            if (article == null || article.url != url || article.primaryMarkdown != markdown) {
                return@withTransaction OfflineAcquiredResult(false, null)
            }
            val current = acquisitionBindingLocked(articleId, url, markdown)
            if (binding != null && current != binding) return@withTransaction OfflineAcquiredResult(false, null)
            var proven = false
            val size = offlineImageStore.putAcquiredIfMissing(articleId, reference, mime, bytes, onNewMapping = {
                if (binding != null && retainedImageReferences(listOf(markdown))?.contains(reference) == true) {
                    try {
                        DriveLateMediaOrigins(lateMediaOriginsRoot, binding.accountId).record(
                            LateMediaOrigin(binding.body, url, reference, mime, DriveV2Codec.hash(bytes)))
                        proven = true
                    } catch (_: Exception) { /* fail closed for publication, preserve offline media */ }
                }
            })
            OfflineAcquiredResult(true, size, proven)
        }
    }

    private suspend fun verifiedLateOriginLocked(accountId: String, origin: LateMediaOrigin): OfflineImageStore.Image? {
        val article = dao.getArticle(origin.body.articleId) ?: return null
        val binding = acquisitionBindingLocked(article.id, origin.baseUrl, article.primaryMarkdown) ?: return null
        if (binding.accountId != accountId || binding.body != origin.body) return null
        if (retainedImageReferences(listOf(article.primaryMarkdown))?.contains(origin.reference) != true) return null
        if (DriveLateMediaOrigins(lateMediaOriginsRoot, accountId).read(origin.key()) != origin) return null
        return offlineImageStore.resolve(article.id, origin.reference)?.takeIf(origin::matches)
    }

    internal suspend fun readProvenLateImage(accountId: String, origin: LateMediaOrigin): SyncLocalImage? =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val image = verifiedLateOriginLocked(accountId, origin) ?: return@withTransaction null
                val bytes = image.file.readBytes()
                if (bytes.size.toLong() != image.size || DriveV2Codec.hash(bytes) != origin.imageHash) return@withTransaction null
                SyncLocalImage(origin.reference, origin.mime, bytes)
            }
        }

    /** Also applies to a resumed journal, not just newly selected work. A
     * missing or changed origin invalidates publication, never article text. */
    internal suspend fun lateMediaPublicationAssociation(accountId: String, descriptor: DriveLateImage): LateMediaAssociation =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val association = lateMediaAssociationLocked(accountId, descriptor)
                if (association != LateMediaAssociation.CURRENT) return@withTransaction association
                val key = offlineImageDigest(descriptor.body.articleId.length.toString() + ":" +
                    descriptor.body.articleId + descriptor.reference)
                val origin = DriveLateMediaOrigins(lateMediaOriginsRoot, accountId).read(key)
                if (origin == null || origin.identity() != descriptor.identity() ||
                    verifiedLateOriginLocked(accountId, origin) == null) LateMediaAssociation.SUPERSEDED
                else LateMediaAssociation.CURRENT
            }
        }

    /** Called only under the same Room transaction as the final restore.
     * An account or body revision must not change between validation and
     * publishing the local mapping. No fields or outbox are modified. */
    private suspend fun lateMediaAssociationLocked(accountId: String, descriptor: DriveLateImage): LateMediaAssociation {
        if (currentSyncAccount() != accountId) return LateMediaAssociation.INACTIVE_ACCOUNT
        val target = descriptor.body
        val states = syncDao.states(accountId, target.articleId).associateBy { it.field }
        if (states["deleted"]?.toSyncFieldStamp()?.value == "true") return LateMediaAssociation.SUPERSEDED
        val body = states["primaryMarkdown"] ?: return LateMediaAssociation.WAIT_FOR_BODY
        val stamp = DriveBodyStamp(target.articleId, body.revision, body.operationId)
        if (stamp != target) {
            return if (body.revision > target.revision ||
                (body.revision == target.revision && body.operationId > target.operationId))
                LateMediaAssociation.SUPERSEDED else LateMediaAssociation.WAIT_FOR_BODY
        }
        val article = dao.getArticle(target.articleId) ?: return LateMediaAssociation.WAIT_FOR_BODY
        if (body.toSyncFieldStamp().value != article.primaryMarkdown) return LateMediaAssociation.UNVERIFIED
        val references = retainedImageReferences(listOf(article.primaryMarkdown)) ?: return LateMediaAssociation.UNVERIFIED
        return if (descriptor.accepts(stamp, references, false)) LateMediaAssociation.CURRENT
            else LateMediaAssociation.SUPERSEDED
    }

    internal suspend fun lateMediaAssociation(accountId: String, descriptor: DriveLateImage): LateMediaAssociation =
        database.withTransaction { lateMediaAssociationLocked(accountId, descriptor) }

    /** Build the same conservative proof gate for audit and final restore.
     * The caller holds the Room transaction; restoration evaluates this
     * predicate again under the store write lock, after network I/O. */
    private fun comparableLateMapping(
        accountId: String, descriptor: DriveLateImage, baseUrl: String?,
    ): (OfflineImageStore.Image) -> Boolean {
        val witnesses = DriveLateMediaWitnesses(lateMediaWitnessesRoot, accountId)
        val articleId = descriptor.body.articleId
        val originKey = offlineImageDigest(articleId.length.toString() + ":" + articleId + descriptor.reference)
        val origin = DriveLateMediaOrigins(lateMediaOriginsRoot, accountId).read(originKey)
        val journal = DriveLateMediaJournal(lateMediaOutgoingRoot, accountId)
        return { existing ->
            witnesses.matches(descriptor, baseUrl, existing) ||
                (origin != null && origin.body == descriptor.body &&
                    origin.baseUrl == baseUrl && origin.reference == descriptor.reference &&
                    origin.matches(existing) && journal.publishedIdentity(origin.identity()))
        }
    }

    /** A remote descriptor alone cannot authorize uploading an unrelated
     * local mapping. Repair requires exact bytes with a current witness or
     * a receipt for a locally acquired and previously published image. */
    private suspend fun verifiedLateRepairImageLocked(accountId: String, descriptor: DriveLateImage): OfflineImageStore.Image? {
        if (lateMediaAssociationLocked(accountId, descriptor) != LateMediaAssociation.CURRENT) return null
        val article = dao.getArticle(descriptor.body.articleId) ?: return null
        val existing = offlineImageStore.resolve(article.id, descriptor.reference) ?: return null
        if (existing.file.name != descriptor.imageHash || existing.mimeType != descriptor.mime) return null
        return existing.takeIf(comparableLateMapping(accountId, descriptor, article.url))
    }

    internal suspend fun readLatePackRepairImage(accountId: String, descriptor: DriveLateImage): SyncLocalImage? =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val image = verifiedLateRepairImageLocked(accountId, descriptor) ?: return@withTransaction null
                val bytes = image.file.readBytes()
                if (bytes.size.toLong() != image.size || DriveV2Codec.hash(bytes) != descriptor.imageHash) return@withTransaction null
                SyncLocalImage(descriptor.reference, descriptor.mime, bytes)
            }
        }

    internal suspend fun latePackRepairAllowed(accountId: String, descriptor: DriveLateImage): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction { verifiedLateRepairImageLocked(accountId, descriptor) != null }
        }

    /** Reopen missing bytes or a verified candidate that outranks the
     * current verified mapping. Unknown local mappings and losing receipts
     * must not trigger downloads merely because their digests differ. */
    internal suspend fun lateMediaNeedsRepair(accountId: String, descriptor: DriveLateImage): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (lateMediaAssociationLocked(accountId, descriptor) != LateMediaAssociation.CURRENT) {
                    return@withTransaction false
                }
                val article = requireNotNull(dao.getArticle(descriptor.body.articleId))
                val existing = offlineImageStore.resolve(article.id, descriptor.reference)
                if (existing == null) {
                    // Do not repeatedly reopen a valid but unproven legacy
                    // file with different content. Identical legacy bytes may
                    // be promoted only through a verified remote receipt.
                    if (!offlineImageStore.hasReference(article.id, descriptor.reference)) {
                        val legacy = syncMediaStore.resolveFile(article.id, descriptor.reference)
                        if (legacy != null) {
                            if (legacy.length() !in 1L..OfflineImageStore.MAX_IMAGE_BYTES.toLong()) return@withTransaction false
                            return@withTransaction DriveV2Codec.hash(legacy.readBytes()) == descriptor.imageHash
                        }
                    }
                    return@withTransaction true
                }
                lateMediaPrecedes(descriptor.imageHash, descriptor.mime, existing.file.name, existing.mimeType) &&
                    comparableLateMapping(accountId, descriptor, article.url)(existing)
            }
        }

    internal suspend fun restoreLateMedia(accountId: String, descriptor: DriveLateImage, bytes: ByteArray): LateMediaRestore =
        withContext(Dispatchers.IO) {
            require(bytes.size in 1..OfflineImageStore.MAX_IMAGE_BYTES && DriveV2Codec.hash(bytes) == descriptor.imageHash)
            database.withTransaction {
                when (lateMediaAssociationLocked(accountId, descriptor)) {
                    LateMediaAssociation.CURRENT -> {
                        val article = requireNotNull(dao.getArticle(descriptor.body.articleId))
                        // The old per-reference store has no revision proof.
                        // Preserve a different nonempty legacy mapping rather
                        // than silently shadowing it with an unproven winner.
                        if (!offlineImageStore.hasReference(article.id, descriptor.reference)) {
                            val legacy = syncMediaStore.resolveFile(article.id, descriptor.reference)
                            if (legacy != null && (legacy.length() != bytes.size.toLong() ||
                                    !legacy.readBytes().contentEquals(bytes))) {
                                return@withTransaction LateMediaRestore.LOCAL_CONFLICT
                            }
                        }
                        val witnesses = DriveLateMediaWitnesses(lateMediaWitnessesRoot, accountId)
                        offlineImageStore.restoreLateIfMissing(article.id, descriptor.reference, descriptor.mime, bytes,
                            canCompare = comparableLateMapping(accountId, descriptor, article.url),
                            onAccepted = { witnesses.record(descriptor, article.url) })
                    }
                    LateMediaAssociation.WAIT_FOR_BODY -> LateMediaRestore.WAIT_FOR_BODY
                    LateMediaAssociation.SUPERSEDED -> LateMediaRestore.SUPERSEDED
                    LateMediaAssociation.INACTIVE_ACCOUNT -> LateMediaRestore.INACTIVE_ACCOUNT
                    LateMediaAssociation.UNVERIFIED -> LateMediaRestore.UNVERIFIED
                }
            }
        }

    /** The V2 body pack has already passed the pack and entry checks.
     * Inline images use the same revision/ref/account gate as late media;
     * covers keep their established storage contract but are also committed
     * under the body transaction. Never promote legacy bytes to acquisition. */
    internal suspend fun restoreV2BodyMedia(
        accountId: String, body: DriveBodyStamp, reference: String, mime: String,
        imageHash: String, packHash: String, packId: String, bytes: ByteArray,
    ): LateMediaRestore {
        require(bytes.size in 1..OfflineImageStore.MAX_IMAGE_BYTES && DriveV2Codec.hash(bytes) == imageHash)
        if (reference != SyncMediaStore.COVER_REF) {
            return restoreLateMedia(accountId, DriveLateImage(body, reference, mime, imageHash, packHash, packId), bytes)
        }
        return withContext(Dispatchers.IO) {
            database.withTransaction {
                if (!isCurrentSyncContent(accountId, body.articleId, body.revision, body.operationId)) {
                    return@withTransaction LateMediaRestore.SUPERSEDED
                }
                val article = dao.getArticle(body.articleId) ?: return@withTransaction LateMediaRestore.SUPERSEDED
                val state = syncDao.states(accountId, body.articleId).firstOrNull { it.field == "primaryMarkdown" }
                if (state?.toSyncFieldStamp()?.value != article.primaryMarkdown) {
                    return@withTransaction LateMediaRestore.UNVERIFIED
                }
                syncMediaStore.saveRestored(body.articleId, reference, mime, bytes)
                LateMediaRestore.STORED
            }
        }
    }

    /** Apply all remote operations in one transaction; a failed page leaves neither fields nor progress partially applied. */
    suspend fun applyRemoteSync(accountId: String, changes: List<SyncChange>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            require(currentSyncAccount() == accountId) { "A conta ativa mudou durante a sincronização." }
            changes.forEach { change ->
                val localClock = syncDao.clock(accountId) ?: 0L
                if (change.revision > localClock) syncDao.setClock(SyncClockEntity(accountId, change.revision))
                val existing = dao.getArticle(change.articleId)
                val winners = syncDao.states(accountId, change.articleId).associateBy { it.field }.toMutableMap()
                val stamps = winners.mapValuesTo(mutableMapOf()) { (_, row) -> row.toSyncFieldStamp() }
                val accepted = linkedMapOf<String, String?>()
                change.fields.forEach { (field, raw) ->
                    val incoming = SyncFieldStamp(change.revision, change.operationId, raw)
                    if (syncFieldWins(field, incoming, stamps)) {
                        accepted[field] = raw
                        syncDao.putState(SyncFieldStateEntity(accountId, change.articleId, field,
                            change.revision, change.operationId, raw?.let { JSONObject.quote(it) } ?: "null"))
                        winners[field] = SyncFieldStateEntity(accountId, change.articleId, field,
                            change.revision, change.operationId, raw?.let { JSONObject.quote(it) } ?: "null")
                        stamps[field] = incoming
                    }
                }
                val isTombstoned = stamps["deleted"]?.value == "true"
                if (isTombstoned) {
                    if (existing != null || "deleted" in accepted) recordMediaDeletion(change.articleId)
                    if (existing != null) dao.deleteArticle(change.articleId)
                } else if (accepted.isNotEmpty()) {
                    val accumulated = stamps.mapValues { it.value.value }
                    val hasIdentity = existing != null || listOf("title", "url", "sourceKind", "primaryMarkdown")
                        .any { accumulated[it]?.isNotBlank() == true }
                    // Metadata can arrive before the original save operation. Wait for its timestamp.
                    if (hasIdentity && (existing != null || accumulated["createdAt"]?.toLongOrNull() != null)) {
                        applyArticleFields(existing, change.articleId, accumulated)
                        accumulated.forEach { (field, raw) ->
                            decodeAnnotation(change.articleId, field, raw)?.let { annotationDao.put(it) }
                        }
                    }
                }
            }
        }
    }

    fun previewFile(articleId: String): File? = previewStore.fileFor(articleId)?.takeIf(File::isFile)
        ?: syncMediaStore.resolveFile(articleId, SyncMediaStore.COVER_REF)?.takeIf(File::isFile)

    suspend fun ensurePreview(articleId: String): Unit = withContext(Dispatchers.IO) {
        if (previewStore.fileFor(articleId) != null) return@withContext
        val article = dao.getArticle(articleId) ?: return@withContext
        if (article.sourceKind != SourceKind.LINK.storedValue) return@withContext
        val snapshot = article.snapshotFile?.let(snapshotStore::read) ?: return@withContext
        val url = article.url ?: return@withContext
        try {
            previewStore.save(articleId, snapshot, url)
        } catch (_: Exception) {
            // A missing preview must not make a saved article unavailable.
        }
    }

    fun observeArticles(): Flow<List<SavedArticle>> = dao.observeArticles().map { entities ->
        entities.map(ArticleEntity::toSavedArticle)
    }

    /** Import each initial article once per installation, even with Google sign-in configured.
     * Mark only successful captures (including an already saved or redirected URL).
     * Failed URLs remain eligible on the next launch; deleted samples are not resurrected.
     */
    suspend fun seedArticles(urls: List<String>) = withContext(Dispatchers.IO) {
        starterMutex.withLock {
            val imported = starterPreferences.getStringSet("imported_urls", emptySet()).orEmpty().toMutableSet()
            for (url in urls.distinct()) {
                currentCoroutineContext().ensureActive()
                if (url in imported) continue
                try {
                    captureLink(url)
                    imported.add(url)
                    // Persist after each success so interrupted launches resume where they stopped.
                    check(starterPreferences.edit().putStringSet("imported_urls", imported.toSet()).commit()) {
                        "Não foi possível persistir o progresso dos artigos iniciais."
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    // A failed source must not block the other articles.
                    android.util.Log.w("FolioStarter", "Falha ao importar artigo inicial; será tentado novamente.", exception)
                }
            }
        }
    }

    fun observeArticleDetails(articleId: String): Flow<ArticleDetails?> =
        combine(dao.observeArticle(articleId), dao.observeResults(articleId)) { entity, results ->
            entity?.let { ArticleDetails(it.toSavedArticle(), results.map(ProcessingResultEntity::toSavedResult)) }
        }

    suspend fun captureSharedContent(rawText: String): String = withContext(Dispatchers.IO) {
        val input = SharedInputParser.parse(rawText)
            ?: throw IllegalArgumentException("O compartilhamento está vazio.")
        if (input.kind == SourceKind.TEXT) captureText(input.value) else captureLink(requireNotNull(input.url))
    }

    internal suspend fun captureQueuedContent(rawText: String, lease: CaptureLease): String = withContext(Dispatchers.IO) {
        val input = requireNotNull(SharedInputParser.parse(rawText))
        if (input.kind == SourceKind.TEXT) captureText(input.value, lease)
        else captureLink(requireNotNull(input.url), lease)
    }

    private suspend fun captureStage(lease: CaptureLease?, stage: String) {
        if (lease != null && database.captureQueueDao().stage(lease.id, lease.token, stage, System.currentTimeMillis()) != 1)
            throw CaptureLeaseLost()
    }

    // Called inside the same Room transaction as the article and sync
    // outbox. A cancelled or superseded worker cannot commit an article.
    private suspend fun completeCapture(lease: CaptureLease?, articleId: String): String {
        if (lease != null && database.captureQueueDao().complete(lease.id, lease.token, articleId, System.currentTimeMillis()) != 1)
            throw CaptureLeaseLost()
        return articleId
    }

    private suspend fun captureText(text: String, lease: CaptureLease? = null): String {
        captureStage(lease, "saving")
        val id = UUID.randomUUID().toString()
        val title = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: "Texto compartilhado"
        val article = ArticleEntity(
                id = id,
                url = null,
                title = title,
                author = null,
                excerpt = null,
                sourceKind = SourceKind.TEXT.storedValue,
                snapshotFile = null,
                primaryMarkdown = text,
                primaryProcessor = null,
                createdAt = System.currentTimeMillis(),
            )
        database.withTransaction {
            dao.upsertArticle(article)
            currentSyncAccount()?.let { account -> enqueueSync(account, id, articleSyncFields(article)) }
            completeCapture(lease, id)
        }
        notifyCaptured(article)
        return id
    }

    /** Exact reuse remains preferred. For legacy spellings, scan only
     * lightweight same-origin candidates in bounded pages. No data migration,
     * URL rewrite, article merge or deletion is performed. */
    private suspend fun capturedLinkId(url: String): String? {
        dao.findCapturedLink(url)?.let { return it.id }
        val key = captureLinkIdentity(url) ?: return null
        var after = ""
        var best: CapturedLinkCandidate? = null
        while (true) {
            currentCoroutineContext().ensureActive()
            val candidates = dao.capturedLinkCandidates(key.originPrefix, after, 128)
            for (candidate in candidates) {
                if (captureLinkIdentity(candidate.url) != key) continue
                val previous = best
                if (previous == null || candidate.createdAt > previous.createdAt ||
                    (candidate.createdAt == previous.createdAt && candidate.id < previous.id)) best = candidate
            }
            if (candidates.size < 128) return best?.id
            after = candidates.last().id
        }
    }

    /**
     * Keep network/extraction outside the DB transaction. Commit only a readable article,
     * its processor variants and sync operation together. A duplicate capture reuses the
     * existing ID (including archived articles) without resetting reading state.
     */
    private suspend fun captureLink(url: String, lease: CaptureLease? = null): String = captureMutex.withLock {
        val normalized = SharedInputParser.validatedHttpUrl(url)
            ?: throw IllegalArgumentException("O link precisa ser HTTP ou HTTPS válido.")
        database.withTransaction {
            capturedLinkId(normalized)?.let { completeCapture(lease, it) }
        }?.let { return@withLock it }
        captureStage(lease, "downloading")
        val fetched = fetcher.fetch(normalized)
        currentCoroutineContext().ensureActive()
        val finalUrl = SharedInputParser.validatedHttpUrl(fetched.finalUrl)
            ?: throw IllegalArgumentException("O destino do link não é HTTP(S) válido.")
        database.withTransaction {
            capturedLinkId(finalUrl)?.let { completeCapture(lease, it) }
        }?.let { return@withLock it }
        captureStage(lease, "extracting")

        val successes = mutableListOf<Pair<ArticleProcessor, ProcessingOutput>>()
        val failures = mutableListOf<Pair<ArticleProcessor, String>>()
        for (processor in processors) {
            currentCoroutineContext().ensureActive()
            try {
                val output = processor.process(fetched.html, finalUrl)
                require(output.markdown.isNotBlank()) { "O processador não encontrou conteúdo legível." }
                successes += processor to output
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failures += processor to (failure.message?.takeIf(String::isNotBlank)
                    ?: "Falha ao processar o artigo.")
            }
        }
        currentCoroutineContext().ensureActive()
        val (primaryProcessor, primary) = successes.firstOrNull()
            ?: throw IllegalStateException("Não foi possível extrair um artigo legível. Tente novamente ou abra o site original.")
        captureStage(lease, "saving")
        val id = UUID.randomUUID().toString()
        val snapshotName = snapshotStore.write(id, fetched.html)
        val hostTitle = runCatching { URI(finalUrl).host }.getOrNull()?.removePrefix("www.") ?: "Artigo salvo"
        val article = ArticleEntity(
            id = id,
            url = finalUrl,
            title = successes.firstNotNullOfOrNull { (_, result) -> result.title?.takeIf(String::isNotBlank) } ?: hostTitle,
            author = successes.firstNotNullOfOrNull { (_, result) -> result.author?.takeIf(String::isNotBlank) },
            excerpt = successes.firstNotNullOfOrNull { (_, result) -> result.excerpt?.takeIf(String::isNotBlank) },
            sourceKind = SourceKind.LINK.storedValue,
            snapshotFile = snapshotName,
            primaryMarkdown = primary.markdown,
            primaryProcessor = primaryProcessor.id.storedValue,
            createdAt = System.currentTimeMillis(),
        )
        try {
            database.withTransaction {
                // Recheck after extraction: a sync operation may have inserted the URL.
                (capturedLinkId(finalUrl) ?: capturedLinkId(normalized))?.let {
                    return@withTransaction completeCapture(lease, it)
                }
                dao.upsertArticle(article)
                successes.forEach { (processor, output) -> persistSuccessfulResult(id, processor, output) }
                failures.forEach { (processor, message) -> persistFailure(id, processor, message) }
                currentSyncAccount()?.let { account -> enqueueSync(account, id, articleSyncFields(article)) }
                completeCapture(lease, id)
            }.also { if (it == id) notifyCaptured(article) }
        } finally {
            // Cancellation can arrive after a successful COMMIT. Never remove a snapshot
            // referenced by a committed row; an uncertain DB read leaves an orphan for GC.
            withContext(NonCancellable) {
                if (runCatching { dao.getArticle(id) == null }.getOrDefault(false)) {
                    snapshotStore.delete(snapshotName)
                }
            }
        }
    }

    private fun notifyCaptured(article: ArticleEntity) {
        try { onArticleCaptured(article.toSavedArticle()) }
        catch (_: Exception) { /* optional prewarming cannot invalidate a committed capture */ }
    }

    suspend fun reprocess(articleId: String, processorId: ProcessorId) = withContext(Dispatchers.IO) {
        val article = dao.getArticle(articleId) ?: throw IllegalArgumentException("Artigo não encontrado.")
        val snapshot = article.snapshotFile?.let(snapshotStore::read)
            ?: throw IllegalStateException("A captura HTML não está disponível neste dispositivo.")
        val processor = processors.firstOrNull { it.id == processorId }
            ?: throw IllegalArgumentException("Processador não disponível.")
        try {
            val output = processor.process(snapshot, article.url ?: throw IllegalStateException("O link do artigo está ausente."))
            persistSuccessfulResult(articleId, processor, output)
            if (article.primaryProcessor == null) {
                dao.selectPrimary(articleId, processor.id.storedValue, output.markdown)
                enqueueCurrentArticleFields(articleId, "primaryMarkdown" to output.markdown, "primaryProcessor" to processor.id.storedValue)
            }
            dao.updateMetadata(articleId, output.title, output.author, output.excerpt, null)
            enqueueCurrentArticleFields(articleId, "title" to output.title, "author" to output.author, "excerpt" to output.excerpt)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            persistFailure(
                articleId,
                processor,
                exception.message?.takeIf(String::isNotBlank) ?: "Falha ao reprocessar o artigo.",
            )
            throw exception
        }
    }

    suspend fun selectPrimary(articleId: String, processorId: String) {
        val result = dao.getResult(articleId, processorId)
        val markdown = result?.markdown?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException("Este processador ainda não tem um resultado válido.")
        database.withTransaction {
            dao.selectPrimary(articleId, processorId, markdown)
            enqueueCurrentArticleFields(articleId, "primaryMarkdown" to markdown, "primaryProcessor" to processorId)
        }
    }

    suspend fun delete(articleId: String) {
        val article = dao.getArticle(articleId)
        database.withTransaction {
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf("deleted" to "true")) }
            recordMediaDeletion(articleId)
            dao.deleteArticle(articleId)
        }
        article?.snapshotFile?.let(snapshotStore::delete)
        previewStore.delete(articleId)
    }

    suspend fun archive(articleId: String) {
        val archivedAt = System.currentTimeMillis()
        database.withTransaction {
            dao.archiveArticle(articleId, archivedAt)
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf("archivedAt" to archivedAt.toString())) }
        }
    }

    suspend fun restore(articleId: String) {
        database.withTransaction {
            dao.restoreArticle(articleId)
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf("archivedAt" to null)) }
        }
    }

    suspend fun setRead(articleId: String, isRead: Boolean) {
        database.withTransaction {
            dao.setRead(articleId, isRead)
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf("isRead" to isRead.toString())) }
        }
    }

    suspend fun setReadingProgress(articleId: String, fraction: Float, openedAt: Long? = null) {
        database.withTransaction {
            val before = dao.getArticle(articleId) ?: return@withTransaction
            val value = com.felipeserver.nous_readitlater.maximumReadProgress(before.readProgress, fraction)
            dao.setReadingProgress(articleId, value, openedAt)
            currentSyncAccount()?.let { account ->
                val fields = buildMap {
                    if (before?.readProgress != value) put("readProgress", value.toString())
                    if (openedAt != null && before?.lastOpenedAt != openedAt) put("lastOpenedAt", openedAt.toString())
                }
                if (fields.isNotEmpty()) enqueueSync(account, articleId, fields)
            }
        }
    }

    fun observeAnnotations(articleId: String): Flow<List<ReaderAnnotationEntity>> = annotationDao.observe(articleId)
    fun observeAllAnnotations(): Flow<List<ReaderAnnotationEntity>> = annotationDao.observeAll()

    suspend fun saveAnnotation(articleId: String, quote: String, note: String, block: Int?, id: String? = null) {
        require(quote.isNotBlank() || note.isNotBlank())
        require(quote.length <= 12000 && note.length <= 12000)
        database.withTransaction {
            checkNotNull(dao.getArticle(articleId))
            val key = id ?: UUID.randomUUID().toString()
            val previous = annotationDao.get(articleId, key)
            val annotation = ReaderAnnotationEntity(articleId, key, quote.trim(), note.trim(),
                block?.takeIf { it > 0 }, previous?.createdAt ?: System.currentTimeMillis())
            annotationDao.put(annotation)
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf(ANNOTATION_PREFIX + key to annotation.syncValue())) }
        }
    }

    suspend fun deleteAnnotation(articleId: String, id: String) {
        database.withTransaction {
            val old = annotationDao.get(articleId, id) ?: return@withTransaction
            annotationDao.put(old.copy(deleted = true, quote = "", note = "", block = null))
            currentSyncAccount()?.let { enqueueSync(it, articleId, mapOf(ANNOTATION_PREFIX + id to null)) }
        }
    }

    /** Remove only highlight records, atomically, preserving notes and Drive tombstones. */
    suspend fun deleteHighlights(articleId: String, ids: List<String>) {
        database.withTransaction {
            val changes = mutableMapOf<String, String?>()
            for (id in ids.distinct()) {
                val old = annotationDao.get(articleId, id) ?: continue
                if (old.deleted || old.note.isNotBlank()) continue
                annotationDao.put(old.copy(deleted = true, quote = "", note = "", block = null))
                changes[ANNOTATION_PREFIX + id] = null
            }
            if (changes.isNotEmpty()) currentSyncAccount()?.let { enqueueSync(it, articleId, changes) }
        }
    }

    /** One-time migration from the old local notes, with deterministic IDs so retries are safe.
     * Keep the old preferences intact; mark only after the Room transaction commits.
     */
    suspend fun migrateLegacyNotes(articleId: String) = withContext(Dispatchers.IO) {
        if (migratedNotes.getBoolean(articleId, false)) return@withContext
        val raw = legacyNotes.getString(articleId, null)
        if (raw != null) {
            val values = runCatching { JSONArray(raw) }.getOrNull() ?: return@withContext
            database.withTransaction {
                if (dao.getArticle(articleId) == null) return@withTransaction
                val changes = linkedMapOf<String, String?>()
                for (index in 0 until values.length()) {
                    val note = values.getString(index).take(12000)
                    if (note.isBlank()) continue
                    val id = UUID.nameUUIDFromBytes("$articleId:legacy:$index".toByteArray(Charsets.UTF_8)).toString()
                    if (annotationDao.get(articleId, id) == null) {
                        val annotation = ReaderAnnotationEntity(articleId, id, "", note, null, System.currentTimeMillis())
                        annotationDao.put(annotation)
                        changes[ANNOTATION_PREFIX + id] = annotation.syncValue()
                    }
                }
                currentSyncAccount()?.let { enqueueSync(it, articleId, changes) }
            }
        }
        migratedNotes.edit().putBoolean(articleId, true).apply()
    }

    private suspend fun enqueueSync(accountId: String, articleId: String, fields: Map<String, String?>) {
        if (fields.isEmpty()) return
        database.withTransaction {
            val revision = (syncDao.clock(accountId) ?: 0L) + 1L
            val operationId = UUID.randomUUID().toString()
            val payload = JSONObject().apply { fields.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) } }.toString()
            syncDao.append(SyncOutboxEntity(operationId, accountId, articleId, revision, payload, System.currentTimeMillis()))
            fields.forEach { (field, value) ->
                syncDao.putState(SyncFieldStateEntity(accountId, articleId, field, revision, operationId,
                    value?.let { JSONObject.quote(it) } ?: "null"))
            }
            syncDao.setClock(SyncClockEntity(accountId, revision))
        }
    }

    private suspend fun enqueueCurrentArticleFields(articleId: String, vararg fields: Pair<String, String?>) {
        val account = currentSyncAccount() ?: return
        val changes = fields.filter { it.second != null }.associate { it.first to it.second }
        if (changes.isEmpty()) return
        database.withTransaction { enqueueSync(account, articleId, changes) }
    }

    private fun articleSyncFields(article: ArticleEntity): Map<String, String?> = mapOf(
        "url" to article.url, "title" to article.title, "author" to article.author, "excerpt" to article.excerpt,
        "sourceKind" to article.sourceKind, "primaryMarkdown" to article.primaryMarkdown,
        "primaryProcessor" to article.primaryProcessor, "createdAt" to article.createdAt.toString(),
        "archivedAt" to article.archivedAt?.toString(), "isRead" to article.isRead.toString(),
        "readProgress" to article.readProgress.toString(), "lastOpenedAt" to article.lastOpenedAt?.toString(),
    )

    private suspend fun applyArticleFields(existing: ArticleEntity?, articleId: String, fields: Map<String, String?>) {
        fun text(name: String, old: String?) = if (name in fields) fields[name] else old
        fun number(name: String, old: Long?) = if (name in fields) fields[name]?.toLongOrNull() else old
        fun flag(name: String, old: Boolean) = fields[name]?.toBooleanStrictOrNull() ?: old
        if (fields["deleted"]?.toBooleanStrictOrNull() == true) {
            recordMediaDeletion(articleId)
            dao.deleteArticle(articleId)
            return
        }
        val old = existing ?: ArticleEntity(articleId, null, "Artigo sincronizado", null, null,
            SourceKind.TEXT.storedValue, null, "", null, checkNotNull(number("createdAt", null)))
        dao.upsertArticle(old.copy(
            url = text("url", old.url), title = text("title", old.title) ?: old.title,
            author = text("author", old.author), excerpt = text("excerpt", old.excerpt),
            sourceKind = text("sourceKind", old.sourceKind) ?: old.sourceKind,
            primaryMarkdown = text("primaryMarkdown", old.primaryMarkdown) ?: old.primaryMarkdown,
            primaryProcessor = text("primaryProcessor", old.primaryProcessor),
            createdAt = number("createdAt", old.createdAt) ?: old.createdAt,
            archivedAt = number("archivedAt", old.archivedAt), isRead = flag("isRead", old.isRead),
            readProgress = com.felipeserver.nous_readitlater.maximumReadProgress(old.readProgress, fields["readProgress"]?.toFloatOrNull() ?: old.readProgress),
            lastOpenedAt = number("lastOpenedAt", old.lastOpenedAt),
        ))
    }

    private suspend fun persistSuccessfulResult(
        articleId: String,
        processor: ArticleProcessor,
        output: ProcessingOutput,
    ) {
        dao.upsertResult(
            ProcessingResultEntity(
                articleId = articleId,
                processorId = processor.id.storedValue,
                processorVersion = processor.version,
                markdown = output.markdown,
                title = output.title,
                author = output.author,
                excerpt = output.excerpt,
                warnings = output.warnings.joinToString("\n"),
                lastError = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun persistFailure(articleId: String, processor: ArticleProcessor, message: String) {
        val previous = dao.getResult(articleId, processor.id.storedValue)
        dao.upsertResult(
            ProcessingResultEntity(
                articleId = articleId,
                processorId = processor.id.storedValue,
                processorVersion = processor.version,
                markdown = previous?.markdown,
                title = previous?.title,
                author = previous?.author,
                excerpt = previous?.excerpt,
                warnings = previous?.warnings.orEmpty(),
                lastError = message,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }
}

interface HtmlFetcher {
    suspend fun fetch(url: String): FetchedHtml
}

class HttpHtmlFetcher : HtmlFetcher {
    override suspend fun fetch(url: String): FetchedHtml = withContext(Dispatchers.IO) {
        var attempt = 1
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                return@withContext fetchOnce(url)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val delayMs = CaptureRetryPolicy.delayMillis(failure, attempt) ?: throw failure
                delay(delayMs)
                attempt++
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    private suspend fun fetchOnce(url: String): FetchedHtml {
        var current = SharedInputParser.validatedHttpUrl(url)
            ?: throw IllegalArgumentException("O link precisa ser HTTP ou HTTPS válido.")
        repeat(MAX_REDIRECTS + 1) { redirectIndex ->
            currentCoroutineContext().ensureActive()
            val connection = URL(current).openConnection() as? HttpURLConnection
                ?: throw IllegalArgumentException("Não foi possível abrir o link.")
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.1")
                connection.setRequestProperty("User-Agent", "Folio/1.0 (Android)")

                val status = connection.responseCode
                if (HtmlResponseDecoder.isRedirect(status)) {
                    if (redirectIndex == MAX_REDIRECTS) throw IllegalStateException("O link redirecionou muitas vezes.")
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("O redirecionamento não informou o destino.")
                    current = SharedInputParser.validatedHttpUrl(URL(URL(current), location).toString())
                        ?: throw IllegalArgumentException("O destino do redirecionamento não é HTTP(S) válido.")
                    return@repeat
                }
                if (status !in 200..299) throw CaptureHttpException(status, connection.getHeaderField("Retry-After"))
                val contentType = connection.contentType.orEmpty()
                if (!HtmlResponseDecoder.accepts(contentType)) {
                    throw IllegalArgumentException("O link não aponta para uma página HTML.")
                }
                val declaredLength = connection.contentLengthLong
                if (declaredLength > MAX_HTML_BYTES) throw IllegalArgumentException("A página é grande demais para salvar.")
                val bytes = connection.inputStream.use { readLimited(it, MAX_HTML_BYTES) }
                val html = HtmlResponseDecoder.decode(bytes, contentType)
                if (html.isBlank()) throw IllegalArgumentException("A página não contém HTML.")
                currentCoroutineContext().ensureActive()
                return FetchedHtml(html, current)
            } finally {
                connection.disconnect()
            }
        }
        throw IllegalStateException("Não foi possível seguir o redirecionamento.")
    }

    private suspend fun readLimited(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw IllegalArgumentException("A página é grande demais para salvar.")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 20_000
        const val MAX_REDIRECTS = 5
        const val MAX_HTML_BYTES = 10 * 1024 * 1024
    }
}

private class HtmlSnapshotStore(private val directory: File) {
    fun write(articleId: String, html: String): String {
        directory.mkdirs()
        val fileName = "$articleId.html.gz"
        val target = File(directory, fileName)
        val temporary = File(directory, "$fileName.tmp")
        try {
            GZIPOutputStream(temporary.outputStream().buffered()).use { it.write(html.toByteArray(Charsets.UTF_8)) }
            if (!temporary.renameTo(target)) throw IllegalStateException("Não foi possível salvar a captura local.")
        } finally {
            temporary.delete()
        }
        return fileName
    }

    fun read(fileName: String): String {
        require(fileName.matches(Regex("[a-fA-F0-9-]+\\.html\\.gz"))) { "Caminho de captura inválido." }
        val file = File(directory, fileName)
        require(file.canonicalFile.parentFile == directory.canonicalFile) { "Caminho de captura inválido." }
        return GZIPInputStream(BufferedInputStream(file.inputStream())).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun delete(fileName: String) {
        if (fileName.matches(Regex("[a-fA-F0-9-]+\\.html\\.gz"))) File(directory, fileName).delete()
    }
}

private fun ArticleEntity.toSavedArticle() = SavedArticle(
    id = id,
    url = url,
    title = title,
    author = author,
    excerpt = excerpt,
    sourceKind = if (sourceKind == SourceKind.LINK.storedValue) SourceKind.LINK else SourceKind.TEXT,
    snapshotFile = snapshotFile,
    primaryMarkdown = primaryMarkdown,
    primaryProcessor = primaryProcessor,
    createdAt = createdAt,
    error = error,
    archivedAt = archivedAt,
    isRead = isRead,
    readProgress = readProgress,
    lastOpenedAt = lastOpenedAt,
)

private fun SyncFieldStateEntity.toSyncFieldStamp(): SyncFieldStamp = SyncFieldStamp(
    revision = revision,
    operationId = operationId,
    value = if (valueJson == "null") null else JSONObject("{\"value\":$valueJson}").get("value").toString(),
)

private fun ProcessingResultEntity.toSavedResult() = SavedProcessingResult(
    articleId = articleId,
    processorId = processorId,
    processorVersion = processorVersion,
    markdown = markdown,
    title = title,
    author = author,
    excerpt = excerpt,
    warnings = warnings.lineSequence().filter(String::isNotBlank).toList(),
    lastError = lastError,
    updatedAt = updatedAt,
)
