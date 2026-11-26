# Segurança e Privacidade

## Comunicação
- Toda comunicação entre clientes e backend usa **HTTPS** (TLS terminado pelo Caddy, proposto).
- Não há envio de dados sensíveis em texto claro.

## Autenticação
- Cadastro e autenticação de dispositivos (mecanismo a definir — proposta).
- Cada dispositivo é vinculado ao usuário.

## Armazenamento local
- Artigos e metadados são armazenados localmente (IndexedDB, Room).
- O dispositivo é responsável pela segurança de seus dados locais.

## Backup
- Cópia criptografada da biblioteca mantida em Object Storage (proposto).
- Algoritmos propostos: **AES-256-GCM** ou **XChaCha20-Poly1305**.
- Chave de recuperação gerenciada pelo usuário.
- Backup incremental e criptografado.

## Integridade
- Hash **SHA-256** (proposto) para artigos e manifestos de backup.
- Detecção de corrupção na restauração.

## Privacidade
- Não é rede social: não há perfis públicos nem compartilhamento social de artigos.
- Dados não são vendidos nem compartilhados com terceiros (princípio de design).

## Estado das decisões
Todas as escolhas de criptografia e segurança estão marcadas como **propostas** até aprovação via ADR.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #arquitetura #seguranca`
