# ADR-0005 — Backend em Go

- **Identificador:** ADR-0005
- **Título:** Backend em Go
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
O servidor precisa de uma API REST para sincronização e backup.

## Problema
Qual linguagem usar para o backend?

## Alternativas avaliadas
1. **Go:** compilado, concorrência nativa, desempenho.
   - Vantagem: rápido, binário único, fácil de deployar.
   - Desvantagem: ecossistema menor que Node/Python para alguns casos.
2. **Node.js / TypeScript:** mesma linguagem da extensão.
   - Vantagem: reuso de conhecimento.
   - Desvantagem: desempenho menor para tarefas intensivas.
3. **Python:** boa para dados/IA.
   - Vantagem: rico ecossistema.
   - Desvantagem: desempenho e deploy um pouco mais pesados.

## Decisão
Adotar Go para o backend (proposta, não aprovada).

## Justificativa
Desempenho, simplicidade de deploy (binário único) e adequação para uma API REST de sincronização.

## Consequências positivas
- Alta performance.
- Deploy simples.
- Boa concorrência para muitos dispositivos.

## Consequências negativas
- Time de desenvolvimento precisa aprender Go (se não dominar).

## Componentes afetados
- Backend.

## Referências
- [Infraestrutura](../../03 - Arquitetura/Infraestrutura.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #backend`
