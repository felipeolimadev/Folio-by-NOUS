package com.felipeserver.nous_readitlater

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.work.WorkManager
import com.felipeserver.nous_readitlater.sync.OfflineImageAvailability
import com.felipeserver.nous_readitlater.sync.OfflineMediaChanges
import kotlinx.coroutines.flow.combine
import com.felipeserver.nous_readitlater.sync.OfflineImageWorker
import com.felipeserver.nous_readitlater.sync.inspectOfflineImages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private data class ReaderMediaStatus(
    val availability: OfflineImageAvailability? = null,
    val active: Boolean = false,
)

/** Keep coroutine/Flow transformations outside composable inline scopes. */
private suspend fun observeReaderMedia(
    context: Context, articleId: String, markdown: String, url: String?,
    publish: (ReaderMediaStatus) -> Unit,
) {
    try {
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("folio-offline-images:$articleId")
            .map { infos -> infos.map { it.id to it.state } }
            .distinctUntilChanged()
            .combine(OfflineMediaChanges.observe(articleId)) { states, _ -> states }
            .collectLatest { states ->
                val active = states.any { !it.second.isFinished }
                publish(ReaderMediaStatus(inspectOfflineImages(context, articleId, markdown, url), active))
            }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        publish(ReaderMediaStatus(OfflineImageAvailability(null, 0, 0, false)))
    }
}

@Composable
internal fun ReaderOfflineMedia(articleId: String?, markdown: String, url: String?) {
    if (articleId == null || "![" !in markdown || LocalInspectionMode.current) return
    val context = LocalContext.current.applicationContext
    key(articleId, markdown, url) {
        ReaderOfflineMediaSession(context, articleId, markdown, url)
    }
}

@Composable
private fun ReaderOfflineMediaSession(context: Context, articleId: String, markdown: String, url: String?) {
    val scope = rememberCoroutineScope()
    var requesting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val status by produceState(ReaderMediaStatus(), refresh) {
        observeReaderMedia(context, articleId, markdown, url) { value = it }
    }
    val availability = status.availability ?: return
    OfflineMediaIndicator(availability, status.active || requesting, message, onRetry = {
        if (!requesting && !status.active) {
            requesting = true
            message = null
            scope.launch {
                try {
                    val accepted = OfflineImageWorker.retryMissing(context, articleId)
                    message = if (accepted) "Recuperação solicitada." else "Nenhuma imagem elegível para recuperar."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = "Não foi possível solicitar a recuperação."
                } finally {
                    requesting = false
                    refresh++
                }
            }
        }
    })
}
