# Componentes

## Extensão de navegador (Chrome + Firefox)

**Responsabilidades:**
- Capturar a aba atual com uma única ação.
- Extrair conteúdo principal (Readability proposta).
- Converter HTML para Markdown (Turndown proposto).
- Capturar metadados (título, autor, data, URL, imagens).
- Armazenar artigos na fila local (IndexedDB).
- Enviar artigos para o backend quando houver conexão.
- Retry automático de operações pendentes.

**Dependências propostas:** Mozilla Readability, Turndown, IndexedDB.

**Contrato:** expõe artigos no formato canônico (JSON + Markdown) para o backend.

---

## Aplicativo Android

**Responsabilidades:**
- Interface de leitura minimalista (Compose proposta).
- Banco de dados local (Room/SQLite).
- Gerenciamento da biblioteca (favoritos, tags, arquivamento).
- Leitura offline de artigos e imagens locais.
- Sincronização em background (WorkManager proposto).
- Download e gerenciamento de assets (imagens).
- Controle de espaço de armazenamento.

**Dependências propostas:** Jetpack Compose, Room, WorkManager.

**Contrato:** consome a API REST do backend; armazena no formato canônico local.

---

## Backend (Go, proposto)

**Responsabilidades:**
- API REST + HTTPS para upload/download de artigos.
- Autenticação e cadastro de dispositivos.
- Gerenciamento de eventos de sincronização (SyncEvent).
- Confirmação de recebimento (ACK) de eventos.
- Filas persistentes de eventos.
- Geração e gerenciamento de backups criptografados.

**Dependências propostas:** Go, SQLite, Object Storage S3, Caddy (proxy), Zstandard, criptografia.

**Contrato:** expõe endpoints REST; armazena eventos persistentes; disponibiliza backup.

---

## Serviços auxiliares

| Serviço | Papel | Status |
|---|---|---|
| Firecrawl Local | Extração alternativa para páginas com JavaScript | Proposto |
| Firebase Cloud Messaging | Notificações push de novos artigos | Proposto |
| Object Storage (S3) | Armazenamento de backups e assets | Proposto |
| Caddy | Proxy reverso, terminação TLS | Proposto |
| Zstandard | Compressão textual | Proposto |
| AES-256-GCM / XChaCha20-Poly1305 | Criptografia de backup | Proposto |

## Limites de cada componente
- A extensão não funciona sem navegador.
- O aplicativo Android não roda em outras plataformas (escopo atual).
- O backend requer infraestrutura de servidor (Caddy, storage, banco).
- O Object Storage depende de provedor externo ou auto-hospedado.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #arquitetura #componentes`
