# ADR-0001 — Arquitetura Local-First

- **Identificador:** ADR-0001
- **Título:** Arquitetura Local-First
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
O Reader Local-First deve permitir leitura de artigos sem depender de conexão com a internet, mantendo cópias locais dos dados nos dispositivos.

## Problema
Como garantir que o aplicativo funcione offline e que o servidor seja secundário (apenas sincronização e backup)?

## Alternativas avaliadas
1. **Arquitetura cloud-first:** dados residem principalmente no servidor; dispositivos são clientes finos.
   - Vantagem: simples de implementar inicialmente.
   - Desvantagem: não funciona offline, depende do servidor para leitura.
2. **Arquitetura local-first:** dispositivos mantêm cópias locais; servidor sincroniza e faz backup.
   - Vantagem: funciona offline, controle local dos dados.
   - Desvantagem: maior complexidade de sincronização e resolução de conflitos.

## Decisão
Adotar arquitetura **local-first** (proposta, não aprovada).

## Justificativa
Alinha-se à decisão confirmada pelo usuário de priorizar disponibilidade offline e controle local dos dados.

## Consequências positivas
- Funciona sem internet.
- Leitura rápida (dados locais).
- Usuário possui seus dados localmente.

## Consequências negativas
- Complexidade de sincronização bidirecional.
- Necessidade de resolução de conflitos.
- Mais lógica no cliente.

## Componentes afetados
- Extensão do navegador.
- Aplicativo Android.
- Backend.
- Banco de dados local (IndexedDB, Room).

## Referências
- [Arquitetura Geral](../../03 - Arquitetura/Arquitetura Geral.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #arquitetura`
