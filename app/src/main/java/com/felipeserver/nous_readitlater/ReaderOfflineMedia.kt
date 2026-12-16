package com.felipeserver.nous_readitlater

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.sync.OfflineImageAvailability

/** Editorial metadata rather than a floating overlay. */
@Composable
internal fun OfflineMediaIndicator(
    availability: OfflineImageAvailability,
    active: Boolean,
    message: String? = null,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = availability.total
    if (total == 0) return
    val complete = availability.allPersisted
    val description = when {
        total == null -> "Disponibilidade das imagens não verificada"
        complete -> if (total == 1) "1 imagem guardada offline" else "$total imagens guardadas offline"
        else -> availability.persisted.toString() + " de $total imagens guardadas offline"
    }
    Column(modifier.fillMaxWidth().testTag("offline-media-indicator").padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (complete) Icons.Outlined.CheckCircle else Icons.Outlined.CloudDownload,
                contentDescription = null, modifier = Modifier.size(18.dp),
                tint = if (complete) FolioPalette.Olive else FolioPalette.Secondary)
            Text(description, style = MaterialTheme.typography.labelMedium,
                color = if (complete) FolioPalette.Olive else FolioPalette.Secondary,
                modifier = Modifier.weight(1f))
        }
        if (active) {
            Text("Recuperação em andamento ou aguardando conexão.", color = FolioPalette.Secondary,
                style = MaterialTheme.typography.bodySmall)
        } else if (availability.retryableMissing > 0) {
            FolioSecondaryAction(onClick = onRetry, modifier = Modifier.fillMaxWidth().testTag("offline-media-retry")) {
                Text("Recuperar imagens", color = FolioPalette.Ink, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (!active && !complete) message?.let {
            Text(it, color = FolioPalette.Secondary, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun OfflineMediaIndicatorPreview() {
    FolioTheme(darkTheme = false, reduceTransparency = true, reduceMotion = true) {
        FolioScene(modifier = Modifier.fillMaxSize(), background = {
            Column(Modifier.padding(24.dp)) {
                OfflineMediaIndicator(OfflineImageAvailability(5, 3, 2, true), false, onRetry = {})
            }
        }, content = {})
    }
}
