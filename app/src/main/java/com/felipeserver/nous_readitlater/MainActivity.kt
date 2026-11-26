package com.felipeserver.nous_readitlater

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.felipeserver.nous_readitlater.ui.theme.NOUSReadItLaterTheme
import com.felipeserver.nous_readitlater.ui.theme.ReaderColors
import com.felipeserver.nous_readitlater.data.ArticleDetails
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.ProcessorId
import com.felipeserver.nous_readitlater.data.SavedArticle
import com.felipeserver.nous_readitlater.data.SharedInputParser
import com.felipeserver.nous_readitlater.data.SourceKind
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ReaderScreen { Library, Offline, Settings, Search, Article }
private enum class CapturePhase { Saving, Saved, Failed }
private data class CaptureFeedback(val shareId: String, val phase: CapturePhase, val message: String? = null)
private enum class ReadingFilter(val label: String) { All("Todos"), Unread("Não lidos"), Completed("Concluídos") }
private enum class SearchFilter(val label: String) { All("Tudo"), Titles("Títulos"), Sources("Sites") }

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
)

private val sampleArticles = listOf(
    Article("software", "A arte de construir software que dura", "Martin Fowler", "Engenharia", 9, reading = true),
    Article("architecture", "A arquitetura que deixa espaço para viver", "Apartamento Magazine", "Design", 12),
    Article("walking", "Cidades feitas para caminhar", "The Pudding", "Urbanismo", 8),
    Article("interfaces", "O peso silencioso das interfaces", "Dense Discovery", "Produto", 6),
    Article("home", "A casa como lugar de atenção", "Kinfolk", "Cultura", 7, complete = true),
)

private val articleMarkdown = """
Existe uma diferença entre um sistema que funciona hoje e um sistema que continua compreensível daqui a cinco anos.

Software durável não nasce de abstrações brilhantes. Ele cresce a partir de decisões pequenas, explícitas e fáceis de revisar.

## Clareza também é manutenção.

Quando uma equipe consegue explicar por que uma decisão foi tomada, o próximo passo fica mais simples. O código deixa de ser apenas uma coleção de instruções e passa a contar a história de um problema resolvido.

> Bons sistemas tornam as escolhas importantes visíveis.

Prefira nomes que expliquem a intenção, funções que façam uma coisa de cada vez e estruturas que ajudem o leitor a seguir o raciocínio.

- Torne o estado explícito.
- Mantenha mudanças pequenas.
- Revise o desenho junto com o comportamento.

Essa atenção cotidiana reduz o custo de mudanças futuras. A manutenção começa no momento em que escrevemos a primeira linha.

## Amostra de formatacao

Use **negrito**, *italico* e `codigo` para destacar trechos.

1. Revise a fonte.
2. Preserve a estrutura.
3. Leia offline.

| Etapa | Objetivo |
| --- | --- |
| Capturar | Guardar a fonte |
| Converter | Preservar a estrutura |
| Ler | Manter o foco |

```kotlin
val leitura = "offline"
```

[Referencia Markdown](https://commonmark.org/)
""".trimIndent()

class MainActivity : ComponentActivity() {
    private var pendingShare by mutableStateOf<PendingShare?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        acceptShareIntent(intent)
        enableEdgeToEdge()
        setContent {
            NOUSReadItLaterTheme {
                ReaderApp(
                    repository = (application as ReaderApplication).articleRepository,
                    pendingShare = pendingShare,
                    onShareConsumed = { shareId -> if (pendingShare?.id == shareId) pendingShare = null },
                )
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
private fun ReaderApp(repository: ArticleRepository, pendingShare: PendingShare?, onShareConsumed: (String) -> Unit) {
    var screen by rememberSaveable { mutableStateOf(ReaderScreen.Library) }
    var previousScreen by rememberSaveable { mutableStateOf(ReaderScreen.Library) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(ReadingFilter.All) }
    var searchFilter by rememberSaveable { mutableStateOf(SearchFilter.All) }
    var selectedArticleId by rememberSaveable { mutableStateOf("software") }
    var selectedProcessorId by rememberSaveable(selectedArticleId) { mutableStateOf(ProcessorId.KLEAD.storedValue) }
    var selectedMarkdownRenderer by rememberSaveable(selectedArticleId) { mutableStateOf(MarkdownRenderer.ENRICHED.storedValue) }
    var favorite by rememberSaveable { mutableStateOf(false) }
    var readerProgress by rememberSaveable { mutableStateOf(14f) }
    var showArticleMenu by remember { mutableStateOf(false) }
    var showMessage by remember { mutableStateOf<String?>(null) }
    var processingProcessor by remember { mutableStateOf<String?>(null) }
    var processingError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val savedArticles by repository.observeArticles().collectAsState(initial = emptyList())
    val articles = remember(savedArticles) {
        sampleArticles + savedArticles.map { saved ->
            val detail = if (saved.sourceKind == SourceKind.LINK) saved.url?.let { runCatching { java.net.URI(it).host }.getOrNull() } else null
            Article(
                id = saved.id,
                title = saved.title,
                source = saved.author ?: detail ?: "Texto compartilhado",
                detail = if (saved.sourceKind == SourceKind.LINK) "Artigo salvo" else "Texto salvo",
                minutes = (saved.primaryMarkdown.split(Regex("\\s+")).size / 200).coerceAtLeast(1),
                markdown = saved.primaryMarkdown,
                saved = saved,
            )
        }
    }

    val article = articles.firstOrNull { it.id == selectedArticleId } ?: articles.first()
    val detailsFlow = remember(article.id, repository) {
        if (article.saved != null) repository.observeArticleDetails(article.id) else flowOf(null)
    }
    val articleDetails by detailsFlow.collectAsState(initial = null)
    val articleKey = article.id
    var captureFeedback by remember { mutableStateOf<CaptureFeedback?>(null) }

    LaunchedEffect(articleKey, articleDetails) {
        val details = articleDetails ?: return@LaunchedEffect
        val primary = details.article.primaryProcessor ?: return@LaunchedEffect
        val selectedHasResult = details.results.any {
            it.processorId == selectedProcessorId && !it.markdown.isNullOrBlank()
        }
        if (!selectedHasResult) selectedProcessorId = primary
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
            try {
                repository.reprocess(articleKey, processor)
            } catch (exception: Exception) {
                processingError = exception.message ?: "Não foi possível reprocessar este artigo."
            } finally {
                processingProcessor = null
            }
        }
    }
    val onProcessorSelected: (String) -> Unit = { processorId ->
        selectedProcessorId = processorId
        val hasResult = articleDetails?.results?.any { it.processorId == processorId && !it.markdown.isNullOrBlank() } == true
        if (!hasResult) reprocess(processorId)
    }
    val onOpenArticle: (Article) -> Unit = { selected ->
        selectedArticleId = selected.id
        if (selected.reading) readerProgress = 14f else readerProgress = 0f
        previousScreen = screen
        screen = ReaderScreen.Article
    }
    BackHandler(enabled = screen == ReaderScreen.Article || screen == ReaderScreen.Search) {
        screen = if (screen == ReaderScreen.Article) previousScreen else ReaderScreen.Library
    }

    val isReader = screen == ReaderScreen.Article
    val bars = WindowInsets.statusBars.asPaddingValues()
    val navigation = WindowInsets.navigationBars.asPaddingValues()

    Scaffold(
        containerColor = ReaderColors.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!isReader) {
                ReaderBottomNavigation(
                    selected = screen,
                    bottomInset = navigation.calculateBottomPadding(),
                    onSelect = { destination -> screen = destination },
                )
            } else {
                ReadingProgressIndicator(
                    progress = readerProgress,
                    bottomInset = navigation.calculateBottomPadding(),
                )
            }
        },
    ) { scaffoldPadding ->
        val topInset = if (isReader) bars.calculateTopPadding() else bars.calculateTopPadding()
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = topInset)
                .padding(bottom = scaffoldPadding.calculateBottomPadding())
        ) {
            Column(Modifier.fillMaxSize()) {
                CaptureStatusBar(feedback = captureFeedback, modifier = Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when (screen) {
                ReaderScreen.Library -> LibraryScreen(
                    articles = articles,
                    filter = selectedFilter,
                    onFilter = { selectedFilter = it },
                    onSearch = { screen = ReaderScreen.Search },
                    onOpenArticle = onOpenArticle,
                    onSeeAll = { screen = ReaderScreen.Offline },
                )
                ReaderScreen.Search -> SearchScreen(
                    query = query,
                    filter = searchFilter,
                    articles = articles,
                    onQueryChange = { query = it },
                    onFilter = { searchFilter = it },
                    onOpenArticle = onOpenArticle,
                )
                ReaderScreen.Article -> ArticleScreen(
                    article = article,
                    articleDetails = articleDetails,
                    selectedProcessorId = selectedProcessorId,
                    selectedMarkdownRenderer = selectedMarkdownRenderer,
                    processingProcessor = processingProcessor,
                    processingError = processingError,
                    favorite = favorite,
                    progress = readerProgress,
                    onBack = { screen = previousScreen },
                    onFavorite = { favorite = !favorite },
                    onMenu = { showArticleMenu = true },
                    onProgress = { readerProgress = it },
                    onSelectProcessor = onProcessorSelected,
                    onSelectMarkdownRenderer = { selectedMarkdownRenderer = it.storedValue },
                    onReprocess = { reprocess(selectedProcessorId) },
                    onUseAsPrimary = {
                        scope.launch {
                            try {
                                repository.selectPrimary(article.id, selectedProcessorId)
                                showMessage = "Resultado definido como conteúdo principal."
                            } catch (exception: Exception) {
                                showMessage = exception.message ?: "Não foi possível selecionar este resultado."
                            }
                        }
                    },
                )
                ReaderScreen.Offline -> StaticDestinationScreen(
                    title = "Offline",
                    subtitle = "Os artigos guardados neste dispositivo aparecerão aqui.",
                    articles = articles.filter { it.saved != null },
                    onOpenArticle = onOpenArticle,
                )
                ReaderScreen.Settings -> SettingsScreen()
                    }
                }
            }
        }
    }

    if (showArticleMenu) {
        AlertDialog(
            onDismissRequest = { showArticleMenu = false },
            title = { Text(if (article.saved != null) "Artigo salvo" else "Artigo de demonstração", fontFamily = FontFamily.Serif) },
            text = {
                Text(
                    if (article.saved != null) "O conteúdo e a captura HTML deste artigo estão salvos no armazenamento interno do dispositivo."
                    else "Este conteúdo é uma demonstração e existe apenas durante esta sessão."
                )
            },
            confirmButton = {
                TextButton(onClick = { showArticleMenu = false }) {
                    Text("Fechar")
                }
            },
        )
    }
    showMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { showMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { showMessage = null }) { Text("Fechar") } },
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
                                Text("✓", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Offline)
                            }
                            CapturePhase.Failed -> Box(
                                modifier = Modifier.size(24.dp).clip(CircleShape).background(ReaderColors.Muted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("!", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Clay)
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
                                    CapturePhase.Failed -> "NÃ£o foi possÃ­vel salvar"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = ReaderColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when (phase) {
                                    CapturePhase.Saving -> "Capturando e preparando para leitura offline"
                                    CapturePhase.Saved -> "Salvo neste dispositivo. DisponÃ­vel offline."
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
    articles: List<Article>,
    filter: ReadingFilter,
    onFilter: (ReadingFilter) -> Unit,
    onSearch: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onSeeAll: () -> Unit,
) {
    val filtered = remember(articles, filter) {
        when (filter) {
            ReadingFilter.All -> articles
            ReadingFilter.Unread -> articles.filterNot { it.complete }
            ReadingFilter.Completed -> articles.filter { it.complete }
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "brand") { BrandHeader() }
        item(key = "title") {
            Text("Biblioteca", style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink, modifier = Modifier.padding(top = 28.dp, bottom = 20.dp))
        }
        item(key = "search") { ReaderSearchField(value = "", placeholder = "Buscar na biblioteca", onValueChange = {}, onClick = onSearch) }
        item(key = "filters") {
            FilterRow(
                labels = ReadingFilter.entries.map { it.label },
                selectedIndex = ReadingFilter.entries.indexOf(filter),
                onSelect = { onFilter(ReadingFilter.entries[it]) },
                modifier = Modifier.padding(top = 20.dp, bottom = 28.dp),
            )
        }
        val inProgress = articles.firstOrNull { it.reading }
        if (inProgress != null && filter == ReadingFilter.All) {
            item(key = "continue_panel") { ContinueReadingPanel(inProgress, onClick = { onOpenArticle(inProgress) }) }
        }
        item(key = "recent_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Artigos", style = MaterialTheme.typography.headlineMedium, color = ReaderColors.Ink, modifier = Modifier.weight(1f))
                TextButton(onClick = onSeeAll, modifier = Modifier.heightIn(min = 44.dp)) { Text("Offline") }
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty") { EmptyState("Nenhum artigo neste filtro", "Experimente outra seleção para continuar explorando.") }
        } else {
            items(filtered, key = { it.id }) { item ->
                ArticleRow(item, onClick = { onOpenArticle(item) })
            }
        }
    }
}

@Composable
private fun SearchScreen(
    query: String,
    filter: SearchFilter,
    articles: List<Article>,
    onQueryChange: (String) -> Unit,
    onFilter: (SearchFilter) -> Unit,
    onOpenArticle: (Article) -> Unit,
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
        Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp),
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
        Text("${results.size} ${if (results.size == 1) "resultado" else "resultados"}", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(bottom = 4.dp))
        if (results.isEmpty()) {
            EmptyState("Nada encontrado", "Tente outro título, site ou assunto.", Modifier.padding(top = 28.dp))
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxWidth()) {
                items(results, key = { it.id }) { item -> ArticleRow(item, onClick = { onOpenArticle(item) }) }
            }
        }
    }
}

@Composable
private fun ArticleScreen(
    article: Article,
    articleDetails: ArticleDetails?,
    selectedProcessorId: String,
    selectedMarkdownRenderer: String,
    processingProcessor: String?,
    processingError: String?,
    favorite: Boolean,
    progress: Float,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onMenu: () -> Unit,
    onProgress: (Float) -> Unit,
    onSelectProcessor: (String) -> Unit,
    onSelectMarkdownRenderer: (MarkdownRenderer) -> Unit,
    onReprocess: () -> Unit,
    onUseAsPrimary: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val readProgress by remember {
        derivedStateOf {
            if (scrollState.maxValue == 0) progress.coerceIn(0f, 100f)
            else (scrollState.value.toFloat() / scrollState.maxValue * 100f).coerceIn(0f, 100f)
        }
    }
    androidx.compose.runtime.LaunchedEffect(readProgress) { onProgress(readProgress) }

    Column(Modifier.fillMaxSize().background(ReaderColors.Canvas)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction("Voltar", ReaderIcon.Back, onBack)
            Text("LEITURA", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary, modifier = Modifier.weight(1f).padding(start = 10.dp), letterSpacing = 1.1.sp)
            IconAction(if (favorite) "Remover dos favoritos" else "Adicionar aos favoritos", if (favorite) ReaderIcon.FavoriteFilled else ReaderIcon.Favorite, onFavorite)
            IconAction("Mais opções", ReaderIcon.More, onMenu)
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
                    Text("Amostra de leitura", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 18.dp, bottom = 20.dp))
                    Text(article.title, style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink)
                    Text(article.source, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 18.dp))
                    Text("${article.minutes} min de leitura", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ReaderColors.Border))
                }
                if (article.saved?.sourceKind == SourceKind.LINK) {
                    PipelineComparison(
                        details = articleDetails,
                        selectedProcessorId = selectedProcessorId,
                        processingProcessor = processingProcessor,
                        processingError = processingError,
                        onSelectProcessor = onSelectProcessor,
                        onReprocess = onReprocess,
                        onUseAsPrimary = onUseAsPrimary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
                MarkdownRendererComparison(
                    selectedRenderer = MarkdownRenderer.fromStoredValue(selectedMarkdownRenderer),
                    onSelectRenderer = onSelectMarkdownRenderer,
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp),
                )
                MarkdownArticle(
                    markdown = if (article.saved == null) articleMarkdown else {
                        articleDetails?.results?.firstOrNull { it.processorId == selectedProcessorId }?.markdown
                            ?: article.saved.primaryMarkdown
                    },
                    renderer = MarkdownRenderer.fromStoredValue(selectedMarkdownRenderer),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun MarkdownRendererComparison(
    selectedRenderer: MarkdownRenderer,
    onSelectRenderer: (MarkdownRenderer) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text("Comparar renderizadores", style = MaterialTheme.typography.titleMedium, color = ReaderColors.Ink)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MarkdownRenderer.entries.forEach { renderer ->
                val chosen = renderer == selectedRenderer
                Surface(
                    onClick = { onSelectRenderer(renderer) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { this.selected = chosen },
                    shape = RoundedCornerShape(10.dp),
                    color = if (chosen) ReaderColors.OliveSoft else ReaderColors.Surface,
                    border = BorderStroke(1.dp, if (chosen) ReaderColors.Olive else ReaderColors.Border),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text(renderer.label, style = MaterialTheme.typography.labelMedium, color = if (chosen) ReaderColors.Olive else ReaderColors.Secondary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Text("Mesmo Markdown · ${selectedRenderer.label}", style = MaterialTheme.typography.bodySmall, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun PipelineComparison(
    details: ArticleDetails?,
    selectedProcessorId: String,
    processingProcessor: String?,
    processingError: String?,
    onSelectProcessor: (String) -> Unit,
    onReprocess: () -> Unit,
    onUseAsPrimary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = details?.results?.firstOrNull { it.processorId == selectedProcessorId }
    Column(modifier) {
        Text("Comparar processamento", style = MaterialTheme.typography.titleMedium, color = ReaderColors.Ink)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProcessorId.entries.forEach { processor ->
                val chosen = processor.storedValue == selectedProcessorId
                Surface(
                    onClick = { onSelectProcessor(processor.storedValue) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { this.selected = chosen },
                    shape = RoundedCornerShape(10.dp),
                    color = if (chosen) ReaderColors.OliveSoft else ReaderColors.Surface,
                    border = BorderStroke(1.dp, if (chosen) ReaderColors.Olive else ReaderColors.Border),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text(processor.displayName, style = MaterialTheme.typography.labelMedium, color = if (chosen) ReaderColors.Olive else ReaderColors.Secondary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        val active = ProcessorId.entries.firstOrNull { it.storedValue == selectedProcessorId }
        Text(
            text = "Exibindo ${active?.displayName ?: "resultado"}${if (selected?.processorVersion != null) " · ${selected.processorVersion}" else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = ReaderColors.Secondary,
            modifier = Modifier.padding(top = 8.dp),
        )
        selected?.warnings?.forEach { warning ->
            Text(warning, style = MaterialTheme.typography.bodySmall, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 4.dp))
        }
        (processingError ?: selected?.lastError)?.let { error ->
            Text(error, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Clay, modifier = Modifier.padding(top = 8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onReprocess, enabled = processingProcessor == null) {
                if (processingProcessor == selectedProcessorId) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("Reprocessar")
            }
            TextButton(onClick = onUseAsPrimary, enabled = !selected?.markdown.isNullOrBlank()) { Text("Usar como principal") }
        }
    }
}

@Composable
private fun BrandHeader(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("NOUS", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 23.sp, lineHeight = 30.sp, color = ReaderColors.Ink, letterSpacing = (-0.5).sp)
        Spacer(Modifier.weight(1f))
        Text("Sua biblioteca", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary)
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
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Surface(
                onClick = { onSelect(index) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { this.selected = selected },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) ReaderColors.OliveSoft else Color.Transparent,
                border = BorderStroke(1.dp, if (selected) ReaderColors.Olive else ReaderColors.Border),
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) ReaderColors.Olive else ReaderColors.Secondary, modifier = Modifier.padding(horizontal = 17.dp, vertical = 10.dp))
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
private fun ArticleRow(article: Article, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Abrir artigo ${article.title}" }.padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(article.title, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = ReaderColors.Ink)
                Text("${article.source}  ·  ${article.detail}", style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            }
            Text("${article.minutes} min", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Tertiary, modifier = Modifier.widthIn(min = 44.dp), textAlign = TextAlign.End, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(ReaderColors.Border))
    }
}

@Composable
private fun ReadingProgressIndicator(progress: Float, bottomInset: androidx.compose.ui.unit.Dp) {
    Column(Modifier.fillMaxWidth().background(ReaderColors.Surface).padding(horizontal = 24.dp).padding(top = 13.dp).padding(bottom = maxOf(bottomInset, 12.dp))) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${progress.roundToInt()}% lido", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Ink)
            Text("${((9 * (100f - progress.coerceIn(0f, 100f)) / 100f).roundToInt()).coerceAtLeast(0)} min restantes", style = MaterialTheme.typography.labelSmall, color = ReaderColors.Secondary)
        }
        ProgressBar(progress / 100f, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(ReaderColors.Border)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(ReaderColors.Olive))
    }
}

@Composable
private fun ReaderBottomNavigation(selected: ReaderScreen, bottomInset: androidx.compose.ui.unit.Dp, onSelect: (ReaderScreen) -> Unit) {
    Surface(color = ReaderColors.Canvas, border = BorderStroke(0.5.dp, ReaderColors.Border)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp).padding(bottom = maxOf(bottomInset, 8.dp)),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomItem("Biblioteca", ReaderIcon.Library, selected == ReaderScreen.Library, Modifier.weight(1f)) { onSelect(ReaderScreen.Library) }
            BottomItem("Offline", ReaderIcon.Offline, selected == ReaderScreen.Offline, Modifier.weight(1f)) { onSelect(ReaderScreen.Offline) }
            BottomItem("Ajustes", ReaderIcon.Settings, selected == ReaderScreen.Settings, Modifier.weight(1f)) { onSelect(ReaderScreen.Settings) }
        }
    }
}

@Composable
private fun BottomItem(label: String, icon: ReaderIcon, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.heightIn(min = 64.dp).clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected; contentDescription = "$label${if (selected) ", selecionado" else ""}" }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ReaderIconView(icon, Modifier.size(24.dp), if (selected) ReaderColors.Olive else ReaderColors.Secondary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) ReaderColors.Olive else ReaderColors.Secondary)
    }
}

@Composable
private fun IconAction(label: String, icon: ReaderIcon, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ReaderIconView(icon, Modifier.size(24.dp), ReaderColors.Ink)
    }
}

@Composable
private fun StaticDestinationScreen(title: String, subtitle: String, articles: List<Article>, onOpenArticle: (Article) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        BrandHeader(Modifier.padding(top = 16.dp))
        Text(title, style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink, modifier = Modifier.padding(top = 32.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
        if (articles.isEmpty()) EmptyState("Nenhum artigo salvo neste dispositivo", "Esta versão usa conteúdo de demonstração em memória. Downloads e persistência ainda não foram implementados.")
        else LazyColumn { items(articles, key = { it.id }) { ArticleRow(it) { onOpenArticle(it) } } }
    }
}

@Composable
private fun SettingsScreen() {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        BrandHeader(Modifier.padding(top = 16.dp))
        Text("Ajustes", style = MaterialTheme.typography.headlineLarge, color = ReaderColors.Ink, modifier = Modifier.padding(top = 32.dp))
        Surface(modifier = Modifier.fillMaxWidth().padding(top = 28.dp), color = ReaderColors.Surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, ReaderColors.Border)) {
            Column(Modifier.padding(18.dp)) {
                Text("Preferências de leitura", style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = ReaderColors.Ink)
                Text("Em desenvolvimento", style = MaterialTheme.typography.labelMedium, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 12.dp))
                Text("Controles de tipografia, tema e sincronização ainda não estão disponíveis.", style = MaterialTheme.typography.bodyLarge, color = ReaderColors.Secondary, modifier = Modifier.padding(top = 6.dp))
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
private fun SearchGlyph(modifier: Modifier = Modifier, tint: Color) {
    androidx.compose.foundation.Canvas(modifier.semantics { contentDescription = "Buscar" }) {
        val stroke = 1.7.dp.toPx()
        val radius = size.minDimension * .31f
        val centerX = size.width * .42f
        val centerY = size.height * .42f
        drawCircle(color = tint, radius = radius, center = androidx.compose.ui.geometry.Offset(centerX, centerY), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
        drawLine(color = tint, start = androidx.compose.ui.geometry.Offset(size.width * .65f, size.height * .65f), end = androidx.compose.ui.geometry.Offset(size.width * .9f, size.height * .9f), strokeWidth = stroke)
    }
}

private enum class ReaderIcon { Back, Favorite, FavoriteFilled, More, Library, Offline, Settings }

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
            ReaderIcon.More -> { circle(.2f,.5f,.065f,true); circle(.5f,.5f,.065f,true); circle(.8f,.5f,.065f,true) }
            ReaderIcon.Library -> { drawRoundRect(tint, androidx.compose.ui.geometry.Offset(.17f*s,.13f*s), androidx.compose.ui.geometry.Size(.66f*s,.74f*s), androidx.compose.ui.geometry.CornerRadius(.08f*s), style = Stroke(stroke)); line(.29f,.34f,.71f,.34f); line(.29f,.5f,.71f,.5f); line(.29f,.66f,.62f,.66f) }
            ReaderIcon.Offline -> { line(.5f,.12f,.5f,.68f); line(.26f,.47f,.5f,.71f); line(.74f,.47f,.5f,.71f); line(.2f,.84f,.8f,.84f) }
            ReaderIcon.Settings -> {
                drawCircle(tint,.31f*s, androidx.compose.ui.geometry.Offset(.5f*s,.5f*s), style = Stroke(stroke))
                circle(.5f,.5f,.09f)
                for (i in 0 until 8) { val a = (i * 45f) * Math.PI / 180.0; val cx=.5f+ kotlin.math.cos(a).toFloat()*.39f; val cy=.5f+ kotlin.math.sin(a).toFloat()*.39f; line(.5f+ kotlin.math.cos(a).toFloat()*.3f,.5f+kotlin.math.sin(a).toFloat()*.3f,cx,cy) }
            }
        }
    }
}
