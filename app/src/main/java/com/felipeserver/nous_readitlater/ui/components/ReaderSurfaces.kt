package com.felipeserver.nous_readitlater.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.ui.theme.ReaderColors

@Composable
internal fun ReaderCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    ReaderGlassLayer(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        enabledByDefault = false,
        fallbackColor = ReaderColors.Surface,
    ) { optical ->
        Surface(
            color = if (optical) Color.Transparent else ReaderColors.Surface,
            contentColor = ReaderColors.Ink,
            shape = shape,
            border = BorderStroke(1.dp, ReaderColors.Border),
            content = content,
        )
    }
}

@Composable
internal fun ReaderDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shape = shape,
        shadowElevation = 0.dp,
        content = {
            ReaderGlassLayer(
                modifier = Modifier.border(1.dp, ReaderColors.Border, shape),
                shape = shape,
                enabledByDefault = true,
                fallbackColor = if (LocalReduceTransparency.current) ReaderColors.Surface else ReaderColors.Muted.copy(alpha = .96f),
            ) {
                Column {
                    CompositionLocalProvider(LocalContentColor provides ReaderColors.Ink) { content() }
                }
            }
        },
    )
}

@Composable
internal fun ReaderOptionSurface(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val fallback = if (selected) ReaderColors.OliveSoft else ReaderColors.Canvas
    ReaderGlassLayer(modifier, shape, enabledByDefault = false, fallbackColor = fallback) { optical ->
        Surface(
            onClick = onClick,
            modifier = Modifier.semantics { this.selected = selected },
            shape = shape,
            color = if (optical) Color.Transparent else fallback,
            contentColor = ReaderColors.Ink,
            border = BorderStroke(
                if (selected && !compact) 1.25.dp else 1.dp,
                if (selected) ReaderColors.Olive else ReaderColors.Border,
            ),
            content = { content() },
        )
    }
}

@Composable
internal fun ReaderPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = ButtonDefaults.shape
    ReaderGlassLayer(
        modifier = modifier,
        shape = shape,
        glass = ReaderGlassOverride(enabled = false),
        fallbackColor = Color.Transparent,
    ) { optical ->
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (optical) Color.Transparent else ReaderColors.Olive,
                contentColor = if (optical) ReaderColors.Ink else MaterialTheme.colorScheme.onPrimary,
            ),
            border = if (optical) BorderStroke(1.dp, ReaderColors.Border) else null,
            content = content,
        )
    }
}
