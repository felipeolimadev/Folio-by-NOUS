# ADR-0003 — Readability + Turndown para captura

- **Identificador:** ADR-0003
- **Título:** Readability + Turndown para captura
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
A extensão do navegador precisa extrair o conteúdo principal de páginas da web e convertê-lo para Markdown.

## Problema
Quais bibliotecas usar para extração de conteúdo e conversão para Markdown?

## Alternativas avaliadas
1. **Mozilla Readability + Turndown:** leitura de conteúdo + conversão para Markdown.
   - Vantagem: padrão da indústria, código aberto.
   - Desvantagem: Readability pode falhar em páginas complexas.
2. **Extrator customizado:** regex ou DOM próprio.
   - Vantagem: controle total.
   - Desvantagem: alto custo de desenvolvimento e manutenção.
3. **Firecrawl Local:** extração alternativa para páginas com JavaScript (proposta como alternativa, não como primária).

## Decisão
Adotar Mozilla Readability para extração e Turndown para conversão HTML → Markdown (proposta, não aprovada).

## Justificativa
Readability é o padrão de fato para extração de conteúdo principal; Turndown é amplamente usado para conversão para Markdown.

## Consequências positivas
- Bibliotecas maduras e testadas.
- Código aberto, sem custo de licenciamento.

## Consequências negativas
- Pode falhar em páginas que exigem JavaScript pesado (mitigado por Firecrawl Local como alternativa).
- Manutenção de dependências externas.

## Componentes afetados
- Extensão do navegador.

## Referências
- [Captura de Artigos](../../05 - Fluxos/Captura de Artigos.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #captura`
