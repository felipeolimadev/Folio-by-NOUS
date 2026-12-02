package com.felipeserver.nous_readitlater

import android.os.Bundle
import android.os.Build
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.felipeserver.nous_readitlater.ui.theme.NOUSReadItLaterTheme
import com.felipeserver.nous_readitlater.ui.theme.ReaderColors
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.NavigationGlassMaterial
import coil3.compose.AsyncImage
import com.felipeserver.nous_readitlater.data.ArticleDetails
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.ProcessorId
import com.felipeserver.nous_readitlater.data.SavedArticle
import com.felipeserver.nous_readitlater.data.SharedInputParser
import com.felipeserver.nous_readitlater.data.SourceKind
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class ReaderScreen { Library, Archive, Settings, Search, Article }
private enum class AppThemeChoice(val label: String, val storedValue: String) {
    System("Sistema", "system"), Light("Claro", "light"), Dark("Escuro", "dark");
    companion object { fun from(value: String?) = entries.firstOrNull { it.storedValue == value } ?: System }
}
private enum class CapturePhase { Saving, Saved, Failed }
private data class CaptureFeedback(val shareId: String, val phase: CapturePhase, val message: String? = null)
private enum class UndoKind { Archive, Delete }
private data class PendingUndo(val article: Article, val kind: UndoKind)
private data class PendingDeleteConfirmation(val article: Article)
private enum class ReadingFilter(val label: String) { All("Todos"), Unread("Não lidos"), Completed("Lidos") }
private enum class SearchFilter(val label: String) { All("Tudo"), Titles("Títulos"), Sources("Sites") }
private enum class ArticleSort(val label: String, val shortLabel: String) {
    Newest("Mais recentes", "Recentes"),
    Oldest("Mais antigos", "Antigos"),
    Title("Título A-Z", "A-Z"),
}

private data class Article(
    val id: String,
    val title: String,
    val source: String,
    val detail: String,
    val minutes: Int,
    val reading: Boolean = false,
    val complete: Boolean = false,
    val markdown: String = "",
    val saved: SavedArticle? = null,
    val savedAt: Long = saved?.createdAt ?: 0L,
    val thumbnailFile: java.io.File? = null,
    val archivedAt: Long? = null,
)

private val articleDayFormatter = DateTimeFormatter.ofPattern("d MMM", Locale("pt", "BR"))
private val articleMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("pt", "BR"))

private fun Article.savedAtMillis(): Long = savedAt
private fun Article.savedDate() = Instant.ofEpochMilli(savedAtMillis()).atZone(ZoneId.systemDefault()).toLocalDate()

private val starterArticleUrls = listOf(
    "https://ourworldindata.org/technology-long-run",
    "https://ourworldindata.org/data-insights/internet-use-became-the-norm-for-humanity-only-very-recently",
    "https://www.theguardian.com/science/2024/feb/20/solar-storms-ice-cores-and-nuns-teeth-inside-the-new-science-of-history",
    "https://www.theguardian.com/science/2024/apr/27/we-live-in-a-golden-time-of-exploration-astronomer-lisa-kaltenegger-on-the-hunt-for-signs-of-extraterrestrial-life",
    "https://waitbutwhy.com/2017/04/neuralink.html",
)
class MainActivity : ComponentActivity() {
    private var pendingShare by mutableStateOf<PendingShare?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        acceptShareIntent(intent)
        enableEdgeToEdge()
        setContent {
            var themeChoice by rememberSaveable {
                mutableStateOf(AppThemeChoice.from(getSharedPreferences("nous_preferences", MODE_PRIVATE).getString("theme", "system")))
            }
            var glasmioRefractionPercent by rememberSaveable {
                mutableStateOf(
                    getSharedPreferences("nous_preferences", MODE_PRIVATE)
                        .getInt("glasmio_refraction_percent", 35)
                        .coerceIn(0, 100),
                )
            }
            var glasmioReadabilityPercent by rememberSaveable {
                mutableStateOf(
                    getSharedPreferences("nous_preferences", MODE_PRIVATE)
                        .getInt("glasmio_readability_percent", 72)
                        .coerceIn(0, 100),
                )
            }
            val useDarkTheme = when (themeChoice) {
                AppThemeChoice.System -> isSystemInDarkTheme()
                AppThemeChoice.Light -> false
                AppThemeChoice.Dark -> true
            }
            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }
            val readerContent: @Composable () -> Unit = {
                NOUSReadItLaterTheme(darkTheme = useDarkTheme) {
                    ReaderApp(
                        repository = (application as ReaderApplication).articleRepository,
                        pendingShare = pendingShare,
                        themeChoice = themeChoice,
                        darkTheme = useDarkTheme,
                        glasmioRefractionPercent = glasmioRefractionPercent,
                        glasmioReadabilityPercent = glasmioReadabilityPercent,
                        onThemeChoice = { choice ->
                            themeChoice = choice
                            getSharedPreferences("nous_preferences", MODE_PRIVATE).edit().putString("theme", choice.storedValue).apply()
                        },
                        onGlasmioSettingsChange = { refraction, readability ->
                            val clampedRefraction = refraction.coerceIn(0, 100)
                            val clampedReadability = readability.coerceIn(0, 100)
                            glasmioRefractionPercent = clampedRefraction
                            glasmioReadabilityPercent = clampedReadability
                            getSharedPreferences("nous_preferences", MODE_PRIVATE)
                                .edit()
                                .putInt("glasmio_refraction_percent", clampedRefraction)
                                .putInt("glasmio_readability_percent", clampedReadability)
                                .apply()
                        },
                        onShareConsumed = { shareId -> if (pendingShare?.id == shareId) pendingShare = null },
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                GlasmioTheme(
                    isDark = useDarkTheme,
                    appearance = GlassAppearance(
                        liquidGlassEnabled = true,
                        reduceTransparency = false,
                    ),
                    content = readerContent,
                )
            } else {
                readerContent()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptShareIntent(intent)
    }

    private fun acceptShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
            ?: return
        if (sharedText.length > MAX_SHARED_TEXT_CHARS || SharedInputParser.parse(sharedText) == null) return
        pendingShare = PendingShare(java.util.UUID.randomUUID().toString(), sharedText)
    }

    private companion object {
        const val MAX_SHARED_TEXT_CHARS = 1_000_000
    }
}
private data class PendingShare(val id: String, val text: String)

@Composable
private fun ReaderApp(
    repository: ArticleRepository,
    pendingShare: PendingShare?,
    themeChoice: AppThemeChoice,
    darkTheme: Boolean,
    glasmioRefractionPercent: Int,
    glasmioReadabilityPercent: Int,
    onThemeChoice: (AppThemeChoice) -> Unit,
    onGlasmioSettingsChange: (Int, Int) -> Unit,
    onShareConsumed: (String) -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(ReaderScreen.Library) }
    var previousScreen by rememberSaveable { mutableStateOf(ReaderScreen.Library) }
    var query by rememberSaveable { mutableStateOf("") }
    var librarySearchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(ReadingFilter.All) }
    var articleSort by rememberSaveable { mutableStateOf(ArticleSort.Newest) }
    var searchFilter by rememberSaveable { mutableStateOf(SearchFilter.All) }
    var selectedArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var previewRefresh by remember { mutableStateOf(0) }
    var selectedProcessorId by rememberSaveable { mutableStateOf(ProcessorId.KLEAD.storedValue) }
    var selectedMarkdownRenderer by rememberSaveable(selectedArticleId) { mutableStateOf(MarkdownRenderer.ENRICHED.storedValue) }
    var favorite by rememberSaveable { mutableStateOf(false) }
    var readerProgress by rememberSaveable { mutableStateOf(14f) }
    var showArticleMenu by remember { mutableStateOf(false) }
    var showMessage by remember { mutableStateOf<String?>(null) }
    var pendingDeleteIds by remember { mutableStateOf(emptySet<String>()) }
    var pendingUndo by remember { mutableStateOf<PendingUndo?>(null) }
    var pendingDeleteConfirmation by remember { mutableStateOf<PendingDeleteConfirmation?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    var processingProcessor by remember { mutableStateOf<String?>(null) }
    var processingError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val setArticleRead: (Article, Boolean) -> Unit = { target, isRead ->
        scope.launch {
            try {
                repository.setRead(target.id, isRead)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showMessage = exception.message ?: "Não foi possível atualizar o status de leitura."
            }
        }
    }

    LaunchedEffect(repository) {
        try {
            repository.seedArticles(starterArticleUrls)
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            showMessage = "Não foi possível baixar os artigos iniciais. Confira sua conexão."
        }
    }

    val savedArticles by repository.observeArticles().collectAsState(initial = emptyList())
    val articles = remember(savedArticles, previewRefresh) {
        savedArticles.map { saved ->
            val host = if (saved.sourceKind == SourceKind.LINK) {
                saved.url?.let { runCatching { java.net.URI(it).host?.removePrefix("www.") }.getOrNull() }
            } else null
            val formattedSource = listOfNotNull(
                host?.takeIf(String::isNotBlank),
                saved.author?.takeIf(String::isNotBlank),
            ).distinct().joinToString(" · ").ifBlank {
                if (saved.sourceKind == SourceKind.LINK) "Link salvo" else "Nota de texto"
            }
            Article(
                id = saved.id,
                title = saved.title,
                source = formattedSource,
                detail = "",
                minutes = (saved.primaryMarkdown.split(Regex("\\s+")).size / 200).coerceAtLeast(1),
                savedAt = saved.createdAt,
                markdown = saved.primaryMarkdown,
                saved = saved,
                complete = saved.isRead,
                thumbnailFile = repository.previewFile(saved.id),
                archivedAt = saved.archivedAt,
            )
        }
    }
    val activeArticles = remember(articles, pendingDeleteIds) {
        articles.filter { it.archivedAt == null && it.id !in pendingDeleteIds }
    }
    val archivedArticles = remember(articles, pendingDeleteIds) {
        articles.filter { it.archivedAt != null && it.id !in pendingDeleteIds }
            .sortedByDescending { it.archivedAt }
    }

    val archiveArticle: (Article) -> Unit = { target ->
        scope.launch {
            try {
                repository.archive(target.id)
                val result = snackbarHostState.showSnackbar("Artigo arquivado", "Desfazer", withDismissAction = true)
                if (result == SnackbarResult.ActionPerformed) {
                    repository.restore(target.id)
                    snackbarHostState.showSnackbar("Artigo restaurado", duration = SnackbarDuration.Short)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showMessage = exception.message ?: "Não foi possível arquivar este artigo."
            }
        }
    }
    val restoreArticle: (Article) -> Unit = { target ->
        scope.launch {
            try {
                repository.restore(target.id)
                snackbarHostState.showSnackbar("Artigo restaurado")
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showMessage = exception.message ?: "Não foi possível restaurar este artigo."
            }
        }
    }
    val deleteArticle: (Article) -> Unit = { target ->
        if (target.id !in pendingDeleteIds) pendingDeleteConfirmation = PendingDeleteConfirmation(target)
    }
    val confirmDeleteArticle: () -> Unit = {
        pendingDeleteConfirmation?.article?.let { target ->
            pendingDeleteIds = pendingDeleteIds + target.id
            pendingUndo = PendingUndo(target, UndoKind.Delete)
        }
        pendingDeleteConfirmation = null
    }
    val undoPendingAction: () -> Unit = {
        val action = pendingUndo
        if (action != null) {
            if (action.kind == UndoKind.Delete) {
                pendingDeleteIds = pendingDeleteIds - action.article.id
                pendingUndo = null
                scope.launch {
                    snackbarHostState.showSnackbar("Artigo restaurado", duration = SnackbarDuration.Short)
                }
            } else scope.launch {
                try {
                    repository.restore(action.article.id)
                    pendingUndo = null
                    snackbarHostState.showSnackbar("Artigo restaurado", duration = SnackbarDuration.Short)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    showMessage = exception.message ?: "Não foi possível desfazer a ação."
                }
            }
        }
    }
    val dismissPendingAction: () -> Unit = {
        val action = pendingUndo
        if (action == null) Unit
        else if (action.kind == UndoKind.Archive) pendingUndo = null
        else scope.launch {
            try {
                if (action.article.saved != null) repository.delete(action.article.id)
                pendingDeleteIds = pendingDeleteIds - action.article.id
                pendingUndo = null
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                pendingDeleteIds = pendingDeleteIds - action.article.id
                pendingUndo = null
                showMessage = exception.message ?: "Não foi possível excluir este artigo."
            }
        }
    }
    LaunchedEffect(pendingUndo) {
        val action = pendingUndo ?: return@LaunchedEffect
        if (action.kind == UndoKind.Delete) {
            delay(5_000L)
            if (pendingUndo == action) dismissPendingAction()
        }
    }

    val article = articles.firstOrNull { it.id == selectedArticleId } ?: articles.firstOrNull()
    val detailsFlow = remember(article?.id, repository) {
        article?.let { repository.observeArticleDetails(it.id) } ?: flowOf(null)
    }
    val articleDetails by detailsFlow.collectAsState(initial = null)
    val articleKey = article?.id
    val currentArticleDetails = articleDetails?.takeIf { it.article.id == articleKey }
    LaunchedEffect(articles, selectedArticleId) {
        if (selectedArticleId == null && articles.isNotEmpty()) selectedArticleId = articles.first().id
    }
    var captureFeedback by remember { mutableStateOf<CaptureFeedback?>(null) }

    LaunchedEffect(articleKey, articleDetails) {
        val details = currentArticleDetails ?: return@LaunchedEffect
        if (details.article.id != articleKey) return@LaunchedEffect
        val selectedHasResult = details.results.any { it.processorId == selectedProcessorId && !it.markdown.isNullOrBlank() }
        if (!selectedHasResult) {
            selectedProcessorId = details.article.primaryProcessor ?: ProcessorId.KLEAD.storedValue
        }
    }


    LaunchedEffect(pendingShare?.id) {
        val share = pendingShare ?: return@LaunchedEffect
        captureFeedback = CaptureFeedback(share.id, CapturePhase.Saving)
        try {
            val id = repository.captureSharedContent(share.text)
            selectedArticleId = id
            previousScreen = ReaderScreen.Library
            screen = ReaderScreen.Article
            selectedProcessorId = ProcessorId.KLEAD.storedValue
            captureFeedback = CaptureFeedback(share.id, CapturePhase.Saved)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            captureFeedback = CaptureFeedback(
                shareId = share.id,
                phase = CapturePhase.Failed,
                message = exception.message ?: "Tente compartilhar o link novamente.",
            )
        } finally {
            onShareConsumed(share.id)
        }
    }

    LaunchedEffect(captureFeedback?.shareId, captureFeedback?.phase) {
        val feedback = captureFeedback ?: return@LaunchedEffect
        if (feedback.phase == CapturePhase.Saving) return@LaunchedEffect
        delay(if (feedback.phase == CapturePhase.Saved) 1_800L else 5_000L)
        if (captureFeedback == feedback) captureFeedback = null
    }
    val reprocess: (String) -> Unit = { processorId ->
        val processor = ProcessorId.entries.firstOrNull { it.storedValue == processorId }
        if (processor != null) scope.launch {
            processingProcessor = processorId
            processingError = null
            try { articleKey?.let { repository.reprocess(it, processor) } }
            catch (exception: Exception) { processingError = exception.message ?: "Falha ao reprocessar este artigo." }
            finally { processingProcessor = null }
        }
    }
    val onProcessorSelected: (String) -> Unit = { processorId ->
        selectedProcessorId = processorId
    }
    val onOpenArticle: (Article) -> Unit = { selected ->
        selectedArticleId = selected.id
        if (selected.reading) readerProgress = 14f else readerProgress = 0f
        previousScreen = screen
        screen = ReaderScreen.Article
    }
    BackHandler(enabled = screen == ReaderScreen.Article || screen == ReaderScreen.Search || screen == ReaderScreen.Archive) {
        screen = when (screen) {
            ReaderScreen.Article -> previousScreen
            ReaderScreen.Search, ReaderScreen.Archive -> ReaderScreen.Library
            else -> screen
        }
    }

    val isReader = screen == ReaderScreen.Article && article != null
    val bars = WindowInsets.statusBars.asPaddingValues()
    val navigation = WindowInsets.navigationBars.asPaddingValues()
    val useGlasmio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val libraryListState = rememberLazyListState()
    val archiveListState = rememberLazyListState()
    val compactNavigation = when (screen) {
        ReaderScreen.Library -> libraryListState.firstVisibleItemIndex > 0 || libraryListState.firstVisibleItemScrollOffset > 24
        ReaderScreen.Archive -> archiveListState.firstVisibleItemIndex > 0 || archiveListState.firstVisibleItemScrollOffset > 24
        else -> false
    }

    val screenScaffold: @Composable () -> Unit = {
      Scaffold(
        containerColor = ReaderColors.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (isReader) 0.dp else navigation.calculateBottomPadding() + 88.dp),
            )
        },
        bottomBar = {
            if (isReader && article != null) {
                ReadingProgressIndicator(
                    progress = readerProgress,
                    articleMinutes = article.minutes,
                    bottomInset = navigation.calculateBottomPadding(),
                )
            }
        },
    ) { scaffoldPadding ->
        val topInset = bars.calculateTopPadding()
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = scaffoldPadding.calculateBottomPadding())
        ) {
            Column(Modifier.fillMaxSize()) {
                CaptureStatusBar(feedback = captureFeedback, modifier = Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            fadeIn(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                                fadeOut(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy))
                        },
                        label = "screen-transition",
                    ) { destination ->
                    if (destination == ReaderScreen.Article && article == null) {
                        EmptyState("Baixando artigos", "Os artigos iniciais aparecerão aqui quando forem carregados.", Modifier.padding(top = topInset))
                    } else when (destination) {
                ReaderScreen.Library -> if (activeArticles.isEmpty()) {
                    EmptyState("Nenhum artigo disponível", "Confira sua conexão ou compartilhe um link para salvar um artigo.", Modifier.padding(top = topInset))
                } else LibraryScreen(
                    listState = libraryListState,
                    articles = activeArticles,
                    repository = repository,
                    statusBarInset = topInset,
                    onPreviewReady = { previewRefresh++ },
                    filter = selectedFilter,
                    sort = articleSort,
                    onFilter = { selectedFilter = it },
                    onSort = { articleSort = it },
                    query = query,
                    onQueryChange = { query = it },
                    searchExpanded = librarySearchExpanded,
                    onSearchExpandedChange = { librarySearchExpanded = it },
                    onOpenArticle = onOpenArticle,
                    onArchiveArticle = archiveArticle,
                    onDeleteArticle = deleteArticle,
                )
                ReaderScreen.Search -> SearchScreen(
                    query = query,
                    filter = searchFilter,
                    articles = activeArticles,
                    repository = repository,
                    statusBarInset = topInset,
                    onPreviewReady = { previewRefresh++ },
                    onQueryChange = { query = it },
                    onFilter = { searchFilter = it },
                    onOpenArticle = onOpenArticle,
                    onArchiveArticle = archiveArticle,
                    onDeleteArticle = deleteArticle,
                )
                ReaderScreen.Archive -> ArchiveScreen(
                    listState = archiveListState,
                    articles = archivedArticles,
                    repository = repository,
                    statusBarInset = topInset,
                    onPreviewReady = { previewRefresh++ },
                    onOpenArticle = onOpenArticle,
                    onRestoreArticle = restoreArticle,
                    onDeleteArticle = deleteArticle,
                )
                ReaderScreen.Article -> article?.let { currentArticle -> ArticleScreen(
                    article = currentArticle,
                    articleDetails = currentArticleDetails,
                    statusBarInset = topInset,
                    selectedProcessorId = selectedProcessorId,
                    selectedMarkdownRenderer = selectedMarkdownRenderer,
                    showArticleMenu = showArticleMenu,
                    processingProcessor = processingProcessor,
                    processingError = processingError,
                    favorite = favorite,
                    isRead = currentArticle.complete,
                    progress = readerProgress,
                    onBack = { screen = previousScreen },
                    onFavorite = { favorite = !favorite },
                    onToggleRead = { setArticleRead(currentArticle, !currentArticle.complete) },
                    onMenu = { showArticleMenu = true },
                    onDismissMenu = { showArticleMenu = false },
                    onProgress = { readerProgress = it },
                    onReadToEnd = { setArticleRead(currentArticle, true) },
                    onSelectProcessor = onProcessorSelected,
                    onSelectMarkdownRenderer = { selectedMarkdownRenderer = it.storedValue },
                    onReprocess = { reprocess(selectedProcessorId) },
                    onUseAsPrimary = {
                        scope.launch {
                        try { repository.selectPrimary(currentArticle.id, selectedProcessorId); showMessage = "Resultado definido como conteúdo principal." }
                        catch (exception: Exception) { showMessage = exception.message ?: "Não foi possível selecionar este resultado." }
                        }
                    },
                ) }
                ReaderScreen.Settings -> SettingsScreen(
                    themeChoice = themeChoice,
                    darkTheme = darkTheme,
                    onThemeChoice = onThemeChoice,
                    refractionPercent = glasmioRefractionPercent,
                    readabilityPercent = glasmioReadabilityPercent,
                    onGlasmioSettingsChange = onGlasmioSettingsChange,
                    statusBarInset = topInset,
                )
                    }
                    }
                }
            }
            if (!isReader) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(topInset + 20.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ReaderColors.Canvas,
                                    ReaderColors.Canvas.copy(alpha = 0.85f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(navigation.calculateBottomPadding() + 80.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ReaderColors.Canvas.copy(alpha = 0.88f),
                                ),
                            ),
                        ),
                )
            }
            if (!isReader && !useGlasmio) {
                LegacyReaderFloatingToolbar(
                    selected = when (screen) {
                        ReaderScreen.Search -> ReaderScreen.Search
                        else -> screen
                    },
                    bottomInset = navigation.calculateBottomPadding(),
                    compact = compactNavigation,
                    onSelect = { destination -> screen = destination },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            if (!useGlasmio) pendingUndo?.takeIf { it.kind == UndoKind.Delete }?.let { action ->
                UndoActionBar(
                    message = if (action.kind == UndoKind.Delete) "Artigo excluído" else "Artigo arquivado",
                    onUndo = undoPendingAction,
                    onDismiss = dismissPendingAction,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp)
                        .padding(bottom = navigation.calculateBottomPadding() + 88.dp),
                )
            }
        }
      }
    }

    if (useGlasmio) {
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = { screenScaffold() },
            overlayContent = {
                Box(Modifier.fillMaxSize()) {
                    if (!isReader) {
                        ReaderFloatingToolbar(
                            selected = if (screen == ReaderScreen.Search) ReaderScreen.Search else screen,
                            bottomInset = navigation.calculateBottomPadding(),
                            compact = compactNavigation,
                            refractionPercent = glasmioRefractionPercent,
                            readabilityPercent = glasmioReadabilityPercent,
                            onSelect = { destination -> screen = destination },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                    pendingUndo?.takeIf { it.kind == UndoKind.Delete }?.let { action ->
                        UndoActionBar(
                            message = if (action.kind == UndoKind.Delete) "Artigo removido" else "Artigo arquivado",
                            onUndo = undoPendingAction,
                            onDismiss = dismissPendingAction,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp)
                                .padding(bottom = navigation.calculateBottomPadding() + 88.dp),
                        )
                    }
                }
            },
        )
    } else {
        screenScaffold()
    }

    showMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { showMessage = null },
            containerColor = ReaderColors.Surface,
            titleContentColor = ReaderColors.Ink,
            textContentColor = ReaderColors.Secondary,
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { showMessage = null }) {
                    Text("Fechar", color = ReaderColors.Olive, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    pendingDeleteConfirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConfirmation = null },
            containerColor = ReaderColors.Surface,
            titleContentColor = ReaderColors.Ink,
            textContentColor = ReaderColors.Secondary,
            title = { Text("Excluir artigo?") },
            text = { Text("\"${confirmation.article.title}\" será removido definitivamente após o período de desfazer.") },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConfirmation = null }) {
                    Text("Cancelar", color = ReaderColors.Secondary)
                }
            },
            confirmButton = {
                TextButton(onClick = confirmDeleteArticle) {
                    Text("Excluir", color = ReaderColors.Clay, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun CaptureStatusBar(feedback: CaptureFeedback?, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = feedback != null, modifier = modifier) {
        val status = feedback ?: return@AnimatedVisibility
        val isSaving = status.phase == CapturePhase.Saving
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(18.dp),
            color = ReaderColors.Surface,
            border = BorderStroke(1.dp, ReaderColors.Border),
            shadowElevation = 2.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AnimatedContent(targetState = status.phase, label = "capture-status-indicator") { phase ->
                        when (phase) {
                            CapturePhase.Saving -> CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ReaderColors.Olive,
                                strokeWidth = 2.5.dp,
                            )
                            CapturePhase.Saved -> Box(
                                modifier = Modifier.size(24.dp).clip(CircleShape).background(ReaderColors.OfflineSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = ReaderColors.Offline,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            CapturePhase.Failed -> Box(
                                modifier = Modifier.size(24.dp).clip(CircleShape).background(ReaderColors.Muted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = ReaderColors.Clay,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = status.phase,
                        modifier = Modifier.weight(1f),
                        label = "capture-status-copy",
                    ) { phase ->
                        Column {
                            Text(
                                text = when (phase) {
                                    CapturePhase.Saving -> "Adicionando artigo"
                                    CapturePhase.Saved -> "Artigo pronto para ler"
                                    CapturePhase.Failed -> "Não foi possível salvar"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = ReaderColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when (phase) {
                                    CapturePhase.Saving -> "Capturando e preparando para leitura offline"
                                    CapturePhase.Saved -> "Salvo neste dispositivo. Disponível offline."
                                    CapturePhase.Failed -> status.message ?: "Tente compartilhar o link novamente."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ReaderColors.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
                AnimatedVisibility(visible = isSaving) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = ReaderColors.Olive,
                        trackColor = ReaderColors.OliveSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    listState: androidx.compose.foundation.lazy.LazyListState,
    articles: List<Article>,
    repository: ArticleRepository?,
    statusBarInset: Dp,
    onPreviewReady: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    filter: ReadingFilter,
    sort: ArticleSort,
    onFilter: (ReadingFilter) -> Unit,
    onSort: (ArticleSort) -> Unit,
    onOpenArticle: (Article) -> Unit,
    onArchiveArticle: (Article) -> Unit,
    onDeleteArticle: (Article) -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val inProgress: Article? = null
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchFocusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val filtered = remember(articles, filter, sort, query) {
        val matching = when (filter) {
            ReadingFilter.All -> articles
            ReadingFilter.Unread -> articles.filterNot { it.complete }
            ReadingFilter.Completed -> articles.filter { it.complete }
        }
        val terms = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        val searched = matching.filter { item ->
            val fields = "${item.title} ${item.source} ${item.detail}"
            terms.all { fields.contains(it, ignoreCase = true) }
        }
        when (sort) {
            ArticleSort.Newest -> searched.sortedByDescending { it.saved?.createdAt ?: 0L }
            ArticleSort.Oldest -> searched.sortedBy { it.saved?.createdAt ?: 0L }
            ArticleSort.Title -> searched.sortedBy { it.title.lowercase() }
        }
    }
    val visibleArticles = remember(filtered, filter, inProgress) {
        if (filter == ReadingFilter.All && inProgress != null) filtered.filterNot { it.id == inProgress.id } else filtered
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(ReaderColors.Canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = statusBarInset + 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "brand") {
            val unreadTotal = articles.count { !it.complete }
            Column(Modifier.fillMaxWidth().animateContentSize()) {
                if (searchExpanded) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ReaderColors.Surface,
                        border = BorderStroke(1.5.dp, ReaderColors.Olive),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = ReaderColors.Olive,
                                modifier = Modifier.size(20.dp),
                            )
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .focusRequester(searchFocusRequester)
                                    .semantics { contentDescription = "Buscar artigos" },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    color = ReaderColors.Ink,
                                ),
                                singleLine = true,
                                cursorBrush = SolidColor(ReaderColors.Olive),
                                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                "Buscar por título, autor ou site…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ReaderColors.Tertiary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                            if (query.isNotEmpty()) {
                                TextButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier.heightIn(min = 44.dp),
                                ) {
                                    Text("Limpar", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Olive)
                                }
                            }
                            IconButton(
                                onClick = {
                                    onQueryChange("")
                                    onSearchExpandedChange(false)
                                    keyboard?.hide()
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Fechar busca",
                                    tint = ReaderColors.Secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "NOUS",
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                color = ReaderColors.Ink,
                                letterSpacing = (-0.6).sp,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ReaderColors.OliveSoft,
                                border = BorderStroke(1.dp, ReaderColors.Olive.copy(alpha = 0.25f)),
                            ) {
                                Text(
                                    text = if (unreadTotal > 0) "$unreadTotal para ler" else "Em dia",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ReaderColors.Olive,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = { onSearchExpandedChange(true) },
                            modifier = Modifier
                                .size(44.dp)
                                .semantics { contentDescription = "Buscar artigos" },
                            shape = CircleShape,
                            color = ReaderColors.Surface,
                            border = BorderStroke(1.dp, ReaderColors.Border),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = ReaderColors.Ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (inProgress != null && filter == ReadingFilter.All) {
            item(key = "continue_panel") { ContinueReadingPanel(inProgress, onClick = { onOpenArticle(inProgress) }) }
        }
        item(key = "filters_and_sort") {
            val totalCount = articles.size
            val unreadCount = articles.count { !it.complete }
            val readCount = articles.count { it.complete }
            val chipCounts = listOf(totalCount, unreadCount, readCount)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReadingFilter.entries.forEachIndexed { index, option ->
                        val selected = option == filter
                        val chipBg by animateColorAsState(
                            targetValue = if (selected) ReaderColors.OliveSoft else ReaderColors.Surface,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                            label = "library-chip-bg",
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (selected) ReaderColors.Olive else ReaderColors.Border,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                            label = "library-chip-border",
                        )
                        Surface(
                            onClick = { onFilter(option) },
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .semantics { this.selected = selected },
                            shape = RoundedCornerShape(10.dp),
                            color = chipBg,
                            border = BorderStroke(if (selected) 1.25.dp else 1.dp, chipBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${option.label} · ${chipCounts[index]}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) ReaderColors.Ink else ReaderColors.Secondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Box {
                    Surface(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .semantics { contentDescription = "Ordenar artigos. Ordem atual: ${sort.label}" },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, ReaderColors.Border),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = null,
                                tint = ReaderColors.Olive,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = sort.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ReaderColors.Ink,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = ReaderColors.Secondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = ReaderColors.Surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ReaderColors.Border),
                    ) {
                        ArticleSort.entries.forEach { option ->
                            val isSelected = sort == option
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = ReaderColors.Ink,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = if (isSelected) ReaderColors.Olive else Color.Transparent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier
                                    .background(if (isSelected) ReaderColors.OliveSoft.copy(alpha = 0.45f) else Color.Transparent)
                                    .semantics { this.selected = isSelected },
                                onClick = { onSort(option); sortMenuExpanded = false },
                            )
                        }
                    }
                }
            }
        }
        if (visibleArticles.isEmpty()) {
            item(key = "empty") { EmptyState("Nenhum artigo neste filtro", "Experimente outra seleção para continuar explorando.") }
        } else if (sort == ArticleSort.Title) {
            item(key = "title_spacer") { Spacer(Modifier.height(14.dp)) }
            items(visibleArticles, key = { it.id }) { item ->
                ArticleRow(item, onClick = { onOpenArticle(item) }, modifier = Modifier.animateItem(), repository = repository, onPreviewReady = onPreviewReady, onArchive = { onArchiveArticle(item) }, onDelete = { onDeleteArticle(item) })
            }
        } else {
            val monthGroups = visibleArticles.groupBy { it.savedDate().withDayOfMonth(1) }
            monthGroups.forEach { (month, monthArticles) ->
                item(key = "month-${month}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = month.format(articleMonthFormatter).uppercase(Locale("pt", "BR")),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = ReaderColors.Tertiary,
                            maxLines = 1,
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            thickness = 1.dp,
                            color = ReaderColors.Border,
                        )
                    }
                }
                items(monthArticles, key = { it.id }) { item ->
                    ArticleRow(item, onClick = { onOpenArticle(item) }, modifier = Modifier.animateItem(), repository = repository, onPreviewReady = onPreviewReady, onArchive = { onArchiveArticle(item) }, onDelete = { onDeleteArticle(item) })
                }
            }
        }
    }
}

@Composable
private fun ArchiveScreen(
    listState: androidx.compose.foundation.lazy.LazyListState,
    articles: List<Article>,
    repository: ArticleRepository,
    statusBarInset: Dp,
    onPreviewReady: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onRestoreArticle: (Article) -> Unit,
    onDeleteArticle: (Article) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(ReaderColors.Canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = statusBarInset + 16.dp, bottom = 128.dp),
    ) {
        item(key = "brand") { BrandHeader() }
        item(key = "title") {
            Text("Arquivo", style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink, modifier = Modifier.padding(top = 28.dp, bottom = 8.dp))
            Text("Deslize para restaurar ou excluir um artigo.", style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(bottom = 20.dp))
        }
        if (articles.isEmpty()) {
            item(key = "empty") {
                EmptyState("Nenhum artigo arquivado", "Artigos arquivados aparecerão aqui e poderão ser restaurados.")
            }
        } else {
            items(articles, key = { it.id }) { item ->
                ArticleRow(
                    article = item,
                    onClick = { onOpenArticle(item) },
                    modifier = Modifier.animateItem(),
                    repository = repository,
                    onPreviewReady = onPreviewReady,
                    onRestore = { onRestoreArticle(item) },
                    onDelete = { onDeleteArticle(item) },
                )
            }
        }
    }
}

@Composable
private fun SearchScreen(
    query: String,
    filter: SearchFilter,
    articles: List<Article>,
    repository: ArticleRepository,
    statusBarInset: Dp,
    onPreviewReady: () -> Unit,
    onQueryChange: (String) -> Unit,
    onFilter: (SearchFilter) -> Unit,
    onOpenArticle: (Article) -> Unit,
    onArchiveArticle: (Article) -> Unit,
    onDeleteArticle: (Article) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val results by remember(query, filter, articles) {
        derivedStateOf {
            val terms = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
            articles.filter { article ->
                val field = when (filter) {
                    SearchFilter.All -> "${article.title} ${article.source} ${article.detail}"
                    SearchFilter.Titles -> article.title
                    SearchFilter.Sources -> article.source
                }
                terms.all { field.contains(it, ignoreCase = true) }
            }
        }
    }
    Column(
        Modifier.fillMaxSize().imePadding().padding(top = statusBarInset).padding(horizontal = 24.dp),
    ) {
        BrandHeader(Modifier.padding(top = 16.dp))
        Column(Modifier.padding(top = 28.dp, bottom = 20.dp)) {
            Text("Buscar", style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink)
            Text("Encontre algo que vale reler", style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 6.dp))
        }
        ReaderSearchField(
            value = query,
            placeholder = "arquitetura",
            onValueChange = onQueryChange,
            focusRequester = focusRequester,
            onSearch = {},
        )
        FilterRow(
            labels = SearchFilter.entries.map { it.label },
            selectedIndex = SearchFilter.entries.indexOf(filter),
            onSelect = { onFilter(SearchFilter.entries[it]) },
            modifier = Modifier.padding(top = 20.dp, bottom = 22.dp),
        )
        Text(
            if (query.isBlank()) "Artigos disponíveis" else "${results.size} ${if (results.size == 1) "resultado" else "resultados"}",
            style = MaterialTheme.typography.labelMedium,
            color = ReaderColors.Secondary,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        AnimatedContent(
            targetState = results,
            transitionSpec = {
                fadeIn(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                    fadeOut(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy))
            },
            label = "search-results-transition",
        ) { visibleResults ->
            if (visibleResults.isEmpty()) {
                EmptyState("Nada encontrado", "Tente outro título, site ou assunto.", Modifier.padding(top = 28.dp))
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), modifier = Modifier.fillMaxWidth()) {
                    items(visibleResults, key = { it.id }) { item ->
                        ArticleRow(item, onClick = { onOpenArticle(item) }, modifier = Modifier.animateItem(), repository = repository, onPreviewReady = onPreviewReady, onArchive = { onArchiveArticle(item) }, onDelete = { onDeleteArticle(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleScreen(
    article: Article,
    articleDetails: ArticleDetails?,
    statusBarInset: Dp,
    selectedProcessorId: String,
    selectedMarkdownRenderer: String,
    showArticleMenu: Boolean,
    processingProcessor: String?,
    processingError: String?,
    favorite: Boolean,
    isRead: Boolean,
    progress: Float,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onToggleRead: () -> Unit,
    onMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onProgress: (Float) -> Unit,
    onReadToEnd: () -> Unit,
    onSelectProcessor: (String) -> Unit,
    onSelectMarkdownRenderer: (MarkdownRenderer) -> Unit,
    onReprocess: () -> Unit,
    onUseAsPrimary: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val contentMarkdown = articleDetails?.results?.firstOrNull { it.processorId == selectedProcessorId }?.markdown
        ?.takeIf(String::isNotBlank)
        ?: article.saved?.primaryMarkdown.orEmpty()
    val readProgress by remember(article.id, contentMarkdown) {
        derivedStateOf {
            if (scrollState.maxValue == 0) progress.coerceIn(0f, 100f)
            else (scrollState.value.toFloat() / scrollState.maxValue * 100f).coerceIn(0f, 100f)
        }
    }
    androidx.compose.runtime.LaunchedEffect(readProgress) { onProgress(readProgress) }
    LaunchedEffect(article.id, contentMarkdown) {
        if (article.saved == null || contentMarkdown.isBlank()) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        androidx.compose.runtime.snapshotFlow { readProgress }.first { it >= 100f }
        onReadToEnd()
    }

    Column(Modifier.fillMaxSize().background(ReaderColors.Canvas).padding(top = statusBarInset)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction("Voltar", ReaderIcon.Back, onBack)
            Text("LEITURA", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary, modifier = Modifier.weight(1f).padding(start = 10.dp), letterSpacing = 1.1.sp)
            if (isRead) IconAction("Marcar como não lido", ReaderIcon.MarkUnread, onToggleRead)
            else TextButton(onClick = onToggleRead) {
                ReaderIconView(ReaderIcon.MarkRead, Modifier.size(18.dp), ReaderColors.Ink)
                Spacer(Modifier.width(6.dp))
                Text("Marcar como lido", color = ReaderColors.Ink, style = MaterialTheme.typography.labelMedium)
            }
            IconAction(if (favorite) "Remover dos favoritos" else "Adicionar aos favoritos", if (favorite) ReaderIcon.FavoriteFilled else ReaderIcon.Favorite, onFavorite)
            Box {
                IconAction("Mais opções", ReaderIcon.More, onMenu)
                DropdownMenu(
                    expanded = showArticleMenu,
                    onDismissRequest = onDismissMenu,
                ) {
                    if (article.saved?.sourceKind == SourceKind.LINK) {
                        MenuSectionLabel("PROCESSAMENTO")
                        ProcessorId.entries.forEach { processor ->
                            val selected = processor.storedValue == selectedProcessorId
                            val result = articleDetails?.results?.firstOrNull { it.processorId == processor.storedValue }
                            val isProcessing = processingProcessor == processor.storedValue
                            val supportingText = when {
                                isProcessing -> "Processando…"
                                !result?.lastError.isNullOrBlank() -> result?.lastError.orEmpty()
                                !result?.warnings.isNullOrEmpty() -> result?.warnings?.firstOrNull().orEmpty()
                                !result?.processorVersion.isNullOrBlank() -> result?.processorVersion.orEmpty()
                                else -> "Toque para processar com esta engine"
                            }
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(processor.displayName, style = MaterialTheme.typography.bodyMedium)
                                        Text(supportingText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                leadingIcon = {
                                    if (isProcessing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    else Text(if (selected) "✓" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                },
                                modifier = Modifier.semantics { this.selected = selected },
                                enabled = processingProcessor == null,
                                onClick = {
                                    onSelectProcessor(processor.storedValue)
                                    onDismissMenu()
                                },
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    }

                    MenuSectionLabel("RENDERIZAÇÃO")
                    MarkdownRenderer.entries.forEach { renderer ->
                        val selected = renderer.storedValue == selectedMarkdownRenderer
                        DropdownMenuItem(
                            text = { Text(renderer.label, style = MaterialTheme.typography.bodyMedium) },
                            leadingIcon = { Text(if (selected) "✓" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.semantics { this.selected = selected },
                            onClick = {
                                onSelectMarkdownRenderer(renderer)
                                onDismissMenu()
                            },
                        )
                    }

                    if (article.saved?.sourceKind == SourceKind.LINK) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        val selectedResult = articleDetails?.results?.firstOrNull { it.processorId == selectedProcessorId }
                        DropdownMenuItem(
                            text = { Text("Reprocessar com ${ProcessorId.entries.firstOrNull { it.storedValue == selectedProcessorId }?.displayName ?: "engine selecionada"}") },
                            leadingIcon = { if (processingProcessor == selectedProcessorId) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) },
                            enabled = processingProcessor == null,
                            onClick = {
                                onReprocess()
                                onDismissMenu()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Usar resultado como principal") },
                            enabled = !selectedResult?.markdown.isNullOrBlank() && articleDetails?.article?.primaryProcessor != selectedProcessorId,
                            onClick = {
                                onUseAsPrimary()
                                onDismissMenu()
                            },
                        )
                        (processingError ?: selectedResult?.lastError)?.let { message ->
                            Text(
                                message,
                                modifier = Modifier.widthIn(max = 300.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp).padding(bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        "Artigo salvo",
                        style = MaterialTheme.typography.labelMedium,
                        color = ReaderColors.Secondary,
                        modifier = Modifier.padding(top = 18.dp, bottom = 20.dp),
                    )
                    Text(article.title, style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink)
                    Text(article.source, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 18.dp))
                    Text("${article.minutes} min de leitura", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ReaderColors.Border))
                }
                MarkdownArticle(
                    markdown = contentMarkdown,
                    renderer = MarkdownRenderer.fromStoredValue(selectedMarkdownRenderer),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuSectionLabel(label: String) {
    Text(
        label,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BrandHeader(modifier: Modifier = Modifier, onSearch: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("NOUS", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 23.sp, lineHeight = 30.sp, color = ReaderColors.Ink, letterSpacing = (-0.5).sp)
        Spacer(Modifier.weight(1f))
        if (onSearch != null) IconAction("Buscar artigos", ReaderIcon.Search, onSearch)
    }
}

@Composable
private fun OfflineStatus(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(999.dp)).background(ReaderColors.OfflineSoft).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(ReaderColors.Offline))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ReaderColors.Offline, letterSpacing = 0.25.sp, maxLines = 1)
    }
}

@Composable
private fun ReaderSearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    onSearch: () -> Unit = {},
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        color = ReaderColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ReaderColors.Border),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchGlyph(Modifier.size(20.dp), ReaderColors.Secondary)
            if (onClick != null) {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Tertiary, modifier = Modifier.padding(start = 12.dp))
            } else {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).padding(start = 12.dp).then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = ReaderColors.Ink),
                    singleLine = true,
                    cursorBrush = SolidColor(ReaderColors.Olive),
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(); keyboard?.hide(); focusManager.clearFocus() }),
                    decorationBox = { inner ->
                        Box {
                            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Tertiary)
                            inner()
                        }
                    },
                )
                if (value.isNotEmpty()) {
            TextButton(onClick = { onValueChange("") }, modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = "Limpar busca" }) { Text("Limpar") }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val selectedColor by animateColorAsState(
                targetValue = if (selected) ReaderColors.OliveSoft.copy(alpha = 0.72f) else Color.Transparent,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                label = "filter-selection-color",
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) ReaderColors.Olive else ReaderColors.Border,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                label = "filter-selection-border",
            )
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.height(48.dp).semantics { this.selected = selected },
                shape = RoundedCornerShape(16.dp),
                color = selectedColor,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = if (selected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
                        color = if (selected) ReaderColors.Ink else ReaderColors.Secondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingPanel(article: Article, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Continuar lendo ${article.title}" },
        color = ReaderColors.Muted,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ReaderColors.Border),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(ReaderColors.Clay))
                Text("Continuar leitura", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(start = 7.dp))
            }
            Text(article.title, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = ReaderColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
            Text("${article.source}  ·  ${article.minutes} min de leitura", style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 7.dp, bottom = 16.dp))
            ProgressBar(0.14f)
        }
    }
}

@Composable
private fun ArticleRow(
    article: Article,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    repository: ArticleRepository? = null,
    onPreviewReady: () -> Unit = {},
    onArchive: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    LaunchedEffect(article.id, article.thumbnailFile) {
        if (article.thumbnailFile == null && article.saved?.sourceKind == SourceKind.LINK) {
            repository?.ensurePreview(article.id)
            if (repository?.previewFile(article.id) != null) onPreviewReady()
        }
    }
    val activeStartAction = onArchive ?: onRestore
    val canSwipe = article.saved != null && (activeStartAction != null || onDelete != null)
    val accessibilityActions = buildList {
        onArchive?.let { action -> add(CustomAccessibilityAction("Arquivar artigo") { action(); true }) }
        onRestore?.let { action -> add(CustomAccessibilityAction("Restaurar artigo") { action(); true }) }
        onDelete?.let { action -> add(CustomAccessibilityAction("Excluir artigo") { action(); true }) }
    }
    if (canSwipe) {
        val dismissState = rememberSwipeToDismissBoxState()
        val swipeScope = rememberCoroutineScope()
        SwipeToDismissBox(
            state = dismissState,
            modifier = modifier.semantics { customActions = accessibilityActions },
            enableDismissFromStartToEnd = activeStartAction != null,
            enableDismissFromEndToStart = onDelete != null,
            onDismiss = { value ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> swipeScope.launch {
                        dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                        activeStartAction?.invoke()
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        onDelete?.invoke()
                        swipeScope.launch { dismissState.reset() }
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            },
            backgroundContent = {
                val direction = dismissState.dismissDirection
                val isDelete = direction == SwipeToDismissBoxValue.EndToStart
                val label = if (isDelete) "Excluir" else if (onRestore != null) "Restaurar" else "Arquivar"
                val icon = if (isDelete) Icons.Outlined.DeleteOutline else if (onRestore != null) Icons.Outlined.Restore else Icons.Outlined.Archive
                val contentColor = if (isDelete) ReaderColors.Clay else ReaderColors.Olive
                val revealAction = direction != SwipeToDismissBoxValue.Settled && dismissState.progress > .01f
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
                ) {
                    if (revealAction) {
                        Surface(
                            modifier = Modifier.widthIn(min = 82.dp).height(72.dp),
                            color = if (isDelete) ReaderColors.Clay.copy(alpha = .16f) else ReaderColors.OliveSoft,
                            contentColor = contentColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, contentColor.copy(alpha = .24f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, maxLines = 1)
                            }
                        }
                    }
                }
            },
            content = {
                ArticleRowContent(article, onClick, Modifier.fillMaxWidth().background(ReaderColors.Canvas))
            },
        )
    } else {
        ArticleRowContent(article, onClick, modifier)
    }
}

@Composable
private fun ArticleRowContent(article: Article, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp)
            .semantics { contentDescription = "Abrir artigo ${article.title}" },
        onClick = onClick,
        color = ReaderColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ReaderColors.Border),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = listOf(article.source, article.detail).filter(String::isNotBlank).distinct().joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = ReaderColors.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 19.sp,
                            lineHeight = 25.sp,
                        ),
                        color = ReaderColors.Ink,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (article.thumbnailFile != null) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ReaderColors.Muted)
                            .border(1.dp, ReaderColors.Border, RoundedCornerShape(12.dp)),
                    ) {
                        AsyncImage(
                            model = article.thumbnailFile,
                            contentDescription = "Imagem de ${article.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            if (article.saved != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (article.complete) {
                        Row(
                            modifier = Modifier.semantics { contentDescription = "Artigo lido" },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = ReaderColors.Olive,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Concluído",
                                style = MaterialTheme.typography.labelSmall,
                                color = ReaderColors.Secondary,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.semantics { contentDescription = "Artigo não lido" },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ReaderColors.Olive),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "Não lido",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ReaderColors.Ink,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = ReaderColors.Tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${article.minutes} min · ${article.savedDate().format(articleDayFormatter)}",
                        modifier = Modifier.padding(start = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = ReaderColors.Tertiary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingProgressIndicator(progress: Float, articleMinutes: Int, bottomInset: androidx.compose.ui.unit.Dp) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 100f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "reading-progress",
    )
    Column(Modifier.fillMaxWidth().background(ReaderColors.Surface).padding(horizontal = 24.dp).padding(top = 13.dp).padding(bottom = maxOf(bottomInset, 12.dp))) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${animatedProgress.roundToInt()}% lido", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Ink)
            Text("${((articleMinutes * (100f - animatedProgress) / 100f).roundToInt()).coerceAtLeast(0)} min restantes", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary)
        }
        ProgressBar(animatedProgress / 100f, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(ReaderColors.Border)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(ReaderColors.Olive))
    }
}

@Composable
private fun ReaderFloatingToolbar(
    selected: ReaderScreen,
    bottomInset: androidx.compose.ui.unit.Dp,
    onSelect: (ReaderScreen) -> Unit,
    compact: Boolean = false,
    refractionPercent: Int = 35,
    readabilityPercent: Int = 72,
    modifier: Modifier = Modifier,
) {
    val veilAlpha = (0.14f + (readabilityPercent / 100f) * 0.78f).coerceIn(0.14f, 0.92f)
    val frostDp = (1f + (readabilityPercent / 100f) * 18f).dp
    val refractionDp = ((refractionPercent / 100f) * 34f).dp
    val refractionHeightDp = if (refractionPercent <= 0) 0.dp else (6f + (refractionPercent / 100f) * 14f).dp
    val isInspection = LocalInspectionMode.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = maxOf(bottomInset, 12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val targetWidth = if (compact) 216.dp else (maxWidth - 32.dp).coerceAtLeast(240.dp)
        val animatedWidth by animateDpAsState(
            targetValue = targetWidth,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "floating-nav-width",
        )
        val animatedHeight by animateDpAsState(
            targetValue = if (compact) 52.dp else 70.dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "floating-nav-height",
        )

        val navRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedHeight)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val librarySelected = selected == ReaderScreen.Library || selected == ReaderScreen.Search
                val archiveSelected = selected == ReaderScreen.Archive
                val settingsSelected = selected == ReaderScreen.Settings
                if (compact) {
                    CompactFloatingNavItem(
                        label = "Biblioteca",
                        icon = if (librarySelected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook,
                        selected = librarySelected,
                        onClick = { onSelect(ReaderScreen.Library) },
                    )
                    CompactFloatingNavItem(
                        label = "Arquivo",
                        icon = if (archiveSelected) Icons.Filled.Archive else Icons.Outlined.Archive,
                        selected = archiveSelected,
                        onClick = { onSelect(ReaderScreen.Archive) },
                    )
                    CompactFloatingNavItem(
                        label = "Ajustes",
                        icon = if (settingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                        selected = settingsSelected,
                        onClick = { onSelect(ReaderScreen.Settings) },
                    )
                } else {
                    ExpandedFloatingNavItem(
                        label = "Biblioteca",
                        icon = if (librarySelected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook,
                        selected = librarySelected,
                        onClick = { onSelect(ReaderScreen.Library) },
                        modifier = Modifier.weight(1f),
                    )
                    ExpandedFloatingNavItem(
                        label = "Arquivo",
                        icon = if (archiveSelected) Icons.Filled.Archive else Icons.Outlined.Archive,
                        selected = archiveSelected,
                        onClick = { onSelect(ReaderScreen.Archive) },
                        modifier = Modifier.weight(1f),
                    )
                    ExpandedFloatingNavItem(
                        label = "Ajustes",
                        icon = if (settingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                        selected = settingsSelected,
                        onClick = { onSelect(ReaderScreen.Settings) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (isInspection || refractionPercent <= 0) {
            Surface(
                modifier = Modifier.width(animatedWidth),
                shape = CircleShape,
                color = ReaderColors.Surface.copy(alpha = veilAlpha),
                border = BorderStroke(1.dp, ReaderColors.Border.copy(alpha = 0.85f)),
                shadowElevation = 6.dp,
            ) {
                navRow()
            }
        } else {
            GlassSurface(
                modifier = Modifier.width(animatedWidth),
                shape = CircleShape,
                material = NavigationGlassMaterial.RegularSmall,
                frostRadius = frostDp,
                preserveBackdropColors = true,
                refractionHeight = refractionHeightDp,
                refractionAmount = refractionDp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ReaderColors.Surface.copy(alpha = veilAlpha * 0.72f))
                        .border(1.dp, ReaderColors.Border.copy(alpha = 0.65f), CircleShape),
                ) {
                    navRow()
                }
            }
        }
    }
}

@Composable
private fun ExpandedFloatingNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) ReaderColors.OliveSoft else Color.Transparent,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "nav-pill-bg",
    )
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .clip(CircleShape)
            .background(pillBg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = "$label${if (selected) ", selecionado" else ""}"
            }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ReaderColors.Olive else ReaderColors.Secondary,
                modifier = Modifier.size(21.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) ReaderColors.Ink else ReaderColors.Secondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactFloatingNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) ReaderColors.OliveSoft else Color.Transparent,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "nav-compact-pill-bg",
    )
    Box(
        modifier = Modifier
            .size(width = 60.dp, height = 40.dp)
            .clip(CircleShape)
            .background(pillBg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = "$label${if (selected) ", selecionado" else ""}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) ReaderColors.Olive else ReaderColors.Secondary,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LegacyReaderFloatingToolbar(selected: ReaderScreen, bottomInset: androidx.compose.ui.unit.Dp, onSelect: (ReaderScreen) -> Unit, compact: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(bottom = maxOf(bottomInset, 12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalFloatingToolbar(
            expanded = !compact,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = ReaderColors.Surface.copy(alpha = 0.86f),
                toolbarContentColor = ReaderColors.Ink,
            ),
            content = {
                if (compact) {
                    CompactToolbarDestination(ReaderIcon.Library, selected == ReaderScreen.Library) { onSelect(ReaderScreen.Library) }
                    CompactToolbarDestination(ReaderIcon.Archive, selected == ReaderScreen.Archive) { onSelect(ReaderScreen.Archive) }
                    CompactToolbarDestination(ReaderIcon.Settings, selected == ReaderScreen.Settings) { onSelect(ReaderScreen.Settings) }
                } else {
                    ToolbarDestination("Biblioteca", ReaderIcon.Library, selected == ReaderScreen.Library) { onSelect(ReaderScreen.Library) }
                    ToolbarDestination("Arquivo", ReaderIcon.Archive, selected == ReaderScreen.Archive) { onSelect(ReaderScreen.Archive) }
                    ToolbarDestination("Ajustes", ReaderIcon.Settings, selected == ReaderScreen.Settings) { onSelect(ReaderScreen.Settings) }
                }
            },
        )
    }
}

@Composable
private fun RowScope.CompactToolbarDestination(icon: ReaderIcon, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected; contentDescription = when (icon) {
                ReaderIcon.Library -> "Biblioteca${if (selected) ", selecionado" else ""}"
                ReaderIcon.Archive -> "Arquivo${if (selected) ", selecionado" else ""}"
                else -> "Ajustes${if (selected) ", selecionado" else ""}"
            } },
        contentAlignment = Alignment.Center,
    ) {
        ReaderIconView(icon, Modifier.size(24.dp), if (selected) ReaderColors.Olive else ReaderColors.Secondary)
    }
}

@Preview(showBackground = true, widthDp = 412, name = "MainActivity - Biblioteca")
@Composable
private fun MainActivityPreview() {
    NOUSReadItLaterTheme(darkTheme = true) {
        val sampleDate = java.time.LocalDate.of(2026, 12, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val novemberDate = java.time.LocalDate.of(2026, 11, 28).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val sampleArticles = listOf(
            Article(
                id = "preview-auto",
                title = "Retrospectiva do Spotify ganha cards físicos colecionáveis",
                source = "tecmundo.com.br · Bruno Andrade",
                detail = "",
                minutes = 4,
                saved = SavedArticle(
                    "preview-auto", "https://tecmundo.com.br/a", "Retrospectiva do Spotify ganha cards físicos colecionáveis",
                    "Bruno Andrade", null, SourceKind.LINK, null, "", null, sampleDate, null,
                ),
                savedAt = sampleDate,
            ),
            Article(
                id = "preview-read",
                title = "Neuralink and the Brain's Magical Future",
                source = "waitbutwhy.com · Tim Urban",
                detail = "",
                minutes = 189,
                complete = true,
                saved = SavedArticle(
                    "preview-read", "https://waitbutwhy.com/a", "Neuralink and the Brain's Magical Future",
                    "Tim Urban", null, SourceKind.LINK, null, "", null, novemberDate, null, isRead = true,
                ),
                savedAt = novemberDate,
            ),
        )
        LibraryScreen(
            listState = rememberLazyListState(),
            articles = sampleArticles,
            repository = null,
            statusBarInset = 12.dp,
            onPreviewReady = {},
            query = "",
            onQueryChange = {},
            searchExpanded = false,
            onSearchExpandedChange = {},
            filter = ReadingFilter.All,
            sort = ArticleSort.Newest,
            onFilter = {},
            onSort = {},
            onOpenArticle = {},
            onArchiveArticle = {},
            onDeleteArticle = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Navegação compacta sem rótulos")
@Composable
private fun CompactNavigationPreview() {
    NOUSReadItLaterTheme(darkTheme = true) {
        Box(Modifier.fillMaxSize().background(ReaderColors.Canvas)) {
            ReaderFloatingToolbar(
                selected = ReaderScreen.Library,
                bottomInset = 0.dp,
                onSelect = {},
                compact = true,
                refractionPercent = 35,
                readabilityPercent = 72,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Card de artigo editorial")
@Composable
private fun ArticleCardLayoutPreview() {
    val savedAt = Instant.parse("2026-12-01T12:00:00Z").toEpochMilli()
    NOUSReadItLaterTheme(darkTheme = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(ReaderColors.Canvas)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            ArticleRowContent(
                article = Article(
                    id = "preview-card",
                    title = "Um título de artigo que ocupa duas linhas sem desaparecer",
                    source = "example.com · Autoria de exemplo",
                    detail = "",
                    minutes = 8,
                    saved = SavedArticle(
                        id = "preview-card",
                        url = "https://example.com/article",
                        title = "Um título de artigo que ocupa duas linhas sem desaparecer",
                        author = "Autoria de exemplo",
                        excerpt = null,
                        sourceKind = SourceKind.LINK,
                        snapshotFile = null,
                        primaryMarkdown = "Conteúdo de exemplo",
                        primaryProcessor = null,
                        createdAt = savedAt,
                        error = null,
                    ),
                    savedAt = savedAt,
                ),
                onClick = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "Ajustes com controle Glasmio")
@Composable
private fun SettingsGlasmioPreview() {
    NOUSReadItLaterTheme(darkTheme = true) {
        SettingsScreen(
            themeChoice = AppThemeChoice.System,
            darkTheme = true,
            onThemeChoice = {},
            refractionPercent = 35,
            readabilityPercent = 72,
            onGlasmioSettingsChange = { _, _ -> },
            statusBarInset = 12.dp,
        )
    }
}

@Composable
private fun UndoActionBar(
    message: String,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ReaderColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ReaderColors.Border),
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Ink, maxLines = 1, modifier = Modifier.weight(1f))
            TextButton(
                onClick = onUndo,
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = "Desfazer ação" },
            ) {
                Text("Desfazer", style = MaterialTheme.typography.labelLarge, color = ReaderColors.Olive)
            }
            Box(
                modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onDismiss)
                    .semantics { contentDescription = "Dispensar aviso" },
                contentAlignment = Alignment.Center,
            ) {
                Text("×", style = MaterialTheme.typography.titleLarge, color = ReaderColors.Secondary)
            }
        }
    }
}

@Composable
private fun RowScope.ToolbarDestination(label: String, icon: ReaderIcon, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.widthIn(min = 88.dp).heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected; contentDescription = "$label${if (selected) ", selecionado" else ""}" }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ReaderIconView(icon, Modifier.size(24.dp), if (selected) ReaderColors.Olive else ReaderColors.Secondary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) ReaderColors.Olive else ReaderColors.Secondary)
    }
}

@Composable
private fun IconAction(label: String, icon: ReaderIcon, onClick: () -> Unit) {
    val tint by animateColorAsState(
        targetValue = if (icon == ReaderIcon.FavoriteFilled) ReaderColors.Clay else ReaderColors.Ink,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
        label = "reader-action-tint",
    )
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                fadeIn(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)) togetherWith
                    fadeOut(animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy))
            },
            label = "reader-action-icon",
        ) { visibleIcon -> ReaderIconView(visibleIcon, Modifier.size(24.dp), tint) }
    }
}

@Composable
private fun SettingsScreen(
    themeChoice: AppThemeChoice,
    darkTheme: Boolean,
    onThemeChoice: (AppThemeChoice) -> Unit,
    refractionPercent: Int,
    readabilityPercent: Int,
    onGlasmioSettingsChange: (Int, Int) -> Unit,
    statusBarInset: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ReaderColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(top = statusBarInset + 16.dp, bottom = 132.dp)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "NOUS",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.6).sp,
            color = ReaderColors.Ink,
        )
        Text(
            text = "Ajustes",
            style = MaterialTheme.typography.headlineLarge,
            color = ReaderColors.Ink,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ReaderColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ReaderColors.Border),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = "Aparência",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                    color = ReaderColors.Ink,
                )
                Text(
                    text = "Escolha entre tema claro, escuro ou acompanhar o sistema.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ReaderColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeChoice.entries.forEach { option ->
                        val selected = themeChoice == option
                        val optionIcon = when (option) {
                            AppThemeChoice.System -> Icons.Outlined.BrightnessAuto
                            AppThemeChoice.Light -> Icons.Outlined.LightMode
                            AppThemeChoice.Dark -> Icons.Outlined.DarkMode
                        }
                        Surface(
                            onClick = { onThemeChoice(option) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics { this.selected = selected },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) ReaderColors.OliveSoft else ReaderColors.Canvas,
                            border = BorderStroke(
                                width = if (selected) 1.25.dp else 1.dp,
                                color = if (selected) ReaderColors.Olive else ReaderColors.Border,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = optionIcon,
                                    contentDescription = null,
                                    tint = if (selected) ReaderColors.Olive else ReaderColors.Secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) ReaderColors.Ink else ReaderColors.Secondary,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ReaderColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ReaderColors.Border),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = "Barra de navegação (Glasmio)",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                    color = ReaderColors.Ink,
                )
                Text(
                    text = "Ajuste a distorção óptica e o fosqueamento sobre os cards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ReaderColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )

                val presets = listOf(
                    Triple("Sutil", 12, 90),
                    Triple("Equilibrado", 35, 72),
                    Triple("Intenso", 85, 20),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (presetLabel, presetRefraction, presetReadability) ->
                        val isPresetActive = kotlin.math.abs(refractionPercent - presetRefraction) <= 3 &&
                            kotlin.math.abs(readabilityPercent - presetReadability) <= 3
                        Surface(
                            onClick = { onGlasmioSettingsChange(presetRefraction, presetReadability) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .semantics { this.selected = isPresetActive },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPresetActive) ReaderColors.OliveSoft else ReaderColors.Canvas,
                            border = BorderStroke(1.dp, if (isPresetActive) ReaderColors.Olive else ReaderColors.Border),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = presetLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isPresetActive) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (isPresetActive) ReaderColors.Ink else ReaderColors.Secondary,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Refração do vidro", style = MaterialTheme.typography.titleSmall, color = ReaderColors.Ink)
                    Text("$refractionPercent%", style = MaterialTheme.typography.labelLarge, color = ReaderColors.Olive)
                }
                Slider(
                    value = refractionPercent.toFloat(),
                    onValueChange = { onGlasmioSettingsChange(it.roundToInt(), readabilityPercent) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = ReaderColors.Olive,
                        activeTrackColor = ReaderColors.Olive,
                        inactiveTrackColor = ReaderColors.OliveSoft,
                    ),
                )
                Text(
                    text = "Controla a curvatura óptica nas bordas (0% desativa a lente).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ReaderColors.Tertiary,
                )

                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Legibilidade e fosqueamento", style = MaterialTheme.typography.titleSmall, color = ReaderColors.Ink)
                    Text("$readabilityPercent%", style = MaterialTheme.typography.labelLarge, color = ReaderColors.Olive)
                }
                Slider(
                    value = readabilityPercent.toFloat(),
                    onValueChange = { onGlasmioSettingsChange(refractionPercent, it.roundToInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = ReaderColors.Olive,
                        activeTrackColor = ReaderColors.Olive,
                        inactiveTrackColor = ReaderColors.OliveSoft,
                    ),
                )
                Text(
                    text = "Aumenta o desfoque (frost) e a opacidade para manter ícones e textos nítidos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ReaderColors.Tertiary,
                )

                Spacer(Modifier.height(16.dp))
                GlasmioLivePreviewCard(
                    refractionPercent = refractionPercent,
                    readabilityPercent = readabilityPercent,
                    darkTheme = darkTheme,
                )
            }
        }
    }
}

@Composable
private fun GlasmioLivePreviewCard(
    refractionPercent: Int,
    readabilityPercent: Int,
    darkTheme: Boolean,
) {
    val veilAlpha = (0.14f + (readabilityPercent / 100f) * 0.78f).coerceIn(0.14f, 0.92f)
    val frostDp = (1f + (readabilityPercent / 100f) * 16f).dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Pré-visualização ao vivo", style = MaterialTheme.typography.titleSmall, color = ReaderColors.Ink)
            Text("Refração $refractionPercent% · Legib. $readabilityPercent%", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(ReaderColors.Canvas)
                .border(1.dp, ReaderColors.Border, RoundedCornerShape(18.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Solar storms, ice cores and nuns' teeth",
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        lineHeight = 21.sp,
                        color = ReaderColors.Ink,
                        maxLines = 2,
                    )
                    Text(
                        text = "theguardian.com · Jacob Mikanowski · 24 min",
                        style = MaterialTheme.typography.labelSmall,
                        color = ReaderColors.Secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ReaderColors.Clay),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("2024", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(74.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ReaderColors.Canvas.copy(alpha = 0.92f)),
                        ),
                    ),
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = CircleShape,
                color = ReaderColors.Surface.copy(alpha = veilAlpha),
                border = BorderStroke(1.dp, ReaderColors.Border.copy(alpha = if (darkTheme) 0.9f else 1f)),
                shadowElevation = 6.dp,
            ) {
                Box {
                    if (refractionPercent > 0) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            ReaderColors.OliveSoft.copy(alpha = (refractionPercent / 100f) * 0.24f),
                                            Color.Transparent,
                                            ReaderColors.Clay.copy(alpha = (refractionPercent / 100f) * 0.12f),
                                        ),
                                    ),
                                )
                                .blur(frostDp / 2),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpandedFloatingNavItem(
                            label = "Biblioteca",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            selected = true,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                        ExpandedFloatingNavItem(
                            label = "Arquivo",
                            icon = Icons.Outlined.Archive,
                            selected = false,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                        ExpandedFloatingNavItem(
                            label = "Ajustes",
                            icon = Icons.Outlined.Settings,
                            selected = false,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 24.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = ReaderColors.Ink)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SectionEyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary, letterSpacing = 1.0.sp)
}

@Composable
private fun SearchGlyph(modifier: Modifier = Modifier, tint: Color, accessibilityLabel: String? = "Buscar") {
    val accessibleModifier = if (accessibilityLabel == null) {
        modifier.semantics { hideFromAccessibility() }
    } else {
        modifier.semantics { contentDescription = accessibilityLabel }
    }
    androidx.compose.foundation.Canvas(accessibleModifier) {
        val stroke = 1.7.dp.toPx()
        val radius = size.minDimension * .31f
        val centerX = size.width * .42f
        val centerY = size.height * .42f
        drawCircle(color = tint, radius = radius, center = androidx.compose.ui.geometry.Offset(centerX, centerY), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
        drawLine(color = tint, start = androidx.compose.ui.geometry.Offset(size.width * .65f, size.height * .65f), end = androidx.compose.ui.geometry.Offset(size.width * .9f, size.height * .9f), strokeWidth = stroke)
    }
}

private enum class ReaderIcon { Back, Favorite, FavoriteFilled, MarkRead, MarkUnread, Close, More, Library, Search, Archive, Delete, Restore, Settings, Recent }

@Composable
private fun ReaderIconView(icon: ReaderIcon, modifier: Modifier = Modifier, tint: Color) {
    androidx.compose.foundation.Canvas(modifier) {
        val s = size.minDimension
        val stroke = s * .085f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, androidx.compose.ui.geometry.Offset(x1 * s, y1 * s), androidx.compose.ui.geometry.Offset(x2 * s, y2 * s), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        fun circle(x: Float, y: Float, radius: Float, filled: Boolean = false) = drawCircle(tint, radius * s, androidx.compose.ui.geometry.Offset(x * s, y * s), style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(stroke))
        when (icon) {
            ReaderIcon.Back -> { line(.72f,.18f,.38f,.5f); line(.38f,.5f,.72f,.82f); line(.4f,.5f,.88f,.5f) }
            ReaderIcon.Favorite, ReaderIcon.FavoriteFilled -> {
                val path = androidx.compose.ui.graphics.Path().apply { moveTo(.5f*s,.83f*s); cubicTo(.4f*s,.73f*s,.16f*s,.56f*s,.16f*s,.35f*s); cubicTo(.16f*s,.12f*s,.44f*s,.1f*s,.5f*s,.29f*s); cubicTo(.57f*s,.1f*s,.84f*s,.12f*s,.84f*s,.35f*s); cubicTo(.84f*s,.56f*s,.61f*s,.73f*s,.5f*s,.83f*s); close() }
                drawPath(path, tint, style = if (icon == ReaderIcon.FavoriteFilled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(stroke))
            }
            ReaderIcon.MarkRead -> { circle(.5f,.5f,.36f); line(.29f,.5f,.44f,.65f); line(.44f,.65f,.73f,.34f) }
            ReaderIcon.MarkUnread -> { circle(.5f,.5f,.34f); circle(.5f,.5f,.07f,true) }
            ReaderIcon.Close -> { line(.28f,.28f,.72f,.72f); line(.72f,.28f,.28f,.72f) }
            ReaderIcon.More -> { circle(.2f,.5f,.065f,true); circle(.5f,.5f,.065f,true); circle(.8f,.5f,.065f,true) }
            ReaderIcon.Library -> { drawRoundRect(tint, androidx.compose.ui.geometry.Offset(.17f*s,.13f*s), androidx.compose.ui.geometry.Size(.66f*s,.74f*s), androidx.compose.ui.geometry.CornerRadius(.08f*s), style = Stroke(stroke)); line(.29f,.34f,.71f,.34f); line(.29f,.5f,.71f,.5f); line(.29f,.66f,.62f,.66f) }
            ReaderIcon.Search -> { circle(.43f,.43f,.27f); line(.62f,.62f,.84f,.84f) }
            ReaderIcon.Recent -> { circle(.5f,.5f,.36f); line(.5f,.27f,.5f,.5f); line(.5f,.5f,.68f,.59f) }
            ReaderIcon.Archive -> { drawRoundRect(tint, androidx.compose.ui.geometry.Offset(.16f*s,.27f*s), androidx.compose.ui.geometry.Size(.68f*s,.56f*s), androidx.compose.ui.geometry.CornerRadius(.08f*s), style = Stroke(stroke)); line(.12f,.2f,.88f,.2f); line(.36f,.47f,.64f,.47f); line(.36f,.47f,.5f,.61f); line(.64f,.47f,.5f,.61f) }
            ReaderIcon.Delete -> { line(.24f,.3f,.76f,.3f); line(.38f,.2f,.62f,.2f); line(.3f,.34f,.35f,.82f); line(.7f,.34f,.65f,.82f); line(.35f,.82f,.65f,.82f); line(.43f,.4f,.45f,.72f); line(.57f,.4f,.55f,.72f) }
            ReaderIcon.Restore -> { line(.78f,.38f,.7f,.22f); line(.7f,.22f,.53f,.16f); line(.53f,.16f,.34f,.2f); line(.34f,.2f,.2f,.33f); line(.2f,.33f,.17f,.52f); line(.17f,.52f,.24f,.7f); line(.24f,.7f,.4f,.81f); line(.4f,.81f,.6f,.82f); line(.5f,.4f,.5f,.68f); line(.5f,.68f,.37f,.56f); line(.5f,.68f,.63f,.56f) }
            ReaderIcon.Settings -> {
                drawCircle(tint,.31f*s, androidx.compose.ui.geometry.Offset(.5f*s,.5f*s), style = Stroke(stroke))
                circle(.5f,.5f,.09f)
                for (i in 0 until 8) { val a = (i * 45f) * Math.PI / 180.0; val cx=.5f+ kotlin.math.cos(a).toFloat()*.39f; val cy=.5f+ kotlin.math.sin(a).toFloat()*.39f; line(.5f+ kotlin.math.cos(a).toFloat()*.3f,.5f+kotlin.math.sin(a).toFloat()*.3f,cx,cy) }
            }
        }
    }
}
