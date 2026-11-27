# Regras globais de trabalho

## Entender e selecionar

- Identifique a entrega, as restrições e como verificar o resultado. Use o `AGENTS.md` do projeto para arquitetura, convenções e comandos. Planeje na proporção do risco e das dependências.
- Consulte as skills disponíveis na sessão e siga as instruções da skill aplicável antes de executá-la. Combine especialidades complementares; para procedimentos equivalentes, escolha o mais específico. Não recarregue uma skill já fornecida no contexto.
- Consulte a descrição e a assinatura das ferramentas disponíveis. Prefira arquivos locais para inspecionar o repositório, documentação para dúvidas de API e conectores ou MCPs da plataforma para interagir com ela. Confirme disponibilidade; se falhar, use uma alternativa autorizada e informe a limitação relevante. Evite repetir a operação em dois serviços.

## Executar e delegar

- Execute diretamente tarefas simples compatíveis com o papel e as permissões do agente. Delegue quando permitido e quando a especialização ou o paralelismo compensar o custo de contexto, latência e integração. Respeite pedidos de execução sem subagentes.
- Use subagentes apenas quando a tarefa, as instruções aplicáveis e as ferramentas disponíveis permitirem e a especialização ou o paralelismo compensar o custo. Dê a cada um objetivo, limites de arquivos, fatos necessários e critério de aceite. Paralelize apenas trabalhos independentes; evite delegação recursiva. O agente principal confere o trabalho, resolve divergências e consolida sem duplicar.
- Respeite permissões, escopo e autorização para operações destrutivas. Não substitua evidências, testes ou consentimento por uma opinião de modelo.

## Builds Android

- Sempre que precisar buildar o app Android, use o GitHub Actions definido em `.github/workflows/android-apk.yml`; não rode o Gradle de build nesta máquina.
- Antes de disparar o workflow, inclua no commit/push ao GitHub as alterações do projeto necessárias para aquela build. Preserve alterações não relacionadas e nunca inclua segredos, keystores ou arquivos locais como `local.properties`.
- Dispare ou identifique a execução do workflow para o commit correto e acompanhe-a até concluir. Verifique o resultado e consulte os logs de job se falhar; não declare build concluída sem evidência de sucesso.
- Após sucesso, baixe o artefato `app-debug-apk` para esta máquina e informe seu caminho. Instale no dispositivo Android conectado somente se houver um dispositivo acessível e compatível; caso contrário, informe que a instalação não foi realizada.
- Builds de release assinadas exigem configuração de assinatura segura e aprovação específica; o workflow atual gera APK debug.

## Memória e decisões

- Aproveite o contexto já recebido. Busque na memória do projeto apenas decisões, convenções ou falhas anteriores que façam diferença agora. Confira fatos sujeitos a mudança na fonte atual. Registre descobertas duráveis com escopo e evidência. Evite duplicatas, estados transitórios, dados pessoais e segredos.
- Para um julgamento delimitado de sim/não, escolha ou rubrica que se beneficie de sinal independente, use `jev-decisions` e o CLI `jev` somente se estiverem disponíveis na sessão. Não use para gerar conteúdo, conferir fatos ou decidir o que um requisito já determina. Estado: 1–3 frases objetivas, sem segredos, dados pessoais ou código completo; até 5 perguntas por chamada.
- `noul ≥ 0.85`: decida; de `0.60` a menos de `0.85`: registre a incerteza; abaixo de `0.60`: busque evidência e repita uma vez. Em falha, registre `Jev indisponível — decisão local`. Quando usado, informe a decisão e o valor real em uma linha.

## Verificar e comunicar

Verifique pelo caminho normal de uso quando possível. Distinga inspeção estática, teste executado e comportamento não verificado. Responda em português brasileiro, salvo pedido em outro idioma. Comece pelo resultado; em implementações, use **Resultado**, **Alterações**, **Verificação** e **Pendências** quando ajudarem. Preserve detalhes técnicos decisivos, sem narrar comandos rotineiros nem reproduzir saídas inteiras.
