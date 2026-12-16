package com.felipeserver.nous_readitlater

import android.app.Application
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SavedArticle
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.CancellationException
import com.felipeserver.nous_readitlater.processing.KleadProcessor
import com.felipeserver.nous_readitlater.sync.DriveSyncSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ReaderApplication : Application() {
    internal val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val readerPrewarm = Channel<SavedArticle>(2, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    val articleRepository: ArticleRepository by lazy {
        ArticleRepository(
            context = this,
            dao = ArticleDatabase.get(this).articleDao(),
            processors = listOf(KleadProcessor(com.felipeserver.nous_readitlater.processing.LocalWebViewArticleSource(this))),
            onArticleCaptured = {
                readerPrewarm.trySend(it)
                if (it.url != null && "![" in it.primaryMarkdown) com.felipeserver.nous_readitlater.sync.OfflineImageWorker.enqueue(this, it.id)
            },
        )
    }

    internal val captureQueue by lazy { com.felipeserver.nous_readitlater.data.CaptureQueue(this, ArticleDatabase.get(this)) }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) ReaderMarkdownCache.clear()
    }

    override fun onCreate() {
        super.onCreate()
        backgroundScope.launch(Dispatchers.IO) {
            try { captureQueue.recover() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* WorkManager periodic repair remains available */ }
            // Capture recovery has priority. Persist the maintenance schedule
            // afterwards instead of competing for WorkManager initialization.
            try { com.felipeserver.nous_readitlater.sync.OfflineImageRecoveryWorker.schedule(this@ReaderApplication) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* next process start repairs scheduling */ }
        }
        backgroundScope.launch(Dispatchers.Default) {
            for (article in readerPrewarm) {
                try {
                    prepareReaderDocument(this@ReaderApplication, article.id, article.primaryMarkdown, article.title, article.author)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) { /* reader will retry on demand */ }
            }
        }
        backgroundScope.launch {
            articleRepository.observeSyncAccount().collectLatest { accountId ->
                if (accountId == null) return@collectLatest
                if (DriveSyncSession.read(this@ReaderApplication)?.id == accountId) {
                    DriveSyncSession.schedule(this@ReaderApplication, accountId)
                }
                articleRepository.observeNewestPendingRevision(accountId).collectLatest { revision ->
                    if (revision != null) {
                        delay(1_000)
                        if (DriveSyncSession.read(this@ReaderApplication)?.id == accountId) {
                            DriveSyncSession.enqueueNow(this@ReaderApplication, accountId)
                        }
                    }
                }
            }
        }
    }
}
