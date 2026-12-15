package com.felipeserver.nous_readitlater.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.felipeserver.nous_readitlater.ReaderApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ProtocolException
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/** The queue is local data, not an article or a Drive operation. Payload is
 * removed on completion/cancellation; WorkManager carries only the opaque ID. */
@Entity(tableName = "capture_queue", indices = [Index(value = ["state", "createdAt"])])
data class CaptureQueueEntry(
    @PrimaryKey val id: String,
    val rawText: String?,
    val title: String,
    val requiresNetwork: Boolean,
    val state: String,
    val createdAt: Long,
    val updatedAt: Long,
    val attempts: Int = 0,
    val token: String? = null,
    val articleId: String? = null,
    val error: String? = null,
)

data class CaptureQueueSummary(
    val id: String,
    val title: String,
    val requiresNetwork: Boolean,
    val state: String,
    val createdAt: Long,
    val updatedAt: Long,
    val attempts: Int,
    val articleId: String?,
    val error: String?,
)

@Dao
interface CaptureQueueDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: CaptureQueueEntry)

    @Query("SELECT id,title,requiresNetwork,state,createdAt,updatedAt,attempts,articleId,error FROM capture_queue WHERE id = :id")
    fun observeOne(id: String): Flow<CaptureQueueSummary?>

    @Query("SELECT * FROM capture_queue WHERE id = :id")
    suspend fun get(id: String): CaptureQueueEntry?

    @Query("SELECT id,title,requiresNetwork,state,createdAt,updatedAt,attempts,articleId,error FROM capture_queue ORDER BY createdAt DESC")
    fun observe(): Flow<List<CaptureQueueSummary>>

    @Query("SELECT id,title,requiresNetwork,state,createdAt,updatedAt,attempts,articleId,error FROM capture_queue WHERE state IN ('queued','processing','downloading','extracting','saving') ORDER BY createdAt")
    suspend fun recoverable(): List<CaptureQueueSummary>

    @Query("UPDATE capture_queue SET state = 'processing', token = :token, attempts = attempts + 1, updatedAt = :now, error = NULL WHERE id = :id AND rawText IS NOT NULL AND state IN ('queued','processing','downloading','extracting','saving')")
    suspend fun claim(id: String, token: String, now: Long): Int

    @Query("UPDATE capture_queue SET state = :stage, updatedAt = :now WHERE id = :id AND token = :token AND state IN ('processing','downloading','extracting','saving')")
    suspend fun stage(id: String, token: String, stage: String, now: Long): Int

    @Query("UPDATE capture_queue SET state = 'saved', rawText = NULL, token = NULL, articleId = :articleId, error = NULL, updatedAt = :now WHERE id = :id AND token = :token AND state IN ('processing','downloading','extracting','saving')")
    suspend fun complete(id: String, token: String, articleId: String, now: Long): Int

    @Query("UPDATE capture_queue SET state = :state, token = NULL, error = :error, updatedAt = :now WHERE id = :id AND token = :token AND state IN ('processing','downloading','extracting','saving')")
    suspend fun fail(id: String, token: String, state: String, error: String, now: Long): Int

    @Query("UPDATE capture_queue SET state = 'cancelled', rawText = NULL, token = NULL, error = NULL, updatedAt = :now WHERE id = :id AND state IN ('queued','processing','downloading','extracting','saving','failed')")
    suspend fun cancel(id: String, now: Long): Int

    @Query("DELETE FROM capture_queue WHERE state IN ('saved','cancelled') AND updatedAt <= :before")
    suspend fun clearHistory(before: Long): Int

    @Query("UPDATE capture_queue SET state = 'queued', attempts = 0, token = NULL, error = NULL, updatedAt = :now WHERE id = :id AND state = 'failed' AND rawText IS NOT NULL")
    suspend fun retry(id: String, now: Long): Int
}

internal data class CaptureLease(val id: String, val token: String)
internal class CaptureLeaseLost : CancellationException("Capture no longer owned")

/** Persistence and scheduling are separate: the recovery job repairs the
 * small crash window between the Room commit and WorkManager enqueue. */
internal class CaptureQueue(
    private val context: Context,
    private val database: ArticleDatabase,
) {
    private val dao = database.captureQueueDao()
    private val manager get() = WorkManager.getInstance(context)

    fun observe(): Flow<List<CaptureQueueSummary>> = dao.observe()
    fun observe(id: String): Flow<CaptureQueueSummary?> = dao.observeOne(id)

    suspend fun enqueue(raw: String, subject: String? = null, id: String = UUID.randomUUID().toString()): String = withContext(Dispatchers.IO) {
        // ID is generated locally by the Activity, never supplied by a sharing app.
        dao.get(id)?.let { return@withContext it.id }
        val parsed = requireNotNull(SharedInputParser.parse(raw)) { "Compartilhamento vazio." }
        require(raw.toByteArray(Charsets.UTF_8).size <= 1_000_000) { "Conteúdo compartilhado grande demais." }
        val now = System.currentTimeMillis()
        val title = subject?.trim()?.take(160)?.takeIf(String::isNotBlank)
            ?: parsed.url?.let { java.net.URI(it).host }
            ?: parsed.value.lineSequence().firstOrNull { it.isNotBlank() }?.take(120)
            ?: "Conteúdo compartilhado"
        // Register recovery before accepting new data. If scheduling the
        // individual item fails, the periodic repair still owns the row.
        ensureRecovery()
        database.withTransaction {
            if (dao.get(id) == null) dao.insert(CaptureQueueEntry(id, raw, title, parsed.kind == SourceKind.LINK, "queued", now, now))
        }
        try { schedule(id, parsed.kind == SourceKind.LINK) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* recovery will schedule the committed row */ }
        id
    }

    /** One transaction for the whole validated batch. Scheduling may be
     * interrupted after commit; the existing repair worker owns every row. */
    suspend fun enqueueLinks(input: String, requestId: String): Int = withContext(Dispatchers.IO) {
        val links = parseCaptureLinks(input)
        require(links.error == null) { links.error ?: "Links inválidos." }
        ensureRecovery()
        val entries = persistCaptureLinkBatch(database, links.urls, requestId)
        entries.filter { it.state in setOf("queued", "processing", "downloading", "extracting", "saving") }.forEach { entry ->
            try { schedule(entry.id, true) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* durable recovery owns the row */ }
        }
        entries.size
    }

    suspend fun cancel(id: String): Boolean = withContext(Dispatchers.IO) {
        if (dao.cancel(id, System.currentTimeMillis()) == 0) return@withContext false
        // The transaction is authoritative; a stale worker cannot commit.
        runCatching { manager.cancelUniqueWork(workName(id)) }
        true
    }

    suspend fun retry(id: String): Boolean = withContext(Dispatchers.IO) {
        if (dao.retry(id, System.currentTimeMillis()) == 0) return@withContext false
        val row = dao.get(id) ?: return@withContext false
        // APPEND_OR_REPLACE keeps a retry requested just before a previous
        // worker returns Result.failure from being swallowed by KEEP.
        try { schedule(id, row.requiresNetwork, ExistingWorkPolicy.APPEND_OR_REPLACE) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* periodic repair owns the queued row */ }
        true
    }

    suspend fun clearHistory(before: Long): Int = withContext(Dispatchers.IO) { dao.clearHistory(before) }

    suspend fun recover() = withContext(Dispatchers.IO) {
        val pending = dao.recoverable()
        if (pending.isEmpty()) return@withContext
        ensureRecovery()
        pending.forEach { schedule(it.id, it.requiresNetwork) }
    }

    private fun ensureRecovery() {
        val repair = PeriodicWorkRequestBuilder<CaptureRecoveryWorker>(15, TimeUnit.MINUTES).build()
        manager.enqueueUniquePeriodicWork("folio-capture-recovery", ExistingPeriodicWorkPolicy.KEEP, repair)
            .result.get()
    }

    private fun schedule(id: String, network: Boolean, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (network) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
            .build()
        val work = OneTimeWorkRequestBuilder<CaptureQueueWorker>()
            .setInputData(workDataOf("capture_id" to id))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        manager.enqueueUniqueWork(workName(id), policy, work).result.get()
    }

    private fun workName(id: String) = "folio-capture-$id"
}

internal const val MAX_CAPTURE_BATCH = 20
internal data class CaptureLinkBatch(val urls: List<String>, val error: String? = null)

internal fun parseCaptureLinks(input: String): CaptureLinkBatch {
    if (input.length > 200_000) return CaptureLinkBatch(emptyList(), "Lista grande demais.")
    val tokens = input.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    if (tokens.isEmpty()) return CaptureLinkBatch(emptyList(), "Informe pelo menos um link.")
    if (tokens.size > MAX_CAPTURE_BATCH) return CaptureLinkBatch(emptyList(), "Adicione até $MAX_CAPTURE_BATCH links por vez.")
    val normalized = tokens.mapIndexed { index, value ->
        SharedInputParser.validatedHttpUrl(value)
            ?: return CaptureLinkBatch(emptyList(), "Link ${index + 1} inválido. Use URLs HTTP(S).")
    }
    return CaptureLinkBatch(normalized.distinct())
}

internal suspend fun persistCaptureLinkBatch(
    database: ArticleDatabase, urls: List<String>, requestId: String,
): List<CaptureQueueEntry> {
    require(urls.isNotEmpty() && urls.size <= MAX_CAPTURE_BATCH)
    require(urls.all { SharedInputParser.validatedHttpUrl(it) == it })
    val now = System.currentTimeMillis()
    val entries = urls.distinct().map { url ->
        val uri = java.net.URI(url)
        val title = (uri.host.removePrefix("www.") + uri.rawPath.orEmpty()).take(160)
        val id = UUID.nameUUIDFromBytes("folio-batch:$requestId:$url".toByteArray(Charsets.UTF_8)).toString()
        CaptureQueueEntry(id, url, title, true, "queued", now, now)
    }
    return database.withTransaction {
        val dao = database.captureQueueDao()
        entries.map { entry ->
            dao.get(entry.id) ?: entry.also { dao.insert(it) }
        }
    }
}

internal fun captureQueueCanRetry(error: Exception, attempts: Int): Boolean {
    if (attempts >= 3 || error !is IOException || error is SSLException || error is ProtocolException) return false
    if (error is CaptureHttpException) {
        if (error.status !in setOf(408, 429, 500, 502, 503, 504)) return false
        // Never ignore a server's long or date-form Retry-After. Keep the
        // item failed and available for explicit retry in this first slice.
        val header = error.retryAfter?.trim()?.takeIf(String::isNotBlank)
        if (header != null && header.toLongOrNull()?.let { it in 0..30 } != true) return false
    }
    return true
}

class CaptureQueueWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("capture_id") ?: return Result.failure()
        val app = applicationContext as ReaderApplication
        val db = ArticleDatabase.get(app)
        val dao = db.captureQueueDao()
        val token = UUID.randomUUID().toString()
        val row = db.withTransaction {
            if (dao.claim(id, token, System.currentTimeMillis()) == 1) dao.get(id) else null
        } ?: return Result.success()
        return try {
            app.articleRepository.captureQueuedContent(requireNotNull(row.rawText), CaptureLease(id, token))
            Result.success()
        } catch (_: CaptureLeaseLost) {
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val retry = captureQueueCanRetry(error, row.attempts)
            val message = when {
                retry -> "Falha temporária. Nova tentativa agendada."
                error is CaptureHttpException -> "O site respondeu com HTTP ${error.status}."
                else -> "Não foi possível capturar. Tente novamente."
            }
            val updated = dao.fail(id, token, if (retry) "queued" else "failed", message, System.currentTimeMillis())
            if (retry && updated == 1) Result.retry() else Result.success()
        }
    }
}

class CaptureRecoveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as ReaderApplication).captureQueue.recover()
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Result.retry()
    }
}
