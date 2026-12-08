package com.felipeserver.nous_readitlater

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.ui.components.LocalReduceTransparency
import com.felipeserver.nous_readitlater.ui.components.ReaderDropdownMenu
import com.felipeserver.nous_readitlater.ui.theme.NOUSReadItLaterTheme
import com.felipeserver.nous_readitlater.ui.theme.ReaderColors

@Preview(name = "Menu aberto · vidro", widthDp = 320, heightDp = 200)
@Composable
private fun NousExpandedGlassMenuPreview() {
    ExpandedMenuPreview(reduceTransparency = false)
}

@Preview(
    name = "Menu aberto · opaco",
    widthDp = 320,
    heightDp = 200,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun NousExpandedOpaqueMenuPreview() {
    ExpandedMenuPreview(reduceTransparency = true)
}

@Composable
private fun ExpandedMenuPreview(reduceTransparency: Boolean) {
    NOUSReadItLaterTheme {
        CompositionLocalProvider(LocalReduceTransparency provides reduceTransparency) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(ReaderColors.Canvas)
                    .padding(24.dp),
            ) {
                ReaderDropdownMenu(expanded = true, onDismissRequest = {}) {
                    DropdownMenuItem(text = { Text("Mais recentes") }, onClick = {})
                    DropdownMenuItem(text = { Text("Mais antigos") }, onClick = {})
                }
            }
        }
    }
}
