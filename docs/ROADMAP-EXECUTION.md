# Folio — execução autônoma e aceite por feature

## Contrato
- Branch: test/folio-roadmap, criada a partir de 0916a4b12903c3ebca36dbf44d3a49df95502d0f (main).
- Roadmap normativo: TODO.md; painel https://chatgpt.com/space/page_9191a950ffc08191bb9367b1445b3f25.
- Nunca usar Android pessoal; Roborazzi e emulador descartável do Actions. Nenhuma publicação de teste no canal main. Não mesclar sem autorização.
- Continue: revisar evidência do SHA mais recente, corrigir, validar, atualizar e só avançar com gate da feature aprovado.

## Gate 10/10
1. Escopo funcional completo, sem comportamento simulado.
2. Estados normal/vazio/carregamento/erro/retry/cancelamento aplicáveis.
3. Persistência, segurança e compatibilidade dos dados; migração/sync quando aplicável.
4. NOUS Design System remoto e identidade editorial do Folio.
5. Usabilidade, feedback e layouts adaptativos.
6. Acessibilidade (semântica, contraste, toque, texto ampliado, redução de movimento/transparência).
7. Motion fluido, reversível/interrompível quando aplicável, sem trabalho óptico redundante.
8. Desempenho: benchmark comparável onde relevante, sem alegar resultados de GPU física a partir de SwiftShader.
9. Regressão: testes dirigidos, suíte integral e lint na aceitação; integração Android no emulador quando pertinente.
10. Evidência: previews reais claro/escuro, relatórios, commit e painel atualizados.

Um critério não aplicável precisa de justificativa. Sem evidência não marcar aprovado. Restrições físicas e integrações que exigem uma conta real ficam explícitas; não acessar dados pessoais nem simular validação. Se um requisito indispensável ficar bloqueado, registrar a causa e executar somente trabalho independente da própria feature até resolver.

## R01 — P0.1 Share Capture Sheet (ativa)

Baseline b89f1ff / CI 49629417226: 56 testes JVM, zero falhas, oito PNGs reais de captura/sucesso/cápsula/erro (claro/escuro), revisão visual realizada. APK 126.1 foi publicado anteriormente na branch histórica. Roborazzi usava redução de movimento e fundo de teste: não confirma integração com outro app nem animação real.

Nesta rodada: configuração da branch, gates e aceitação em Android emulado. Verificar captura de texto sem rede, retorno ao app de origem, abertura do artigo persistido por ID, biblioteca, erro de entrada inválida e screenshots reais da Activity translúcida. O fluxo usa superfícies Folio econômicas, não refração fictícia de pixels de outro app. Não introduzir fila durável nesta etapa; pertence a P0.2.

Status: **em validação**, não 10/10. Run 128: preflight JVM integral, APK e assinatura aprovados; primeiro teste de emulador não identificou o estado final. Run 129: ACTION_SEND foi resolvido, o texto foi salvo e Abrir agora iniciou MainActivity; o harness confundiu o título do cartão com o Reader e usou package-scoped am start. Run 130 corrigiu o harness e confirmou, com screenshot real, o Reader e o corpo do artigo após Abrir agora. Também revelou um defeito real: ao compartilhar novamente com MainActivity existente, Android reutiliza a tarefa do Folio e não inicia ShareOverlayActivity, trazendo MainActivity para frente. Causa: afinidade de tarefa padrão da Activity de captura. Correção aplicada nesta rodada: taskAffinity vazio e exclusão de recents preservada, isolando a captura numa tarefa transitória para manter o app de origem visível e restaurar sua tela ao fechar. A validação repetida do cenário com MainActivity já aberta é obrigatória antes de aprovar P0.1. Próxima feature: P0.2 somente após todos os gates de P0.1. Validação no Poco fora do escopo autorizado.

### Gate complementar R01

A aceitação agora inclui HTTP 404 controlado, retry explícito com HTML real, extração Klead, abertura do texto renderizado, deduplicação por URL, tema escuro e font_scale 1.3. O servidor é local ao runner e encaminhado apenas ao emulador descartável via adb reverse; não usa conta ou site externo. O timeout de acessibilidade real do Android amplia a janela de inspeção da cápsula sem modificar timers de produção. Metadados da confirmação são best effort após o commit, calculados em IO; a estimativa de leitura evita uma alocação por palavra. P0.1 permanece aberta até o gate passar.

Run 131: preflight, lint, APK e assinatura aprovados. O gate foi bloqueado por ANR do Pixel Launcher do emulador (artefato 16928176993, failure-screen.png); o cartão do Folio com "Artigo salvo" está visível atrás do diálogo. Não equivale a falha de captura nem a aprovação do fluxo. O harness agora registra e fecha somente esse diálogo externo exato, com limite de duas ocorrências, nunca um ANR/crash do Folio. O gate continua exigindo as interações reais e evidências.

### R03 — Acessibilidade e evidências

Run 132 (ff40360): suíte integral 57/57, sem falhas/erros/ignorados, oito previews Roborazzi conferidos (artifact 16928227630). A revisão do DS .13 identificou altura fixa em GlassPill e maxLines=1 em GlassTextAction. A Capture Sheet passa a empilhar ações em largura inferior a 320 dp ou fonte ≥1,5×, usar GlassPill remoto com altura proporcional e labels que podem quebrar linha; cápsula clicável com mínimo 48 dp. Testes 320 dp/2× claro e escuro verificam alcance e callbacks de todas as ações e exportam novos previews. Cancelamento durável e estados de fila seguem P0.2; fechar durante processamento não é promessa de execução em segundo plano. Aprovação de acessibilidade, emulador e P0.1 ainda pendentes.

### R04 — Integração aprovada e acabamento acessível

Run 132 (ff40360) concluiu preflight, lint, assinatura e os nove cenários Android; results.json sem falhas e zero ANRs externos (artifact 16929295643). Capturas reais: confirmação, cápsula, leitor, biblioteca, retorno ao app de origem, entrada inválida, HTTP 404, retry/extração Klead e deduplicação em modo escuro com font_scale 1.3. Run 133 preflight 59/59 (artifact 16927589478), mas os PNGs a 320 dp/2× revelam status cortado após rolar até as ações. Correção: layout compacto para fonte ampliada, status e ações fixos quando há altura suficiente, prévia rolável; janelas muito baixas mantêm rolagem integral. Testes reforçam visibilidade do status e ações e cobrem janela 320×360 dp. P0.1 segue em validação até os novos resultados, sem aprovação física.

### R05 — Revisão de evidência de acessibilidade

Run 133 (9082ff8): nove cenários Android aprovados, sem falha nem ANR externo (artifact 16929566688). Run 134 (3313c54): preflight integral 60/60, zero falhas/erros/ignorados (artifact 16931341141). Inspeção dos PNGs em 320 dp/fonte 2× confirma cabeçalhos completos, contraste e ações visíveis nos dois temas. Em 320×360 dp, a rolagem integral é deliberada para permitir alcançar todas as ações; os previews após rolagem mostram os controles. Evidência exibida no chat e painel atualizado. O candidato 3313c54 aguarda lint, APK assinado e aceitação Android; nenhuma nova alteração de código neste registro. A aprovação definitiva depende do resultado desse SHA; não repetir build por alteração documental.


### R06 — Encerramento P0.1 e início P0.2

Run 134 (3313c54) concluído com sucesso: 60/60 JVM, lint, APK assinado e 9/9 cenários Android, sem falhas/ANRs externos. Proveniência SHA 3313c54deca15985d9152e6a5a65a1e4827646ec, artefato 16930432378. Previews e screenshots reais revisados. P0.1 concluída no escopo funcional e visual em emulador; qualidade de movimento em GPU física não certificada. Sem publicação experimental nem acesso ao Poco.

P0.2 ativa: fundação da fila em Room v6 (migração aditiva 5→6), WorkManager com restrição de rede por item, recuperação periódica do intervalo entre gravação e agendamento, estados reais, lease por tentativa, conclusão atômica com artigo e outbox, retry limitado e cancelamento transacional. Payload removido em sucesso/cancelamento; IDs opacos no WorkManager. Duplicatas de URL preservam artigo existente; texto repetido intencional permanece permitido. Retry-After longo/data-form não é antecipado automaticamente nesta primeira entrega. Testes JVM de reabertura, cancelamento, falha/retry, duplicatas e política de tentativas adicionados. Ainda não há integração da UI, captura em lote, recuperação em reboot testada, migração 5→6 testada nem validação da fila no emulador. Não considerar P0.2 concluída. Próxima rodada: revisar CI, testar migração e conectar entradas/UI, mantendo regressão cumulativa de P0.1.

### R07 — Integração inicial da fila com Capture Sheet

Run 49649238978 (f9fdc0d): 65/65 testes JVM, cinco da fila, zero falhas. Capture Sheet passa a observar um item persistido; estados queued/downloading/extracting/saving/saved/failed são derivados do Room, sem percentual inventado. Fechar após registro não cancela; cancelamento explícito invalida o lease; retry reutiliza ID e payload. ID gerado localmente preservado em savedInstanceState, enqueue idempotente por ID. Testes de UI claro/escuro com estados reais modelados e callbacks; teste de migração recria schema v5 a partir do conjunto de tabelas preexistentes e verifica artigo/anotação. Harness HTTP habilita rede no emulador para satisfazer restrição do WorkManager; cenário adicional verifica fila offline, fechamento, force-stop, reabertura e reconexão. Recuperação proativa ao iniciar o app (sem cadastrar trabalho quando não há itens recuperáveis). Estado processing representa aquisição do lease antes da etapa de I/O. P0.2 permanece aberta: painel de fila, entradas manual/legada, lote, aceitação offline/reboot/process death, revisão visual e regressão do APK pendentes.

### R08 — Gerenciamento da fila

Run 135 (ac66d92): 66/66 JVM, migração 5→6 aprovada no teste, lint e APK assinado concluídos; previews queued/downloading em claro/escuro (16933000553) revisados e exibidos. Aceitação Android ainda em execução no momento da implementação do painel, que pertence à mesma P0.2. Painel lista estados reais, pendências/histórico, retry, cancelamento com confirmação e abertura de artigo existente; sem manter uma nova barra óptica permanente. Entrada na biblioteca apenas quando há pendência e pelo formulário de link a qualquer momento. Captura manual e legada usam fila; não informam artigo salvo antes de commit. Testes UI de callbacks e previews. Lote, política de retenção do histórico, reboot e aceitação cumulativa pendentes.

### R09 — Aceitação offline e refinamento do painel

Run 135 (ac66d92) integral aprovado: 66/66 JVM, lint, APK assinado e 11/11 Android, sem ANRs externos (artifact 16933401061). Capturas 19/21 mostram link em fila offline e artigo recuperado na biblioteca após fechar, force-stop, reabrir e restaurar conexão. Run 136 (c23eb79): 66/68 JVM; duas falhas em CaptureQueueSheetTest.light/dark, relatório XML informa cartão saved presente na árvore não mesclada, não encontrado no finder padrão. Previews reais pendentes/cancelamento claro/escuro (artifact 16933971110) revisados; tema claro carecia de separação visual entre cartões. Corrigido com contorno semântico Folio e tag da LazyColumn para scroll por chave, seguido de verificação do cartão e ação Abrir artigo. Gate Android adicional exercita entrada manual offline, cancelar/Manter, confirmação e histórico. Novo CI pendente. P0.2 continua aberta: lote, retenção, reboot e aprovação cumulativa.

### R10 — Captura em lote

Run 137 (c50340e): preflight 68/68, zero falhas/erros/ignorados (artifact 16934816441). Previews pendências/histórico claro/escuro revisados: contornos distinguem cartões, ação Abrir artigo disponível. Aceitação Android ainda em execução no início desta rodada. Formulário manual aceita até 20 URLs separadas por whitespace; inválida bloqueia todo o lote, duplicatas exatas normalizadas agrupadas, queries preservadas. Room persiste todo o lote em uma transação antes de agendar; IDs derivados de UUID local e URL tornam reenvio da mesma solicitação idempotente. A reparação existente recupera itens não agendados. Testes JVM de validação, reabertura/idempotência, cancelamento e UI claro/escuro. Gate Android adicional registra dois links distintos offline, agrupa duplicata e cancela cada item independentemente. Não interpreta texto compartilhado automaticamente como lote para não perder notas. Retenção, reboot, aceitação cumulativa e inspeção dos novos previews pendentes; não publicar nem acessar Android pessoal.

### R11 — Acessibilidade do lote e limpeza do histórico

Run 137 integral aprovado: 68/68 JVM e 12/12 Android, sem ANR externo (16935425701). Entrada manual offline, cancelamento com confirmação e histórico comprovados. Run 138: 70/72 JVM; dois testes do botão desativado apontaram ausência de semântica Disabled no adaptador FolioPrimaryAction. Previews do lote claro/escuro (16934009572) revisados. Corrige semântica de botão desativado, sem clique, com material econômico; formulário empilha ações com largura/fonte reduzidas e testa nó explícito. Histórico exibe somente estados terminais e pode ser limpo por confirmação até timestamp observado, preservando artigos e pendências; sem expiração automática. Testes de UI e Room verificam limite e preservação. Limpar histórico explicitamente elimina registros de idempotência terminais; reenvio posterior de um link ainda é deduplicado pelo repositório. Aceitação cumulativa do lote, limpeza e reboot adicionada ao harness Android (reinicia exclusivamente o emulador descartável, restaura adb reverse e verifica download único e artigo anterior preservado); execução e previews finais pendentes.

### R12 — Gate JVM aprovado; indisponibilidade externa

Run 139 (de7fe59): preflight integral 73/73 testes JVM, zero falhas/erros/ignorados (artifact 16937270764). Previews reais do lote e histórico terminal claro/escuro revisados e exibidos no chat. Build interrompida na recuperação do client ID OAuth pelo Bitwarden (HTTP 503); fast-feedback paralelo falhou no download do binário da action, sem executar testes. Não é regressão do aplicativo. Reexecução apenas dos jobs falhos do run 49658951983 iniciada (attempt 2), preservando o SHA e preflight aprovado. Sem mudança de código, pin, credenciais ou assinatura. Gate Android de lote, limpeza e reboot ainda pendente; P0.2 continua aberta.

### R13 — APK interno recuperado, gate Android em execução

Run 49658951983, tentativa 2, SHA de7fe59fe217fd3f516ae8dc29bb8fed9e254ad2: preflight 73/73 preservado; Bitwarden, verificação da chave unificada, validação/lint, compilação e descarte de material temporário de assinatura aprovados. APK Folio-debug-139-2.apk, artifact 16937845232 (81.972.752 bytes). Publish e runtime-diagnostic ignorados conforme perfil interno. Previews de lote inválido claro/escuro do artifact 16937270764 revisados: mensagem legível, ação desativada e acesso à fila mantido; evidência apresentada no chat. Aceitação Android em execução; ainda não há results.json nem prova de lote/limpeza/reboot para este SHA. Não iniciar P0.3, repetir build ou mudar código aprovado enquanto o gate da P0.2 permanece ativo. Contexto mestre solicitado não localizado na busca; normas do repositório e handoff Folio disponíveis. Sem acesso ao Android pessoal, sem publicação e sem mudanças em main ou dependência.

### R14 — Entrada real do lote e precisão da automação

Run 139.2 (de7fe59): 73/73 JVM, lint e APK assinado aprovados; 12 cenários Android aprovados até captura manual/cancelamento, sem ANR externo. Gate interrompido no lote: o texto real observado no EditText termina em "https://batch-one.invalid/a https://batch-two.invalid/b h", não contém a terceira URL inteira; o app rejeitou corretamente o link 3 e desativou o submit. Evidência artifact 16935658648 (results.json, failure-ui.xml e failure-screen.png), screenshot real de histórico também revisado. Não há evidência de limite de caracteres no GlassTextField remoto (.13); hipótese de perda de eventos sintéticos sob carga do emulador. Harness passa a inserir segmentos curtos, verificar o valor editável e a presença integral da duplicata antes de submeter; recuperação limitada apenas de prefixo verificado, erro em divergência. Testes JVM claro/escuro passam a editar o campo real via performTextReplacement, verificando estado integral, não apenas injetar estado do componente. Nenhum relaxamento do gate de lote, limpeza ou reboot. P0.2 permanece aberta; não avançar P0.3 antes de aprovação. Nenhuma mudança no código de produção, pin ou assinatura.

### R15 — Edição real aprovada; novo bloqueio de infraestrutura

Run 140 (e670d08): preflight integral 73/73, zero falhas/erros/ignorados; quatro testes CaptureQueueSheetTest aprovados, incluindo edição real e deduplicação em ambos os temas. Artifact 16937018744: previews reais de lote válido e inválido revisados e exibidos, texto integral, duas URLs distintas e ação desativada corretamente. Build interrompida antes da compilação ao buscar segredos de assinatura no Bitwarden (HTTP 504 Gateway Timeout); CI JVM paralelo aprovado. Reexecução dos jobs falhos solicitada no run 49664095991, preservando o SHA e preflight. git diff de7fe59..e670d08 em app/src/main e pin confirma código de produção idêntico. Não alterar assinatura/credenciais, não iniciar P0.3 e não repetir suíte aprovada. Lote/limpeza/reboot Android ainda pendentes. Sem publicação ou acesso ao Android pessoal.

### R16 — Candidato 140.2 compilado; aceitação Android em curso

Run 49664095991, tentativa 2, SHA e670d087053f13b67017406d5b1f51fe4bde4099: preflight integral 73/73 preservado, build concluída com sucesso após recuperação do Bitwarden; APK interno Folio-debug-140-2.apk (artifact 16938137716, 81.972.752 bytes), validação de distribuição artifact 16938198841. Publish ignorado conforme contrato da branch. Gate Android cumulativo em execução; sem results.json novo até a consulta. Comparação entre SHA testado e HEAD documental sem diferenças em app, tools, workflows ou pin. Previews de lote já revisados na R15; não repetir geração ou suíte por registro documental. P0.2 permanece aberta até prova do lote, limpeza e reboot. Nenhum acesso ao Android pessoal, alteração na main, publicação ou mudança de credenciais.

### R17 — P0.2 concluída; P0.3 ativa

Run 140.2 (e670d08) integral aprovado: 73/73 JVM, lint, assinatura e 15/15 cenários Android. Artifact 16941095341, SHA256 APK c9ffddb38d4fbbd5eae5478d5bedc17061b740edf3475ef71922db1267cbb0e8. Lote, limpeza de histórico e reboot comprovados; screenshots 40/56/57/59 revisados e exibidos. Um ANR externo do Pixel Launcher tratado pelo harness; failure null, sem falha do Folio. P0.2 concluída no escopo automatizado, não comprova performance física nem OAuth real. P0.3 ativa: primeira entrega endurece decodificação HTML (BOM > charset HTTP > meta no head limitado a 4096 bytes > UTF-8 válido > Windows-1252), MIME exato e somente redirects 301/302/303/307/308. Sem biblioteca nova, sem executar JS ou contornar autenticação; snapshots continuam UTF-8. Testes JVM de codificação e protocolo; novo cenário HTTP local em emulador de redirecionamento relativo e artigo português Windows-1252. Validação pendente. Fallback semântico, tabelas/código, HTML malformado e fallback JS limitado ainda pendentes.

### R18 — Preservação de estrutura no leitor e teste de extração

Run 141 (974e079): preflight integral 79/79, zero falhas/erros/ignorados (artifact 16941041989), build/lint/assinatura concluídos; aceitação Android em execução no início da rodada. Auditoria do leitor detectou que a limpeza de metadados do lead não reconhecia cercas de til, código indentado, listas, tabelas e divisores; passa a interromper a limpeza ao encontrar essas estruturas. Teste JVM de preservação e previews do Markdown real renderizado pelo componente em claro/escuro; fixture HTTP local de HTML com fechamentos omitidos, tabela e código. Aceitação verifica artigo aberto e Markdown persistido (cópia temporária Room/WAL do emulador descartável após force-stop, apenas conteúdo sintético, não publicado), exige tabela, cerca de código e exclusão de nav/footer. Não introduz parser novo nem presume que Klead passa no fixture; caso falhe, corrigir extração com base na evidência. Fallback JavaScript e gate P0.3 pendentes. Sem alteração de schema, pin ou assinatura.
