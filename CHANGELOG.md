# Changelog

Registro contínuo de alterações. Entradas novas devem indicar a branch exata e possuir ID único.

<!-- NOUS-CHANGELOG-ENTRIES -->
- [hybrid-changelog-v1] [main] **Melhorias:** O histórico de mudanças combina notas registradas pelos agentes e commits não documentados, organizado por categoria na release e no Updates.
- [manual-consumer-sync-v1] [main] **Melhorias:** A publicação do Design System não dispara mais builds nem atualiza automaticamente a dependência; compilações automáticas ficam restritas a alterações relevantes do aplicativo.

- [folio-main-ds-policy-001] [main] **Melhorias:** Atualiza as instruções do consumidor para usar a main oficial do NOUS Design System e versões Maven imutáveis, preservando pins legados até migração deliberada e bloqueando builds cruzados automáticos.
- [folio-artefact-001] [experiment/artefact-foundation] **Design:** Migração experimental dos componentes NOUS antigos para a fundação Artefact: novo tema, motor óptico Backdrop, menus ancorados, controles, sliders, cards e barras de vidro. Dependência Maven experimental fixa e build separado, preservando identidade e assinatura do Folio.
- [folio-artefact-002] [experiment/artefact-foundation] **Correções:** Fallback opaco composto com a cor pública do novo tema, sem depender de API interna da biblioteca.
- [folio-artefact-003] [experiment/artefact-foundation] **Correções:** Preservado o escopo BoxScope nas camadas do GlassStage, permitindo alinhamento da barra flutuante na prévia.
- [folio-artefact-004] [experiment/artefact-foundation] **Correções:** Removida a resolução automática Foojay na branch experimental; o workflow instala o JDK 25 exigido pela configuração do daemon Gradle.
- [folio-artefact-005] [experiment/artefact-foundation] **Design:** Restaurada a paleta original do Folio, clara e escura, com os valores exatos da dependência anterior. Fundo neutro original, cores semânticas e vidro adaptados ao tema editorial oliva, mantendo Backdrop, refração e animações Artefact.
- [folio-artefact-006] [experiment/artefact-foundation] **Design:** Substituídas barras, abas, busca, filtros, cards, sheets, diálogos, campos de texto, controles tipográficos e ações de onboarding/sincronização pelos componentes nativos Artefact, preservando a paleta Folio e as rotinas do aplicativo. Dependência experimental atualizada para 0.1.0-artefact.2.
- [folio-artefact-007] [experiment/artefact-foundation] **Melhorias:** Publicação automática de cada APK experimental compilado e com assinatura verificada no GitHub Releases, em pré-release única vinculada ao commit, preservando a versão principal.
- [folio-artefact-008] [experiment/artefact-foundation] **Design:** Barra superior, filtro e ordenação passam a compartilhar o token de raio de 18 dp dos cards, aplicado diretamente ao motor de vidro da biblioteca 0.1.0-artefact.3. Dock inferior preservado.
- [folio-artefact-009] [experiment/artefact-foundation] **Design:** Configuração do material oliva para menus, diálogos e sheets, com 82% de opacidade, desfoque de 24 dp, bordas suaves, raio compartilhado de 18 dp e destaque semântico das seleções. Alterações locais sem build, conforme solicitado.
- [folio-artefact-010] [experiment/artefact-foundation] **Correções:** Campos das buscas transparentes dentro da própria barra de vidro. Restaurado o download automático dos cinco artigos iniciais independentemente da configuração OAuth, com progresso persistente, novas tentativas de falhas e proteção contra duplicatas e recriação de artigos excluídos. Teste de regressão adicionado; sem build.
- [folio-artefact-011] [experiment/artefact-foundation] **Melhorias:** Fixada a versão experimental 0.1.0-artefact.4 para validar e distribuir as correções acumuladas de materiais, busca e artigos iniciais.
- [folio-artefact-012] [experiment/artefact-foundation] **Design:** Curvatura relativa de 16% compartilhada por cards e controles superiores; seleção do dock com vidro translúcido, lente em repouso e desfoque maior. Refração fixada em 100% e legibilidade em 12%, removidos os controles manuais de vidro e preservada a redução de transparência. Reflexo de borda suave (25%), contorno adaptativo desativado.
- [folio-artefact-013] [experiment/artefact-foundation] **Design:** Seletor de quatro contornos em Ajustes, com prévias nativas, escolha persistente e aplicação nos materiais do Folio. Mantidos os valores fixos de vidro e a opção de reduzir transparência. Dependência experimental 0.1.0-artefact.6.
- [folio-artefact-014] [experiment/artefact-foundation] **Design:** Escala de cantos por categoria: filtros 12 dp, barra superior 16 dp, cards e menus 20 dp, diálogos e sheets 24 dp. Squircle nos diálogos de geometria estável, preservados cantos circulares em superfícies móveis e cápsula/círculo da navegação e busca. Biblioteca 0.1.0-artefact.7.
- [folio-artefact-015] [experiment/artefact-foundation] **Correções:** Ajustes agora é destino independente, sem dock da biblioteca, com cabeçalho fixo e voltar explícito para a origem. Troca de tema recria as camadas ópticas de Ajustes, preserva o scroll e usa superfícies editoriais opacas com reflexo configurável para evitar a mistura temporária de paletas.
- [folio-artefact-016] [experiment/artefact-foundation] **Desempenho:** Habilitada gravação de cache de tarefas Gradle nas builds manuais confiáveis da branch, removida atualização forçada de dependências imutáveis e ajustados heap e paralelismo à memória/CPU do runner. Verificação remota do pin, assinatura e publicação preservadas; ganho ainda não medido.
- [folio-artefact-017] [experiment/artefact-foundation] **Desempenho:** Adicionado perfil manual probe para testar reutilização estrita de Configuration Cache em duas invocações autenticadas no mesmo runner, com criptografia obrigatória, cache remoto somente leitura e sem publicar APK de diagnóstico.
- [folio-artefact-018] [experiment/artefact-foundation] **Desempenho:** Integrado motor adaptativo NOUS 0.1.0-artefact.8 à rolagem, navegação e leitura, com pré-aquecimento de shaders e seletor persistente Qualidade/Adaptativo/Desempenho. Adaptativo padrão; ganho físico ainda não medido.
- [folio-artefact-019] [experiment/artefact-foundation] **Design:** Dock compacta e expande continuamente em 280 ms, com altura, ícones e rótulos sincronizados e histerese na rolagem. Removido card Continuar leitura e seu overlay; o artigo volta à lista normal sem perder progresso salvo. Biblioteca 0.1.0-artefact.9.
- [folio-artefact-020] [experiment/artefact-foundation] **Design:** Tipografia unificada em Outfit para interface e leitura moderna, Fraunces para marca e leitura editorial (variantes ópticas de texto e display). Pesos da marca 500, cards 600 e título do leitor 700; tamanho e espaçamento de leitura preservados. Código mantém fonte monoespaçada. Biblioteca 0.1.0-artefact.10.
- [folio-artefact-021] [experiment/artefact-foundation] **Novidades:** Dock do leitor expansível por toque, recolhido por padrão e durante rolagem; ações de narração TTS, índice com leitura de seções, notas locais e compartilhamento. Seleção nativa preservada; grifos ancorados, tradução e sincronização de notas ainda pendentes.
- [folio-artefact-022] [experiment/artefact-foundation] **Motion:** dock do leitor usa GlassMotion.shape/shapeBack e Fluid.rise/dismiss/fade; respeita redução de movimento e limita raio/rotação ao intervalo válido. Corrigido escape Kotlin inválido no texto TTS. Menu contextual customizado fora do escopo por decisão do proprietário.

- [folio-fast-feedback-001] [experiment/artefact-foundation] **Desempenho:** Separada a validação Kotlin/JVM da entrega APK, com cache Gradle, Robolectric/Roborazzi e teste visual e interativo do seletor de desempenho; assinatura permanece obrigatória para distribuição.

- [folio-visual-artifacts-001] [experiment/artefact-foundation] **Melhorias:** Entrega obrigatória de previews reais como arquivos anexados à conversa para facilitar a inspeção no celular.

- [folio-visual-html-001] [experiment/artefact-foundation] **Melhorias:** Padronizada a entrega de previews em um único HTML autocontido, sem PDF ou ZIP.

- [folio-action-bar-jvm-001] [experiment/artefact-foundation] **Melhorias:** Testes JVM da barra superior e dock de leitura, com captura clara/escura e interação de leitura, tipografia, narração e painéis.

- [folio-action-bar-jvm-002] [experiment/artefact-foundation] **Correções:** Filtro Gradle --tests reconhecido pelo guard de assinatura; bootstrap visual exige revisão antes de aprovação do CI.

- [folio-action-bar-jvm-003] [experiment/artefact-foundation] **Melhorias:** Seis referências visuais reais da Action Bar aprovadas pelo proprietário e versionadas; CI volta à verificação estrita sem gravação automática.

- [folio-reader-resume-001] [experiment/artefact-foundation] **Correções:** Progresso máximo monotônico local e na aplicação de sync, posição de leitura independente persistida por artigo e reabertura do leitor ativo; SVG inline decorativo removido da apresentação sem alterar Markdown original. Testes de regressão adicionados.

- [folio-perf-reader-001] [experiment/artefact-foundation] **Desempenho:** Progresso exato isolado do escopo global de composição; dock observa apenas porcentagem inteira, persistência de posição limitada durante rolagem com flush final, estilo Markdown e handler reutilizados; redução de movimento respeitada no progresso. Validação integrada pendente.

- [folio-perf-reader-002] [experiment/artefact-foundation] **Desempenho:** Isola a animação de progresso na fase de desenho, atualiza textos apenas quando seu conteúdo muda e evita gravações idênticas da posição de leitura. Validação pendente.

- [folio-perf-markdown-002] [experiment/artefact-foundation] **Desempenho:** Reutiliza estilos tipográficos dos dois renderizadores Markdown por tema e preferências de leitura, sem alterar a formatação. Validação pendente.

- [folio-perf-diagnostic-001] [experiment/artefact-foundation] **Desempenho:** Acrescenta perfil manual de diagnóstico com APK assinado pelo fluxo existente, digest verificado e benchmark isolado, sem criar release. Execução pendente.

- [folio-perf-reader-proof-001] [experiment/artefact-foundation] **Desempenho:** Registra referência Perfetto e acrescenta teste de atualização dos rótulos de progresso; arredonda a largura desenhada como no layout anterior. Validação pendente.

- [folio-performance-lab-001] [experiment/artefact-foundation] **Novidades:** Integra Performance Lab aos ajustes, com gravação manual, três testes A/B independentes, trace opcional e exportação ZIP. Perfil de compilação lab não publica release.

- [folio-performance-lab-schema2] [experiment/artefact-foundation] **Correções:** Atualiza biblioteca para .12 com identificação VSync, callbacks brutos e diagnóstico de prazos contraditórios; prepara comparações A/B em dispositivo físico.
- [folio-reader-compose-001] [experiment/artefact-foundation] **Desempenho:** Klead passa a ser o único extrator de novos artigos, Compose MP o único renderizador. Cache limitado de árvores sintáticas em memória, parsing assíncrono, restauração aguarda documento, estilos editoriais explícitos e backup do Markdown principal preservado. Virtualização e cache persistente de AST ainda pendentes.
- [folio-reader-compose-002] [experiment/artefact-foundation] **Desempenho:** Leitor em lista virtualizada única, incluindo cabeçalho, blocos Markdown e reserva inferior; preparo de texto e resolução de mídia assíncronos, posição por bloco e offset, migração proporcional da posição antiga e prévias com parser real. Desempenho e aparência em dispositivo ainda não medidos.
- [folio-reader-compose-003] [experiment/artefact-foundation] **Desempenho:** Cache descartável de AST em disco, versionado e limitado, com verificação de integridade, reconstrução de referências e pré-aquecimento assíncrono de capturas novas em fila limitada. O backup continua com Markdown portável; restauração em outro dispositivo pode reconstruir a AST sem extrair HTML. Validação física pendente.
- [folio-credits-001] [experiment/artefact-foundation] **Melhorias:** Ajustes → Sobre → Licenças e créditos, com versão do Folio, bibliotecas, recursos NOUS e avisos originais dos SDKs Google disponíveis offline; README e inventário atualizados para Klead + Compose MP.

- [folio-reader-tools-001] [experiment/artefact-foundation] **Novidades:** Índice pela AST com navegação direta; busca interna substitui Ações; narração com idioma automático ou manual, voz, velocidade, tonalidade, pausa, navegação por trechos e temporizador; anotações estruturadas no Room e Sync V2 por ID, migração das notas legadas, biblioteca de destaques e marcação de blocos. Interface composta com primitivas Artefact e paleta Folio. Validação física pendente.
- [folio-credits-ci-002] [experiment/artefact-foundation] **Correções:** Permite relatório Gradle dependencies no fluxo JVM-only sem exigir chave de assinatura; APKs permanecem sujeitos à assinatura unificada.
- [folio-credits-ci-003] [experiment/artefact-foundation] **Correções:** Reconhece a invocação isolada do relatório debugRuntimeClasspath, incluindo os argumentos Gradle, no fluxo JVM; tarefas de APK continuam exigindo assinatura unificada.
- [folio-reader-tools-002] [experiment/artefact-foundation] **Correções:** Corrige a expressão regular de normalização de citações e usa o token HORIZONTAL_RULE da API JetBrains Markdown para o índice e a busca.
- [folio-reader-tools-003] [experiment/artefact-foundation] **Correções:** Atualiza apenas as referências visuais expandidas da barra de leitura após revisão das capturas reais do CI (claro/escuro), refletindo a substituição aprovada de Ações por Buscar. Mantém a verificação visual e os demais testes ativos.
- [folio-reader-tools-004] [experiment/artefact-foundation] **Correções:** Usa LocalLocale observável no painel de narração, preservando atualização de idioma e eliminando o erro NonObservableLocale do Android Lint.
- [folio-reader-tools-005] [experiment/artefact-foundation] **Melhorias:** Índice inclui títulos editoriais numerados e rótulos confirmados por links de sumário no Markdown, preservando âncoras do corpo. Busca do leitor migra para tela cheia com cápsula expansível do dock, e Notas vira destino permanente entre Biblioteca e Arquivo. Previews Roborazzi separados em claro/escuro e testes de navegação, busca e títulos editoriais.
- [folio-reader-tools-006] [experiment/artefact-foundation] **Melhorias:** Navegação por índice, busca e notas usa animateScrollToItem com espaço para a barra superior e respeita movimento reduzido. Busca em tela cheia recebe backdrop próprio, sem amostrar imagens do artigo oculto. Menu nativo da seleção Compose MP ganha Salvar como nota, enviando o texto selecionado ao editor Artefact sem clipboard; painel de notas deixa de exigir digitação manual. Testes de seleção e âncora entre blocos.
- [folio-reader-tools-007] [experiment/artefact-foundation] **Testes:** Isola somente a lupa óptica nativa no teste Robolectric de seleção, pois a superfície do Magnifier não é criada nesse ambiente. Mantém long press, menu contextual e asserção do texto real selecionado. Nenhuma alteração no comportamento da lupa em produção.

- [folio-reader-tools-008] [experiment/artefact-foundation] **Design:** Menu contextual próprio do Folio sobre o Markdown, com primitivas Artefact, posicionamento adaptativo e ações Copiar, Destacar, Nota e Ouvir trecho; preserva seleção Compose e registro de anotações Room/Sync. Previews e testes JVM adicionados; validação física pendente.

- [folio-reader-tools-009] [experiment/artefact-foundation] **Design:** Refina o menu contextual após revisão dos PNGs JVM: remove a folga de 100 px reservada pelo Compose ao toolbar nativo, usa distância própria das alças e reúne as ações em uma barra compacta que se adapta à largura. Teste de proximidade adicionado.

- [folio-reader-tools-010] [experiment/artefact-foundation] **Design:** A barra inferior de progresso assume as ações contextuais de seleção do Markdown, sem menu sobre o texto; mantém progresso, alças, copiar, destacar, nota, ouvir, seleção e cancelamento. Transição no mesmo cartão de vidro, respeitando movimento reduzido.
- [folio-nous-main-001] [experiment/artefact-foundation] **Melhorias:** Folio passa a consumir a fundação Artefact oficial da main do NOUS, versão imutável .13; a verificação mantém a proveniência da publicação original e compara as árvores da biblioteca promovida.

- [folio-reader-tools-011] [experiment/artefact-foundation] **Design:** Barra contextual simplificada para Copiar, Destacar, Nota e Fechar. Destaques persistentes usam o caminho dos caracteres renderizados, sem fundo de parágrafo e sem marcar notas com comentário; anotações têm cards editoriais, toque para editar, pressão longa para ir ao trecho e gesto de excluir com confirmação. Preserva armazenamento e sincronização existentes.

- [folio-reader-tools-012] [experiment/artefact-foundation] **Testes:** Monta a folha de anotações e o diálogo no FolioScene, reproduzindo o host óptico real para os testes de gestos e capturas.

- [folio-reader-tools-013] [experiment/artefact-foundation] **Correções:** Corrige snackbar com altura excessiva, usa o destaque visual como confirmação e permite remover marcações pela seleção com exclusão sincronizada, preservando notas com comentário.
- [folio-reader-dock-morph-001] [experiment/artefact-foundation] **Design:** Unifica o host inferior entre biblioteca e artigo; largura, altura e margem da cápsula interpolam enquanto a busca se contrai, e as ações de leitura assumem o espaço. Mantém abas Artefact, progresso e redução de movimento. Testes de geometria e capturas intermediárias adicionados.

- [folio-reader-dock-morph-002] [experiment/artefact-foundation] **Correções:** Ajusta os testes de geometria do dock e do snackbar para calcular dimensões pelas bordas do DpRect retornado pelo Compose, mantendo as verificações de tamanho.

- [folio-ci-focused-001] [experiment/artefact-foundation] **Desempenho:** Adota feedback JVM por classes afetadas, com seleção automática conservadora e escopos manuais; mantém fallback completo para alterações amplas e exige suíte completa, Roborazzi e lint antes de publicar APK.

- [folio-reader-dock-morph-003] [experiment/artefact-foundation] **Correções:** Mede a geometria da cápsula inferior persistente no teste intermediário de morph, sem depender da presença do conteúdo de leitura antes da troca. Verifica expansão, estado final e retorno.

- [folio-reader-dock-morph-004] [experiment/artefact-foundation] **Correções:** Amostra determinística da geometria intermediária do dock no Roborazzi, independente do relógio pausado da JVM; mantém validação dos estados reais de entrada e retorno com o relógio normal.

- [folio-ci-chain-001] [experiment/artefact-foundation] **Melhorias:** Encadeia Fast Feedback, validação completa/Roborazzi, lint, build assinada e publicação no mesmo workflow de distribuição, sem disparos intermediários manuais. Preserva número de versão, SHA, assinatura, release imutável e fluxo JVM isolado para desenvolvimento.

- [folio-share-capture-001] [experiment/artefact-foundation] **Design:** Substitui overlay compartilhado de altura excessiva por cartão editorial compacto e cápsula de confirmação com morph de geometria, metadados reais, acesso ao artigo já salvo, biblioteca e retry; não simula etapas de rede nem refração de pixels de outro aplicativo. Roadmap de evolução aprovado registrado.

- [folio-main-promotion-001] [main] **Melhorias:** Promove Artefact e todas as entregas do leitor, cache, índice, busca, narração, destaques, anotações sincronizadas, Morphing, Capture Sheet, Performance Lab e roadmap para main. Preserva dados, assinatura e pin .13; distribuição encadeada no canal oficial Folio.apk do NOUS Updates.

- [folio-roadmap-autonomous-001] [test/folio-roadmap] **Melhorias:** Abre branch isolada para execução autônoma do roadmap aprovado, com gate de aceitação por feature, evidências Roborazzi e emulador Android descartável. Mantém o canal main protegido e sem acesso ao dispositivo pessoal.

- [folio-roadmap-r01-diagnostics-002] [test/folio-roadmap] **Correções:** Amplia o diagnóstico de aceitação Android com verificação do resolvedor ACTION_SEND, confirmação da Activity em foreground, hierarquia acessível, screenshot, informações do pacote e logcat completo em falhas. A causa do primeiro teste de emulador permanece em investigação.

- [folio-roadmap-r01-navigation-gate-003] [test/folio-roadmap] **Correções:** Torna a aceitação de compartilhamento determinística: confirma ACTION_SEND no PackageManager, direciona a Activity resolvida, espera MainActivity e corpo exclusivo do artigo após Abrir agora, e valida a cápsula antes do auto-dismiss. Acrescenta retentativas para falhas transitórias da árvore de acessibilidade.

- [folio-roadmap-r01-task-isolation-004] [test/folio-roadmap] **Correções:** Isola ShareOverlayActivity em tarefa Android transitória com afinidade vazia, evitando reutilização indevida da tarefa da MainActivity em compartilhamentos repetidos. Preserva o retorno ao aplicativo de origem ao fechar a captura.

- [folio-roadmap-r01-link-acceptance-005] [test/folio-roadmap] **Melhorias:** Amplia gate da Capture Sheet com servidor HTTP local via adb reverse no emulador, erro real e retry explícito, extração de HTML e deduplicação, tema escuro e texto ampliado. Estabiliza janela da cápsula com timeout de acessibilidade do Android; desloca metadados pós-commit para IO e estima leitura sem alocar lista de palavras.

- [folio-roadmap-r01-accessibility-006] [test/folio-roadmap] **Melhorias:** Adapta ações da Capture Sheet a telas estreitas e fontes ampliadas, reutilizando GlassPill com altura proporcional, rótulos multilinha e ações empilhadas; garante mínimo de 48 dp na cápsula interativa. Novos testes de acessibilidade e previews claro/escuro.

- [folio-roadmap-r01-accessible-layout-007] [test/folio-roadmap] **Correções:** Mantém status e ações visíveis em fonte ampliada com prévia rolável, compacta espaçamentos e conserva rolagem integral em janelas muito baixas. Reforça testes e registra nove cenários Android aprovados no run 132.

- [folio-roadmap-r01-evidence-008] [test/folio-roadmap] **Validação:** Registra aceitação Android 133 (9/9), preflight 134 (60/60), revisão dos previews acessíveis claro/escuro e janela curta. Sem mudança de código ou nova build documental; aceite do candidato 134 permanece em andamento.

- [folio-roadmap-r02-queue-core-001] [test/folio-roadmap] **Melhorias:** Conclui aceite em emulador da Capture Sheet (run 134) e cria fundação local-first da fila persistente: Room v6, WorkManager, recuperação, lease, etapas reais, conclusão transacional, retry limitado e cancelamento. UI e testes de integração da fila ainda pendentes.

- [folio-roadmap-r02-queue-overlay-002] [test/folio-roadmap] **Melhorias:** Conecta a Capture Sheet à fila Room/WorkManager: confirmação apenas após commit, estados reais, fechar sem cancelar, cancelamento explícito, retry do mesmo item e ID local preservado na recriação da Activity. Adiciona previews dos estados e teste de migração 5→6.

- [folio-roadmap-r02-queue-manager-003] [test/folio-roadmap] **Melhorias:** Adiciona painel de fila com estados persistidos, histórico, retry, cancelamento confirmado e abertura de artigos disponíveis. Entrada contextual na biblioteca, inclusive vazia, e acesso pelo formulário de link. Captura manual e legada passam a registrar na mesma fila. Testes de UI claro/escuro e callbacks.

- [folio-roadmap-r02-queue-manager-004] [test/folio-roadmap] **Correções:** Reforça separação editorial dos cartões da fila nos dois temas; corrige navegação do teste do histórico por chave na árvore de acessibilidade não mesclada e amplia gate Android com entrada manual offline, cancelamento confirmado e histórico. Registra recuperação offline aprovada na build 135.

- [folio-roadmap-r02-queue-batch-005] [test/folio-roadmap] **Melhorias:** Adiciona captura manual em lote de até 20 URLs, validação integral antes do commit, deduplicação sem descartar parâmetros, transação Room única e IDs idempotentes por solicitação. Testes de reabertura, entradas inválidas e previews claro/escuro do formulário.

- [folio-roadmap-r02-queue-history-006] [test/folio-roadmap] **Melhorias:** Corrige semântica acessível de ação desativada, adapta formulário em lote a fontes ampliadas, separa histórico terminal e adiciona limpeza confirmada que preserva artigos e capturas pendentes. Testes Room e UI.

- [folio-roadmap-r02-queue-validation-007] [test/folio-roadmap] **Validação:** Registra 73/73 testes JVM e previews da build 139; compilação interrompida por indisponibilidade externa do Bitwarden. Reexecuta somente jobs falhos, sem modificar código ou credenciais.

- [folio-roadmap-r02-queue-validation-008] [test/folio-roadmap] **Validação:** Retry da build 139.2 supera indisponibilidade do Bitwarden, preserva suíte JVM aprovada, conclui lint e APK assinado interno; revisão visual dos estados inválidos. Gate Android em execução.

- [folio-roadmap-r02-queue-validation-009] [test/folio-roadmap] **Testes:** Registra 12 cenários Android aprovados no APK 139.2 e falha de entrada sintética incompleta do lote. Verifica valor editável integral antes de submissão, com segmentos curtos e testes Compose de edição real; preserva validação e deduplicação.

- [folio-roadmap-r02-queue-validation-010] [test/folio-roadmap] **Validação:** Registra 73/73 JVM na build 140, edição real do lote aprovada nos dois temas e reexecução dos jobs falhos após timeout externo do Bitwarden; sem alterar código de produção ou assinatura.

- [folio-roadmap-r02-queue-validation-011] [test/folio-roadmap] **Validação:** Segunda tentativa 140.2 recupera dependência externa, conclui APK interno assinado e preserva preflight 73/73; aceitação Android cumulativa em andamento.

- [folio-roadmap-r03-html-decoding-001] [test/folio-roadmap] **Melhorias:** Encerra P0.2 após 15/15 cenários Android e 73/73 JVM; inicia P0.3 com decodificação HTML por BOM, HTTP e meta, fallback legado, MIME estrito e redirecionamentos válidos. Testes unitários e fixture HTTP em português.

- [folio-roadmap-r03-structured-reader-002] [test/folio-roadmap] **Correções:** Protege tabelas, listas, citações, divisores e blocos de código no início do Markdown contra limpeza indevida de metadados. Testes de preservação, previews claro/escuro do leitor e fixture HTML malformado para verificar extração e persistência real de tabela/código.

- [folio-roadmap-r03-structured-reader-003] [test/folio-roadmap] **Correções:** Ajusta largura das células de tabelas em telas compactas e preserva rolagem horizontal para tabelas maiores; registra previews diagnósticos antes das asserções. Estende digitação verificada à captura individual no gate Android e impede leitura de XML obsoleto.

- [folio-roadmap-r03-structured-reader-004] [test/folio-roadmap] **Correções:** Preserva células longas da tabela Compose MP por quebra de texto multilinha sem alterar o parser ou a semântica existente; revisa matcher exato normalizado e adiciona teste de layout sem truncamento. Previews 143 confirmam colunas e código visíveis.

- [folio-roadmap-r03-semantic-fallback-005] [test/folio-roadmap] **Melhorias:** Mantém Klead como extrator primário; em falha, tenta uma única extração estática de contêiner semântico inequívoco, sem scripts, rede adicional ou recuperação de conteúdo oculto. Declara explicitamente Ksoup 0.2.6 já resolvido transitivamente. Seis testes de escopo, restrições, sucesso primário, recuperação e cancelamento.

- [folio-roadmap-r03-semantic-fallback-006] [test/folio-roadmap] **Correções:** Trata o retorno nullable de Element do Ksoup sem asserção insegura, acrescenta teste de fallback com nova extração Klead real e estabiliza o toque nas ações do cartão de captura animado no emulador.

- [folio-roadmap-r03-rendered-fallback-007] [test/folio-roadmap] **Melhorias:** Adiciona fallback limitado de HTML dinâmico local com WebView descartável, somente para shell elegível, CSP restritiva, origem sintética, bloqueio de rede/arquivos, timeout, extração semântica visível e retorno ao Klead. Não acessa scripts externos, APIs, login ou paywalls. Testes JVM de política e fixture Android de script inline com tentativa de rede bloqueada; aprovação pendente.

- [folio-roadmap-r03-rendered-acceptance-008] [test/folio-roadmap] **Validação:** Build 146 integral aprovada, 89/89 JVM e 17/17 cenários Android; comprova codificação legada, redirect, tabela e código persistidos. Amplia gate dinâmico com verificação de Markdown/proveniência no banco e falha segura por timeout, sem artigo vazio. Sem mudança de produção.

- [folio-roadmap-r03-rendered-validation-009] [test/folio-roadmap] **Documentação:** Confirma build 147 com 94/94 JVM e APK interno assinado; atualiza contrato Core para fila durável, extração em camadas e limites do fallback JavaScript. Aceitação Android dinâmica permanece pendente, sem nova compilação documental.

- [folio-roadmap-r03-rendered-recovery-010] [test/folio-roadmap] **Correções:** Usa documento data/base64 de origem opaca no WebView descartável, viewport limitado e camada software; consulta readyState sem depender de onPageFinished. Diagnóstico por estágios sem registrar URL ou conteúdo do artigo. Preserva timeout, CSP e bloqueios. Novo teste de inserção CSP sem head; aceitação Android pendente.

- [folio-roadmap-r03-rendered-csp-011] [test/folio-roadmap] **Correções:** Insere CSP antes de qualquer markup do autor, sem localizar tags head possivelmente presentes em comentários/scripts; preserva doctype HTML5 inicial. Teste de regressão para tags falsas e BOM. Gate do novo SHA pendente; build 148 compilada com 94/94 JVM, 149 ainda na fila.

- [folio-roadmap-r03-emulator-recovery-012] [test/folio-roadmap] **Validação:** Registra 14 cenários aprovados da build 148 e ANR externo do System UI durante reboot; screenshot mostra artigo recuperado, mas gate incompleto. Aguarda somente diálogo de sistema identificado durante reboot, com limite e evidência; coleta diagnóstico categórico do renderer também no sucesso. Build 149 preflight 95/95.

- [folio-roadmap-r03-rendered-validation-013] [test/folio-roadmap] **Documentação:** Registra candidato 149 compilado e assinado após 95/95 JVM, com aceitação Android em execução; atualiza contrato Core com transporte opaco e limites de CSP do candidato 150. Sem mudança de produção.

- [folio-roadmap-r03-acceptance-transport-014] [test/folio-roadmap] **Validação:** Build 149 interrompida por falha transitória de acessibilidade no reboot; build 150 aprovou 96/96 JVM. Preserva flag global de reboot, permite retry de dump somente no deadline original e executa fixture dinâmico antes do reboot, mantendo gate integral. Sem mudança de produção.

- [folio-roadmap-r03-rendered-initial-document-015] [test/folio-roadmap] **Correções:** Build 150 passa 17 regressões Android e falha na captura dinâmica. Restringe exceção de interceptação ao documento data inicial exato (GET, frame principal, uso único), preserva todos os bloqueios externos e distingue ausência/ambiguidade de raiz nos diagnósticos. Teste de regressão e novo gate pendente.

- [folio-roadmap-r03-rendered-validation-016] [test/folio-roadmap] **Validação:** Build 151 reproduz falha dinâmica anterior; build 152 aprova 97/97 JVM, lint e APK interno assinado, com aceitação Android em curso. Atualiza contrato Core e registra hipótese de interceptação inicial ainda não confirmada. Sem mudança de produção.

- [folio-roadmap-r03-dynamic-acceptance-017] [test/folio-roadmap] **Validação:** Build 152 comprova extração JavaScript local, persistência, proveniência, exclusão de conteúdo oculto, bloqueio de probe e timeout seguro. Isola cenário seguinte cancelando pela UI a captura de timeout intencional após comprovar sua persistência; mantém gate cumulativo. Sem alteração de produção.

- [folio-roadmap-r04-offline-storage-001] [test/folio-roadmap] **Melhorias:** Encerra P0.3 após 97/97 JVM e 20/20 Android na build 153. Inicia P0.4 com armazenamento persistente de imagens por SHA-256, índice atômico, deduplicação entre artigos, verificação de integridade e integração não destrutiva com SyncMediaStore. Testes do novo candidato pendentes.

- [folio-roadmap-r04-offline-acquisition-002] [test/folio-roadmap] **Melhorias:** Descobre imagens pelo AST Markdown, incluindo referências, ignora exemplos em código, resolve URLs relativas e grava mídias em trabalho independente após captura. Limites de rede/tamanho/dimensões, bloqueio de destinos não públicos, MIME e dimensões conferidos, retries limitados. Reutiliza armazenamento e preserva Markdown canônico. Testes JVM e integração pendentes.

- [folio-roadmap-r04-offline-dns-003] [test/folio-roadmap] **Correções:** Implementa Dns do OkHttp por objeto explícito em vez de SAM incompatível; preserva filtragem de destinos e amplia asserções de endereços especiais. Registra 20/20 regressões Android da build 154 e falha de compilação da 155. Nova validação pendente.

- [folio-roadmap-r04-offline-recovery-004] [test/folio-roadmap] **Melhorias:** Recuperação periódica paginada da aquisição de imagens para artigos novos, antigos e revisados; marcador persistente de tentativa por revisão evita repetição infinita de resultados parciais e permite reparar interrupções antes da conclusão. Mantém o texto disponível, sem mudança de schema ou pin. Nova validação pendente.

- [folio-roadmap-r04-offline-http-005] [test/folio-roadmap] **Validação:** Build 157 aprova 109/109 JVM. Corrige prontidão do usuário/pacote/launcher no reboot descartável após recusa de Activity na 156, sem ignorar falhas da aplicação. Adiciona testes HTTP reais locais da aquisição (redirect, bytes, limite streaming, MIME e redirecionamento privado), com DNS injetado exclusivamente no teste; política de produção preservada.

- [folio-roadmap-r04-offline-storage-budget-006] [test/folio-roadmap] **Melhorias:** Limita aquisição automática de imagens a 512 MiB de blobs únicos, sem despejar dados existentes nem truncar restauração de backup. Coleta conservadora diária de blobs antigos sem referência, com bloqueio de gravação/GC, carência de 24h após substituição e abortamento diante de índice inválido. Três novos testes de cota, compartilhamento, carência e corrupção; validação pendente.

- [folio-roadmap-r04-offline-startup-007] [test/folio-roadmap] **Correções:** Prioriza recuperação da captura de texto antes de agendar manutenção de imagens e aplica atraso persistente de 30s ao scan inicial. Registra ANR real após reboot na build 157; harness mantém falha explícita e coleta relatório DropBox do Folio no emulador descartável. Mitigação de concorrência na inicialização ainda depende de validação.

- [folio-roadmap-r04-offline-contracts-008] [test/folio-roadmap] **Documentação:** Registra 115/115 JVM e APK assinado da build 159, limites efetivos de mídia offline e contratos para limpeza segura e sincronização tardia sem mudar a revisão do conteúdo. Preserva o gate Android 160; nenhuma mudança de produção.

- [folio-roadmap-r04-reboot-probe-009] [test/folio-roadmap] **Correções:** Substitui comando de prontidão de usuário incompatível no emulador pelo estado do ActivityManager usado pelo CTS; mantém exigência de desbloqueio, resolver e launcher retomado. Registra falha de infraestrutura da build 159 antes do lançamento pós-reboot, sem alterar código de produção ou dispensar teste de ANR.

- [folio-roadmap-r04-offline-reader-integration-010] [test/folio-roadmap] **Validação:** Registra 115/115 JVM e APK interno assinado da build 160; adiciona dois testes de integração Robolectric da preparação real do documento com mídia persistente, descarte de caches derivados, deduplicação, referências Markdown e rejeição de corrupção. Testes novos pendentes; não comprova renderização de pixels ou aquisição Android.

- [folio-roadmap-r04-offline-reader-uri-011] [test/folio-roadmap] **Correções:** Usa destino URI de arquivo codificado sem delimitadores angulares no Markdown derivado do leitor; mantém testes de referência e corrupção, com diagnóstico do nó quando destino ausente. JVM 72 falhou nos dois novos testes; correção precisa de validação. Build 160 interrompida por sondagem antiga do reboot.

- [folio-roadmap-r04-offline-render-preview-012] [test/folio-roadmap] **Validação:** Fast feedback 73 aprova 117/117 JVM, incluindo dois testes da integração de mídia com o leitor. Adiciona previews claro/escuro do renderer real com Coil e arquivo persistente sintético, verificando pixels da imagem após descarte de caches. Novos testes ainda pendentes.

- [folio-roadmap-r04-offline-article-budget-013] [test/folio-roadmap] **Correções:** Reserva tamanho de todas as imagens persistentes elegíveis antes de adquirir faltantes, independentemente da ordem das referências e retries; preserva mídia restaurada concorrente quando detectada. Build 161 aprovou 20/20 regressões Android, JVM 74 aprovou 119/119 incluindo pixels em tema claro/escuro. Dois novos testes de orçamento pendentes.

- [folio-roadmap-r04-offline-bounded-attempt-014] [test/folio-roadmap] **Correções:** Limita início de novas requisições de imagem a uma janela monotônica de três minutos por tentativa, mantendo progresso e retry limitado. Revalida referência sob o lock de restauração/publicação para impedir sobrescrita de imagem válida por aquisição concorrente. Build 162 aprova 121/121 JVM; três testes novos ainda pendentes.

- [folio-roadmap-r04-offline-staging-gc-015] [test/folio-roadmap] **Correções:** Limpeza diária de arquivos temporários de escrita de imagens abandonados há pelo menos 24h, sob o lock dos escritores, antes da coleta de blobs órfãos. Preserva arquivos desconhecidos, referências, temporários recentes e backups. JVM 76 aprovou 124/124; dois testes novos pendentes.

- [folio-roadmap-r04-offline-live-reference-audit-016] [test/folio-roadmap] **Melhorias:** Audita referências de artigos existentes em páginas de cinco IDs; considera Markdown principal e resultados alternativos, preserva artigos com operações de sincronização pendentes, índices ambíguos e referências recentes. Reinicia carência do blob antes de remover índice obsoleto. Build 162 aprovou 20/20 Android e JVM 77 126/126; quatro testes novos pendentes.

- [folio-roadmap-r04-offline-deletion-audit-017] [test/folio-roadmap] **Melhorias:** Registra exclusões locais e remotas para limpeza diferida de referências de mídia; revalida ausência do artigo e de operações pendentes em qualquer conta dentro de transação Room, preservando compartilhamento e carência de 24h. JVM 78 aprovou 130/130; dois testes novos pendentes.

- [folio-roadmap-r04-offline-availability-018] [test/folio-roadmap] **Melhorias:** Distingue tentativa terminal de disponibilidade real de imagens Markdown persistentes verificadas; contabiliza faltantes elegíveis para retry explícito sem duplicar worker, sem confundir cache temporário com persistência. JVM 79 aprovou 132/132; três testes novos pendentes. Interface ainda não integrada.

- [folio-roadmap-r04-offline-reader-indicator-019] [test/folio-roadmap] **Novidades:** Adiciona indicador editorial de imagens guardadas offline no cabeçalho do leitor, ação Recuperar imagens e estado de recuperação/espera por conexão observado via WorkManager. Reusa ação Artefact publicada e mantém conteúdo protagonista. JVM 80 aprovou 135/135; novos testes/previews pendentes.

- [folio-roadmap-r04-offline-indicator-bytecode-020] [test/folio-roadmap] **Correções:** Separa observação de mídia/WorkManager e composição visual do indicador, retirando transformações Flow de escopos Compose inline; estado desconhecido explícito em falha de observação. JVM 81 falhou nos dois testes visuais por ClassFormatError, sem screenshots; nova validação pendente.

- [folio-roadmap-r04-offline-live-document-021] [test/folio-roadmap] **Melhorias:** Atualiza documento e indicador do leitor após publicação de mídia local ou restauração, sem descartar conteúdo durante preparação. Mantém índice e chaves de leitura ancorados ao corpo canônico quando estrutura AST coincide. JVM 82 aprovou 137/137 e seis previews do indicador; três novos testes pendentes.

- [folio-roadmap-r04-late-media-contract-022] [test/folio-roadmap] **Melhorias:** Define descritor imutável de mídia tardia separado de operações de texto, associado ao stamp original do corpo e aos hashes de imagem/pack; valida identidade e rejeita associação a corpo superado ou tombstone. JVM 83 aprovou 140/140; quatro testes novos pendentes. Transporte ainda não integrado.

- [folio-roadmap-r04-late-media-association-023] [test/folio-roadmap] **Melhorias:** Validação e restauração de mídia tardia em transação Room, distinguindo corpo futuro, superado, conta inativa e estado não verificado; preserva imagem local válida conflitante e não altera campos/outbox. JVM 84 aprovou 144/144; três testes novos pendentes. Transporte ainda não integrado.

- [folio-roadmap-r04-late-media-journal-024] [test/folio-roadmap] **Melhorias:** Implementa journal de transferência tardia isolado por conta, com IDs reservados e bytes imutáveis persistidos antes de publicação, pack antes do descritor, revalidação de associação e recibo idempotente. JVM 85 aprovou 147/147; três testes novos de transporte simulado pendentes. Ainda não ativado no engine.

- [folio-roadmap-r04-late-media-inbox-025] [test/folio-roadmap] **Melhorias:** Fila persistente de recepção de mídia tardia por conta, deduplicação por objeto imutável, revalidação antes e depois do download, retenção de futuros/conflitos e recibos duráveis. Restringe pack tardio a uma imagem e 20 MiB descompactados. JVM 86 aprovou 150/150; quatro testes novos pendentes; engine ainda não conectado.

- [folio-roadmap-r04-late-media-inbox-junit-026] [test/folio-roadmap] **Correções:** Explicita retorno Unit nos quatro testes de inbox; JUnit rejeitou a classe porque a última asserção assertThrows inferiu retorno não-void. Build 163 aprova 20/20 regressões Android sem ANR ou retry de árvore. Reteste JVM pendente, sem alteração de produção.

- [folio-roadmap-r04-late-media-engine-receive-027] [test/folio-roadmap] **Melhorias:** Integra recepção de descritores tardios ao DriveSyncEngine, com descoberta em instalação nova/upgrade, checkpoint após inbox durável, quarentena de descritores inválidos e processamento paginado após texto. JVM 88 aprovou 154/154; três testes de engine/Room pendentes. Publicação tardia ainda não ativada.

- [folio-roadmap-r04-late-media-origin-028] [test/folio-roadmap] **Melhorias:** Registra origem comprovada de novo download por conta, stamp, URL base, referência, MIME e hash; revalida aquisição em transação Room antes de gravar. Não promove mapeamentos existentes a prova de nova revisão. JVM 89 aprovou 157/157; três testes Room novos pendentes. Publicação ainda desativada.

- [folio-roadmap-r04-late-media-engine-publish-029] [test/folio-roadmap] **Melhorias:** Integra publicação tardia ao DriveSyncEngine, revalida origem e mapping sob Room, retoma journal e envia apenas imagens comprovadas sem editar texto; usa recibo por identidade. JVM 90 aprovou 160/160; dois testes novos de engine/Room pendentes.

- [folio-roadmap-r04-late-media-scheduling-030] [test/folio-roadmap] **Melhorias:** Solicita sync após aquisição comprovada, coalesce follow-up por conta ativa, sinaliza continuação de páginas de publicação/recepção sem loop de conflitos. JVM 91 aprovou 162/162; teste de nove imagens pendente.

- [folio-roadmap-r04-late-media-pack-reuse-031] [test/folio-roadmap] **Melhorias:** Reutiliza packs remotos de bytes idênticos verificados para mídia tardia, inclusive entre sessões; journal preserva distinção de pack existente e novo. Pack ausente ou divergente não recebe associação nova. JVM 92 aprovou 163/163; dois testes novos e asserções adicionais de deduplicação pendentes.

- [folio-roadmap-r04-late-media-conflict-032] [test/folio-roadmap] **Melhorias:** Resolve conflitos entre imagens comprovadas da mesma revisão por ordem de hash/MIME; protege imagens locais não comprovadas e aquisições ainda não publicadas. Testes de deduplicação 165/165 aprovados; três testes novos de convergência pendentes.

- [folio-roadmap-r04-late-media-receipt-repair-033] [test/folio-roadmap] **Melhorias:** Reaudita recibos concluídos de mídia tardia em lotes, reabre atomicamente quando imagem atual falta ou está corrompida, reutiliza gate transacional e não baixa novamente descritor. JVM 94 aprovou 168/168; dois testes novos de reparo e proteção de revisão/exclusão pendentes.

- [folio-roadmap-r04-late-media-preferred-repair-034] [test/folio-roadmap] **Correções:** Reauditoria de recibos recupera candidato prioritário após restauração de fallback comprovado, usando o mesmo desempate SHA-256/MIME e gate da restauração. Preserva mapping válido sem prova. JVM 95 aprovou 170/170; dois testes novos pendentes.

- [folio-roadmap-r04-late-media-descriptor-repair-035] [test/folio-roadmap] **Correções:** Reconstrói descritores tardios locais corrompidos por nome/hash remoto verificado, preserva chave de recuperação em erro e continua processamento dos demais recibos. JVM 96 aprovou 172/172; três testes novos pendentes.

- [folio-roadmap-r04-late-media-pack-fallback-036] [test/folio-roadmap] **Correções:** Restauração tardia busca cópias remotas de pacote idêntico por SHA-256 quando ID original está ausente ou divergente, preserva pendência em falta de cópia válida e permite retry. JVM 97 aprovou 175/175; dois testes de engine pendentes.

- [folio-roadmap-r04-late-media-rebuild-pack-037] [test/folio-roadmap] **Correções:** Reconstrói pacote remoto indisponível sob demanda quando mapping local tem prova vigente e produz ZIP de hash idêntico; cria cópia imutável, preserva original e descritor, revalida antes de upload. JVM 98 aprovou 177/177; dois testes novos pendentes.

- [folio-roadmap-r04-late-media-outgoing-quarantine-038] [test/folio-roadmap] **Correções:** Isola journal de envio tardio inválido sem apagar os bytes nem confiar nos IDs reservados, permite nova seleção da origem comprovada e mantém objetos remotos. JVM 99 aprovou 179/179; três testes novos pendentes.

- [folio-roadmap-r04-offline-snapshot-acceptance-039] [test/folio-roadmap] **Melhorias:** Amplia aceitação de mídia offline com snapshot real, delta posterior e restauração tardia em DB nova; emulador testa imagem persistente após parar processo e remover cache em modo avião, conferindo pixels reais de fixture sem rede. JVM 100 aprovou 182/182; gates novos pendentes.

- [folio-roadmap-r04-offline-live-reader-040] [test/folio-roadmap] **Melhorias:** Amplia aceitação do leitor aberto com restauração tardia real no Compose, estabilidade de índice/posição e prova de pixels Coil, screenshots antes/depois. JVM 101 aprovou 183/183 incluindo snapshot; novo teste pendente.

- [folio-roadmap-r04-offline-worker-integration-041] [test/folio-roadmap] **Melhorias:** Valida aquisição pelo worker real do WorkManager com Room e fixture HTTP, restrição de rede, KEEP, duas imagens persistidas e wakeup Drive coalescido. Injeção interna exclusiva do WorkerFactory de teste; DNS padrão de produção preservado. JVM 102 aprovou 184/184, incluindo leitor aberto e scroll; novo teste pendente.

- [folio-roadmap-r04-late-discovery-queue-042] [test/folio-roadmap] **Correções:** Desacopla descoberta durável de descritores tardios do cursor textual e transfere em lotes independentes; falha de mídia preserva pendência sem bloquear delta textual. JVM 103 185/185 e Android 164 21/21 aprovados; dois testes novos pendentes.

- [folio-roadmap-r04-late-rediscovery-audit-043] [test/folio-roadmap] **Correções:** Reenumera inventário remoto periodicamente, uma página por sessão com checkpoint independente, para reconstruir descobertas e recibos locais perdidos sem replay textual. JVM 104 aprovou 187/187; dois testes novos pendentes.

- [folio-roadmap-r04-v2-media-transactional-044] [test/folio-roadmap] **Correções:** Restauração de imagens inline de packs V2 passa pelo gate transacional de mídia tardia, protege arquivos locais/legados divergentes, mantém pendências e isola falha de pack das outras restaurações. Capa mantém contrato com gate transacional. JVM 105 aprovou 189/189; três testes novos pendentes.

- [folio-roadmap-r04-v2-media-cache-audit-045] [test/folio-roadmap] **Correções:** Reaudita mídia inline antiga pelo cache validado de segmentos/snapshots, reabre apenas referências faltantes ou prioritárias comprovadas, sem replay textual. JVM 106 aprovou 192/192; dois testes novos pendentes.

- [folio-roadmap-r04-late-remote-pack-audit-046] [test/folio-roadmap] **Correções:** Audita proativamente packs tardios concluídos com cópia local comprovada, até um pack por sessão e intervalo de 24h após passagem; recupera por hash exato sem reabrir recibo nem alterar texto. JVM 107 aprovou 194/194; dois testes novos pendentes.

- [folio-roadmap-r04-v2-multi-pack-repair-047] [test/folio-roadmap] **Correções:** Compartilha fallback de hash exato para packs V2 inline multi-imagem e permite reconstrução sob demanda apenas com todas as imagens comprovadas e ZIP idêntico. JVM 108 aprovou 196/196; três testes novos pendentes.

- [folio-roadmap-r04-offline-reboot-final-gate-048] [test/folio-roadmap] **Validação:** Amplia aceitação Android com reboot real do SO em modo avião após remover caches, verifica boot ID distinto, hash persistido e pixels sem reseed. JVM 109 aprovou 199/199; build integral pendente.

- [folio-roadmap-r04-offline-accessibility-gate-049] [test/folio-roadmap] **Validação:** Adiciona critérios de texto ampliado 2× em 320dp nos temas claro/escuro para indicador e ação de recuperação offline, verifica overflow, área de toque e mudança de estado. JVM 110 199/199; build 165 concluída, aceitação em execução; novos testes pendentes.

- [folio-roadmap-r04-accessibility-bounds-fix-050] [test/folio-roadmap] **Correções:** Ajusta teste de acessibilidade à API DpRect do Compose disponível, calculando largura/altura pelos limites; preserva gate de 48dp, overflow e estados. JVM 111 falhou na compilação do teste; nova execução pendente.

- [folio-roadmap-r04-offline-adaptive-retry-051] [test/folio-roadmap] **Correções:** Corrige overflow real da ação Recuperar imagens com texto ampliado, usando GlassPill do pin remoto com altura adaptativa e padding de 12dp em escalas elevadas; mantém geometria normal e texto sem redução. JVM 112 199/201; dois testes de acessibilidade falharam; nova validação pendente.

- [folio-roadmap-r04-offline-retry-measurement-052] [test/folio-roadmap] **Correções:** Ação offline ampliada usa largura ponderada dentro do GlassPill e gate registra dimensões reais de parágrafo/constraints/overflow sem relaxar assertions. Android 165 aprovou 22/22, inclusive reboot de mídia em modo avião; JVM 113 199/201 ainda falhou em overflow apesar dos previews visualmente completos.

- [folio-roadmap-r04-accessibility-acceptance-053] [test/folio-roadmap] **Validação:** JVM 114 aprovou 201/201 incluindo acessibilidade 320dp/2x em ambos os temas; quatro previews reais conferidos. Android 165 aprovou 22/22 no SHA anterior, inclusive reboot de mídia. Aceitação cumulativa com correção visual pendente.

- [folio-roadmap-r04-cumulative-preflight-054] [test/folio-roadmap] **Validação:** Registra preflight cumulativo 201/201, compilação, assinatura e lint sem erros da build 166; 112 warnings/8 hints não são ausência de pendências. Aceitação Android ainda em execução.

- [folio-roadmap-r04-offline-integrity-workload-055] [test/folio-roadmap] **Validação:** Adiciona ensaio de inspeção offline com 32 referências/32 MiB, deduplicação entre artigos, limite de crescimento, cinco amostras de latência e corrupção de blob compartilhado. Tempos diagnósticos, sem limiar físico inventado. Android 166 ainda em aceitação.

- [folio-roadmap-r05-canonical-link-identity-056] [test/folio-roadmap] **Melhorias:** Encerra aceitação automatizada P0.4 (JVM 115 202/202 e Android 166 22/22); inicia P0.5 com dedup conservadora de URL, busca paginada e confirmação transacional sem apagar dados ou parâmetros. Cinco testes novos pendentes.

- [folio-roadmap-r05-lossless-url-input-057] [test/folio-roadmap] **Correções:** Preserva caminhos brutos, query, fragmentos e pontuação válida na entrada compartilhada/manual; valida portas HTTP(S), sem reescrever links existentes. Três testes adicionais pendentes.

- [folio-roadmap-r05-canonical-lookup-workload-058] [test/folio-roadmap] **Melhorias:** Reduz consulta exata a ID com desempate determinístico, exclui prefixos de hosts distintos na projeção de candidatos e testa biblioteca de 4101 artigos com três páginas e medições diagnósticas. JVM 117 aprovou 210/210; ensaio novo pendente.

- [folio-roadmap-r05-capture-race-rollback-059] [test/folio-roadmap] **Validação:** JVM 118 aprovou 211/211, consulta de 4101 artigos com mediana diagnóstica de 10,752ms. Acrescenta dois testes de concorrência entre repositórios independentes e falha SQL no commit final, verificando artigo, resultados, outbox, relógio e snapshots; pendentes.
