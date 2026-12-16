package com.felipeserver.nous_readitlater.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.felipeserver.nous_readitlater.*
import com.felipeserver.nous_readitlater.sync.SyncMediaStore
import com.github.takahirom.roborazzi.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/** Real Folio renderer + Coil + persistent file. The fixture has no HTTP
 * image remaining in its prepared AST. A distinctive pixel color proves
 * actual image painting rather than just a successful URI lookup. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "pt-rBR-w393dp-h700dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineReaderPreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = exercise(false, "light")
    @Test fun dark() = exercise(true, "dark")

    @Test fun liveRestorationKeepsReaderPositionAndPaintsImage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val id = UUID.randomUUID().toString()
        val reference = "live-restoration.png"
        val anchor = "Trecho de leitura preservado."
        val source = (1..12).joinToString("\n\n") { "Parágrafo inicial $it. Conteúdo de teste." } +
            "\n\n" + anchor + "\n\n![Imagem restaurada]($reference)\n\n" +
            (1..18).joinToString("\n\n") { "Parágrafo posterior $it. Conteúdo de teste." }
        val bitmap = Bitmap.createBitmap(240, 128, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(0, 207, 154))
        val bytes = try {
            ByteArrayOutputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
        } finally { bitmap.recycle() }

        val current = AtomicReference<ReaderDocument?>()
        lateinit var scroll: LazyListState
        lateinit var scope: CoroutineScope
        compose.setContent {
            FolioTheme(darkTheme = false, reduceTransparency = true, reduceMotion = true) {
                val document = rememberReaderDocument(source, id)
                val listState = rememberLazyListState()
                val coroutineScope = rememberCoroutineScope()
                SideEffect {
                    current.set(document)
                    scroll = listState
                    scope = coroutineScope
                }
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("live-offline-reader")) {
                    MarkdownArticle(source, MarkdownRenderer.MIKEPENZ, Modifier.fillMaxSize(),
                        articleId = id, document = document, managedDocument = true, lazyListState = listState)
                }
            }
        }
        compose.waitUntil(15_000) { current.get()?.index != null }
        val original = requireNotNull(current.get())
        val index = requireNotNull(original.index)
        assertTrue((original.state as com.mikepenz.markdown.model.State.Success).content.contains(reference))
        val anchorItem = index.blocks.indexOfFirst { source.substring(it.start, it.end).contains(anchor) } + 1
        assertTrue(anchorItem > 0)
        compose.runOnIdle { scope.launch { scroll.scrollToItem(anchorItem, 0) } }
        compose.waitUntil(15_000) { scroll.firstVisibleItemIndex == anchorItem }
        compose.onNodeWithText(anchor, substring = true).assertIsDisplayed()
        val before = compose.runOnIdle { scroll.firstVisibleItemIndex to scroll.firstVisibleItemScrollOffset }
        val root = compose.onNodeWithTag("live-offline-reader")
        val directory = File("build/outputs/roborazzi/previews").absoluteFile
        directory.mkdirs()
        root.captureRoboImage(File(directory, "reader-live-before.png"), RoborazziOptions(taskType = RoborazziTaskType.Record))
        try {
            runBlocking { SyncMediaStore(context).saveRestored(id, reference, "image/png", bytes) }
            compose.waitUntil(15_000) {
                (current.get()?.state as? com.mikepenz.markdown.model.State.Success)?.content?.contains("file:///") == true
            }
            assertEquals(index, current.get()?.index)
            compose.waitUntil(15_000) {
                val pixels = root.captureToImage().toPixelMap()
                var matches = 0
                for (y in 0 until pixels.height step 4) {
                    for (x in 0 until pixels.width step 4) {
                        val pixel = pixels[x, y]
                        if (pixel.red < .07f && pixel.green > .72f &&
                            pixel.green < .9f && pixel.blue > .52f && pixel.blue < .68f) matches++
                    }
                }
                matches > 100
            }
            compose.onNodeWithText(anchor, substring = true).assertIsDisplayed()
            assertEquals(before, compose.runOnIdle { scroll.firstVisibleItemIndex to scroll.firstVisibleItemScrollOffset })
        } finally {
            root.captureRoboImage(File(directory, "reader-live-after.png"), RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
    }

    private fun exercise(dark: Boolean, theme: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val id = UUID.randomUUID().toString()
        val reference = "https://example.invalid/offline-preview.png"
        val source = "# Leitura offline\n\nO conteúdo permanece disponível sem conexão.\n\n![Ilustração de teste]($reference)\n\nImagem guardada no dispositivo."
        val bitmap = Bitmap.createBitmap(240, 128, Bitmap.Config.ARGB_8888)
        // Synthetic image solely for test; no mock of the renderer or Coil.
        bitmap.eraseColor(Color.rgb(0, 207, 154))
        val bytes = try {
            ByteArrayOutputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
        } finally { bitmap.recycle() }

        val document = runBlocking {
            SyncMediaStore(context).saveRestored(id, reference, "image/png", bytes)
            ReaderMarkdownCache.clear()
            context.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
            prepareReaderDocument(context, id, source)
        }
        val prepared = document.state as com.mikepenz.markdown.model.State.Success
        assertTrue("Prepared image must be a local file", prepared.content.contains("file:///"))
        assertTrue("No network image in this fixture", !prepared.content.contains(reference))

        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("offline-reader")) {
                    MarkdownArticle(source, MarkdownRenderer.MIKEPENZ, Modifier.fillMaxSize().padding(20.dp),
                        articleId = id, document = document, managedDocument = true)
                }
            }
        }
        val root = compose.onNodeWithTag("offline-reader")
        val output = File("build/outputs/roborazzi/previews/reader-offline-$theme.png").absoluteFile
        requireNotNull(output.parentFile).mkdirs()

        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                val pixels = root.captureToImage().toPixelMap()
                var matches = 0
                for (y in 0 until pixels.height step 4) {
                    for (x in 0 until pixels.width step 4) {
                        val pixel = pixels[x, y]
                        if (pixel.red < .07f && pixel.green > .72f &&
                            pixel.green < .9f && pixel.blue > .52f && pixel.blue < .68f) matches++
                    }
                }
                matches > 100
            }
            compose.onNodeWithText("O conteúdo permanece disponível sem conexão.", substring = true).assertIsDisplayed()
        } finally {
            // Keep real evidence even when a visual assertion fails.
            root.captureRoboImage(output, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
    }
}
