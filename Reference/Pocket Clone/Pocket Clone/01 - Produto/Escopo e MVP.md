# Escopo e MVP

## Escopo do produto
O Reader Local-First abrange:
- Extensão de navegador (Chrome e Firefox) para captura de artigos.
- Aplicativo Android para leitura e gerenciamento da biblioteca.
- Backend próprio para sincronização e backup.
- Serviços auxiliares: proxy reverso, object storage, notificações push, compressão e criptografia.

## Escopo do MVP (Mínimo Viável)
O MVP deve entregar:
1. Captura automática de artigos via extensão do navegador.
2. Conversão do conteúdo capturado para Markdown.
3. Armazenamento local dos artigos no Android (Room/SQLite).
4. Leitura offline dos artigos salvos.
5. Sincronização básica de artigos entre pelo menos dois dispositivos.
6. Backup simples da biblioteca.

## Fora do escopo do MVP
- Rede social ou compartilhamento público de artigos.
- Anotações e destaques dentro dos artigos.
- Recomendações algorítmicas.
- Exportação para múltiplos formatos.
- Aplicativo iOS ou desktop.

## Critérios de conclusão do MVP
- Usuário consegue salvar um artigo pela extensão e lê-lo no Android sem internet.
- Sincronização de um artigo salvo no computador aparece no celular (e vice-versa).
- Biblioteca pode ser restaurada em um dispositivo novo a partir do backup.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #produto #mvp`
