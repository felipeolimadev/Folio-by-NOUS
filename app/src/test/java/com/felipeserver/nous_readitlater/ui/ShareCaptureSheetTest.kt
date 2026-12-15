package com.felipeserver.nous_readitlater.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.*
import com.github.takahirom.roborazzi.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "pt-rBR-w393dp-h700dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShareCaptureSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = exercise(false, "light")
    @Test fun dark() = exercise(true, "dark")

    @Test fun readingEstimateDoesNotCountWhitespaceAsWords() {
        assertEquals(1, captureReadingMinutes(""))
        assertEquals(1, captureReadingMinutes("  one\n\ttwo  "))
        assertEquals(2, captureReadingMinutes(("word  \n").repeat(400)))
        assertEquals(50, captureReadingMinutes("word ".repeat(10_000)))
    }

    @Test fun enlargedTextLight() = enlargedText(false, "light")
    @Test fun enlargedTextDark() = enlargedText(true, "dark")

    @Test fun enlargedTextShortWindow() = enlargedText(false, "short-light", shortWindow = true)

    private fun enlargedText(dark: Boolean, suffix: String, shortWindow: Boolean = false) {
        val metadata = CapturePresentation("Neuralink and the Brain’s Magical Future", "waitbutwhy.com", 18)
        val state = mutableStateOf<ShareCaptureState>(ShareCaptureState.Saved("saved-id", metadata))
        var opened = ""
        var library = 0
        var closed = 0
        var retry = 0
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                    Box(Modifier.size(320.dp, if (shortWindow) 360.dp else 600.dp).background(FolioPalette.Canvas).testTag("large-text-capture")) {
                        ShareOverlayContent(state.value, false, { retry++ }, { closed++ }, { opened = it }, { library++ })
                    }
                }
            }
        }
        fun capture(name: String) {
            val file = File("build/outputs/roborazzi/previews/share-capture-accessible-$name-$suffix.png").absoluteFile
            requireNotNull(file.parentFile).mkdirs()
            compose.onNodeWithTag("large-text-capture").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
        fun reach(label: String): SemanticsNodeInteraction {
            val node = compose.onNodeWithText(label)
            return (if (shortWindow) node.performScrollTo() else node).assertIsDisplayed()
        }
        fun assertStatusVisible(label: String) {
            if (shortWindow) return
            val status = compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
            val bounds = status.getUnclippedBoundsInRoot()
            val card = compose.onNodeWithTag("share-capture-card").getUnclippedBoundsInRoot()
            assertTrue("Status is not clipped", bounds.top >= card.top && bounds.bottom <= card.bottom)
        }
        assertStatusVisible("Artigo salvo")
        reach("Abrir agora").performClick()
        reach("Ver biblioteca").performClick()
        reach("Fechar").performClick()
        assertStatusVisible("Artigo salvo")
        capture("saved")
        compose.runOnIdle {
            assertEquals("saved-id", opened)
            assertEquals(1, library)
            assertEquals(1, closed)
            state.value = ShareCaptureState.Failed("Confira sua conexão e tente novamente.", presentation = metadata)
        }
        assertStatusVisible("Não foi possível salvar")
        reach("Tentar novamente").performClick()
        reach("Fechar").performClick()
        assertStatusVisible("Não foi possível salvar")
        capture("error")
        compose.runOnIdle {
            assertEquals(1, retry)
            assertEquals(2, closed)
        }
    }

    private fun exercise(dark: Boolean, suffix: String) {
        val metadata = CapturePresentation("Neuralink and the Brain’s Magical Future", "waitbutwhy.com", 18)
        val state = mutableStateOf<ShareCaptureState>(ShareCaptureState.Saving(metadata.copy(minutes = null)))
        val compact = mutableStateOf(false)
        var opened: String? = null
        var retries = 0
        var libraries = 0
        var closes = 0
        var cancels = 0
        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("capture-preview")) {
                    ShareOverlayContent(state.value, compact.value, { retries++ }, { closes++ },
                        { opened = it }, { libraries++ }, { cancels++ })
                }
            }
        }
        fun capture(name: String) {
            val file = File("build/outputs/roborazzi/previews/share-capture-$name-$suffix.png").absoluteFile
            requireNotNull(file.parentFile).mkdirs()
            compose.onNodeWithTag("capture-preview").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
        val card = compose.onNodeWithTag("share-capture-card")
        fun height() = card.getUnclippedBoundsInRoot().let { it.bottom - it.top }
        compose.onNodeWithText("Salvando no Folio", useUnmergedTree = true).assertIsDisplayed()
        assertTrue("Saving must not cover the screen", height() < 340.dp)
        capture("saving")
        compose.runOnIdle { state.value = ShareCaptureState.Pending("queued", null, metadata.copy(minutes = null)) }
        compose.onNodeWithText("Na fila de captura", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Artigo salvo").assertDoesNotExist()
        compose.onNodeWithText("Continuar depois").performClick()
        compose.onNodeWithText("Cancelar captura").performClick()
        compose.runOnIdle { assertEquals(1, closes); assertEquals(1, cancels); closes = 0 }
        capture("queued")
        compose.runOnIdle { state.value = ShareCaptureState.Pending("downloading", null, metadata.copy(minutes = null)) }
        compose.onNodeWithText("Baixando conteúdo", useUnmergedTree = true).assertIsDisplayed()
        capture("downloading")
        compose.runOnIdle { state.value = ShareCaptureState.Pending("extracting", null, metadata.copy(minutes = null)) }
        compose.onNodeWithText("Extraindo artigo", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { state.value = ShareCaptureState.Pending("saving", null, metadata.copy(minutes = null)) }
        compose.onNodeWithText("Salvando artigo", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { state.value = ShareCaptureState.Saved("saved-id", metadata) }
        compose.onNodeWithText("Abrir agora").assertIsDisplayed().performClick()
        compose.onNodeWithText("Ver biblioteca").performClick()
        compose.onNodeWithText("Fechar").performClick()
        compose.runOnIdle { assertEquals("saved-id", opened); assertEquals(1, libraries); assertEquals(1, closes) }
        assertTrue("Success must not cover the screen", height() < 420.dp)
        val expanded = height()
        capture("saved")
        compose.runOnIdle { compact.value = true }
        compose.onNodeWithText("Abrir agora").assertDoesNotExist()
        compose.onNodeWithText("Toque para abrir", useUnmergedTree = true).assertIsDisplayed()
        assertTrue("Confirmation capsule contracts", height() < expanded)
        capture("compact")
        compose.runOnIdle { state.value = ShareCaptureState.Failed("Confira sua conexão e tente novamente.", presentation = metadata) }
        compose.onNodeWithText("Tentar novamente").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, retries) }
        capture("error")
        compose.runOnIdle { state.value = ShareCaptureState.Failed("Conteúdo inválido.", canRetry = false) }
        compose.onNodeWithText("Tentar novamente").assertDoesNotExist()
    }
}
