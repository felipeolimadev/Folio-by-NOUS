package com.felipeserver.nous_readitlater.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.*
import com.github.takahirom.roborazzi.*
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.parseMarkdown
import org.intellij.markdown.MarkdownElementTypes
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
class StructuredArticlePreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun light() = exercise(false, "light")
    @Test fun dark() = exercise(true, "dark")

    private fun exercise(dark: Boolean, theme: String) {
        val source = """
            # Guia de leitura
            Por Ana

            | Campo | Valor |
            | --- | --- |
            | Amostra | 42 |
            | Estado | Pronto |
            | Observação | Texto longo que precisa de várias linhas. |

            ## Exemplo

            ~~~kotlin
            val sample = 42
            println(sample)
            ~~~

            - Preserve a estrutura.
            - Leia com atenção.
        """.trimIndent()
        val clean = stripRedundantArticleLead(source, "Guia de leitura", "Ana")
        val state = parseMarkdown(clean) as State.Success
        assertTrue(state.node.children.any { it.type == MarkdownElementTypes.CODE_FENCE })
        // The table must be parsed as a structure, not as a plain paragraph.
        assertTrue(state.node.children.any { it.type.toString().contains("TABLE", ignoreCase = true) })
        compose.setContent {
            FolioTheme(darkTheme = dark, reduceTransparency = true, reduceMotion = true) {
                Box(Modifier.fillMaxSize().background(FolioPalette.Canvas).testTag("structured-reader")) {
                    MarkdownArticle(clean, MarkdownRenderer.MIKEPENZ, Modifier.fillMaxSize().padding(20.dp),
                        document = ReaderDocument(state, null), managedDocument = true)
                }
            }
        }
        // Save diagnostics even if the visual assertions fail. A parsed
        // table alone does not prove that every cell can be read on screen.
        val file = File("build/outputs/roborazzi/previews/reader-structured-$theme.png").absoluteFile
        requireNotNull(file.parentFile).mkdirs()
        compose.onNodeWithTag("structured-reader").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        compose.onRoot(useUnmergedTree = true).printToLog("StructuredReader-$theme")
        compose.onNodeWithText("Amostra", substring = true, useUnmergedTree = true).assertIsDisplayed()
        // GFM cell tokens may include the spaces next to the pipe.
        // Match the entire normalized cell, not a substring of code.
        fun cell(value: String) = compose.onNode(SemanticsMatcher("cell with trimmed text: $value") { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.trim() == value } == true
        }, useUnmergedTree = true)
        cell("42").assertIsDisplayed()
        val longCell = cell("Texto longo que precisa de várias linhas.")
        longCell.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        longCell.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> action(layouts) }
        assertTrue("Long table text must wrap and remain readable", layouts.any { it.lineCount > 1 && !it.hasVisualOverflow })
        compose.onNodeWithText("val sample = 42", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }
}
