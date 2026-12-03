package com.felipeserver.nous_readitlater

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import com.felipeserver.nous.designsystem.NousColors as ReaderColors

@Composable
internal fun ReaderGlassAction(
    label: String,
    active: Boolean = false,
    useRealGlass: Boolean = false,
    refractionPercent: Int = 25,
    readabilityPercent: Int = 80,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .focusable()
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        FloatingGlassContainer(
            useGlasmio = useRealGlass && refractionPercent > 0,
            darkTheme = isSystemInDarkTheme(),
            refractionPercent = refractionPercent,
            readabilityPercent = readabilityPercent,
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            border = BorderStroke(1.5.dp, if (active) ReaderColors.Olive else Color.Transparent),
            level = if (useRealGlass) GlassLevel.Real else GlassLevel.Translucent,
        ) {
            Box(
                Modifier.size(40.dp)
                    .then(if (focused) Modifier.border(2.dp, ReaderColors.Olive, CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) { content() }
        }
    }
}
