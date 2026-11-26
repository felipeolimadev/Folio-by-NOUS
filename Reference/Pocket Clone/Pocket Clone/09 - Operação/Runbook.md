# Runbook — Reader Local-First

## Procedimentos operacionais

### Falha de sincronização
1. Verificar se o backend está online.
2. Verificar conectividade de rede do dispositivo.
3. Verificar fila de operações pendentes no dispositivo.
4. Tentar sincronização manual.

### Backup falhou
1. Verificar espaço disponível no Object Storage.
2. Verificar credenciais de acesso ao storage.
3. Verificar logs do backend.
4. Reexecutar backup manualmente.

### Restauração falhou
1. Validar chave de recuperação informada.
2. Validar integridade do backup (SHA-256).
3. Verificar versão do formato de backup vs. versão do app.
4. Se corrompido, usar backup anterior válido.

### Artigo não aparece em outro dispositivo
1. Verificar se o dispositivo de origem enviou o evento (ACK recebido).
2. Verificar se o dispositivo de destino consultou eventos pendentes.
3. Verificar WorkManager (proposto) no Android.
4. Verificar notificações FCM (propostas).

## Observações
- Este runbook será expandido conforme a implementação avança e problemas reais forem encontrados.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #operacao #runbook`
