# Fluxo — Backup e Restauração

## Descrição
Uma cópia criptografada da biblioteca é mantida em Object Storage, permitindo recuperação em caso de perda do dispositivo ou instalação em dispositivo novo.

## Diagrama (Mermaid)

```mermaid
flowchart TD
    A[Backup periódico ou manual] --> B[Backend gera backup da biblioteca]
    B --> C[Compressão Zstandard proposta]
    C --> D[Criptografia AES-256-GCM ou XChaCha20-Poly1305 proposta]
    D --> E[Upload para Object Storage S3 proposta]
    E --> F[Gera BackupManifest com SHA-256]
    F --> G[Usuário instala app em dispositivo novo]
    G --> H[Usuário informa credenciais/chave de recuperação]
    H --> I[App baixa backup do Object Storage]
    I --> J[Valida integridade SHA-256]
    J --> K[Descriptografa e descomprime]
    K --> L[Restaura biblioteca localmente]
```

## Entradas
- Biblioteca completa (artigos, assets, estados de leitura).
- Chave de recuperação do usuário.
- Credenciais de acesso ao Object Storage.

## Saídas
- Arquivo de backup criptografado no Object Storage.
- BackupManifest com metadados e hash SHA-256.
- Biblioteca restaurada no dispositivo de destino.

## Componentes envolvidos
- Backend (Go, proposta).
- Object Storage compatível com S3 (proposto).
- Zstandard (proposta, compressão).
- AES-256-GCM / XChaCha20-Poly1305 (propostas, criptografia).
- Aplicativo Android (restauração).

## Erros possíveis
- Falha no upload do backup (sem conexão, erro de storage).
- Backup corrompido durante transferência.
- Chave de recuperação perdida ou incorreta.
- Falha de espaço no Object Storage.
- Falha durante a restauração (arquivo inválido, versão incompatível).

## Condições de sucesso
- Backup incremental e criptografado gerado com sucesso.
- BackupManifest permite verificação de integridade (SHA-256).
- Restauração em dispositivo novo validada pelo hash SHA-256.
- Biblioteca completa restaurada localmente.

## Cenários negativos
- **Backup corrompido:** rejeitar na validação SHA-256 e manter o backup anterior válido.
- **Falha durante restauração:** não deixar a biblioteca inconsistente (rollback ou restauração atômica).
- **Chave perdida:** não é possível descriptografar — avisar o usuário que o backup não pode ser recuperado sem a chave.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #fluxos #backup`
