# Monitoramento — Reader Local-First

## O que será monitorado (proposto)
- Disponibilidade da API do backend.
- Taxa de sucesso de sincronização (ACK recebido).
- Erros de captura na extensão.
- Falhas de backup e restauração.
- Uso de armazenamento no Object Storage.

## Alertas (propostos)
- API fora do ar.
- Falha repetida de sincronização em um dispositivo.
- Backup falhou.
- Erro de autenticação/criptografia.

## Observações
- Nenhuma ferramenta de monitoramento foi escolhida ainda.
- Métricas específicas serão definidas conforme a implementação avança (NFR-010 desempenho ainda sem limites numéricos definidos).

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #operacao #monitoramento`
