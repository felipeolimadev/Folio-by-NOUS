# ArticleDocument v1 — Contrato de Dados

**Status:** rascunho técnico sujeito à revisão.

## Propriedade
Identificador único do artigo em todo o sistema. Gerado no momento da captura.

```json
"id": "550e8400-e29b-41d4-a716-446655440000"
```

## url
URL original do artigo. Deve ser normalizada antes do armazenamento.

```json
"url": "https://exemplo.com.br/meu-artigo"
```

## title
Título do artigo extraído da página.

```json
"title": "Como ler artigos offline com local-first"
```

## author (opcional)
Autor do artigo, quando disponível.

```json
"author": "João da Silva"
```

## publishedAt (opcional)
Data de publicação original, em ISO 8601.

```json
"publishedAt": "2026-10-15T08:30:00Z"
```

## excerpt (opcional)
Resumo curto ou chapéu do artigo.

```json
"excerpt": "Um guia prático para construir aplicativos de leitura local-first."
```

## contentMarkdown
Conteúdo principal do artigo convertido para Markdown. Campo obrigatório.

```json
"contentMarkdown": "# Como ler artigos offline\n\nEste artigo explica..."
```

## contentHtml (opcional)
HTML original extraído, mantido para referência ou re-processamento.

```json
"contentHtml": "<article><h1>Como ler artigos offline</h1>..."
```

## wordCount (opcional)
Número de palavras do conteúdo.

```json
"wordCount": 1240
```

## readingTimeMinutes (opcional)
Tempo estimado de leitura em minutos.

```json
"readingTimeMinutes": 5
```

## language (opcional)
Idioma detectado do conteúdo (tag BCP 47).

```json
"language": "pt-BR"
```

## createdAt / updatedAt
Datas de criação e última atualização, em ISO 8601.

```json
"createdAt": "2026-11-26T14:00:00Z",
"updatedAt": "2026-11-26T14:00:00Z"
```

## sha256
Hash SHA-256 do conteúdo Markdown, para verificação de integridade.

```json
"sha256": "e3b0c44298fc1c149afbf4c8996fb924..."
```

## assets (opcional)
Lista de assets associados ao artigo.

```json
"assets": [
  {
    "id": "asset-001",
    "url": "https://exemplo.com.br/img/capa.jpg",
    "localPath": "assets/article-001/capa.webp",
    "mimeType": "image/webp",
    "sizeBytes": 45210,
    "sha256": "..."
  }
]
```

## tags (opcional)
Tags do artigo.

```json
"tags": ["leitura", "tecnologia", "local-first"]
```

## isArchived / isFavorite / isRead
Flags de estado do artigo na biblioteca.

```json
"isArchived": false,
"isFavorite": true,
"isRead": false
```

## readPosition (opcional)
Posição de leitura salva.

```json
"readPosition": "65%"
```

---

### Exemplo JSON completo (válido)

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "url": "https://exemplo.com.br/meu-artigo",
  "title": "Como ler artigos offline com local-first",
  "author": "João da Silva",
  "publishedAt": "2026-10-15T08:30:00Z",
  "excerpt": "Um guia prático para construir aplicativos de leitura local-first.",
  "contentMarkdown": "# Como ler artigos offline\n\nEste artigo explica os conceitos básicos de arquitetura local-first aplicada a leitura de artigos da internet.\n\n## Principais benefícios\n\n- Disponibilidade offline\n- Controle local dos dados\n- Sincronização automática entre dispositivos",
  "contentHtml": "<article><h1>Como ler artigos offline com local-first</h1><p>Este artigo explica...</p></article>",
  "wordCount": 180,
  "readingTimeMinutes": 2,
  "language": "pt-BR",
  "createdAt": "2026-11-26T14:00:00Z",
  "updatedAt": "2026-11-26T14:00:00Z",
  "sha256": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "assets": [],
  "tags": ["leitura", "tecnologia"],
  "isArchived": false,
  "isFavorite": true,
  "isRead": false,
  "readPosition": null
}
```

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos #artigo`
