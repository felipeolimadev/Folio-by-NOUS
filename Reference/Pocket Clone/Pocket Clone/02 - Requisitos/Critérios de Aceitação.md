# Critérios de Aceitação

Este documento consolida os critérios de aceitação dos requisitos funcionais e não funcionais, organizados por requisito, para facilitar a validação e a rastreabilidade.

## Requisitos Funcionais

| Requisito | Critério | Verificável? | Estado |
|---|---|---|---|
| FR-001 | Salvar artigo com uma única ação; extração sem seleção manual | Sim | Planejado |
| FR-001 | Artigo sem conteúdo principal gera aviso | Sim | Planejado |
| FR-002 | Conteúdo sem navegação/rodapé da página original | Sim | Planejado |
| FR-002 | Imagens do artigo principal preservadas | Sim | Planejado |
| FR-003 | HTML convertido para Markdown sem perda de informação essencial | Sim | Planejado |
| FR-003 | Links internos preservados | Sim | Planejado |
| FR-004 | Artigo gravado em banco local (IndexedDB/Room) | Sim | Planejado |
| FR-004 | Artigo disponível para leitura sem internet | Sim | Planejado |
| FR-005 | Biblioteca aberta sem conexão | Sim | Planejado |
| FR-005 | Artigo renderizado offline (texto + imagens locais) | Sim | Planejado |
| FR-006 | Artigo salvo no computador aparece no celular | Sim | Planejado |
| FR-006 | Artigo salvo no celular aparece no computador | Sim | Planejado |
| FR-006 | Servidor confirma recebimento (ACK) | Sim | Planejado |
| FR-006 | Eventos duplicados não geram artigos duplicados | Sim | Planejado |
| FR-007 | Imagens baixadas como assets locais | Sim | Planejado |
| FR-007 | Imagens otimizadas (AVIF/WebP propostos) | Proposta | Planejado |
| FR-008 | Estado de leitura sincronizado entre dispositivos | Sim | Planejado |
| FR-009 | Favoritos, tags e arquivamento persistidos e filtráveis | Sim | Planejado |
| FR-010 | Backup incremental e criptografado gerado | Sim | Planejado |
| FR-010 | Manifesto de backup verificável (SHA-256) | Sim | Planejado |
| FR-011 | Restauração em dispositivo novo com validação SHA-256 | Sim | Planejado |

## Requisitos Não Funcionais

| Requisito | Critério | Verificável? | Estado |
|---|---|---|---|
| NFR-001 | Leitura offline completa | Sim | Planejado |
| NFR-002 | Backup criptografado | Sim | Planejado |
| NFR-003 | Hash SHA-256 para artigos e backups | Sim | Planejado |
| NFR-004 | Idempotência de eventos; restauração sem inconsistência | Sim | Planejado |
| NFR-005 | API apenas via HTTPS; backup criptografado | Sim | Planejado |
| NFR-006 | Extensão em Chrome e Firefox; app em Android | Sim | Planejado |
| NFR-007 | Substituição de componente sem reescrita dos outros | Sim | Planejado |
| NFR-008 | Exportação/importação JSON + Markdown | Sim | Planejado |
| NFR-009 | Acessibilidade básica da interface de leitura | Não | Planejado |
| NFR-010 | Métricas de desempenho a definir | Não | Planejado |
| NFR-011 | Controle de armazenamento e compressão | Não | Planejado |
| NFR-012 | Consumo de memória adequado | Não | Planejado |

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #requisitos #aceitacao`
