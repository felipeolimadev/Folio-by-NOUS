package com.felipeserver.nous_readitlater

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.data.CaptureQueueSummary
import com.nous.designsystem.ui.glass.*
import com.nous.designsystem.ui.theme.FrauncesDisplay

internal fun CaptureQueueSummary.isPendingCapture() = state !in setOf("saved", "cancelled")

private fun CaptureQueueSummary.statusLabel() = when (state) {
    "queued" -> "Na fila"
    "processing" -> "Preparando"
    "downloading" -> "Baixando conteúdo"
    "extracting" -> "Extraindo artigo"
    "saving" -> "Salvando artigo"
    "failed" -> "Precisa de atenção"
    "saved" -> "Salvo na biblioteca"
    "cancelled" -> "Cancelado"
    else -> "Estado desconhecido"
}

@Composable
internal fun CaptureQueueEntryPoint(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(FolioPalette.OliveSoft)
        .clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag("capture-queue-entry"), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Fila de captura", style = MaterialTheme.typography.titleSmall.copy(fontFamily = FrauncesDisplay), color = FolioPalette.Ink)
            Text(if (count == 1) "1 captura pendente" else "$count capturas pendentes",
                style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
        }
        Text("Ver fila", style = MaterialTheme.typography.labelMedium, color = FolioPalette.Olive)
    }
}

@Composable
internal fun CaptureQueueSheet(rows: List<CaptureQueueSummary>, availableIds: Set<String>,
    onDismiss: () -> Unit, onRetry: (String) -> Unit, onCancel: (String) -> Unit, onOpen: (String) -> Unit, onClearHistory: (Long) -> Unit = {}) {
    var showHistory by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf<CaptureQueueSummary?>(null) }
    var clearBefore by remember { mutableStateOf<Long?>(null) }
    val pending = rows.filter { it.isPendingCapture() }
    val history = rows.filterNot { it.isPendingCapture() }
    val visible = if (showHistory) history else pending
    GlassSheet(onDismiss = onDismiss, title = "Fila de captura",
        subtitle = "Os links registrados são processados quando possível.") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FolioChoice(!showHistory, { showHistory = false }, Modifier.weight(1f)) {
                    Text("Pendentes · ${pending.size}", color = FolioPalette.Ink)
                }
                FolioChoice(showHistory, { showHistory = true }, Modifier.weight(1f)) {
                    Text("Histórico", color = FolioPalette.Ink)
                }
            }
            if (showHistory && history.isNotEmpty()) GlassTextAction("Limpar histórico", { clearBefore = history.maxOf { it.updatedAt } }, accent = FolioPalette.Clay)
            if (visible.isEmpty()) {
                Text(if (showHistory) "Nenhuma captura registrada" else "Tudo em dia",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FrauncesDisplay), color = FolioPalette.Ink)
                Text(if (showHistory) "Os próximos compartilhamentos aparecerão aqui." else "Não há capturas aguardando processamento.",
                    style = MaterialTheme.typography.bodyMedium, color = FolioPalette.Secondary)
            } else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp).testTag("capture-queue-list"),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible, key = { it.id }) { item ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(FolioPalette.Surface).border(1.dp, FolioPalette.Border, RoundedCornerShape(18.dp))
                        .padding(14.dp).testTag("capture-queue-${item.id}"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.statusLabel(), style = MaterialTheme.typography.labelMedium,
                            color = if (item.state == "failed") FolioPalette.Clay else FolioPalette.Olive)
                        Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FrauncesDisplay),
                            color = FolioPalette.Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        item.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary) }
                        if (item.state == "queued" && item.error == null)
                            Text("Aguardando conexão ou processamento.", style = MaterialTheme.typography.bodySmall, color = FolioPalette.Secondary)
                        if (item.state == "failed") {
                            FolioPrimaryAction({ onRetry(item.id) }, Modifier.fillMaxWidth()) { Text("Tentar novamente") }
                        }
                        if (item.isPendingCapture()) GlassTextAction("Cancelar captura", { confirmCancel = item }, accent = FolioPalette.Clay)
                        if (item.state == "saved" && item.articleId != null && item.articleId in availableIds) {
                            FolioPrimaryAction({ item.articleId?.let(onOpen) }, Modifier.fillMaxWidth()) { Text("Abrir artigo") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    clearBefore?.let { cutoff ->
        GlassDialog(onDismiss = { clearBefore = null }, title = "Limpar histórico?",
            confirm = "Limpar", onConfirm = { onClearHistory(cutoff); clearBefore = null }, dismiss = "Manter",
            accent = FolioPalette.Clay, confirmInk = MaterialTheme.colorScheme.onPrimary) {
            Text("Remove apenas os registros de capturas concluídas ou canceladas. Seus artigos e capturas pendentes serão preservados.", color = FolioPalette.Ink)
        }
    }
    confirmCancel?.let { item ->
        GlassDialog(onDismiss = { confirmCancel = null }, title = "Cancelar captura?",
            confirm = "Sim, cancelar", onConfirm = { onCancel(item.id); confirmCancel = null }, dismiss = "Manter",
            accent = FolioPalette.Clay, confirmInk = MaterialTheme.colorScheme.onPrimary) {
            Text("O processamento será interrompido. Artigos já salvos não serão removidos.", color = FolioPalette.Ink)
        }
    }
}
