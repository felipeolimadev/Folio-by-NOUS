# Versionamento e Migrações

## Versionamento dos contratos
Cada contrato de dados (ArticleDocument, LibraryEntry, Asset, etc.) tem uma versão indicada no nome do arquivo (ex.: `ArticleDocument v1.md`).

- Mudanças que quebram compatibilidade exigem novo plano de migração.
- Mudanças aditivas (campos opcionais novos) devem manter retrocompatibilidade.

## Versionamento do backup
O `BackupManifest` inclui um campo `version` que identifica o formato do backup. Backups de versões antigas devem ser migrados antes da restauração.

## Migrações
Quando o modelo de dados muda:
1. Criar um ADR documentando a mudança.
2. Escrever scripts de migração para cada camada (IndexedDB, Room, SQLite do servidor).
3. Testar migração com dados reais e sintéticos.
4. Registrar a migração no changelog.

## Estratégia de migração (proposta)
- **Android (Room):** usar migrations do Room entre versões do banco.
- **Extensão (IndexedDB):** versão do banco de dados com `onupgradeneeded`.
- **Backend (SQLite):** scripts SQL de migração versionados.
- **Backup:** ler o `version` do `BackupManifest` e aplicar migrações antes de restaurar.

---
**Maturidade:** rascunho técnico (proposta) · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #dados #contratos #migracao`
