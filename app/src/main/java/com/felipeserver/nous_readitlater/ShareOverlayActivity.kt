package com.felipeserver.nous_readitlater

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.CaptureQueue
import kotlinx.coroutines.flow.collectLatest
import java.util.UUID
import com.felipeserver.nous_readitlater.data.SharedInputParser
import com.nous.designsystem.ui.glass.*
import com.nous.designsystem.ui.theme.FrauncesDisplay
import java.io.File
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val MAX_SHARED_TEXT_CHARS = 1_000_000
internal const val EXTRA_CAPTURE_DESTINATION = "com.felipeserver.nous_readitlater.CAPTURE_DESTINATION"

/** Estimate without allocating one String per word of a potentially large article. */
internal fun captureReadingMinutes(markdown: String): Int {
    var words = 0
    var inWord = false
    for (character in markdown) {
        if (character.isWhitespace()) inWord = false
        else if (!inWord) {
            words++
            inWord = true
        }
    }
    return (words / 200).coerceAtLeast(1)
}

internal data class CapturePresentation(
    val title: String = "Link compartilhado",
    val source: String = "",
    val minutes: Int? = null,
    val thumbnail: File? = null,
)

internal sealed interface ShareCaptureState {
    val presentation: CapturePresentation
    data class Saving(override val presentation: CapturePresentation) : ShareCaptureState
    data class Pending(val stage: String, val message: String?, override val presentation: CapturePresentation) : ShareCaptureState
    data class Saved(val articleId: String, override val presentation: CapturePresentation) : ShareCaptureState
    data class Failed(val message: String, val canRetry: Boolean = true,
        override val presentation: CapturePresentation = CapturePresentation()) : ShareCaptureState
}

private class ShareCaptureViewModel(private val repository: ArticleRepository, private val queue: CaptureQueue) : ViewModel() {
    private val _state = MutableStateFlow<ShareCaptureState>(ShareCaptureState.Saving(CapturePresentation()))
    val state = _state.asStateFlow()
    private var sharedText: String? = null
    private var subject: String? = null
    private var captureId: String? = null
    private var accepted = false
    private var observing = false
    private var initialPresentation = CapturePresentation()
    private var started = false

    fun start(raw: String?, subject: String?, id: String) {
        if (started) return
        started = true
        val text = raw?.takeIf { it.length <= MAX_SHARED_TEXT_CHARS && it.toByteArray(Charsets.UTF_8).size <= MAX_SHARED_TEXT_CHARS }
        val parsed = SharedInputParser.parse(text)
        if (parsed == null || text == null) {
            _state.value = ShareCaptureState.Failed("Não foi possível ler o conteúdo compartilhado.", canRetry = false)
            return
        }
        val host = parsed.url?.let { runCatching { URI(it).host?.removePrefix("www.") }.getOrNull() }
        initialPresentation = CapturePresentation(
            title = subject?.trim()?.take(160)?.takeIf { it.isNotBlank() }
                ?: if (host != null) "Link compartilhado" else parsed.value.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: "Texto compartilhado",
            source = host ?: "Texto compartilhado",
        )
        sharedText = text
        this.subject = subject
        captureId = id
        submit()
    }

    fun retry() {
        if (_state.value !is ShareCaptureState.Failed) return
        if (!observing) { submit(); return }
        val id = captureId ?: return
        viewModelScope.launch {
            try { queue.retry(id) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* persisted failure stays visible */ }
        }
    }

    fun cancel(onCancelled: () -> Unit) {
        val id = captureId ?: return
        viewModelScope.launch {
            try { if (queue.cancel(id)) onCancelled() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* no false confirmation */ }
        }
    }

    private fun submit() {
        if (observing) return
        val text = sharedText
        if (!accepted && text == null) return
        val id = captureId ?: return
        _state.value = ShareCaptureState.Saving(initialPresentation)
        observing = true
        viewModelScope.launch {
            try {
                if (!accepted) {
                    queue.enqueue(requireNotNull(text), subject, id)
                    accepted = true
                    sharedText = null
                }
                queue.observe(id).collectLatest { row ->
                    if (row == null) return@collectLatest
                    _state.value = when (row.state) {
                        "saved" -> saved(requireNotNull(row.articleId))
                        "failed" -> ShareCaptureState.Failed(row.error ?: "Não foi possível capturar. Tente novamente.", presentation = initialPresentation)
                        "cancelled" -> ShareCaptureState.Failed("Captura cancelada.", canRetry = false, presentation = initialPresentation)
                        else -> ShareCaptureState.Pending(row.state, row.error, initialPresentation)
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                _state.value = ShareCaptureState.Failed("Não foi possível consultar a captura. Tente novamente.", presentation = initialPresentation)
            } finally { observing = false }
        }
    }

    private suspend fun saved(id: String): ShareCaptureState {
            // The commit is already successful. Metadata is best effort and
            // must never turn a committed capture into an apparent failure/retry.
            val metadata = try {
                withContext(Dispatchers.IO) {
                    val article = withTimeoutOrNull(1200L) {
                        repository.observeArticleDetails(id).first()
                    }?.article
                    if (article == null) initialPresentation else CapturePresentation(
                        title = article.title,
                        source = article.url?.let { runCatching { URI(it).host?.removePrefix("www.") }.getOrNull() }
                            ?: initialPresentation.source,
                        minutes = captureReadingMinutes(article.primaryMarkdown),
                        thumbnail = repository.previewFile(id),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                initialPresentation
            }
        return ShareCaptureState.Saved(id, metadata)
    }
}

class ShareOverlayActivity : ComponentActivity() {
    private lateinit var captureModel: ShareCaptureViewModel
    private lateinit var captureId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                (application as ReaderApplication).let { ShareCaptureViewModel(it.articleRepository, it.captureQueue) } as T
        })[ShareCaptureViewModel::class.java]
        captureId = savedInstanceState?.getString("folio_capture_id") ?: UUID.randomUUID().toString()
        captureModel.start(readSharedText(intent), intent.getStringExtra(Intent.EXTRA_SUBJECT), captureId)
        setContent {
            val prefs = getSharedPreferences("nous_preferences", MODE_PRIVATE)
            val dark = when (prefs.getString("theme", "system")) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val reduceTransparency = prefs.getBoolean("glass_reduce_transparency", false)
            val reduceMotion = remember { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            FolioTheme(darkTheme = dark, reduceTransparency = reduceTransparency, reduceMotion = reduceMotion,
                glass = FolioGlassStyle.copy(contour = readFolioContour(this@ShareOverlayActivity)),
                performance = readFolioPerformance(this@ShareOverlayActivity), performanceWindow = window) {
                val state by captureModel.state.collectAsState()
                var compact by remember(state) { mutableStateOf(false) }
                ShareOverlayContent(
                    state, compact, captureModel::retry, ::finish,
                    onOpen = { openFolio(it) }, onLibrary = { openFolio("") },
                    onCancel = { captureModel.cancel(::finish) },
                )
                LaunchedEffect(state) {
                    if (state is ShareCaptureState.Saved) {
                        // Allow reading and choosing an action before automatic dismissal.
                        val accessibility = getSystemService(android.view.accessibility.AccessibilityManager::class.java)
                        val timeout = accessibility?.getRecommendedTimeoutMillis(6500,
                            android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT or
                                android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS) ?: 6500
                        delay(timeout.toLong())
                        compact = true
                        delay((accessibility?.getRecommendedTimeoutMillis(1800,
                            android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT or
                                android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS) ?: 1800).toLong())
                        finish()
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("folio_capture_id", captureId)
    }

    private fun openFolio(articleId: String) {
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_CAPTURE_DESTINATION, articleId)
        })
        finish()
    }

    private fun readSharedText(source: Intent): String? =
        source.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: source.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
}

/** Other apps' pixels are outside our window's Compose backdrop. Use the Folio
 * material surface instead of a fake live refraction of the originating app. */
@Composable
internal fun ShareOverlayContent(
    state: ShareCaptureState,
    compact: Boolean = false,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onOpen: (String) -> Unit,
    onLibrary: () -> Unit,
    onCancel: () -> Unit = {},
) {
    val reduceMotion = LocalReduceMotion.current
    val capsule = compact && state is ShareCaptureState.Saved
    var entered by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { entered = true }
    val entrance by animateFloatAsState(if (entered) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(280), label = "capture-entrance")
    val corner by animateDpAsState(if (capsule) 32.dp else 26.dp,
        animationSpec = if (reduceMotion) snap() else tween(280), label = "capture-corner")
    val shape = RoundedCornerShape(corner)
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val targetWidth = if (capsule) minOf(maxWidth, 292.dp) else minOf(maxWidth, 420.dp)
        val fontScale = LocalDensity.current.fontScale
        // The DS pills have a fixed height and the stock text action is single-line.
        // Keep their visual language, but give enlarged labels room to wrap and
        // preserve full-width, independently reachable touch targets.
        val stackActions = targetWidth < 320.dp || fontScale >= 1.5f
        val actionHeight = (48f + 16f * (fontScale.coerceAtLeast(1f) - 1f)).dp
        // At large text sizes keep the status and actions visible. Only the
        // article preview scrolls when there is enough vertical room. In
        // very short windows the entire sheet remains scrollable instead.
        val pinControls = stackActions && !capsule && maxHeight >= 520.dp && fontScale <= 2f
        val contentPadding = if (capsule) 14.dp else if (stackActions) 12.dp else 20.dp
        val contentGap = if (capsule) 0.dp else if (stackActions) 10.dp else 14.dp
        val width by animateDpAsState(targetWidth, animationSpec = if (reduceMotion) snap() else tween(300),
            label = "capture-width")
        FolioGlassSurface(
            modifier = Modifier.width(width).graphicsLayer {
                alpha = entrance
                translationY = (1f - entrance) * 24.dp.toPx()
                scaleX = .96f + .04f * entrance
                scaleY = scaleX
            }.shadow(16.dp, shape, clip = false)
                .border(1.dp, FolioPalette.Border, shape)
                .animateContentSize(animationSpec = if (reduceMotion) snap() else tween(300))
                .testTag("share-capture-card"),
            shape = shape, optical = false,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)
                .then(if (pinControls) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(contentGap)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("share-capture-status").then(if (capsule && state is ShareCaptureState.Saved)
                        Modifier.heightIn(min = 48.dp).clickable { onOpen(state.articleId) } else Modifier)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Box(Modifier.size(if (stackActions && !capsule) 32.dp else 42.dp).clip(CircleShape)
                        .background(if (state is ShareCaptureState.Failed) FolioPalette.Clay.copy(alpha = .15f) else FolioPalette.OliveSoft),
                        contentAlignment = Alignment.Center) {
                        when (state) {
                            is ShareCaptureState.Saving -> GlassLoader(size = 24.dp, color = FolioPalette.Olive, label = "Salvando")
                            is ShareCaptureState.Pending -> if (state.stage == "queued") Icon(Icons.Outlined.Link, null, tint = FolioPalette.Olive) else GlassLoader(size = 24.dp, color = FolioPalette.Olive, label = "Processando")
                            is ShareCaptureState.Saved -> Icon(Icons.Outlined.Check, null, tint = FolioPalette.Olive)
                            is ShareCaptureState.Failed -> Icon(Icons.Outlined.Info, null, tint = FolioPalette.Clay)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(when (state) {
                            is ShareCaptureState.Saving -> "Salvando no Folio"
                            is ShareCaptureState.Pending -> when (state.stage) {
                                "queued" -> "Na fila de captura"
                                "downloading" -> "Baixando conteúdo"
                                "extracting" -> "Extraindo artigo"
                                "saving" -> "Salvando artigo"
                                else -> "Preparando captura"
                            }
                            is ShareCaptureState.Saved -> "Artigo salvo"
                            is ShareCaptureState.Failed -> "Não foi possível salvar"
                        }, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FrauncesDisplay),
                            color = FolioPalette.Ink)
                        Text(when (state) {
                            is ShareCaptureState.Saving -> "Capturando e preparando a leitura"
                            is ShareCaptureState.Pending -> state.message ?: if (state.stage == "queued") "Aguardando conexão ou processamento." else "O Folio está preparando a leitura."
                            is ShareCaptureState.Saved -> if (capsule) "Toque para abrir" else "Disponível na sua biblioteca"
                            is ShareCaptureState.Failed -> state.message
                        }, style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
                    }
                }
                if (!capsule) {
                    Box(Modifier.fillMaxWidth().then(if (pinControls)
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()) else Modifier)) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(FolioPalette.Muted)
                            .padding(if (stackActions) 10.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!stackActions) Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(FolioPalette.OliveSoft),
                                contentAlignment = Alignment.Center) {
                                val thumbnail = state.presentation.thumbnail
                                if (thumbnail != null) AsyncImage(model = thumbnail, contentDescription = null,
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else Icon(if (state.presentation.source == "Texto compartilhado") Icons.Outlined.Description else Icons.Outlined.Link,
                                    null, tint = FolioPalette.Olive)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(state.presentation.title, fontFamily = FrauncesDisplay, style = MaterialTheme.typography.titleMedium,
                                    color = FolioPalette.Ink, maxLines = if (stackActions) 2 else 3, overflow = TextOverflow.Ellipsis)
                                val subtitle = listOfNotNull(state.presentation.source.takeIf { it.isNotBlank() },
                                    state.presentation.minutes?.let { "$it min de leitura" }).joinToString(" · ")
                                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = FolioPalette.Secondary,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (stackActions) 8.dp else 14.dp)) {
                        when (state) {
                            is ShareCaptureState.Saving -> Text("Registrando a captura.", style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
                            is ShareCaptureState.Pending -> {
                                Text("Você pode fechar esta tela. A captura continuará quando possível.", style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
                                if (stackActions) {
                                    CaptureAccessibleAction("Continuar depois", onClose, actionHeight, primary = true)
                                    CaptureAccessibleAction("Cancelar captura", onCancel, actionHeight)
                                } else {
                                    FolioPrimaryAction(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Continuar depois") }
                                    GlassTextAction("Cancelar captura", onCancel, accent = FolioPalette.Clay)
                                }
                            }
                            is ShareCaptureState.Saved -> {
                                if (stackActions) {
                                    CaptureAccessibleAction("Abrir agora", { onOpen(state.articleId) }, actionHeight, primary = true)
                                    CaptureAccessibleAction("Ver biblioteca", onLibrary, actionHeight)
                                    CaptureAccessibleAction("Fechar", onClose, actionHeight)
                                } else {
                                    FolioPrimaryAction(onClick = { onOpen(state.articleId) }, modifier = Modifier.fillMaxWidth()) { Text("Abrir agora") }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        GlassTextAction("Ver biblioteca", onLibrary, accent = FolioPalette.Olive)
                                        GlassTextAction("Fechar", onClose, accent = FolioPalette.Secondary)
                                    }
                                }
                            }
                            is ShareCaptureState.Failed -> {
                                if (stackActions) {
                                    if (state.canRetry) CaptureAccessibleAction("Tentar novamente", onRetry, actionHeight, primary = true)
                                    CaptureAccessibleAction("Fechar", onClose, actionHeight)
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        GlassTextAction("Fechar", onClose, accent = FolioPalette.Secondary)
                                        if (state.canRetry) FolioPrimaryAction(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Tentar novamente") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureAccessibleAction(label: String, onClick: () -> Unit, height: androidx.compose.ui.unit.Dp, primary: Boolean = false) {
    GlassPill(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        tint = if (primary) FolioPalette.Olive else Color.Unspecified,
        height = height,
        horizontalPadding = 12.dp,
        label = label,
    ) {
        Text(label, color = if (primary) MaterialTheme.colorScheme.onPrimary else FolioPalette.Ink,
            style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Preview(name = "Captura — salvo", widthDp = 393, heightDp = 700)
@Composable
private fun ShareOverlayPreview() {
    FolioTheme(darkTheme = false, reduceMotion = true, reduceTransparency = true) {
        Box(Modifier.fillMaxSize().background(FolioPalette.Canvas)) {
            ShareOverlayContent(ShareCaptureState.Saved("sample", CapturePresentation("The future of intelligence", "example.com", 8)),
                onRetry = {}, onClose = {}, onOpen = {}, onLibrary = {})
        }
    }
}
