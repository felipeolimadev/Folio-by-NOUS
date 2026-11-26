# Deploy — Reader Local-First

## Estratégia de deploy (proposta)
Não há deploy realizado ainda. O documento será preenchido conforme a implementação avança.

## Componentes a implantar
- Backend API (Go, proposta).
- Proxy reverso (Caddy, proposto).
- Object Storage compatível com S3 (proposto).
- Extensão para Chrome Web Store.
- Aplicativo Android para distribuição.

## Passos planejados
1. Configurar pipeline de CI/CD (TASK-056).
2. Configurar Caddy com TLS (TASK-055).
3. Fazer deploy em ambiente de homologação (TASK-057).
4. Validar em homologação.
5. Fazer deploy em produção (usuários piloto).

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #operacao #deploy`
