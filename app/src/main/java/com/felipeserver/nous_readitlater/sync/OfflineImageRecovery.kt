package com.felipeserver.nous_readitlater.sync

import android.content.Context
import androidx.work.*
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/** A completion marker describes an attempted document revision, not offline
 * completeness. A partial result remains partial until explicitly retried. */
internal class OfflineImageAttempts(private val root: File) {
    fun revision(url: String, markdown: String): String =
        offlineImageDigest(url.length.toString() + ":" + url + markdown)

    fun attempted(articleId: String, revision: String): Boolean =
        runCatching {
            val file = marker(articleId)
            file.isFile && file.length() == 64L && file.readText() == revision
        }.getOrDefault(false)

    fun record(articleId: String, revision: String) {
        require(revision.matches(Regex("[a-f0-9]{64}")))
        atomicOfflineImageWrite(marker(articleId), revision.toByteArray(Charsets.UTF_8))
    }

    private fun marker(articleId: String) = File(root, offlineImageDigest(articleId))
}

/** Repairs the commit/enqueue window and discovers old or updated articles.
 * Scan a bounded page per run; persist the cursor only after enqueue succeeds.
 * Completed partial attempts do not cause an endless automatic retry loop. */
class OfflineImageRecoveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val database = ArticleDatabase.get(applicationContext)
            val dao = database.articleDao()
            val preferences = applicationContext.getSharedPreferences("offline_image_recovery", Context.MODE_PRIVATE)
            val cursor = preferences.getString("cursor", "").orEmpty()
            val ids = dao.offlineImageCandidateIds(cursor, PAGE_SIZE)
            val attempts = OfflineImageAttempts(File(applicationContext.filesDir, "offline-images-v1/attempts"))
            for (id in ids) {
                currentCoroutineContext().ensureActive()
                val article = dao.getArticle(id) ?: continue
                val url = article.url ?: continue
                val revision = attempts.revision(url, article.primaryMarkdown)
                if (!attempts.attempted(id, revision)) {
                    OfflineImageWorker.enqueue(applicationContext, id, await = true)
                }
            }
            val next = if (ids.size < PAGE_SIZE) "" else ids.last()
            check(preferences.edit().putString("cursor", next).commit())
            // Separate bounded cursor includes live articles whose revised
            // primary body no longer contains any image markup.
            val store = OfflineImageStore(File(applicationContext.filesDir, "offline-images-v1"))
            val auditCursor = preferences.getString("audit_cursor", "").orEmpty()
            val auditIds = dao.offlineMediaAuditIds(auditCursor, AUDIT_PAGE_SIZE)
            for (id in auditIds) {
                currentCoroutineContext().ensureActive()
                auditLiveArticleMedia(database, store, id)
            }
            val nextAudit = if (auditIds.size < AUDIT_PAGE_SIZE) "" else auditIds.last()
            check(preferences.edit().putString("audit_cursor", nextAudit).commit())
            // At most daily, after a complete acquisition scan. Reclaim
            // unreferenced blobs only, not legacy media or covers.
            val now = System.currentTimeMillis()
            val deletions = OfflineMediaDeletionAudit(File(applicationContext.filesDir, "offline-images-v1/deletions"))
            val deletionCursor = preferences.getString("deletion_cursor", "").orEmpty()
            val deletionKeys = deletions.page(deletionCursor, AUDIT_PAGE_SIZE)
            for (key in deletionKeys) {
                currentCoroutineContext().ensureActive()
                val deletedId = deletions.eligibleId(key, now) ?: continue
                auditDeletedArticleMedia(database, store, deletedId, now)
            }
            val nextDeletion = if (deletionKeys.size < AUDIT_PAGE_SIZE) "" else deletionKeys.last()
            check(preferences.edit().putString("deletion_cursor", nextDeletion).commit())
            val lastGc = preferences.getLong("last_gc", 0L)
            if (next.isEmpty() && (lastGc <= 0L || now - lastGc >= DAY_MS)) {
                store.collectInterruptedWrites(now)
                store.collectOrphanedBlobs(now)
                check(preferences.edit().putLong("last_gc", now).commit())
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PAGE_SIZE = 25
        private const val AUDIT_PAGE_SIZE = 5
        private const val DAY_MS = 24L * 60 * 60 * 1000
        internal fun schedule(context: Context) {
            val manager = WorkManager.getInstance(context)
            val periodic = PeriodicWorkRequestBuilder<OfflineImageRecoveryTick>(15, TimeUnit.MINUTES)
                .setInitialDelay(15, TimeUnit.MINUTES).build()
            manager.enqueueUniquePeriodicWork("folio-offline-recovery-periodic", ExistingPeriodicWorkPolicy.KEEP, periodic).result.get()
            // One shared unique name for scans prevents competing cursor writes.
            requestScan(context, startup = true)
        }

        internal fun requestScan(context: Context, startup: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<OfflineImageRecoveryWorker>()
                // Give the foreground and pending text captures priority at
                // cold start. WorkManager persists the delayed maintenance.
                .setInitialDelay(if (startup) 30L else 0L, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("folio-offline-recovery-scan",
                ExistingWorkPolicy.KEEP, request).result.get()
        }
    }
}

class OfflineImageRecoveryTick(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            OfflineImageRecoveryWorker.requestScan(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
