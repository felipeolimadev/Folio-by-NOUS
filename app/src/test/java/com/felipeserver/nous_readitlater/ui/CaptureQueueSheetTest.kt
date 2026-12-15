package com.felipeserver.nous_readitlater.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.*
import com.felipeserver.nous_readitlater.data.CaptureQueueSummary
import com.github.takahirom.roborazzi.*
import org.junit.Assert.assertEquals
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
class CaptureQueueSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = exercise(false, "light")
    @Test fun dark() = exercise(true, "dark")

    @Test fun batchLight() = batch(false, "light")
    @Test fun batchDark() = batch(true, "dark")

    private fun batch(dark: Boolean, suffix: String) {
        var input by mutableStateOf("")
        val fullBatch = "https://example.test/a\nhttps://example.test/b\nhttps://example.test/a"
        var submissions = 0
        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("batch-root")) {
                    ManualLinkSheetContent(input, { input = it }, if (input.contains("invalid")) "Link inválido." else null,
                        false, {}, { submissions++ })
                }
            }
        }
        compose.onNodeWithTag("manual-capture-links").performTextReplacement(fullBatch)
        compose.runOnIdle { assertEquals(fullBatch, input) }
        compose.onNodeWithText("2 links válidos").assertIsDisplayed()
        compose.onNodeWithTag("manual-capture-submit", useUnmergedTree = true).assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, submissions) }
        val file = File("build/outputs/roborazzi/previews/capture-batch-$suffix.png").absoluteFile
        requireNotNull(file.parentFile).mkdirs()
        compose.onNodeWithTag("batch-root").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        compose.onNodeWithTag("manual-capture-links").performTextReplacement("https://example.test/a\ninvalid")
        compose.runOnIdle { assertEquals("https://example.test/a\ninvalid", input) }
        compose.onNodeWithTag("manual-capture-submit", useUnmergedTree = true).assertIsNotEnabled().assertHasNoClickAction()
        compose.runOnIdle { assertEquals(1, submissions) }
        compose.onNodeWithText("Link inválido.").assertIsDisplayed()
        compose.onNodeWithTag("batch-root").captureRoboImage(File(file.parentFile, "capture-batch-invalid-$suffix.png"), RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    private fun exercise(dark: Boolean, suffix: String) {
        val rows = mutableStateListOf(
            CaptureQueueSummary("failed", "Uma biblioteca pessoal de conhecimento", true, "failed", 3, 3, 1, null, "O site respondeu com HTTP 404."),
            CaptureQueueSummary("queued", "The art of paying attention", true, "queued", 2, 2, 0, null, null),
            CaptureQueueSummary("saved", "Neuralink and the Brain’s Magical Future", true, "saved", 1, 1, 1, "article", null),
        )
        var shown by mutableStateOf(false)
        var opened = ""
        var retried = ""
        var cancelled = ""
        var cleared = 0L
        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("queue-root")) {
                    FolioScene(modifier = Modifier.fillMaxSize(), background = {
                        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Folio", color = FolioPalette.Ink)
                            CaptureQueueEntryPoint(rows.count { it.isPendingCapture() }, { shown = true })
                        }
                    }, content = {
                        if (shown) CaptureQueueSheet(rows, setOf("article"), { shown = false },
                            onRetry = { retried = it },
                            onCancel = { id -> cancelled = id; rows.removeAll { it.id == id } },
                            onOpen = { opened = it }, onClearHistory = { cutoff -> cleared = cutoff; rows.removeAll { !it.isPendingCapture() && it.updatedAt <= cutoff } })
                    })
                }
            }
        }
        fun capture(name: String) {
            val file = File("build/outputs/roborazzi/previews/capture-queue-$name-$suffix.png").absoluteFile
            requireNotNull(file.parentFile).mkdirs()
            compose.onNodeWithTag("queue-root").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
        compose.onNodeWithTag("capture-queue-entry").performClick()
        compose.onNodeWithText("Precisa de atenção").assertIsDisplayed()
        compose.onNodeWithText("Tentar novamente").assertIsDisplayed()
        capture("pending")
        compose.onNodeWithText("Tentar novamente").performClick()
        compose.runOnIdle { assertEquals("failed", retried) }
        // A cancellation requires explicit confirmation.
        compose.onAllNodesWithText("Cancelar captura")[0].performClick()
        compose.onNodeWithText("Cancelar captura?").assertExists()
        compose.onNodeWithText("Manter").performClick()
        compose.runOnIdle { assertEquals("", cancelled) }
        compose.onAllNodesWithText("Cancelar captura")[0].performClick()
        compose.onNodeWithText("Cancelar captura?").assertExists()
        capture("cancel")
        compose.onNodeWithText("Sim, cancelar").performClick()
        compose.runOnIdle { assertEquals("failed", cancelled) }
        compose.onNodeWithText("Histórico").performClick()
        compose.onNodeWithTag("capture-queue-list", useUnmergedTree = true).performScrollToKey("saved")
        compose.onNodeWithTag("capture-queue-saved", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Abrir artigo", useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("article", opened) }
        capture("history")
        compose.onNodeWithText("Limpar histórico").performClick()
        compose.onNodeWithText("Manter").performClick()
        compose.runOnIdle { assertEquals(0L, cleared) }
        compose.onNodeWithText("Limpar histórico").performClick()
        compose.onNodeWithText("Limpar", substring = false).performClick()
        compose.runOnIdle { assertEquals(1L, cleared); assertEquals("queued", rows.single().id) }
        compose.onNodeWithText("Nenhuma captura registrada").assertIsDisplayed()
    }
}
