# Markdown e Recursos

## Formato do conteúdo
O conteúdo dos artigos é armazenado em **Markdown**, que é o formato canônico do Reader Local-First.

### Por que Markdown
- Formato leve e legível em texto puro.
- Fácil de renderizar em diferentes plataformas (Android, navegador).
- Suporta formatação essencial: títulos, listas, negrito, itálico, links, imagens, tabelas, blocos de código.
- Simples de converter a partir de HTML (via Turndown, proposto).

### Elementos preservados na conversão HTML → Markdown
- Títulos (h1–h6)
- Parágrafos
- Listas ordenadas e não ordenadas
- Negrito e itálico
- Links
- Imagens (referenciadas como assets locais após download)
- Tabelas
- Blocos de código (código-fonte do artigo)

## Recursos (assets)
Imagens e outros recursos da página original são:
1. Baixados durante a captura.
2. Otimizados (AVIF/WebP propostos para imagens).
3. Armazenados localmente ao lado do artigo.
4. Referenciados no Markdown por caminhos locais.

### Exemplo de referência a asset no Markdown
```markdown
![Capa do artigo](./assets/article-001/capa.webp)
```

## Versionamento do formato
O formato Markdown dos artigos segue a versão do contrato ArticleDocument. Mudanças no formato devem ser documentadas em [Versionamento e Migrações](./Versionamento e Migrações.md).

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos #markdown`
