# Arquitetura Geral — Reader Local-First

## Princípio orientador
**Local-first:** os dispositivos mantêm cópias locais dos artigos. A leitura não depende do servidor. O servidor próprio é utilizado principalmente para sincronização e armazenamento de backups. O sistema deve funcionar mesmo sem conexão com a internet.

## Visão geral dos componentes
O sistema é composto por três clientes (extensão do navegador, aplicativo Android, backend) e serviços auxiliares.

```
[Usuário]
   │
   ├── [Extensão Chrome/Firefox] ── captura ──> [IndexedDB] ── fila ──> [Backend API]
   │                                          (local)             (REST + HTTPS)
   │
   └── [Aplicativo Android] ── leitura ──> [Room/SQLite] <── WorkManager ── [Backend API]
                                        (local)                       (Firebase FCM opcional)
                                                          │
                                                          └── [Object Storage S3] ── backup criptografado
```

## Componentes

### Aplicativo Android
- **Interface de leitura:** Jetpack Compose (proposta), minimalista, foco em tipografia.
- **Banco Room:** SQLite local para LibraryEntry, ArticleDocument, estado de leitura.
- **Gerenciamento de biblioteca:** favoritos, tags, arquivamento, busca local.
- **Cache local:** artigos e imagens prontos para leitura offline.
- **Sincronização em background:** WorkManager (proposta) para baixar/enviar atualizações.
- **Download de arquivos:** imagens e assets dos artigos.
- **Gerenciamento de recursos:** limpeza e controle de espaço de armazenamento.

### Extensão de navegador
- **Chrome e Firefox:** captura da aba atual.
- **Extração do conteúdo principal:** Mozilla Readability (proposta).
- **Conversão para Markdown:** Turndown (proposta).
- **Captura de metadados:** título, autor, data, URL, imagens.
- **Armazenamento no IndexedDB:** fila de operações pendentes e artigos capturados.
- **Fila de operações pendentes:** retry automático quando houver conexão.

### Backend
- **API REST:** HTTPS, endpoints para upload/download de artigos e eventos.
- **Autenticação:** cadastro e autenticação de dispositivos (a definir).
- **Cadastro de dispositivos:** cada dispositivo vinculado ao usuário.
- **Gerenciamento de eventos:** fila persistente de SyncEvent, confirmação de recebimento (ACK).
- **Filas persistentes:** eventos aguardando processamento ou entrega.
- **Gerenciamento de backups:** geração e disponibilização de backup criptografado.

### Serviços auxiliares
- **Firecrawl Local:** extração alternativa para páginas que dependem de JavaScript (proposta).
- **Firebase Cloud Messaging:** notificações de novos artigos (proposta).
- **Object Storage compatível com S3:** armazenamento de backups e possivelmente assets (proposta).
- **Proxy reverso:** Caddy (proposta), termina TLS e encaminha para o backend Go.
- **Compressão e criptografia:** Zstandard (proposta) para compressão; AES-256-GCM ou XChaCha20-Poly1305 (propostas) para criptografia de backup.

## Responsabilidades, dependências, contratos e limites

| Componente | Responsabilidades | Dependências | Limites |
|---|---|---|---|
| Extensão | Capturar, extrair, converter, enfileirar | Readability, Turndown, IndexedDB | Não roda sem navegador |
| Android | Ler, gerenciar biblioteca, sincronizar bg | Room, WorkManager | Só Android |
| Backend | API, autenticação, eventos, backup | Go, SQLite, Object Storage | Requer servidor |
| FCM | Notificar dispositivos | Serviço Google | Dependência externa |
| Object Storage | Armazenar backups | S3-compatível | Custo de armazenamento |

## Observações
- Todas as tecnologias listadas acima estão marcadas como **propostas** até aprovação definitiva via ADR.
- O sistema deve permitir substituição de componentes sem exigir reescrita completa das outras partes (acoplamento fraco, contratos bem definidos).
- Não foi implementado nenhum componente ainda; esta é documentação de arquitetura proposta.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #arquitetura`
