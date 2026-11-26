# ADR-0010 — Formato de armazenamento de imagens

- **Identificador:** ADR-0010
- **Título:** Formato de armazenamento de imagens
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
Imagens de artigos precisam ser otimizadas para armazenamento local e offline.

## Problema
Qual formato de imagem usar?

## Alternativas avaliadas
1. **AVIF:** alta compressão, qualidade boa.
   - Vantagem: tamanhos pequenos.
   - Desvantagem: suporte mais limitado em versões antigas do Android.
2. **WebP:** bom equilíbrio, amplo suporte.
   - Vantagem: bem suportado no Android e navegadores.
   - Desvantagem: compressão um pouco inferior ao AVIF.
3. **Manter original (JPEG/PNG):** sem conversão.
   - Vantagem: simples, sem perda.
   - Desvantagem: arquivos maiores.

## Decisão
Usar AVIF ou WebP (proposta, não aprovada — decisão ainda em aberto).

## Justificativa
Ambos reduzem tamanho significativamente. A escolha final depende do suporte alvo no Android.

## Consequências positivas
- Menor consumo de armazenamento.
- Download mais rápido.

## Consequências negativas
- Necessidade de biblioteca de conversão de imagens.
- Possível necessidade de fallback para formatos mais antigos.

## Componentes afetados
- Extensão, Android, backend.

## Referências
- [Otimização de imagens - Fluxo de dados não tem arquivo dedicado; ver Infraestrutura](../../03 - Arquitetura/Infraestrutura.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #imagens`
