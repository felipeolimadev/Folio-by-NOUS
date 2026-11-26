# LibraryEntry v1 — Contrato de Dados

**Status:** rascunho técnico sujeito à revisão.

## id
Identificador único da entrada na biblioteca do usuário.

```json
"id": "6ba7b810-9dad-11d1-80b4-00c04fd430c8"
```

## articleId
Referência ao ArticleDocument associado.

```json
"articleId": "550e8400-e29b-41d4-a716-446655440000"
```

## deviceId
Dispositivo que criou a entrada na biblioteca.

```json
"deviceId": "dev-android-001"
```

## addedAt
Data em que o artigo foi adicionado à biblioteca, em ISO 8601.

```json
"addedAt": "2026-11-26T14:05:00Z"
```

## syncedAt (opcional)
Data da última sincronização dessa entrada com o servidor.

```json
"syncedAt": "2026-11-26T14:10:00Z"
```

## isSynced
Indica se a entrada já foi sincronizada com o servidor.

```json
"isSynced": true
```

---

### Exemplo JSON completo (válido)

```json
{
  "id": "6ba7b810-9dad-11d1-80b4-00c04fd430c8",
  "articleId": "550e8400-e29b-41d4-a716-446655440000",
  "deviceId": "dev-android-001",
  "addedAt": "2026-11-26T14:05:00Z",
  "syncedAt": "2026-11-26T14:10:00Z",
  "isSynced": true
}
```

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos #biblioteca`
