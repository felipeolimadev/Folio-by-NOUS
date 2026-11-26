# ADR-0004 — Firecrawl Local como extração alternativa

- **Identificador:** ADR-0004
- **Título:** Firecrawl Local como extração alternativa
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
Algumas páginas da web dependem de JavaScript para renderizar o conteúdo, o que Readability pode não conseguir extrair.

## Problema
Como capturar conteúdo de páginas que exigem JavaScript?

## Alternativas avaliadas
1. **Firecrawl Local:** execução local de navegador headless para renderização.
   - Vantagem: renderiza JavaScript.
   - Desvantagem: mais pesado, consome mais recursos.
2. **Não suportar páginas com JavaScript:** aceitar limitação.
   - Vantagem: simplicidade.
   - Desvantagem: muitos artigos modernos não seriam capturáveis.

## Decisão
Usar Firecrawl Local como mecanismo alternativo de extração (proposta, não aprovada).

## Justificativa
Garante cobertura de páginas modernas sem tornar a captura primária dependente de um processo pesado.

## Consequências positivas
- Captura de páginas com JavaScript.
- Readability continua como primária (mais leve).

## Consequências negativas
- Maior consumo de recurso quando usado.
- Complexidade adicional de manter dois caminhos de extração.

## Componentes afetados
- Extensão do navegador.

## Referências
- [Captura de Artigos](../../05 - Fluxos/Captura de Artigos.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #captura`
