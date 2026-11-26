# Asset v1 — Contrato de Dados

**Status:** rascunho técnico sujeito à revisão.

## id
Identificador único do asset.

```json
"id": "asset-001"
```

## articleId
Artigo ao qual o asset pertence.

```json
"articleId": "550e8400-e29b-41d4-a716-446655440000"
```

## url
URL original do recurso na página.

```json
"url": "https://exemplo.com.br/img/capa.jpg"
```

## localPath
Caminho local do arquivo baixado no dispositivo (relativo ao diretório da biblioteca).

```json
"localPath": "assets/article-001/capa.webp"
```

## mimeType
Tipo MIME do recurso.

```json
"mimeType": "image/webp"
```

## sizeBytes
Tamanho do arquivo em bytes.

```json
"sizeBytes": 45210
```

## sha256
Hash SHA-256 do arquivo para verificação de integridade.

```json
"sha256": "e3b0c44298fc1c149afbf4c8996fb924..."
```

## width / height (opcional)
Dimensões da imagem, quando aplicável.

```json
"width": 1200,
"height": 630
```

---

### Exemplo JSON completo (válido)

```json
{
  "id": "asset-001",
  "articleId": "550e8400-e29b-41d4-a716-446655440000",
  "url": "https://exemplo.com.br/img/capa.jpg",
  "localPath": "assets/article-001/capa.webp",
  "mimeType": "image/webp",
  "sizeBytes": 45210,
  "sha256": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "width": 1200,
  "height": 630
}
```

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos #asset`
