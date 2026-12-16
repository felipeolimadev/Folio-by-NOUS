package com.felipeserver.nous_readitlater.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.*
import com.felipeserver.nous_readitlater.sync.OfflineImageAvailability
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
class OfflineMediaIndicatorTest {
    @get:Rule val compose = createComposeRule()
    @Test fun light() = exercise(false, "light")
    @Test fun dark() = exercise(true, "dark")

    private fun exercise(dark: Boolean, suffix: String) {
        var availability by mutableStateOf(OfflineImageAvailability(5, 3, 2, true))
        var active by mutableStateOf(false)
        var clicks = 0
        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("preview-root")) {
                    FolioScene(modifier = Modifier.fillMaxSize(), background = {
                        Column(Modifier.fillMaxWidth().padding(24.dp)) {
                            androidx.compose.material3.Text("Leitura offline", style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = FolioPalette.Ink)
                            OfflineMediaIndicator(availability, active, onRetry = { clicks++; active = true })
                            Spacer(Modifier.height(20.dp))
                            androidx.compose.material3.Text("O artigo continua disponível para leitura.", color = FolioPalette.Ink)
                        }
                    }, content = {})
                }
            }
        }
        fun capture(state: String) {
            val file = File("build/outputs/roborazzi/previews/offline-indicator-$state-$suffix.png").absoluteFile
            file.parentFile.mkdirs()
            compose.onNodeWithTag("preview-root").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
        compose.onNodeWithText("3 de 5 imagens guardadas offline").assertIsDisplayed()
        capture("partial")
        compose.onNodeWithTag("offline-media-retry").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
        compose.onNodeWithText("Recuperação em andamento ou aguardando conexão.").assertIsDisplayed()
        compose.onNodeWithTag("offline-media-retry").assertDoesNotExist()
        capture("active")
        compose.runOnIdle { availability = OfflineImageAvailability(5, 5, 0, true); active = false }
        compose.onNodeWithText("5 imagens guardadas offline").assertIsDisplayed()
        compose.onNodeWithTag("offline-media-retry").assertDoesNotExist()
        capture("complete")
        compose.runOnIdle { availability = OfflineImageAvailability(null, 0, 0, true) }
        compose.onNodeWithText("Disponibilidade das imagens não verificada").assertIsDisplayed()
        compose.runOnIdle { availability = OfflineImageAvailability(0, 0, 0, false) }
        compose.onNodeWithTag("offline-media-indicator").assertDoesNotExist()
    }
}
