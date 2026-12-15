# Folio — execução autônoma e aceite por feature

## Contrato
- Branch: test/folio-roadmap, criada a partir de 0916a4b12903c3ebca36dbf44d3a49df95502d0f (main).
- Roadmap normativo: TODO.md; painel https://chatgpt.com/space/page_9191a950ffc08191bb9367b1445b3f25.
- Nunca usar Android pessoal; Roborazzi e emulador descartável do Actions. Nenhuma publicação de teste no canal main. Não mesclar sem autorização.
- Continue: revisar evidência do SHA mais recente, corrigir, validar, atualizar e só avançar com gate da feature aprovado.

## Gate 10/10
1. Escopo funcional completo, sem comportamento simulado.
2. Estados normal/vazio/carregamento/erro/retry/cancelamento aplicáveis.
3. Persistência, segurança e compatibilidade dos dados; migração/sync quando aplicável.
4. NOUS Design System remoto e identidade editorial do Folio.
5. Usabilidade, feedback e layouts adaptativos.
6. Acessibilidade (semântica, contraste, toque, texto ampliado, redução de movimento/transparência).
7. Motion fluido, reversível/interrompível quando aplicável, sem trabalho óptico redundante.
8. Desempenho: benchmark comparável onde relevante, sem alegar resultados de GPU física a partir de SwiftShader.
9. Regressão: testes dirigidos, suíte integral e lint na aceitação; integração Android no emulador quando pertinente.
10. Evidência: previews reais claro/escuro, relatórios, commit e painel atualizados.

Um critério não aplicável precisa de justificativa. Sem evidência não marcar aprovado. Restrições físicas e integrações que exigem uma conta real ficam explícitas; não acessar dados pessoais nem simular validação. Se um requisito indispensável ficar bloqueado, registrar a causa e executar somente trabalho independente da própria feature até resolver.

## R01 — P0.1 Share Capture Sheet (ativa)

Baseline b89f1ff / CI 49629417226: 56 testes JVM, zero falhas, oito PNGs reais de captura/sucesso/cápsula/erro (claro/escuro), revisão visual realizada. APK 126.1 foi publicado anteriormente na branch histórica. Roborazzi usava redução de movimento e fundo de teste: não confirma integração com outro app nem animação real.

Nesta rodada: configuração da branch, gates e aceitação em Android emulado. Verificar captura de texto sem rede, retorno ao app de origem, abertura do artigo persistido por ID, biblioteca, erro de entrada inválida e screenshots reais da Activity translúcida. O fluxo usa superfícies Folio econômicas, não refração fictícia de pixels de outro app. Não introduzir fila durável nesta etapa; pertence a P0.2.

Status: **em validação**, não 10/10. Run 128 (SHA 4d77eef): preflight JVM integral, APK e assinatura aprovados; o primeiro teste de emulador não identificou o estado final e não coletou evidência suficiente. Run 129 (SHA 86133fc): o Android instalou o APK, resolveu ACTION_SEND para ShareOverlayActivity e salvou o primeiro texto; o botão Abrir agora iniciou MainActivity. O teste teve dois falsos positivos/negativos: procurou o título ainda visível no cartão em vez do corpo do artigo no Reader, e usou package-scoped am start para repetir a intent, trazendo a MainActivity existente para frente. A aplicação não foi considerada defeituosa. A rodada atualiza o gate para esperar MainActivity + corpo exclusivo do artigo, usa o componente resolvido explicitamente após verificar o intent-filter, tolera falhas transitórias de UiAutomation e verifica o texto da cápsula antes do auto-dismiss. Próxima feature: P0.2 apenas após a conclusão dos gates aplicáveis à P0.1. Validação física no Poco permanece fora do escopo autorizado.
