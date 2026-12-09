# Migração do vidro para Haze

A partir do Haze 2.2.0, o app pode usar `haze-glass` para refração, desfoque de fundo, iluminação e dispersão cromática. O Haze desenha o material. O layout, a navegação, a acessibilidade e a identidade visual continuam no app.

| Responsabilidade anterior | Substituição |
| --- | --- |
| `NousGlassHost`, `NousGlassSurface`, Glasmio no leitor | `ReaderGlassHost` grava o conteúdo com `hazeSource`. O material em `ReaderGlass.kt` aplica `hazeGlass` nas superfícies da Biblioteca e do leitor. |
| `NousFloatingNavigationBar` e `NousToolbarActionGroup` | Componentes Compose locais preservam abas, modo compacto, busca, foco, ações e insets. As superfícies usam o material compartilhado. |
| `NousCard`, `NousOptionSurface`, `NousDropdownMenu`, `NousPrimaryButton` | Componentes Material 3 locais, com as cores, formas, seleção e contraste do app. |
| `NousTheme`, `NousColors` e preferências de acessibilidade | Tema e paleta local do app. Os ajustes anteriores continuam sendo lidos pelas mesmas chaves e alimentam o vidro Haze. |
| Módulo Gradle apontando para um repositório irmão | Artefatos `dev.chrisbanes.haze:haze` e `dev.chrisbanes.haze:haze-glass` do Maven Central. |

## Implementação e validação

1. Recolocar os elementos de interface e seus tokens sob controle do app. Retirar o vínculo Gradle com o checkout irmão.
2. Capturar o fundo uma vez, aplicar o material às superfícies ópticas e ligar o controle de refração, o desfoque e a redução de transparência. Áreas sem fonte ativa usam os tokens do tema. O renderer Haze escolhe o fallback quando a plataforma não consegue refratar.
3. Compilar a partir de um checkout do app sem NOUS-Components. Conferir Biblioteca, busca e leitor, inclusive os controles que ocultam e reaparecem com a rolagem, em um Android que suporte o efeito.

Referências primárias: [Haze 2.2.0](https://github.com/chrisbanes/haze/releases/tag/2.2.0) e [guia do efeito Glass](https://github.com/chrisbanes/haze/blob/2.2.0/docs/effects/glass/index.md).
