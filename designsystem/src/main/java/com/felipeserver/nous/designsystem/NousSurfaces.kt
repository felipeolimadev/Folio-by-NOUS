package com.felipeserver.nous.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Uses an opaque menu background when the host enables reduced transparency. */
val LocalReduceTransparency = staticCompositionLocalOf { false }

@Composable
fun NousDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val container = if (LocalReduceTransparency.current) {
        NousColors.GlassVeilDense.copy(alpha = 1f)
    } else {
        NousColors.GlassVeil.copy(alpha = 0.92f)
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = container,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NousColors.GlassHighlightTop.copy(alpha = 0.72f)),
        shadowElevation = 6.dp,
        content = content,
    )
}

@Composable
fun NousOptionSurface(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = RoundedCornerShape(if (compact) 10.dp else 12.dp),
        color = if (selected) NousColors.OliveSoft else NousColors.Canvas,
        border = BorderStroke(
            width = if (selected && !compact) 1.25.dp else 1.dp,
            color = if (selected) NousColors.Olive else NousColors.Border,
        ),
        content = content,
    )
}

@Composable
fun NousCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NousColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NousColors.Border),
        content = content,
    )
}
