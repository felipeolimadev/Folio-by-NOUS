# ADR-0007 — Sincronização baseada em eventos

- **Identificador:** ADR-0007
- **Título:** Sincronização baseada em eventos
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
Dispositivos precisam sincronizar artigos e estados de leitura entre si.

## Problema
Qual modelo de sincronização usar?

## Alternativas avaliadas
1. **Sincronização baseada em eventos (SyncEvent):** cada mudança gera um evento com sequência.
   - Vantagem: ordem determinística, idempotência, suporte a offline.
   - Desvantagem: mais complexo que sincronização de estado completo.
2. **Sincronização de estado completo (full sync):** envia todo o estado a cada conexão.
   - Vantagem: simples.
   - Desvantagem: ineficiente para bibliotecas grandes, não detecta conflitos finos.

## Decisão
Adotar sincronização baseada em eventos (proposta, não aprovada).

## Justificativa
Suporta offline-first, permite idempotência e detecção de conflitos por sequência.

## Consequências positivas
- Funciona offline (fila local de eventos).
- Eventos duplicados são idempotentes.
- Ordem determinística via número de sequência.

## Consequências negativas
- Maior complexidade de implementação.
- Necessita de resolução de conflitos.

## Componentes afetados
- Backend, extensão, Android.

## Referências
- [Sincronização](../../05 - Fluxos/Sincronização.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #sincronizacao`
