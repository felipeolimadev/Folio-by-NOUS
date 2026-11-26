# Modelo de Dados — Reader Local-First

## Formato canônico
O formato canônico de artigos é **JSON UTF-8** com conteúdo em **Markdown**. Todas as camadas (extensão, Android, backend) usam o mesmo modelo para evitar dados incompatíveis.

**Status:** rascunho técnico sujeito à revisão — não é contrato definitivamente aprovado.

## Entidades iniciais

### ArticleDocument
Representa o conteúdo completo de um artigo capturado.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único do artigo |
| url | string (URL) | sim | URL original do artigo |
| title | string | sim | Título do artigo |
| author | string | não | Autor do artigo |
| publishedAt | string (ISO 8601) | não | Data de publicação original |
| excerpt | string | não | Resumo/chapéu do artigo |
| contentMarkdown | string | sim | Conteúdo principal em Markdown |
| contentHtml | string | não | HTML original extraído (opcional, para referência) |
| wordCount | número | não | Número de palavras |
| readingTimeMinutes | número | não | Tempo estimado de leitura |
| language | string | não | Idioma detectado (ex.: pt-BR) |
| createdAt | string (ISO 8601) | sim | Data de captura |
| updatedAt | string (ISO 8601) | sim | Data da última atualização |
| sha256 | string | sim | Hash SHA-256 do conteúdo (integridade) |
| assets | lista de Asset | não | Imagens e recursos associados |
| tags | lista de string | não | Tags do artigo |
| isArchived | booleano | não | Se o artigo está arquivado |
| isFavorite | booleano | não | Se o artigo é favorito |
| isRead | booleano | não | Estado de leitura |
| readPosition | string | não | Posição de leitura (ex.: percentual ou âncora) |

### LibraryEntry
Representa a entrada do artigo na biblioteca do usuário.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único da entrada |
| articleId | string | sim | Referência ao ArticleDocument |
| deviceId | string | sim | Dispositivo que criou a entrada |
| addedAt | string (ISO 8601) | sim | Data em que foi adicionado à biblioteca |
| syncedAt | string (ISO 8601) | não | Data da última sincronização |
| isSynced | booleano | não | Se a entrada já foi sincronizada com o servidor |

### Asset
Representa um recurso (imagem, arquivo) associado a um artigo.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único do asset |
| articleId | string | sim | Artigo ao qual pertence |
| url | string (URL) | sim | URL original do recurso |
| localPath | string | sim | Caminho local do arquivo baixado |
| mimeType | string | sim | Tipo MIME (ex.: image/webp) |
| sizeBytes | número | sim | Tamanho em bytes |
| sha256 | string | sim | Hash SHA-256 do arquivo |
| width | número | não | Largura da imagem (se aplicável) |
| height | número | não | Altura da imagem (se aplicável) |

### SyncEvent
Representa um evento de sincronização entre dispositivo e servidor.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único do evento |
| deviceId | string | sim | Dispositivo de origem |
| type | string | sim | Tipo (article_created, article_updated, article_deleted, read_state_changed, etc.) |
| payload | JSON | sim | Dados do evento |
| timestamp | string (ISO 8601) | sim | Data/hora do evento |
| seqNumber | número | sim | Número de sequência para ordenação |
| acked | booleano | não | Se o servidor confirmou recebimento |
| ackedAt | string (ISO 8601) | não | Data da confirmação |

### Device
Representa um dispositivo vinculado ao usuário.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único do dispositivo |
| name | string | sim | Nome amigável do dispositivo |
| platform | string | sim | Plataforma (android, chrome, firefox) |
| lastSeenAt | string (ISO 8601) | não | Última sincronização |
| publicKey | string | não | Chave pública para criptografia (se aplicável) |

### BackupManifest
Representa o manifesto de um backup da biblioteca.

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| id | string (UUID) | sim | Identificador único do backup |
| createdAt | string (ISO 8601) | sim | Data de criação do backup |
| deviceId | string | sim | Dispositivo que gerou o backup |
| articleCount | número | sim | Quantidade de artigos incluídos |
| totalSizeBytes | número | sim | Tamanho total do backup |
| sha256 | string | sim | Hash SHA-256 do arquivo de backup |
| encryptionAlgorithm | string | sim | Algoritmo usado (ex.: AES-256-GCM) |
| storageLocation | string | sim | Local no Object Storage |
| version | número | sim | Versão do formato de backup |

## Deduplicação
- Artigos são deduplicados por URL canônica.
- Mesma URL em dispositivos diferentes resulta em um único ArticleDocument, com LibraryEntry por dispositivo.

## Normalização
- URLs são normalizadas (remoção de parâmetros de rastreamento comuns, trailing slash, etc.).
- Markdown é padronizado no formato canônico.

## Referências a arquivos
- Assets são referenciados por `localPath` no dispositivo e por `url` no servidor/backup.
- Caminhos locais são relativos ao diretório da biblioteca do aplicativo.

## Exportação e importação
- Exportação: biblioteca completa em JSON UTF-8 + Markdown + assets.
- Importação: leitura do mesmo formato, validação de hashes SHA-256, recriação de LibraryEntry.

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos`
