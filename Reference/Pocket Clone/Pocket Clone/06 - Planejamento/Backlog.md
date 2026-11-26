# Backlog — Reader Local-First

Todas as tarefas estão com estado `planejado` ou `backlog`. Nenhuma foi iniciada.

## Fundação documental
- [ ] TASK-001 — Estruturar vault e pastas do projeto
- [ ] TASK-002 — Documentar visão do produto e escopo MVP
- [ ] TASK-003 — Definir requisitos funcionais (FR-001 a FR-011)
- [ ] TASK-004 — Definir requisitos não funcionais (NFR-001 a NFR-012)
- [ ] TASK-005 — Documentar arquitetura geral e componentes
- [ ] TASK-006 — Definir contratos de dados (ArticleDocument, LibraryEntry, Asset)
- [ ] TASK-007 — Criar Canvas — Mapa Geral
- [ ] TASK-008 — Criar modelos de tarefa e ADR

## Modelo de dados
- [ ] TASK-009 — Validar exemplos JSON de ArticleDocument
- [ ] TASK-010 — Validar exemplos JSON de LibraryEntry
- [ ] TASK-011 — Validar exemplos JSON de Asset
- [ ] TASK-012 — Criar JSON Schemas formais (propostos)
- [ ] TASK-013 — Definir estratégia de versionamento e migrações

## Extensão do navegador
- [ ] TASK-014 — Criar esqueleto da extensão Chrome/Firefox
- [ ] TASK-015 — Integrar Readability para extração de conteúdo
- [ ] TASK-016 — Integrar Turndown para conversão HTML → Markdown
- [ ] TASK-017 — Implementar armazenamento local em IndexedDB
- [ ] TASK-018 — Implementar fila de operações pendentes
- [ ] TASK-019 — Implementar captura automática com uma ação

## Extração de artigos
- [ ] TASK-020 — Testar extração em páginas com JavaScript (Firecrawl Local proposta)
- [ ] TASK-021 — Testar extração em páginas sem conteúdo principal
- [ ] TASK-022 — Testar extração de imagens e assets
- [ ] TASK-023 — Testar extração de tabelas e blocos de código

## Aplicativo Android
- [ ] TASK-024 — Criar esqueleto do app (Kotlin + Compose propostos)
- [ ] TASK-025 — Implementar banco Room para biblioteca local
- [ ] TASK-026 — Implementar renderização de Markdown
- [ ] TASK-027 — Implementar interface de leitura minimalista
- [ ] TASK-028 — Implementar gerenciamento de biblioteca (favoritos, tags, arquivamento)
- [ ] TASK-029 — Implementar leitura offline completa

## Backend
- [ ] TASK-030 — Criar API REST em Go (proposto)
- [ ] TASK-031 — Implementar cadastro e autenticação de dispositivos
- [ ] TASK-032 — Implementar eventos de sincronização (SyncEvent)
- [ ] TASK-033 — Implementar confirmações de recebimento (ACK)
- [ ] TASK-034 — Implementar filas persistentes de eventos

## Sincronização
- [ ] TASK-035 — Implementar sincronização bidirecional básica
- [ ] TASK-036 — Implementar retry automático em falha de conexão
- [ ] TASK-037 — Implementar idempotência de eventos
- [ ] TASK-038 — Definir estratégia de resolução de conflitos (ADR necessário)

## Otimização de imagens
- [ ] TASK-039 — Baixar e otimizar imagens (AVIF/WebP propostos)
- [ ] TASK-040 — Implementar deduplicação de assets por hash
- [ ] TASK-041 — Controlar espaço de armazenamento local

## Segurança
- [ ] TASK-042 — Definir algoritmo de criptografia (ADR necessário)
- [ ] TASK-043 — Implementar backup criptografado
- [ ] TASK-044 — Implementar geração de chave de recuperação
- [ ] TASK-045 — Implementar restauração em dispositivo novo

## Backup
- [ ] TASK-046 — Integrar Object Storage compatível com S3 (proposto)
- [ ] TASK-047 — Implementar backup incremental
- [ ] TASK-048 — Validar integridade com SHA-256

## Testes
- [ ] TASK-049 — Criar estratégia de testes
- [ ] TASK-050 — Testes de captura (páginas com/sem conteúdo, JS, tabelas, código)
- [ ] TASK-051 — Testes de leitura offline
- [ ] TASK-052 — Testes de sincronização (PC ↔ celular, eventos duplicados, falha de rede)
- [ ] TASK-053 — Testes de backup e restauração
- [ ] TASK-054 — Testes de segurança e criptografia

## Deploy
- [ ] TASK-055 — Configurar proxy reverso Caddy (proposto)
- [ ] TASK-056 — Configurar CI/CD para build do app e backend
- [ ] TASK-057 — Deploy em ambiente de homologação
- [ ] TASK-058 — Preparar lançamento para usuários piloto

## Publicação
- [ ] TASK-059 — Publicar extensão na Chrome Web Store
- [ ] TASK-060 — Publicar app na Google Play Store (ou distribuição alternativa)
- [ ] TASK-061 — Documentar instruções de instalação para usuários

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #backlog #planejamento`
