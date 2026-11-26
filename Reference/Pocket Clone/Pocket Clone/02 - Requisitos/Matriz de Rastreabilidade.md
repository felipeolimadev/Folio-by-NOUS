# Matriz de Rastreabilidade

Conecta requisitos → funcionalidades → componentes → tarefas → testes → evidências.

| Requisito | Componente | Tarefa | Teste | Estado | Evidência |
|---|---|---|---|---|---|
| FR-001 Captura automática | Extensão do navegador | TASK-011 | Capturar artigo de página HTML | Planejado | — |
| FR-002 Extração de conteúdo | Extensão do navegador | TASK-012 | Página sem conteúdo principal | Planejado | — |
| FR-003 Conversão Markdown | Extensão / Backend | TASK-013 | Conversão de página HTML complexa | Planejado | — |
| FR-004 Armazenamento local | Android / Extensão | TASK-021 | Abrir artigo sem rede | Planejado | — |
| FR-005 Leitura offline | Android | TASK-022 | Dispositivo offline | Planejado | — |
| FR-006 Sincronização | Backend / Android / Extensão | TASK-031 | Enviar artigo PC → celular | Planejado | — |
| FR-006 Sincronização | Backend | TASK-032 | Eventos recebidos duas vezes | Planejado | — |
| FR-007 Imagens e recursos | Backend / Extensão | TASK-041 | Página com imagens | Planejado | — |
| FR-008 Estado de leitura | Android / Extensão / Backend | TASK-033 | Sincronizar estado de leitura | Planejado | — |
| FR-009 Favoritos/tags/arquivamento | Android / Extensão | TASK-023 | (não definido) | Planejado | — |
| FR-010 Backup | Backend / Storage | TASK-051 | Criar backup | Planejado | — |
| FR-010 Backup | Backend / Storage | TASK-052 | Corrupção de arquivos | Planejado | — |
| FR-011 Restauração | Android / Backend | TASK-053 | Restaurar biblioteca | Planejado | — |
| NFR-002 Privacidade | Backend / Criptografia | TASK-061 | (não definido) | Planejado | — |
| NFR-003 Integridade | Backend / Criptografia | TASK-062 | SHA-256 de artigos e backups | Planejado | — |
| NFR-004 Recuperação de falhas | Backend / Android | TASK-063 | Falha durante a restauração | Planejado | — |
| NFR-005 Segurança | Backend / API | TASK-064 | API apenas via HTTPS | Planejado | — |

**Legenda de estado:** Planejado (não iniciado), Em andamento, Concluída (com evidência), Bloqueada, Descartada.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #requisitos #rastreabilidade`
