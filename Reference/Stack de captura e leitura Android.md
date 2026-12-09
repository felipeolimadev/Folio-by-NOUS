# Stack de captura e leitura Android

## Stack e defaults atuais

- Engine padrão: Klead `1.0.2`, que extrai e entrega Markdown.
- Engine alternativa: Readability4K `0.3.2` seguido por Xberg Android `3.10.6`.
- Renderizador Markdown padrão: Enriched Compose `0.3.0`.
- Renderizador alternativo: Compose Multiplatform Markdown Renderer da MikePenz `0.45.0`.
- O HTML recebido do link continua salvo localmente para permitir reprocessamento offline. O texto compartilhado é salvo diretamente como Markdown.

As duas engines e os dois renderizadores ficam disponíveis no menu de três pontos da tela do artigo. A engine pode ser reprocessada a partir do mesmo snapshot HTML, e seu resultado pode ser definido como o Markdown principal.

## Notas da comparação

- **Klead `1.0.2`**: parser/conversor que entrega Markdown. Na comparação do artigo salvo do Tecnoblog, deixou trechos de biografia e artigos populares; no fixture com página sem artigo, ainda retornou texto de cookie banner. Preservou a identificação de linguagem em blocos de código no fixture rico.
- **Compose Multiplatform Markdown Renderer da MikePenz `0.45.0`**: segue disponível como alternativa para comparar a renderização do mesmo Markdown.

A comparação automatizada local cobriu um fixture rico, um artigo curto, HTML malformado e uma página sem conteúdo editorial. Ambos os parsers mantiveram as estruturas principais no fixture rico e curto; ambos também aceitaram conteúdo de shell como resultado em página sem artigo. Para o artigo real salvo, Readability4K + Xberg produziu menos conteúdo periférico. Essa amostra é insuficiente para afirmar superioridade em todos os sites.

## Como retomar uma alternativa

As versões, resultados e implementação anteriores podem ser consultados no histórico Git. Para reintroduzir uma opção, primeiro recupere a dependência e a implementação correspondentes, depois valide com uma coleção maior de páginas reais e fixtures, incluindo páginas sem artigo e blocos de código.

Ao abrir artigos antigos sem resultado Klead, o artigo mantém o processador principal já salvo até que Klead seja processado e escolhido. Não remova `ProcessorId.KLEAD` sem uma migração que trate as linhas antigas de `processing_results`.
