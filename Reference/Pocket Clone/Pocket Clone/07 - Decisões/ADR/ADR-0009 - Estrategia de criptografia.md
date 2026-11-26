# ADR-0009 — Estratégia de criptografia

- **Identificador:** ADR-0009
- **Título:** Estratégia de criptografia
- **Data:** 2026-11-26
- **Estado:** proposta

## Contexto
Backups na nuvem devem ser criptografados para proteger a privacidade do usuário.

## Problema
Qual algoritmo de criptografia usar para backups?

## Alternativas avaliadas
1. **AES-256-GCM:** padrão, amplamente suportado, autenticado.
   - Vantagem: rápido com instruções AES-NI, autenticação embutida.
   - Desvantagem: nonce reuse é catastrófico.
2. **XChaCha20-Poly1305:** moderno, resistente a nonce misuse.
   - Vantagem: mais seguro contra erros de implementação, rápido em software.
   - Desvantagem: suporte um pouco menor em algumas bibliotecas.

## Decisão
Escolher entre AES-256-GCM ou XChaCha20-Poly1305 (proposta, não aprovada — decisão ainda em aberto).

## Justificativa
Ambos são algoritmos modernos e autenticados. A escolha final deve ser feita com base nas bibliotecas disponíveis em cada plataforma.

## Consequências positivas
- Backup criptografado.
- Integridade e confidencialidade.

## Consequências negativas
- Necessidade de gerenciamento de chaves (chave de recuperação).
- Perda da chave = perda do backup.

## Componentes afetados
- Backend, Android, extensão.

## Referências
- [Segurança e Privacidade](../../03 - Arquitetura/Segurança e Privacidade.md)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #adr #seguranca`
