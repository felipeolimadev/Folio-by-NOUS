# Folio — roadmap de produto

**Canal oficial: main. Branch autorizada de execução autônoma do roadmap: test/folio-roadmap.**

Protocolo e gates: [docs/ROADMAP-EXECUTION.md](docs/ROADMAP-EXECUTION.md).

**Visão:** biblioteca pessoal de conhecimento, local-first, editorial e imersiva. Capturar → Organizar → Ler → Aprender → Redescobrir. Ideias aprovadas por Felipe em 15/12/2026; aprovação do roadmap não equivale a implementação ou validação física. Este documento é o backlog ativo; Reference/ permanece histórico. Preservar dados, assinatura e NOUS Design System remoto.

## P0 — Folio Core
- [x] Captura Android de links/texto e entrada manual; Klead como extrator atual; Markdown persistido, snapshots HTML, retry limitado, transação atômica e deduplicação exata local.
- [x] P0.1 Share Capture Sheet: superfície flutuante compacta, estados recebendo/processando/salvo/erro; metadados reais quando disponíveis; morph de confirmação para cápsula; Abrir agora, Ver biblioteca, Fechar; retry seguro. Sem inventar progresso, miniaturas ou disponibilidade integral offline. Implementação inicial b89f1ff; CI e APK 126.1 aprovados/publicados na branch histórica. R01: run 129 confirmou salvamento inicial. Run 130 confirmou Reader/corpo do artigo, mas revelou defeito real na segunda captura: a afinidade padrão faz Android trazer MainActivity existente para frente e não abrir ShareOverlayActivity. Correção aplicada em AndroidManifest.xml com taskAffinity vazio; o gate repetirá compartilhamento com Folio já aberto e verificará retorno ao app de origem. Run 131: APK/assinatura aprovados, gate interrompido por ANR do Pixel Launcher (cartão salvo visível atrás do diálogo). R02 amplia aceitação com recuperação limitada desse erro de infraestrutura, retry HTTP real, extração, deduplicação, modo escuro e fonte ampliada. Metadados calculados fora da UI. R04: run 132 aprovou nove cenários Android e 57 testes JVM; run 133 preflight 59/59. Revisão visual 320 dp/2× revelou cabeçalho cortado após rolagem; layout acessível revisado com status e ações fixos quando há espaço e rolagem em janelas baixas. R05: 133 concluiu nove cenários Android; 134 aprovou 60/60 JVM e os previews acessíveis revisados, incluindo janelas baixas. R06: run 134 integral aprovado (60/60 JVM, lint, assinatura e 9/9 Android; artifact 16930432378). Gate funcional e visual em emulador concluído; fluidez física não medida. Validação no dispositivo pessoal excluída por decisão do proprietário.
- [x] P0.2 Fila durável (aceitação automatizada concluída): captura offline, persistência antes de I/O, retomada após morte do processo/reboot, retry/cancelamento/status por item e captura em lote; conectar estados reais de download, extração, gravação e fila à UI. R06: fundação Room v6 e WorkManager implementada, transação de conclusão, lease, retry e cancelamento; testes novos em validação. R07: Capture Sheet ligada à fila, 66/66 JVM incluindo migração 5→6. R09: integração Android 135 aprovada (11/11 incluindo force-stop e reconexão); 136 teve duas falhas de consulta semântica do histórico, corrigidas com scroll por chave na árvore não mesclada. Painel com contornos editoriais e teste de aceitação manual/cancelamento em validação. R08: painel com pendências/histórico, retry, cancelamento confirmado, abertura de artigo salvo e entrada manual/legada via fila. R10: 137 preflight 68/68 e previews revisados; lote manual de até 20 URLs, validação integral, deduplicação e persistência atômica/idempotente implementados. R11: 137 integral aprovado (12/12 Android); 138 70/72 JVM, corrigida semântica do botão desativado. Limpeza confirmada de histórico terminal e formulário adaptativo implementados. R12: 73/73 JVM e previews revisados no run 139; build bloqueada por Bitwarden HTTP 503, reexecução dos jobs falhos iniciada. Aceitação Android do lote, limpeza e reboot pendente. R13: retry 139.2 recuperou Bitwarden, aprovou lint, assinatura e compilou APK interno (artifact 16937845232); preview de URL inválida revisado, ação desativada e erro visível nos dois temas. Aceitação Android 139.2 aprovou 12 cenários, mas a entrada sintética do lote perdeu parte da terceira URL; validação rejeitou corretamente. R14 fortalece automação com verificação do valor completo e testes de edição real do campo; lote, limpeza e reboot aguardam novo gate. R15: build 140 preflight 73/73, previews de edição real aprovados; build bloqueada por Bitwarden HTTP 504 na recuperação de assinatura. Reexecução dos jobs falhos solicitada, gate Android pendente. R16: tentativa 140.2 concluiu build, lint e assinatura; APK interno artifact 16938137716. Gate Android em execução, ainda sem resultado de lote/limpeza/reboot. R17: run 140.2 integral aprovado, 73/73 JVM e 15/15 Android, lote/limpeza/reboot e artigo preservado comprovados (artifact 16941095341); um ANR externo do Launcher tratado conforme protocolo; sem prova física.
- [ ] P0.3 (ativa; R17: decodificação BOM/HTTP/meta e redirecionamentos HTTP estritos, 79/79 JVM; R18: proteção de estruturas na preparação do Markdown; R19: 142 com 80/82 JVM, duas falhas de visibilidade da segunda coluna; largura compacta e harness de entrada individual revisados; R20: previews 143 confirmam tabela/código visíveis, 80/82 JVM; matcher de célula normalizado e quebra de texto longa implementados, R21: build 144 aprovou 82/82 JVM e previews multilinha; fallback semântico estático conservador implementado, testes pendentes; R22: build 145 falhou na nulabilidade de Element do Ksoup, corrigida; build 144 Android parou após sete cenários com coordenadas desatualizadas durante morph do cartão salvo, harness agora exige ação estável; novo teste de retry com Klead real; R23: 146 aprovou 89/89 JVM, fallback semântico 7/7; renderização local de HTML com JS inline implementada; R24: 146 integral aprovado, 17/17 Android, tabela/código persistidos e português com redirect comprovados; gate dinâmico reforçado com persistência/proveniência e timeout sem artigo vazio; R25: 147 aprovou 94/94 JVM e APK assinado, gate Android em execução; 148 pendente; contrato Core atualizado; R26: 147 passou 17 cenários, falhou na captura JS; carga data/base64, viewport limitado e diagnóstico por estágio implementados; R27: 148 aprovou 94/94 JVM e build; inserção CSP antes de markup não confiável e regressão de head falso implementadas; R28: 148 Android passou 14 cenários, bloqueado por ANR do System UI após reboot (artigo visível atrás do diálogo); 149 aprovou 95/95 JVM, build em execução; recuperação limitada do diálogo e diagnóstico dinâmico persistente no harness; R29: 149 APK assinado e gate Android em execução, 150 na fila; contrato Core revisado; R30: 149 parou após 14 cenários por dump XML no reboot, 150 96/96 JVM e APK compilado; preserva escopo de reboot e adiciona retry limitado de árvore, antecipa fixture dinâmico sem remover regressões) Fallback limitado para páginas JavaScript, tabelas, código, redirects e HTML malformado; não contornar autenticação/paywalls.
- [ ] P0.4 Offline completo: descobrir e baixar imagens/assets, limites, integridade, deduplicação, mapeamento local, limpeza, retry de faltantes, sincronização e indicador de completude; testar modo avião após reinício/cache eviction.
- [ ] P0.5 Robustez: duplicatas canônicas sem eliminar parâmetros significativos, escritas interrompidas, cancelamento, migrações, bibliotecas grandes, concorrência, recuperação de snapshots/órfãos e testes físicos.
- [ ] P0.6 Sync V2 e OAuth: validar estado atual da autenticação; dois dispositivos, conflitos, tombstones, upload/download interrompido, isolamento de conta, restauração de mídia, latência/memória. Não apagar dados para testar.

## P1 — Folio Library
- [ ] Favoritos persistentes por artigo e sincronizados.
- [ ] Coleções temáticas muitos-para-muitos; tags personalizadas e filtros combináveis.
- [ ] Coleções inteligentes: não lidos, curtos, favoritos, anotados, autores.
- [ ] Busca global de texto completo via SQLite FTS (artigos, notas, destaques), ranking, trechos e salto à ocorrência.
- [ ] Seleção múltipla e arquivar/excluir/organizar/exportar em lote; gestão de duplicatas.

## P1 — Folio Reader
- [x] Leitor virtualizado Compose MP, cache AST em memória/disco, tipografia básica, restauração de posição; índice, busca interna, tempo estimado, TTS e controles contextuais implementados.
- [ ] Modo imersivo com gesto de retorno dos controles; régua de leitura, marcadores em várias posições, presets de tipografia/margens/espaçamento e tema sépia.
- [ ] Imagens em tela cheia, zoom, compartilhamento/salvamento; links internos contextuais e notas de rodapé.
- [ ] Dicionário, tradução de seleção/artigo com original preservado, rolagem automática com velocidade ajustável.
- [ ] Narração: miniplayer persistente, acompanhamento do trecho, MediaSession e controles Android/background; validar recursos atuais de voz/velocidade/temporizador.

## P1 — Folio Knowledge
- [x] Destaques inline, notas Room/Sync V2, seleção contextual, remoção, biblioteca de anotações e swipe com confirmação implementados.
- [ ] Cores de destaque com significados personalizáveis, comentar sem perder destaque, tags de anotações, filtros artigo/data/cor/assunto.
- [ ] Âncoras resistentes a trechos repetidos/reprocessamento; manter citações e sincronização; exportar com autor, título e URL; cartões editoriais compartilháveis.
- [ ] Revisão periódica opcional e redescoberta de destaques esquecidos.

## P2 — Folio Daily
- [ ] Seleção editorial da própria biblioteca: leituras interrompidas, artigos esquecidos, destaque do dia e sugestões pelo tempo disponível.
- [ ] Sem competição, sequências obrigatórias ou notificações excessivas; preferências e lembretes opt-in; não reintroduzir card de continuar leitura na biblioteca sem aprovação.

## P2 — Folio Everywhere
- [ ] Extensão Chrome/Firefox para capturar no computador; importação Pocket e favoritos HTML, vários links; avaliar PDF/EPUB como formatos de entrada.
- [ ] Integração Orbit (salvar página), Lens (texto/OCR), Hub (leituras/coleções/destaques), Updates (distribuição). Sem builds cruzadas ou mudanças em outros repositórios sem autorização.

## P0/P1 — Propriedade e recuperação dos dados
- [ ] Backup ZIP independente do Drive, Markdown compatível com Obsidian, exportação de artigos e citações, backup criptografado opcional e restauração verificada com anotações.
- [ ] Controle de armazenamento, lixeira recuperável, diagnóstico transparente de sync; avaliar PDF/EPUB export; testar restore sem Drive.

## P3 — Folio Intelligence (após Core e Library)
- [ ] IA opcional: resumo, conceitos principais, perguntas fundamentadas e referenciadas no artigo, conexões entre ideias, busca semântica, tags/recomendações, tradução e explicação.
- [ ] Local-first quando viável; serviço externo apenas opcional, consentimento explícito, privacidade, original preservado.

## Engenharia e design transversal
- [ ] Otimizar superfícies opacas, estados de progresso/scroll, Markdown e integração Morphing sem duplicar o motor óptico. Refatoração do motor na main do Design System por agente separado; não avançar pin automaticamente.
- [ ] Decompor MainActivity gradualmente em telas, estado e ViewModels; acessibilidade, fontes ampliadas, layouts adaptativos, tablets/dobráveis, erros/vazios/loading, documentação atualizada.
- [ ] Testes proporcionais e previews reais claro/escuro; gate de distribuição completo (JVM, Roborazzi, lint, assinatura e digest) encadeado em Actions; validar fluidez física, offline e restauração antes de marcar como concluído.
- [ ] Sem backend Go/S3 desnecessário. Preservar arquitetura local-first, dados e ID do app.

**Ordem de execução:** correção Share Capture Sheet; confiabilidade de captura/offline; coleções/tags e busca; evolução de destaques; leitura imersiva; propriedade dos dados; Daily/Everywhere; Intelligence. Ajustar prioridade conforme dependências sem apagar itens aprovados.
