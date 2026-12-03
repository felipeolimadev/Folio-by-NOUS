# Design system do NOUS

Inclua `include(":designsystem")` no `settings.gradle.kts` do projeto consumidor e
`implementation(project(":designsystem"))` nas dependências do módulo Android
com Compose. O módulo usa o catálogo de versões deste repositório, `compileSdk = 37`
e `minSdk = 29`.

`NousTheme` aplica a paleta e a tipografia do NOUS. O padrão acompanha o tema
do sistema. Passe `darkTheme` para controlá-lo pelo aplicativo. Forneça
`LocalReduceTransparency` com a preferência do aplicativo. O valor padrão é
`false` e o valor `true` torna o fundo do menu opaco. `NousColors` expõe as cores
da paleta ativa para conteúdo que precise delas.

O consumidor controla a expansão do menu, a seleção, os rótulos, os cliques e
o conteúdo dos slots. Defina as alturas e o espaçamento interno nos
chamadores, conforme a tela.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.felipeserver.nous.designsystem.LocalReduceTransparency
import com.felipeserver.nous.designsystem.NousCard
import com.felipeserver.nous.designsystem.NousDropdownMenu
import com.felipeserver.nous.designsystem.NousOptionSurface
import com.felipeserver.nous.designsystem.NousPrimaryButton
import com.felipeserver.nous.designsystem.NousTheme

@Composable
fun SortSettings(reduceTransparency: Boolean, onSave: (Boolean) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var newestFirst by rememberSaveable { mutableStateOf(true) }

    NousTheme {
        CompositionLocalProvider(LocalReduceTransparency provides reduceTransparency) {
            NousCard {
                Column(Modifier.padding(16.dp)) {
                    Box {
                        NousOptionSurface(
                            selected = newestFirst,
                            onClick = { expanded = true },
                            compact = true,
                        ) {
                            Text(
                                text = if (newestFirst) "Mais recentes" else "Mais antigos",
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        NousDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Mais recentes") },
                                onClick = {
                                    newestFirst = true
                                    expanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Mais antigos") },
                                onClick = {
                                    newestFirst = false
                                    expanded = false
                                },
                            )
                        }
                    }
                    NousPrimaryButton(onClick = { onSave(newestFirst) }, enabled = !expanded) {
                        Text("Salvar")
                    }
                }
            }
        }
    }
}
```
