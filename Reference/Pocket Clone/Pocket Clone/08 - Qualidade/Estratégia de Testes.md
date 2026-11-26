# Estratégia de Testes — Reader Local-First

## Abordagem
A estratégia de testes cobre as camadas do sistema (extensão, Android, backend) com foco em fluxos críticos: captura, leitura offline, sincronização, backup e restauração.

## Tipos de teste

### Testes de unidade
Validam funções isoladas (ex: conversão HTML → Markdown, geração de hash SHA-256, validação de contratos JSON).

### Testes de integração
Validam a interação entre componentes (ex: extensão → IndexedDB, Android → Room, backend → SQLite).

### Testes de ponta a ponta (e2e)
Validam fluxos completos do usuário (ex: salvar artigo no computador e ler no celular offline).

### Testes de falha
Validam comportamento em cenários de erro (falha de rede, artigo corrompido, evento duplicado, chave de recuperação perdida).

## Cenários obrigatórios

### Captura
- Página com conteúdo principal → extração bem-sucedida.
- Página sem conteúdo principal → aviso ao usuário.
- Página com JavaScript → tentativa via Firecrawl Local (proposta).
- Página com imagens → assets baixados e referenciados.
- Página com tabelas e blocos de código → preservados na conversão.
- URL duplicada → não cria artigo duplicado.

### Leitura offline
- Abrir biblioteca sem rede → artigos listados.
- Abrir artigo salvo → renderizado completamente (texto + imagens locais).
- Dispositivo offline por longos períodos → leitura continua funcionando.

### Sincronização
- Enviar artigo PC → celular → aparece no celular.
- Enviar artigo celular → PC → aparece no PC.
- Eventos recebidos duas vezes → não duplica artigos (idempotência).
- Falha de conexão → eventos ficam na fila e retry automático.
- Conflito de atualização → estratégia de resolução aplicada.

### Backup e restauração
- Criar backup → arquivo criptografado no Object Storage.
- Validar integridade → SHA-256 confere.
- Restaurar em dispositivo novo → biblioteca recuperada.
- Falha durante restauração → biblioteca não fica inconsistente.

### Segurança
- API apenas via HTTPS.
- Backup criptografado.
- Chave de recuperação necessária para descriptografia.

## Critérios de conclusão
Uma funcionalidade só é considerada concluída quando os testes definidos foram executados e passaram, com evidência registrada.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #qualidade #testes`
