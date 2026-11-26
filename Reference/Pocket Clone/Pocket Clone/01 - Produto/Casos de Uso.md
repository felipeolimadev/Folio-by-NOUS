# Casos de Uso

## CU-001 — Salvar artigo pelo computador
**Ator:** Usuário no navegador desktop.  
**Fluxo:**
1. Usuário acessa um artigo.
2. Ativa a extensão do navegador.
3. Extensão captura automaticamente o conteúdo principal.
4. HTML é convertido para Markdown; metadados e imagens são extraídos.
5. Conteúdo é salvo localmente (IndexedDB) e enviado ao servidor quando houver conexão.

## CU-002 — Salvar artigo pelo Android
**Ator:** Usuário no aplicativo Android.  
**Fluxo:**
1. Usuário compartilha um link para o Reader Local-First.
2. Aplicativo envia o link ao backend para processamento/captura.
3. Artigo é processado e disponibilizado na biblioteca local.

## CU-003 — Ler artigo offline
**Ator:** Usuário no Android.  
**Fluxo:**
1. Usuário abre o aplicativo sem conexão com a internet.
2. Seleciona um artigo da biblioteca local.
3. Lê o conteúdo em Markdown com imagens locais.

## CU-004 — Sincronizar entre dispositivos
**Ator:** Usuário com celular e computador.  
**Fluxo:**
1. Artigo salvo no computador é enviado ao servidor.
2. Servidor registra o evento e notifica os dispositivos vinculados.
3. Celular baixa, valida e armazena o artigo localmente.

## CU-005 — Restaurar biblioteca em dispositivo novo
**Ator:** Usuário instalando o aplicativo em um novo celular.  
**Fluxo:**
1. Usuário informa credenciais/chave de recuperação.
2. Aplicativo baixa o backup criptografado do armazenamento.
3. Biblioteca é descriptografada e restaurada localmente.

## CU-006 — Marcar artigo como lido/favorito/arquivado
**Ator:** Usuário em qualquer dispositivo.  
**Fluxo:**
1. Usuário altera o estado do artigo.
2. Alteração é sincronizada entre dispositivos.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #produto #casos-de-uso`
