# Roadmap — Reader Local-First

O roadmap abaixo é uma **proposta** sujeita a revisão. Os marcos podem ser reordenados conforme dependências técnicas forem descobertas.

## M0 — Fundação documental
- Vault organizado com estrutura de documentação.
- Arquitetura documentada (componentes, fluxo de dados, infraestrutura).
- Requisitos funcionais e não funcionais definidos.
- Contratos de dados planejados (ArticleDocument, LibraryEntry, Asset, etc.).
- Canvas criado.
- **Critério de conclusão:** todos os documentos obrigatórios da estrutura existem e estão interligados.

## M1 — Modelo universal de dados
- ArticleDocument definido e validado.
- LibraryEntry definido e validado.
- Asset definido e validado.
- JSON Schemas formais (propostos).
- Exemplos de importação e exportação.
- Testes de validação dos contratos.
- **Critério de conclusão:** exemplos JSON válidos para cada entidade e validação de schema funcionando.

## M2 — Captura local no navegador
- Extensão para Chrome e Firefox.
- Readability para extração de conteúdo principal.
- Turndown para conversão HTML → Markdown.
- IndexedDB para armazenamento local da extensão.
- Captura automática (uma única ação).
- Biblioteca local da extensão.
- **Critério de conclusão:** usuário consegue salvar um artigo pela extensão e lê-lo offline no navegador.

## M3 — Leitor Android offline
- Aplicativo Android (Kotlin + Jetpack Compose propostos).
- Banco Room/SQLite local.
- Renderização de Markdown.
- Leitura sem internet.
- Gerenciamento de biblioteca (favoritos, tags, arquivamento).
- **Critério de conclusão:** usuário consegue ler um artigo salvo no Android totalmente offline.

## M4 — Backend e sincronização
- API REST + HTTPS.
- Cadastro e autenticação de dispositivos.
- Eventos de sincronização (SyncEvent).
- Confirmações de recebimento (ACK).
- Sincronização bidirecional.
- Retentativas e fila persistente.
- **Critério de conclusão:** artigo salvo no computador aparece no celular (e vice-versa) após conexão.

## M5 — Recursos e armazenamento
- Imagens otimizadas (AVIF/WebP propostos).
- Compressão (Zstandard proposta).
- Deduplicação de conteúdo e assets.
- Object Storage compatível com S3.
- Controle de espaço de armazenamento.
- **Critério de conclusão:** artigos com imagens são sincronizados com assets locais e backup funcionando.

## M6 — Segurança e recuperação
- Criptografia de backup (AES-256-GCM ou XChaCha20-Poly1305 propostas).
- Chaves de recuperação.
- Backup incremental e criptografado.
- Restauração em dispositivo novo.
- Testes de segurança.
- **Critério de conclusão:** backup pode ser restaurado em dispositivo novo com validação de integridade.

## M7 — Estabilização
- Testes de integração.
- Testes de falhas de rede.
- Performance.
- Acessibilidade.
- Deploy.
- Preparação para lançamento.
- **Critério de conclusão:** app estável, testado e pronto para uso por usuários piloto.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #roadmap #planejamento`
