# Folio Core — confiabilidade da captura

> Estado da branch test/folio-roadmap, R34. Para evidências por commit e critérios de aceitação, consulte ROADMAP-EXECUTION.md e TODO.md. A main não recebeu estas entregas experimentais.

## Captura e persistência

URLs HTTP(S) validadas, deduplicação local exata do endereço original/destino, mutex de captura, download e extração fora da transação. Artigo, resultado do processador, outbox de sincronização e conclusão da fila são gravados atomicamente. O primeiro motor bem-sucedido é preservado; artigo existente não tem estado de leitura/arquivamento redefinido. O HTML original permanece em snapshot para reprocessamento. Uma falha não deve criar artigo vazio; snapshots órfãos após interrupção permanecem sujeitos à futura rotina de limpeza.

A fila Room (schema 6) registra texto ou URL antes do processamento, com lease por tentativa. WorkManager aplica restrição de rede aos links, trabalho único por item, backoff exponencial de 30 segundos e reparo periódico de 15 minutos. A abertura do aplicativo também recupera itens pendentes. Fechar a Capture Sheet não cancela um item registrado. Cancelar invalida o lease; retry manual reutiliza o item. Lotes de até 20 URLs são validados antes da transação e deduplicados dentro do lote. Limpar histórico remove somente registros terminais, não artigos.

Há limites separados no fetcher e nas tentativas do worker; não interpretar três tentativas do worker como máximo global de três requisições HTTP. Não há retry automático para TLS/protocolo, HTTP permanente ou Retry-After longo/data. Cancelamento é verificado entre leituras bloqueantes; não é garantia de interrupção instantânea de socket. Deduplicação exata não equivale a canonicalização de tracking ou merge entre dispositivos.

## Extração

- HTTP: redirects explícitos 301/302/303/307/308, até cinco saltos, URL validada a cada destino. MIME HTML/XHTML, limite de 10 MiB, BOM/HTTP/meta/UTF-8 válido/Windows-1252.
- Klead é prioritário. Fallback semântico estático tenta um único contêiner inequívoco, exclui ruído e sinais conhecidos de restrição, sem nova rede ou scripts.
- O candidato experimental adiciona fallback JavaScript local limitado para shells elegíveis de até 1 milhão de caracteres com script inline. WebView descartável, documento data/base64 de origem opaca, CSP antes do markup de terceiros, exceção de uso único para o documento data inicial exato no candidato 152, restrições de rede/navegação, file/content, storage e ausência de bridge nativa. Espera de renderização limitada a seis segundos; não é garantia de tempo total do processo ou proteção absoluta contra todo JS hostil. Não carrega a URL original nem suporta dependências externas/API. Revalida o contêiner visível e usa Klead. Não é recurso de autenticação, login ou contorno de paywall.
- O snapshot preserva o HTML originalmente baixado, não o DOM renderizado. A leitura usa o Markdown persistido; reprocessar pode repetir a renderização. Assets/imagens offline e sua integridade são P0.4, não uma capacidade já aprovada.

## Evidências e distribuição

Build 140.2: 73/73 JVM e 15/15 cenários Android (fila offline, encerramento, lote, histórico, reboot). Build 146: 89/89 JVM, 17/17 Android, incluindo Windows-1252, redirect, tabela/código persistidos. Build 147: 94/94 JVM, APK assinado e 17 cenários Android anteriores aprovados, porém falha na extração dinâmica. Build 148: 94/94 JVM e APK assinado; 14 cenários Android aprovados antes de ANR externo do System UI no reboot (artigo recuperado visível atrás do diálogo; gate não aprovado). Build 149: 95/95 JVM e APK assinado, 14 cenários Android aprovados antes de falha de leitura da árvore de acessibilidade no reboot. Build 150: 96/96 JVM, APK assinado e 17 regressões Android aprovadas; falha dinâmica com recurso bloqueado e DOM ambiguous. Build 151: 96/96 JVM, APK assinado, nove cenários Android aprovados antes do fixture dinâmico antecipado, que reproduziu o mesmo diagnóstico. Build 152: 97/97 JVM, lint e APK assinado; 13 cenários Android aprovados, incluindo extração dinâmica real, proveniência, ausência de conteúdo oculto, bloqueio de probe e timeout sem artigo vazio. O gate cumulativo falhou porque o fixture de timeout permaneceu corretamente pendente; harness agora comprova recuperação e cancela essa captura pela UI antes dos cenários independentes. P0.3 ainda não encerrada.

Na branch de roadmap, somente Actions e emuladores descartáveis, com suíte integral/lint/assinatura antes do APK interno. Publicação do canal main é ignorada. Fast feedback JVM não gera APK. Não alterar assinatura, pacote, OAuth ou pin NOUS. Validação automatizada não comprova desempenho físico nem OAuth real. Nenhum acesso ao Android pessoal.
