# ADR-0002 — Formato canônico JSON + Markdown

- **Identificador:** ADR-0002
- **Título:** Formato canônico JSON + Markdown
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
O sistema precisa de um formato comum para representar artigos entre extensão, Android e backend.

## Problema
Qual formato usar para armazenar e trocar artigos sem criar modelos incompatíveis entre camadas?

## Alternativas avaliadas
1. **JSON puro:** conteúdo armazenado como string escapada ou base64.
   - Vantagem: simples de serializar.
   - Desvantagem: conteúdo não legível diretamente, difícil de versionar.
2. **Markdown puro:** sem metadados estruturados.
   - Vantagem: legível.
   - Desvantagem: não guarda metadados (URL, autor, hash, assets).
3. **JSON UTF-8 com conteúdo em Markdown:** metadados em JSON, corpo em Markdown dentro do JSON.
   - Vantagem: metadados estruturados + conteúdo legível.
   - Desvantagem: requer parsing de JSON para acessar o conteúdo.

## Decisão
Adotar JSON UTF-8 com conteúdo em Markdown (proposta, não aprovada).

## Justificativa
Oferece o melhor equilíbrio entre estrutura (metadados) e legibilidade (Markdown), e é portável entre todas as camadas.

## Consequências positivas
- Mesmo contrato em Android, extensão e backend.
- Conteúdo legível diretamente.
- Fácil de exportar/importar.

## Consequências negativas
- Overhead de parsing JSON.
- Cuidado com escapes de caracteres especiais no Markdown dentro do JSON.

## Componentes afetados
- ArticleDocument (contrato de dados).
- Todas as camadas de persistência.

## Referências
- [Modelo de Dados](../../04 - Dados e Contratos/Modelo de Dados.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #dados`
