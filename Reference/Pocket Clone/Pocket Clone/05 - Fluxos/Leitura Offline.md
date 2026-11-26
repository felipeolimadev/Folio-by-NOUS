# Fluxo — Leitura Offline

## Descrição
O usuário lê um artigo salvo sem conexão com a internet. Todo o conteúdo necessário está armazenado localmente no dispositivo.

## Diagrama (Mermaid)

```mermaid
flowchart TD
    A[Usuário abre o app Android sem internet] --> B[App lista artigos da biblioteca Room]
    B --> C[Usuário seleciona um artigo]
    C --> D[App carrega ArticleDocument do Room]
    D --> E[App renderiza Markdown + assets locais]
    E --> F[Usuário lê o artigo offline]
    F --> G[App salva estado de leitura localmente]
    G -->|quando houver conexão| H[Sincroniza estado com o backend]
```

## Entradas
- Artigo já salvo no banco local (Room no Android).
- Ação do usuário (seleção do artigo na biblioteca).

## Saídas
- Artigo renderizado na tela (Markdown + imagens locais).
- Estado de leitura atualizado localmente (posição, lido/não lido).

## Componentes envolvidos
- Aplicativo Android (Jetpack Compose proposto).
- Banco Room/SQLite local.
- Cache de assets (imagens locais).
- WorkManager (proposta, para sincronização posterior).

## Erros possíveis
- Artigo não foi baixado completamente (falha na captura/sincronização anterior).
- Asset (imagem) ausente ou corrompido.
- Banco Room corrompido.
- Dispositivo sem espaço para novos downloads.

## Condições de sucesso
- Biblioteca aberta sem conexão.
- Artigo renderizado completamente offline (texto e imagens locais).
- Estado de leitura salvo localmente e sincronizado quando houver conexão.

## Cenários negativos
- **Imagem ausente:** exibir placeholder ou texto alternativo sem quebrar a leitura.
- **Artigo incompleto:** permitir leitura do conteúdo disponível e avisar que alguns recursos não estão offline.
- **Banco corrompido:** oferecer restauração a partir do backup.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #fluxos #offline`
