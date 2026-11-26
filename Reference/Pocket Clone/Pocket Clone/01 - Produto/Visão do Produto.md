# Visão do Produto — Reader Local-First

## Problema que o aplicativo resolve
Usuários salvam artigos da internet para ler depois, mas as soluções existentes:
- Dependem de serviços centralizados e exigem conexão com a internet para leitura.
- Não garantem cópias locais dos artigos nos dispositivos.
- Apresentam anúncios, pop-ups e elementos desnecessários que prejudicam a experiência de leitura.
- Não oferecem controle local dos dados nem backup criptografado sob responsabilidade do usuário.

## Proposta de valor
Um aplicativo de leitura local-first que permite salvar artigos de qualquer dispositivo, manter a biblioteca disponível offline, sincronizar automaticamente entre dispositivos e ler com uma interface minimalista e tipografia confortável.

## Público-alvo
Leitores que consomem artigos da internet regularmente e valorizam:
- Disponibilidade offline.
- Privacidade e controle local dos dados.
- Experiência de leitura limpa, sem distrações.

## Experiência desejada
- Interface minimalista, focada na leitura.
- Tipografia confortável e boa organização.
- Remoção automática de elementos desnecessários das páginas originais.
- Captura automática: salvar um artigo sem selecionar manualmente os elementos da página.
- Funcionamento sem conexão com a internet.

## Princípios de design
1. **Leitura em primeiro lugar:** tudo o que não serve à leitura é removido ou escondido.
2. **Local-first:** o dispositivo mantém cópias locais; o servidor serve principalmente para sincronização e backup.
3. **Captura automática:** o usuário salva sem esforço manual de seleção de elementos.
4. **Minimalismo:** não se transforma em rede social nem em gerenciador complexo de conhecimento.
5. **Sincronização bidirecional:** funciona tanto do celular para o computador quanto no sentido inverso.

## Funcionalidades essenciais (MVP)
- Capturar artigos automaticamente de qualquer página.
- Extrair o conteúdo principal da página.
- Converter conteúdo para Markdown.
- Salvar artigos localmente no dispositivo.
- Ler artigos offline.
- Sincronizar artigos entre dispositivos.
- Preservar imagens e recursos necessários.
- Sincronizar estado de leitura (lido/não lido, posição).
- Favoritos, tags e arquivamento.
- Backup e restauração da biblioteca.

## Funcionalidades futuras (pós-MVP)
- Recomendações baseadas no histórico de leitura (apenas local, sem rede social).
- Anotações e destaques nos artigos.
- Exportação da biblioteca para outros formatos.
- Integração com mais fontes de captura (e-mail, compartilhamento nativo do Android).

## O que o produto deliberadamente não pretende ser
- **Rede social:** não há perfis públicos, compartilhamento social nem feed comunitário.
- **Gerenciador complexo de conhecimento:** não é um substituto para Notion, Obsidian ou similares como ferramenta de anotação geral.
- **Plataforma com gamificação:** não há pontos, badges, rankings ou métricas de engajamento social.

---
**Maturidade:** proposta · Última atualização: 2026-11-26  
**Tag:** `#projeto/reader-local-first #produto`
