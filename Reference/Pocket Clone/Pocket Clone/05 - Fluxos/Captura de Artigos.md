# Fluxo — Captura de Artigos

## Descrição
O usuário salva um artigo de qualquer dispositivo. O sistema captura automaticamente o conteúdo principal, converte para Markdown e armazena localmente.

## Diagrama (Mermaid)

```mermaid
flowchart TD
    A[Usuário abre artigo no navegador] --> B[Ativa extensão do navegador]
    B --> C[Extensão captura HTML da aba]
    C --> D[Readability extrai conteúdo principal proposta]
    D --> E[Turndown converte HTML para Markdown proposta]
    E --> F[Extrai metadados e imagens]
    F --> G[Salva em IndexedDB localmente]
    G --> H[Fila de operações pendentes]
    H -->|quando houver conexão| I[Envia para backend API REST]
    I --> J[Backend grava artigo e gera SyncEvent]
    J --> K[ACK de confirmação ao dispositivo]
```

## Entradas
- URL da página aberta no navegador.
- Conteúdo HTML da aba.
- Ação do usuário (clique na extensão).

## Saídas
- Artigo salvo localmente em IndexedDB (formato ArticleDocument).
- Markdown do conteúdo principal.
- Assets (imagens) baixados e armazenados.
- Registro na fila de operações pendentes.
- Envio ao backend quando houver conexão.

## Componentes envolvidos
- Extensão do navegador (Chrome/Firefox).
- Mozilla Readability (proposta).
- Turndown (proposta).
- IndexedDB (banco local da extensão).
- Backend API (Go, proposta).
- Firebase Cloud Messaging (proposta, para notificar outros dispositivos).

## Erros possíveis
- Página bloqueada ou protegida (paywall, login).
- Página sem conteúdo principal identificável.
- HTML malformado que prejudica a extração.
- Falha de conexão ao enviar para o backend.
- Sem espaço de armazenamento no dispositivo.

## Condições de sucesso
- Conteúdo principal extraído e convertido para Markdown.
- Artigo disponível para leitura offline no dispositivo.
- Artigo enviado ao servidor e confirmado (ACK) quando há conexão.

## Cenários negativos
- **Página sem conteúdo principal:** exibir aviso ao usuário de que não foi possível extrair.
- **Página com JavaScript necessário:** tentar Firecrawl Local (proposta) como alternativa.
- **Falha de conexão:** manter na fila de operações pendentes e tentar novamente posteriormente.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #fluxos #captura`
