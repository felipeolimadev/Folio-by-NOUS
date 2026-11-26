# Requisitos Não Funcionais

Cada requisito tem identificador estável (NFR-XXX), nome, descrição, categoria, prioridade, estado e critérios de aceitação.

**Nota:** não são inventados limites numéricos de desempenho. Metas são registradas como propostas quando não existem dados ou decisões suficientes.

## NFR-001 — Disponibilidade offline
- **Nome:** Funcionamento off-line
- **Categoria:** Disponibilidade
- **Descrição:** O aplicativo deve funcionar totalmente sem conexão com a internet para leitura de artigos já salvos.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:** Artigo salvo é lido completamente sem rede; sincronização retoma automaticamente ao restabelecer conexão.

## NFR-002 — Privacidade dos dados
- **Nome:** Privacidade
- **Categoria:** Privacidade
- **Descrição:** Os dados do usuário permanecem sob controle local; cópias na nuvem são criptografadas.
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:** Backup é criptografado; chave de recuperação é gerenciada pelo usuário.

## NFR-003 — Integridade dos dados
- **Nome:** Integridade
- **Categoria:** Integridade
- **Descrição:** Artigos e backups devem ser verificáveis quanto a corrupção (SHA-256 proposto).
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:** Hash SHA-256 é calculado para artigos e manifestos de backup; corrupção é detectada na restauração.

## NFR-004 — Recuperação de falhas
- **Nome:** Recuperação de falhas
- **Categoria:** Recuperação
- **Descrição:** O sistema deve recuperar de falhas de conexão, eventos duplicados e corrupção de arquivos sem perda de dados.
- **Prioridade:** P1
- **Estado:** planejado
- **Critérios de aceitação:** Eventos recebidos duas vezes são idempotentes; falha durante restauração não deixa a biblioteca inconsistente.

## NFR-005 — Segurança
- **Nome:** Segurança
- **Categoria:** Segurança
- **Descrição:** Comunicação entre dispositivos e servidor usa HTTPS; criptografia de backup (AES-256-GCM ou XChaCha20-Poly1305 propostas).
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:** API exposta apenas via HTTPS; backup criptografado.

## NFR-006 — Compatibilidade
- **Nome:** Compatibilidade
- **Categoria:** Compatibilidade
- **Descrição:** Suporte a Chrome e Firefox (extensão) e Android (aplicativo).
- **Prioridade:** P0
- **Estado:** planejado
- **Critérios de aceitação:** Extensão funciona em Chrome e Firefox; aplicativo roda em Android.

## NFR-007 — Manutenibilidade
- **Nome:** Manutenibilidade
- **Categoria:** Manutenibilidade
- **Descrição:** O sistema deve permitir substituição de componentes sem reescrita completa das outras partes (acoplamento fraco).
- **Prioridade:** P2
- **Estado:** planejado
- **Critérios de aceitação:** Componentes possuem contratos/documentação bem definidos; substituição de um componente não exige reescrita dos outros.

## NFR-008 — Portabilidade
- **Nome:** Portabilidade
- **Categoria:** Portabilidade
- **Descrição:** Dados exportáveis em formato canônico (JSON UTF-8 + Markdown) para importação em outros sistemas.
- **Prioridade:** P2
- **Estado:** planejado
- **Critérios de aceitação:** Biblioteca pode ser exportada em JSON + Markdown; importação de artigos nesse formato é suportada.

## NFR-009 — Acessibilidade
- **Nome:** Acessibilidade
- **Categoria:** Acessibilidade
- **Descrição:** Interface de leitura deve ser navegável e legível, respeitando padrões básicos de acessibilidade.
- **Prioridade:** P3
- **Estado:** planejado
- **Critérios de aceitação:** (não definido ainda — proposta)

## NFR-010 — Desempenho
- **Nome:** Desempenho
- **Categoria:** Desempenho
- **Descrição:** Captura, conversão e leitura devem ser responsivas. Não há métricas numéricas definidas nesta fase.
- **Prioridade:** P2
- **Estado:** planejado
- **Critérios de aceitação:** (métricas a serem definidas após protótipo — proposta)

## NFR-011 — Consumo de armazenamento
- **Nome:** Consumo de armazenamento
- **Categoria:** Armazenamento
- **Descrição:** Controle de espaço ocupado pelos artigos e imagens locais; compressão (Zstandard proposta) e deduplicação para reduzir uso.
- **Prioridade:** P2
- **Estado:** planejado
- **Critérios de aceitação:** (não definido ainda — proposta)

## NFR-012 — Consumo de memória
- **Nome:** Consumo de memória
- **Categoria:** Memória
- **Descrição:** O aplicativo Android e a extensão devem consumir memória de forma adequada aos dispositivos alvo.
- **Prioridade:** P3
- **Estado:** planejado
- **Critérios de aceitação:** (não definido ainda — proposta)

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #requisitos #nao-funcionais`
