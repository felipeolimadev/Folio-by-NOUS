# Registro de Decisões Técnicas (ADR)

Este documento lista todas as decisões de arquitetura do projeto Reader Local-First.

Cada decisão tem um arquivo individual em `07 - Decisões/ADR/`.

## Estados
- **proposta**: recomendação ainda não aprovada.
- **aceita**: decisão aprovada pelo usuário.
- **rejeitada**: alternativa descartada.
- **substituída**: decisão que foi substituída por outra.

## Lista de ADRs

| ADR | Título | Estado | Área |
|-----|--------|--------|------|
| ADR-0001 | Arquitetura Local-First | proposta | arquitetura |
| ADR-0002 | Formato canônico JSON + Markdown | proposta | dados |
| ADR-0003 | Readability + Turndown para captura | proposta | captura |
| ADR-0004 | Firecrawl Local como extração alternativa | proposta | captura |
| ADR-0005 | Backend em Go | proposta | backend |
| ADR-0006 | SQLite no servidor | proposta | backend |
| ADR-0007 | Sincronização baseada em eventos | proposta | sincronização |
| ADR-0008 | Object Storage compatível com S3 | proposta | infraestrutura |
| ADR-0009 | Estratégia de criptografia | proposta | segurança |
| ADR-0010 | Formato de armazenamento de imagens | proposta | recursos |

> **Importante:** todas as ADRs acima estão com estado `proposta`. Nenhuma foi aprovada formalmente ainda. Não transforme uma recomendação em decisão aprovada sem registro explícito de aprovação.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #decisoes #adr`
