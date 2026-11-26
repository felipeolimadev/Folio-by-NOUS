# ADR-0006 — SQLite no servidor

- **Identificador:** ADR-0006
- **Título:** SQLite no servidor
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
O backend precisa de um banco de dados para eventos de sincronização e metadados.

## Problema
Qual banco de dados usar no servidor?

## Alternativas avaliadas
1. **SQLite:** arquivo local, sem servidor separado.
   - Vantagem: simples, zero configuração, adequado para uso moderado.
   - Desvantagem: não escala para escritas massivas concorrentes.
2. **PostgreSQL:** servidor dedicado.
   - Vantagem: robusto, escalável.
   - Desvantagem: mais complexo de operar.
3. **MongoDB:** NoSQL.
   - Vantagem: flexível.
   - Desvantagem: overkill para este escopo.

## Decisão
Usar SQLite no servidor (proposta, não aprovada).

## Justificativa
Simplicidade operacional e adequação para o escopo inicial do MVP.

## Consequências positivas
- Sem infraestrutura de banco separada.
- Backup simples (cópia do arquivo).

## Consequências negativas
- Limite de escalabilidade para escritas concorrentes elevadas (pode ser revisado no futuro).

## Componentes afetados
- Backend.

## Referências
- [Infraestrutura](../../03 - Arquitetura/Infraestrutura.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #backend`
