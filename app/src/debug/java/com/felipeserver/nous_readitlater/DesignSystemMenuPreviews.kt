package com.felipeserver.nous_readitlater

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.felipeserver.nous.designsystem.components.NousDropdownMenu
import com.felipeserver.nous.designsystem.foundation.NousColors
import com.felipeserver.nous.designsystem.foundation.NousSpacing
import com.felipeserver.nous.designsystem.foundation.NousTheme
import com.felipeserver.nous.designsystem.materials.NousGlassHost
import com.felipeserver.nous.designsystem.materials.NousGlassStyle

@Preview(name = "Menu aberto, vidro", widthDp = 320, heightDp = 200)
@Composable
private fun NousExpandedGlassMenuPreview() {
    ExpandedMenuPreview(darkTheme = false, reduceTransparency = false)
}

@Preview(
    name = "Menu aberto, opaco",
    widthDp = 320,
    heightDp = 200,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun NousExpandedOpaqueMenuPreview() {
    ExpandedMenuPreview(darkTheme = true, reduceTransparency = true)
}

@Composable
private fun ExpandedMenuPreview(darkTheme: Boolean, reduceTransparency: Boolean) {
    NousTheme(
        darkTheme = darkTheme,
        reduceTransparency = reduceTransparency,
        reduceMotion = false,
        glass = NousGlassStyle(),
    ) {
        NousGlassHost(
            modifier = Modifier.fillMaxSize(),
            background = {
                Box(Modifier.fillMaxSize().background(NousColors.Canvas))
            },
            content = {
                Box(Modifier.fillMaxSize().padding(NousSpacing.xl)) {
                    NousDropdownMenu(expanded = true, onDismissRequest = {}) {
                        DropdownMenuItem(text = { Text("Mais recentes") }, onClick = {})
                        DropdownMenuItem(text = { Text("Mais antigos") }, onClick = {})
                    }
                }
            },
        )
    }
}
