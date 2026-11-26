# Requisitos Funcionais

Cada requisito tem identificador estável (FR-XXX), nome, descrição, justificativa, prioridade, estado, critérios de aceitação, componentes envolvidos, testes relacionados e dependências.

Estados utilizados: `planejado`, `pronta`, `em_andamento`, `bloqueada`, `concluida`, `descartada`.

## FR-001 — Capturar artigos automaticamente
- **Nome:** Captura automática de artigos
- **Descrição:** O usuário deve conseguir salvar um artigo de qualquer dispositivo sem selecionar manualmente os elementos da página. O sistema identifica e extrai automaticamente o conteúdo principal.
- **Justificativa:** Decisão confirmada pelo usuário — captura automática é obrigatória.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Usuário salva um artigo com uma única ação na extensão/navegador.
  2. Conteúdo principal é extraído sem seleção manual de elementos.
  3. Artigo sem conteúdo principal gera aviso ao usuário (cenário negativo).
- **Componentes envolvidos:** Extensão do navegador, Mozilla Readability (proposta), Backend (proposta).
- **Testes relacionados:** Capturar artigo de página HTML; Página sem conteúdo principal; Página com JavaScript.
- **Dependências:** Modelo de dados ArticleDocument (TASK-001).

## FR-002 — Extrair o conteúdo principal
- **Nome:** Extração de conteúdo principal
- **Descrição:** O sistema identifica automaticamente a parte relevante da página (artigo), removendo anúncios, navegação, rodapé e outros elementos desnecessários.
- **Justificativa:** Decisão confirmada — foco na experiência de leitura.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Conteúdo extraído não contém barra de navegação nem rodapé da página original.
  2. Imagens do artigo principal são preservadas.
  3. Tabelas e blocos de código são mantidos na conversão.
- **Componentes envolvidos:** Extensão do navegador, Mozilla Readability (proposta), Turndown (proposta).
- **Testes relacionados:** Página com JavaScript; Página com imagens; Página com tabelas; Página com código.
- **Dependências:** FR-001.

## FR-003 — Converter conteúdo para Markdown
- **Nome:** Conversão HTML → Markdown
- **Descrição:** O conteúdo HTML extraído é convertido para Markdown, preservando formatação essencial (títulos, listas, negrito, itálico, links, imagens, tabelas, código).
- **Justificativa:** Decisão confirmada — Markdown é o formato canônico de artigos.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. HTML válido é convertido para Markdown sem perda de informação essencial.
  2. Links internos do artigo são preservados.
  3. Imagens são referenciadas como assets locais após download.
- **Componentes envolvidos:** Extensão do navegador, Turndown (proposta), Backend (proposta).
- **Testes relacionados:** Conversão de página HTML complexa; Página com código.
- **Dependências:** FR-002.

## FR-004 — Salvar artigos localmente
- **Nome:** Armazenamento local de artigos
- **Descrição:** Os dispositivos mantêm cópias locais dos artigos. A leitura não depende do servidor.
- **Justificativa:** Decisão confirmada — armazenamento local-first.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Artigo capturado é gravado no banco local do dispositivo (IndexedDB na extensão, Room no Android).
  2. Artigo está disponível para leitura sem conexão com a internet.
- **Componentes envolvidos:** Extensão do navegador (IndexedDB), Aplicativo Android (Room/SQLite).
- **Testes relacionados:** Abrir artigo sem rede; Dispositivo offline.
- **Dependências:** Modelo de dados ArticleDocument e LibraryEntry (TASK-001, TASK-002).

## FR-005 — Disponibilizar leitura offline
- **Nome:** Leitura offline
- **Descrição:** O usuário consegue ler artigos salvos sem conexão com a internet, incluindo imagens e recursos necessários.
- **Justificativa:** Decisão confirmada — disponibilidade offline é prioritária.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Aplicativo abre a biblioteca sem conexão.
  2. Artigo salvo é renderizado completamente offline (texto e imagens locais).
  3. Sincronização é retomada automaticamente quando a conexão é restabelecida.
- **Componentes envolvidos:** Aplicativo Android, Banco Room, Cache local, Download de arquivos.
- **Testes relacionados:** Abrir artigo sem rede; Página com imagens.
- **Dependências:** FR-004.

## FR-006 — Sincronizar artigos entre dispositivos
- **Nome:** Sincronização bidirecional
- **Descrição:** Artigos salvos em um dispositivo são disponibilizados nos demais dispositivos vinculados, funcionando tanto do celular para o computador quanto no sentido inverso.
- **Justificativa:** Decisão confirmada — sincronização automática entre dispositivos.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Artigo salvo no computador aparece no celular após conexão.
  2. Artigo salvo no celular aparece no computador após conexão.
  3. Servidor confirma recebimento (ACK) de cada evento.
  4. Eventos recebidos duas vezes não duplicam o artigo (idempotência).
- **Componentes envolvidos:** Backend (API Go, SQLite, eventos persistentes), Aplicativo Android (WorkManager), Extensão do navegador, Firebase Cloud Messaging (proposta).
- **Testes relacionados:** Enviar artigo PC → celular; Eventos recebidos duas vezes; Falha de conexão.
- **Dependências:** Modelo de dados SyncEvent e Device (TASK-007, TASK-008).

## FR-007 — Preservar imagens e recursos
- **Nome:** Preservação de imagens e recursos
- **Descrição:** Imagens e outros recursos necessários à leitura do artigo são baixados, otimizados e armazenados localmente.
- **Justificativa:** Leitura offline completa requer recursos locais.
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Imagens do artigo são baixadas e armazenadas como assets locais.
  2. Imagens são otimizadas (AVIF/WebP propostos).
  3. Referências no Markdown apontam para os assets locais.
- **Componentes envolvidos:** Extensão, Backend, Object Storage (proposta), Processamento de imagens.
- **Testes relacionados:** Página com imagens; Conversão e otimização de imagens.
- **Dependências:** FR-003, Modelo de dados Asset (TASK-003).

## FR-008 — Sincronizar estado de leitura
- **Nome:** Sincronização de estado de leitura
- **Descrição:** Estado de leitura (lido/não lido, posição de leitura, favorito, tags, arquivamento) é sincronizado entre dispositivos.
- **Justificativa:** Experiência consistente entre dispositivos.
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Alterar estado de leitura em um dispositivo reflete nos outros.
  2. Favoritos, tags e arquivamento são persistidos e sincronizados.
- **Componentes envolvidos:** Aplicativo Android, Extensão, Backend, Banco Room/IndexedDB.
- **Testes relacionados:** Sincronizar estado de leitura.
- **Dependências:** FR-006.

## FR-009 — Favoritos, tags e arquivamento
- **Nome:** Organização da biblioteca
- **Descrição:** O usuário pode marcar artigos como favoritos, adicionar tags e arquivar artigos para organizar a biblioteca.
- **Justificativa:** Boa organização da biblioteca de leitura.
- **Prioridade:** P2
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Usuário marca/desmarca artigo como favorito.
  2. Usuário adiciona/remove tags em um artigo.
  3. Usuário arquiva/desarquiva um artigo.
  4. Biblioteca pode ser filtrada por favoritos, tags e arquivados.
- **Componentes envolvidos:** Aplicativo Android, Extensão, Banco Room/IndexedDB.
- **Testes relacionados:** (nenhum definido ainda)
- **Dependências:** Modelo de dados LibraryEntry (TASK-002).

## FR-010 — Recuperar a biblioteca através de backup
- **Nome:** Backup da biblioteca
- **Descrição:** Uma cópia criptografada da biblioteca é mantida no armazenamento de backup configurado, permitindo recuperação.
- **Justificativa:** Decisão confirmada — backup criptografado.
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Backup incremental e criptografado é gerado periodicamente.
  2. Manifesto de backup permite verificar integridade (SHA-256).
  3. Usuário pode iniciar backup manual.
- **Componentes envolvidos:** Backend, Object Storage (proposta), Compressão (Zstandard proposta), Criptografia (proposta).
- **Testes relacionados:** Criar backup; Corrupção de arquivos; Falha durante a restauração.
- **Dependências:** Modelo de dados BackupManifest (TASK-009).

## FR-011 — Restaurar biblioteca em dispositivo novo
- **Nome:** Restauração de biblioteca
- **Descrição:** O usuário consegue restaurar a biblioteca completa em um dispositivo novo a partir do backup criptografado.
- **Justificativa:** Recuperação de falhas e troca de dispositivo.
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:**
  1. Usuário informa credenciais/chave de recuperação.
  2. Backup é baixado, descriptografado e validado (SHA-256).
  3. Biblioteca é restaurada localmente no novo dispositivo.
- **Componentes envolvidos:** Aplicativo Android, Backend, Object Storage, Criptografia.
- **Testes relacionados:** Restaurar biblioteca; Falha durante a restauração.
- **Dependências:** FR-010, Estratégia de criptografia.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #requisitos #funcionais`
