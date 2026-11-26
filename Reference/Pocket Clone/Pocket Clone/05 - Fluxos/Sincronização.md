# Fluxo — Sincronização

## Descrição
Artigos e estados de leitura são sincronizados entre dispositivos de forma bidirecional (celular ↔ computador), usando o servidor como intermediário para eventos de sincronização.

## Diagrama (Mermaid)

```mermaid
flowchart TD
    A[Dispositivo A salva artigo] --> B[Grava SyncEvent localmente]
    B -->|conexão| C[Envia evento para backend API]
    C --> D[Backend grava evento persistente]
    D --> E[ACK de confirmação ao dispositivo A]
    E --> F[Backend notifica dispositivos vinculados proposta FCM]
    F --> G[Dispositivo B consulta eventos pendentes]
    G --> H[Dispositivo B baixa e valida o artigo]
    H --> I[Dispositivo B armazena em Room local]
    I --> J[Dispositivo B envia ACK ao backend]
```

## Entradas
- Artigos novos ou atualizados em qualquer dispositivo.
- Mudanças de estado de leitura (lido/não lido, favorito, tags, arquivado).
- Conexão com a internet.

## Saídas
- Artigos disponíveis em todos os dispositivos vinculados.
- Estados de leitura consistentes entre dispositivos.
- Confirmação de recebimento (ACK) para cada evento.

## Componentes envolvidos
- Extensão do navegador.
- Aplicativo Android (WorkManager proposto).
- Backend API (Go, proposta).
- Banco SQLite do servidor (proposto).
- Filas persistentes de eventos no backend.
- Firebase Cloud Messaging (proposta).

## Erros possíveis
- Falha de conexão durante o envio/recebimento.
- Evento recebido duas vezes (dupplicação).
- Conflito de atualização do mesmo artigo em dispositivos diferentes.
- Artigo corrompido durante a transferência.

## Condições de sucesso
- Artigo salvo em um dispositivo aparece nos outros após conexão.
- Servidor confirma recebimento (ACK) de cada evento.
- Eventos duplicados não geram artigos duplicados (idempotência).
- Estado de leitura sincronizado entre dispositivos.

## Cenários negativos
- **Evento duplicado:** usar número de sequência (seqNumber) para ignorar eventos já processados.
- **Falha de conexão:** manter eventos em fila local e retry automático.
- **Conflito de atualização:** aplicar estratégia de "último escreve vence" ou mesclar por campo (a definir via ADR).
- **Artigo corrompido:** validar SHA-256 no recebimento e rejeitar se inválido.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #fluxos #sincronizacao`
