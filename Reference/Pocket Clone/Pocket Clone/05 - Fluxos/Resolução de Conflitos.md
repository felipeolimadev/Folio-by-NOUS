# Fluxo — Resolução de Conflitos

## Descrição
Quando o mesmo artigo é modificado em dois dispositivos diferentes antes da sincronização, o sistema deve resolver o conflito sem perder dados.

## Diagrama (Mermaid)

```mermaid
flowchart TD
    A[Dispositivo A modifica artigo X] --> B[Dispositivo B modifica artigo X]
    B --> C[Ambos enviam SyncEvent ao backend]
    C --> D[Backend detecta conflito na mesma versão]
    D --> E[Aplica estratégia de resolução proposta]
    E --> F[Grava versão vencedora]
    F --> G[Notifica dispositivos sobre a resolução]
    G --> H[Dispositivo perdedor atualiza localmente]
```

## Entradas
- Dois ou mais SyncEvents referentes ao mesmo artigo com timestamps ou versões diferentes.
- Conteúdo divergente do mesmo ArticleDocument ou LibraryEntry.

## Saídas
- Uma versão vencedora do artigo/estado.
- Registro do conflito e da resolução (para auditoria).
- Atualização propagada para todos os dispositivos.

## Componentes envolvidos
- Backend API (Go, proposta).
- Banco SQLite do servidor (proposto).
- Clientes (extensão e Android).

## Erros possíveis
- Perda de dados de um dos dispositivos.
- Loop de sincronização se o conflito não for resolvido de forma determinística.
- Inconsistência entre dispositivos após a resolução.

## Condições de sucesso
- Conflito resolvido de forma determinística.
- Nenhum dado é perdido silenciosamente.
- Todos os dispositivos convergem para o mesmo estado.

## Cenários negativos
- **Edição simultânea do conteúdo:** aplicar estratégia "último escreve vence" por timestamp, ou mesclar campo a campo (a definir via ADR).
- **Edição simultânea de estado de leitura:** priorizar o estado mais recente.
- **Exclusão em um dispositivo e edição em outro:** tratar exclusão como prioridade, ou manter o artigo e avisar o usuário (a definir).

> **Nota:** a estratégia definitiva de resolução de conflitos ainda não foi decidida e deve ser registrada em um ADR antes da implementação da sincronização.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #fluxos #conflitos`
