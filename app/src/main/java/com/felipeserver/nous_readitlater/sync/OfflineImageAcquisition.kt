package com.felipeserver.nous_readitlater.sync

import android.content.Context
import android.graphics.BitmapFactory
import androidx.work.*
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.ReaderApplication
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.parseMarkdown
import com.mikepenz.markdown.utils.resolveImageLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Discover actual Markdown image nodes, not example syntax in code blocks.
 * Keep the reference used by the reader distinct from the resolved HTTP URL. */
internal data class OfflineImageReference(val original: String, val url: HttpUrl)

internal fun offlineImageReferences(markdown: String, baseUrl: String): List<OfflineImageReference> {
    if ("![" !in markdown) return emptyList()
    val base = baseUrl.toHttpUrlOrNull() ?: return emptyList()
    val state = parseMarkdown(markdown) as? State.Success ?: return emptyList()
    val found = linkedMapOf<String, OfflineImageReference>()
    val nodes = ArrayDeque<ASTNode>()
    nodes.add(state.node)
    while (nodes.isNotEmpty()) {
        val node = nodes.removeFirst()
        if (node.type == MarkdownElementTypes.IMAGE) {
            val ref = node.resolveImageLink(state.content, state.referenceLinkHandler)
                ?.removePrefix("<")?.removeSuffix(">")?.takeIf(String::isNotBlank)
            if (ref != null) {
                val url = base.resolve(ref)
                if (url != null && url.username.isEmpty() && url.password.isEmpty() &&
                    !ref.startsWith("data:", true) && !ref.startsWith("file:", true) &&
                    !ref.startsWith("content:", true)) {
                    found.putIfAbsent(ref, OfflineImageReference(ref, url.newBuilder().fragment(null).build()))
                }
            }
        } else node.children.asReversed().forEach(nodes::addFirst)
    }
    return found.values.toList()
}

/** Bind validation to the actual DNS results used by OkHttp. Do not allow
 * arbitrary article markup to probe local services or metadata endpoints. */
internal fun publicImageAddress(address: InetAddress): Boolean {
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress) return false
    val a = address.address.map { it.toInt() and 255 }
    if (a.size == 4) {
        return a[0] in 1..223 && a[0] != 127 &&
            !(a[0] == 100 && a[1] in 64..127) &&
            !(a[0] == 169 && a[1] == 254) &&
            !(a[0] == 192 && a[1] == 0) &&
            !(a[0] == 192 && a[1] == 88 && a[2] == 99) &&
            !(a[0] == 198 && a[1] == 51 && a[2] == 100) &&
            !(a[0] == 203 && a[1] == 0 && a[2] == 113) &&
            !(a[0] == 198 && a[1] in 18..19)
    }
    // Only IPv6 global unicast; exclude transition and documentation ranges.
    return a.size == 16 && a[0] in 0x20..0x3f &&
        !(a[0] == 0x20 && a[1] == 0x02) &&
        !(a[0] == 0x20 && a[1] == 0x01 && (a[2] < 2 || (a[2] == 0x0d && a[3] == 0xb8)))
}

internal data class DownloadedImage(val mime: String, val bytes: ByteArray)

internal class OfflineImageFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                Dns.SYSTEM.lookup(hostname).filter(::publicImageAddress)
                    .ifEmpty { throw UnknownHostException("Non-public image destination") }
        })
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun fetch(initial: HttpUrl, limit: Int): DownloadedImage? = withContext(Dispatchers.IO) {
        var url = initial
        repeat(4) {
            currentCoroutineContext().ensureActive()
            // OkHttp can bypass DNS for numeric hosts: reject such destinations
            // here as well. DNS hostnames are checked by the client above.
            if (url.username.isNotEmpty() || url.password.isNotEmpty() ||
                ((url.host.contains(':') || url.host.all { it.isDigit() || it == '.' }) &&
                    !publicImageAddress(InetAddress.getByName(url.host)))) return@withContext null
            val request = Request.Builder().url(url).header("Accept", "image/*").build()
            client.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val next = response.header("Location")?.let(url::resolve) ?: return@withContext null
                    if (url.isHttps && !next.isHttps) return@withContext null
                    url = next
                } else {
                    if (response.code != 200) return@withContext null
                    val body = response.body ?: return@withContext null
                    val mime = body.contentType()?.let { it.type + "/" + it.subtype } ?: return@withContext null
                    if (mime !in SUPPORTED || body.contentLength() > limit) return@withContext null
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    body.byteStream().use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (bytes.size() + count > limit) return@withContext null
                            bytes.write(buffer, 0, count)
                        }
                    }
                    val data = bytes.toByteArray()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                    if (bounds.outMimeType != mime || bounds.outWidth !in 1..16000 ||
                        bounds.outHeight !in 1..16000 ||
                        bounds.outWidth.toLong() * bounds.outHeight > 40_000_000L) return@withContext null
                    return@withContext DownloadedImage(mime, data)
                }
            }
        }
        null
    }

    private companion object {
        val SUPPORTED = setOf("image/jpeg", "image/png", "image/webp", "image/gif")
    }
}

internal const val OFFLINE_ARTICLE_IMAGE_BUDGET = 32L * 1024 * 1024

internal data class OfflineImagePlan(val missing: List<OfflineImageReference>, val remaining: Long)

/** Reserve all already-persisted references before attempting any missing
 * image, regardless of document order or the order of previous retries. */
internal fun planOfflineImages(
    refs: List<OfflineImageReference>,
    existingSize: (OfflineImageReference) -> Long?,
    budget: Long = OFFLINE_ARTICLE_IMAGE_BUDGET,
): OfflineImagePlan {
    require(budget >= 0)
    var remaining = budget
    val missing = mutableListOf<OfflineImageReference>()
    for (ref in refs) {
        val size = existingSize(ref)
        if (size == null) missing += ref
        else {
            require(size > 0)
            remaining = (remaining - size).coerceAtLeast(0L)
        }
    }
    return OfflineImagePlan(missing, remaining)
}

/** A monotonic admission budget, not a hard cancellation deadline. An
 * already-running HTTP call may finish after this window; no new image
 * request is admitted once the window has elapsed. */
internal class OfflineImageAttemptWindow(
    private val nanoTime: () -> Long = System::nanoTime,
    private val budgetNanos: Long = TimeUnit.MINUTES.toNanos(3),
) {
    init { require(budgetNanos > 0L) }
    private val started = nanoTime()
    fun canStartImage(): Boolean = nanoTime() - started < budgetNanos
}

/** Independent from the capture transaction. WorkManager persists the job;
 * image failures never mark an otherwise saved article as failed. */
/** The injectable dependencies are internal, used by the test-only
 * WorkerFactory. Normal WorkManager construction always uses production DNS
 * and the application repository. Resolve dependencies on the worker IO path. */
internal data class OfflineImageWorkerDependencies(
    val database: ArticleDatabase,
    val repository: ArticleRepository,
    val fetcher: OfflineImageFetcher,
)

class OfflineImageWorker internal constructor(
    context: Context, params: WorkerParameters,
    private val dependencies: () -> OfflineImageWorkerDependencies,
) : CoroutineWorker(context, params) {
    constructor(context: Context, params: WorkerParameters) : this(context, params, {
        val app = context.applicationContext as ReaderApplication
        OfflineImageWorkerDependencies(ArticleDatabase.get(app), app.articleRepository, OfflineImageFetcher())
    })

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val window = OfflineImageAttemptWindow()
        val id = inputData.getString("article_id") ?: return@withContext Result.failure()
        val inputs = dependencies()
        val dao = inputs.database.articleDao()
        val article = dao.getArticle(id) ?: return@withContext Result.success()
        val url = article.url ?: return@withContext Result.success()
        val repository = inputs.repository
        val binding = repository.acquisitionBinding(id, url, article.primaryMarkdown)
        val attempts = OfflineImageAttempts(java.io.File(applicationContext.filesDir, "offline-images-v1/attempts"))
        val revision = attempts.revision(url, article.primaryMarkdown)
        val refs = offlineImageReferences(article.primaryMarkdown, url).take(32)
        val store = OfflineImageStore(java.io.File(applicationContext.filesDir, "offline-images-v1"))
        val fetcher = inputs.fetcher
        val workerContext = currentCoroutineContext()
        val plan = planOfflineImages(refs, existingSize = { ref ->
            workerContext.ensureActive()
            store.resolve(id, ref.original)?.size
        })
        var remaining = plan.remaining
        var transientFailure = false
        for (ref in plan.missing) {
            currentCoroutineContext().ensureActive()
            // A concurrent restoration may have supplied an image since
            // planning. Preserve it and reserve its bytes as well.
            val existing = store.resolve(id, ref.original)
            if (existing != null) { remaining = (remaining - existing.size).coerceAtLeast(0L); continue }
            if (remaining <= 0) break
            if (dao.getArticle(id)?.let { it.url == url && it.primaryMarkdown == article.primaryMarkdown } != true) return@withContext Result.success()
            if (!window.canStartImage()) {
                // Retain already-persisted progress. A subsequent bounded
                // attempt will skip it; after the retry limit the result
                // remains partial, not an assertion of offline completeness.
                transientFailure = true
                break
            }
            try {
                val image = fetcher.fetch(ref.url, minOf(remaining, OfflineImageStore.MAX_IMAGE_BYTES.toLong()).toInt())
                    ?: continue
                val persisted = repository.persistAcquiredImage(id, url, article.primaryMarkdown, binding,
                    ref.original, image.mime, image.bytes)
                if (!persisted.current) return@withContext Result.success()
                if (persisted.proven && binding != null) {
                    // Proof is already durable. A scheduling failure must not
                    // invalidate offline media; periodic sync can recover it.
                    try {
                        DriveSyncSession.enqueueNow(applicationContext, binding.accountId, await = true)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) { /* periodic sync repairs missed wakeups */ }
                }
                val persistedSize = persisted.persistedSize
                if (persistedSize != null) {
                    remaining = (remaining - persistedSize).coerceAtLeast(0L)
                } else {
                    // The automatic allowance is exhausted. Preserve the
                    // text and all existing images, without evicting them.
                    break
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                transientFailure = true
            }
        }
        if (transientFailure && runAttemptCount < 2) return@withContext Result.retry()
        val current = dao.getArticle(id)
        if (current != null && current.url == url && current.primaryMarkdown == article.primaryMarkdown) {
            // Publish only after the attempt terminates; a stopped worker leaves
            // no marker, so recovery can schedule the same document again.
            try { attempts.record(id, revision) }
            catch (_: IOException) { return@withContext if (runAttemptCount < 2) Result.retry() else Result.failure() }
        }
        Result.success()
    }

    companion object {
        /** Explicit retry is independent of a terminal marker. KEEP joins
         * an existing unique request instead of starting competing writers.
         * Success means a request was accepted/kept, not images downloaded. */
        internal suspend fun retryMissing(context: Context, articleId: String): Boolean = withContext(Dispatchers.IO) {
            val dao = ArticleDatabase.get(context.applicationContext).articleDao()
            val article = dao.getArticle(articleId) ?: return@withContext false
            val availability = inspectOfflineImages(context, articleId, article.primaryMarkdown, article.url)
            if (availability.retryableMissing == 0) return@withContext false
            val current = dao.getArticle(articleId) ?: return@withContext false
            if (current.url != article.url || current.primaryMarkdown != article.primaryMarkdown) return@withContext false
            enqueue(context.applicationContext, articleId, await = true)
            true
        }

        internal fun enqueue(context: Context, articleId: String, await: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<OfflineImageWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf("article_id" to articleId))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            val operation = WorkManager.getInstance(context).enqueueUniqueWork("folio-offline-images:$articleId", ExistingWorkPolicy.KEEP, request)
            if (await) operation.result.get()
        }
    }
}
