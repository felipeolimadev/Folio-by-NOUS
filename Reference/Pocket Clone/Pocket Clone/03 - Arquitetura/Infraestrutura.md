# Infraestrutura

## Servidor (backend)
- Aplicação em **Go** (proposta).
- Banco de dados **SQLite** (proposto).
- Proxy reverso **Caddy** (proposto) com terminação TLS.
- Hospedagem a definir.

## Armazenamento de objetos
- **Object Storage compatível com S3** (proposto) para backups e possivelmente assets.
- Provedor ou auto-hospedagem a definir.

## Notificações
- **Firebase Cloud Messaging** (proposto) para notificar dispositivos de novos artigos.

## Compressão
- **Zstandard** (proposto) para compressão textual de artigos e backups.

## Imagens
- Formatos **AVIF / WebP** (propostos) para otimização de imagens dos artigos.

## Resumo da pilha proposta (não aprovada)
| Camada | Tecnologia | Status |
|---|---|---|
| Cliente Android | Kotlin + Jetpack Compose | Proposto |
| Banco Android | Room / SQLite | Proposto |
| Extensão | TypeScript | Proposto |
| Banco extensão | IndexedDB | Proposto |
| Extração | Mozilla Readability | Proposto |
| Conversão | Turndown | Proposto |
| Extração alternativa | Firecrawl Local | Proposto |
| Backend | Go | Proposto |
| API | REST + HTTPS | Proposto |
| Banco servidor | SQLite | Proposto |
| Proxy reverso | Caddy | Proposto |
| Notificações | Firebase Cloud Messaging | Proposto |
| Sincronização bg | WorkManager | Proposto |
| Compressão | Zstandard | Proposto |
| Imagens | AVIF / WebP | Proposto |
| Armazenamento | Object Storage S3 | Proposto |
| Backup | Incremental + criptografado | Proposto |
| Integridade | SHA-256 | Proposto |
| Criptografia | AES-256-GCM / XChaCha20-Poly1305 | Proposto |

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #arquitetura #infraestrutura`
