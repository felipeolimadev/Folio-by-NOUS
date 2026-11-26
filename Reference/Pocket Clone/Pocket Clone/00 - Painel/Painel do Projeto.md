# Painel do Projeto — Reader Local-First

## Visão resumida
Aplicativo de leitura de artigos da internet inspirado no Pocket, com arquitetura **local-first**: o usuário salva artigos de qualquer dispositivo, mantém a biblioteca disponível offline e sincroniza automaticamente entre dispositivos. A experiência prioriza a leitura, com interface minimalista e tipografia confortável.

## Estado atual do desenvolvimento
- Fase: **M0 — Fundação documental** (em andamento)
- Status do vault: documentação sendo estruturada
- Implementação do aplicativo: **não iniciada** (esta tarefa só produz documentação)

## Próximo marco
**M0 — Fundação documental**: vault organizado, arquitetura documentada, requisitos definidos, contratos planejados e Canvas criado.

## Próximas tarefas prioritárias
| ID | Título | Área | Prioridade | Estado |
|---|---|---|---|---|
| TASK-001 | Definir contrato ArticleDocument | dados | P0 | planejado |
| TASK-002 | Definir contrato LibraryEntry | dados | P0 | planejado |
| TASK-003 | Definir contrato Asset | dados | P0 | planejado |
| TASK-004 | Criar ADR: Arquitetura Local-First | decisões | P0 | planejado |
| TASK-005 | Definir fluxo de captura de artigos | extensão | P0 | planejado |
| TASK-006 | Definir fluxo de leitura offline | android | P0 | planejado |

## Bloqueios conhecidos
- Nenhum componente do aplicativo foi implementado ainda; não há código para inspecionar.
- Nenhuma decisão técnica foi formalmente aprovada via ADR; todas as tecnologias listadas no contexto estão marcadas como **propostas**.

## Decisões pendentes
- Confirmação definitiva da stack tecnológica (Kotlin/Compose, Go, Room, IndexedDB, etc.).
- Estratégia de criptografia (AES-256-GCM vs XChaCha20-Poly1305).
- Formato de armazenamento de imagens (AVIF vs WebP).
- Backend: Go definitivo ou alternativa.

## Links rápidos
- [[01 - Produto/Visão do Produto|Visão do Produto]]
- [[02 - Requisitos/Requisitos Funcionais|Requisitos Funcionais]]
- [[03 - Arquitetura/Arquitetura Geral|Arquitetura Geral]]
- [[06 - Planejamento/Roadmap|Roadmap]]
- [[06 - Planejamento/Backlog|Backlog]]
- [[Canvas/Mapa Geral|Canvas — Mapa Geral]]
- [[07 - Decisões/Registro de Decisões|Registro de Decisões (ADR)]]
- [[10 - Histórico/Diário de Implementação|Diário de Implementação]]

---
**Maturidade:** rascunho inicial · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first`
