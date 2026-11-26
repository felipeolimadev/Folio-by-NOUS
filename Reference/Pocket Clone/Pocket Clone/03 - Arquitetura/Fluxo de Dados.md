# Fluxo de Dados

## Fluxo principal — salvar artigo (computador → celular)

```
Usuário abre artigo no navegador
        │
        ▼
[Extensão] captura aba atual ──> Readability extrai conteúdo principal ──> Turndown converte HTML→Markdown
        │                                                                                      │
        ▼                                                                                      ▼
Metadados + imagens extraídos                                                          Conteúdo otimizado salvo em IndexedDB
        │                                                                                      │
        └───────────────────────────────> Fila de operações pendentes ──────────────────────────┘
                                                      │
                                                      ▼ (quando houver conexão)
                                          [Backend API] recebe artigo ──> grava SyncEvent ──> ACK
                                                      │
                                                      ▼
                                          Dispositivos vinculados notificados (FCM proposto)
                                                      │
                                                      ▼
                                          [Android WorkManager] baixa artigo ──> valida ──> armazena em Room
                                                      │
                                                      ▼
                                          Usuário lê offline
```

### Entradas, saídas, componentes, erros e condições de sucesso

| Etapa | Entrada | Saída | Componente | Erros possíveis | Condição de sucesso |
|---|---|---|---|---|---|
| Captura | URL da aba | HTML da página | Extensão | Página bloqueada, JS necessário | HTML obtido |
| Extração | HTML | Conteúdo principal | Readability | Página sem conteúdo principal | Conteúdo extraído |
| Conversão | Conteúdo HTML | Markdown | Turndown | HTML malformado | Markdown válido |
| Armazenamento local | Markdown + assets | Registro em IndexedDB | Extensão | Sem espaço, quota excedida | Artigo na fila local |
| Upload | Registro IndexedDB | Artigo no backend | Extensão/Backend | Sem conexão, erro 5xx | ACK recebido |
| Sincronização | Evento no backend | Artigo no Android | Backend/WorkManager | Falha de rede, conflito | Artigo na Room local |
| Leitura offline | Registro na Room | Artigo renderizado | Android | Arquivo corrompido | Artigo lido sem rede |

---

## Fluxo inverso — salvar artigo (celular → computador)

O mesmo fluxo se aplica no sentido inverso: o Android compartilha um link, o backend processa, e a extensão/navegador recebe a atualização ao abrir.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #arquitetura #fluxo-de-dados`
