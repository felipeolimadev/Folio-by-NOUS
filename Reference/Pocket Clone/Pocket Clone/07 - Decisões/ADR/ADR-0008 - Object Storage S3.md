# ADR-0008 — Object Storage compatível com S3

- **Identificador:** ADR-0008
- **Título:** Object Storage compatível com S3
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
Backups criptografados precisam de um local de armazenamento durável.

## Problema
Onde armazenar os backups?

## Alternativas avaliadas
1. **Object Storage compatível com S3:** MinIO, AWS S3, ou similar.
   - Vantagem: durável, acessível via HTTP, padrão da indústria.
   - Desvantagem: custo ou infraestrutura adicional.
2. **Armazenamento local no servidor de backend.**
   - Vantagem: simples.
   - Desvantagem: não durável se o servidor falhar, não é offsite.

## Decisão
Usar Object Storage compatível com S3 (proposta, não aprovada).

## Justificativa
Durabilidade e possibilidade de armazenamento offsite para backups.

## Consequências positivas
- Backups duráveis.
- Acesso via API padronizada.

## Consequências negativas
- Custo de armazenamento ou necessidade de auto-hospedar (ex.: MinIO).

## Componentes afetados
- Backend, fluxo de backup e restauração.

## Referências
- [Backup e Restauração](../../05 - Fluxos/Backup e Restauração.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #infraestrutura`
