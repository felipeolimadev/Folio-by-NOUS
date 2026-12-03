package com.felipeserver.nous_readitlater.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.felipeserver.nous.designsystem.NousTheme

@Composable
fun NOUSReadItLaterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    NousTheme(darkTheme = darkTheme, content = content)
}

@androidx.compose.ui.tooling.preview.Preview(name = "NOUS theme", showBackground = true)
@Composable
private fun NOUSThemePreview() {
    NOUSReadItLaterTheme {
        androidx.compose.material3.Surface {
            androidx.compose.material3.Text("NOUS · Ler depois")
        }
    }
}
