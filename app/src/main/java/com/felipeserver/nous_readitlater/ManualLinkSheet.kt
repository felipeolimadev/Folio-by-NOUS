package com.felipeserver.nous_readitlater

import com.felipeserver.nous_readitlater.*
import com.nous.designsystem.ui.glass.*
import com.nous.designsystem.ui.theme.clear
import com.nous.designsystem.ui.theme.Candy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.data.CaptureQueue
import com.felipeserver.nous_readitlater.data.parseCaptureLinks
import com.felipeserver.nous_readitlater.data.MAX_CAPTURE_BATCH
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.net.URI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManualLinkSheet(queue: CaptureQueue, onDismiss: () -> Unit, onSaved: () -> Unit, onQueue: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var requestId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val batch = remember(input) { parseCaptureLinks(input) }
    val validationError = batch.error
    ManualLinkSheetSurface(
        onDismissRequest = { if (!saving) onDismiss() },
        input = input,
        onInputChange = { input = it; requestId = UUID.randomUUID().toString(); error = null },
        error = error ?: if (input.isNotBlank()) validationError else null,
        saving = saving,
        onPaste = { clipboard.getText()?.text?.let { input = it; requestId = UUID.randomUUID().toString(); error = null } },
        onQueue = onQueue,
        onSave = {
            val link = input.trim()
            val validationMessage = parseCaptureLinks(link).error
            if (validationMessage != null) { error = validationMessage; return@ManualLinkSheetSurface }
            if (!saving) {
                focus.clearFocus(); saving = true; error = null
                scope.launch {
                    try { queue.enqueueLinks(link, requestId); onSaved() }
                    catch (cancel: CancellationException) { throw cancel }
                    catch (failure: Exception) { error = failure.message?.takeIf(String::isNotBlank) ?: "Não foi possível salvar. Tente novamente." }
                    finally { saving = false }
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualLinkSheetSurface(
    onDismissRequest: () -> Unit,
    input: String,
    onInputChange: (String) -> Unit,
    error: String?,
    saving: Boolean,
    onPaste: () -> Unit,
    onSave: () -> Unit,
    onQueue: () -> Unit,
) {
    val focus = LocalFocusManager.current
    GlassSheet(onDismiss = onDismissRequest, dismissible = !saving) {
        ManualLinkSheetContent(input, onInputChange, error, saving, onPaste, onSave, onQueue)
    }
}

@Composable
internal fun ManualLinkSheetContent(
    input: String,
    onInputChange: (String) -> Unit,
    error: String?,
    saving: Boolean,
    onPaste: () -> Unit,
    onSave: () -> Unit,
    onQueue: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val batch = remember(input) { parseCaptureLinks(input) }
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Adicionar links", style = MaterialTheme.typography.headlineSmall, color = FolioPalette.Ink)
        Text("Links", style = MaterialTheme.typography.labelMedium, color = FolioPalette.Secondary)
        Text("Cole até $MAX_CAPTURE_BATCH URLs, uma por linha. Links repetidos serão agrupados.", style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
        GlassTextField(value = input, onValueChange = onInputChange,
            placeholder = "https://exemplo.com/artigo", modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp).testTag("manual-capture-links"),
            singleLine = false,
            enabled = !saving, error = error != null, accent = FolioPalette.Olive, errorColor = FolioPalette.Clay,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Default),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
        if (batch.error == null && batch.urls.size > 1) Text("${batch.urls.size} links válidos", style = MaterialTheme.typography.labelMedium, color = FolioPalette.Olive)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val stacked = maxWidth < 320.dp || fontScale >= 1.5f
            val label = if (batch.urls.size > 1) "Adicionar ${batch.urls.size} à fila" else "Adicionar à fila"
            val enabled = batch.error == null && !saving
            val submit: @Composable (Modifier) -> Unit = { actionModifier ->
                if (stacked && enabled) {
                    GlassPill(onClick = onSave, modifier = actionModifier.testTag("manual-capture-submit"),
                        tint = FolioPalette.Olive, height = (48f + 16f * (fontScale.coerceAtLeast(1f) - 1f)).dp,
                        horizontalPadding = 12.dp, label = label) {
                        Text(label, color = MaterialTheme.colorScheme.onPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                } else FolioPrimaryAction(onClick = onSave,
                    modifier = actionModifier.heightIn(min = 48.dp).testTag("manual-capture-submit"), enabled = enabled) {
                    if (saving) GlassLoader(size = 28.dp, color = FolioPalette.Olive, label = "Registrando")
                    else Text(label, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            if (stacked) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                submit(Modifier.fillMaxWidth())
                GlassTextAction("Colar link", onPaste, enabled = !saving, accent = FolioPalette.Olive)
            } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassTextAction("Colar link", onPaste, enabled = !saving, accent = FolioPalette.Olive)
                submit(Modifier.weight(1f))
            }
        }
        GlassTextAction("Ver fila de captura", onQueue, enabled = !saving, accent = FolioPalette.Olive)
    }
}

@Preview(name = "Manual link · claro", showBackground = true)
@Composable
private fun ManualLinkSheetLightPreview() {
    FolioTheme(darkTheme = false) {
        Surface(color = FolioPalette.Surface, modifier = Modifier.width(390.dp)) {
            ManualLinkSheetContent("https://exemplo.com/artigo", {}, null, false, {}, {})
        }
    }
}

@Preview(name = "Manual link · escuro", showBackground = true)
@Composable
private fun ManualLinkSheetDarkPreview() {
    FolioTheme(darkTheme = true) {
        Surface(color = FolioPalette.Surface, modifier = Modifier.width(390.dp)) {
            ManualLinkSheetContent("https://exemplo.com/artigo", {}, "Falha temporária. Tente novamente.", false, {}, {})
        }
    }
}
