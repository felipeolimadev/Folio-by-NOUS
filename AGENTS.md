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

- O desenvolvimento e as edições de código acontecem nesta máquina; nunca rode Gradle de build Android localmente.
- Para cada APK, faça commit e push ao GitHub das alterações necessárias, preservando mudanças não relacionadas. Nunca inclua segredos, keystores ou `local.properties` no commit.
- A VM builder persistente é `android-vm` (ID atual: `vm-93c53f600404472aafb0f697fa844340`). Acesse por SSH com `npx freestyle@latest vm ssh vm-93c53f600404472aafb0f697fa844340 --team acct-2b0166ad0e134888b342a56a1a7f9024`.
- Atualize o checkout na VM para o commit exato enviado ao GitHub e execute `./gradlew --no-daemon assembleDebug` dentro da VM. O repositório requer autenticação GitHub; use credenciais de curta duração/escopo mínimo e nunca grave tokens no clone, histórico ou logs.
- A VM tem OpenJDK 17 e Android SDK em `/opt/android-sdk`; `ANDROID_HOME` e `ANDROID_SDK_ROOT` são exportados pelo `/etc/profile.d/android-sdk.sh`, carregado no `.bashrc` do usuário ubuntu. O SDK inclui platform-tools e plataformas API 37.0 e 37.2-beta3; aceite as licenças necessárias antes do build.
- Reutilize os caches Gradle na VM. Configure credenciais de assinatura somente por canal seguro. O workflow anterior assina debug com keystore próprio do GitHub Actions; para atualizar a instalação existente, o APK precisa da mesma chave. Não substitua essa chave silenciosamente por um debug keystore diferente.
- Acompanhe o build até concluir, confira os logs e confirme que o APK corresponde ao commit esperado. Se falhar, consulte os logs da VM e informe a causa.
- Transfira o APK da VM para esta máquina e informe o caminho local. Instale no dispositivo Android conectado somente se houver dispositivo acessível e compatível; caso contrário, informe que a instalação não foi realizada.
- Não declare build concluída sem evidência de sucesso. Builds release assinadas exigem configuração segura e aprovação específica.

## Memória e decisões

- Aproveite o contexto já recebido. Busque na memória do projeto apenas decisões, convenções ou falhas anteriores que façam diferença agora. Confira fatos sujeitos a mudança na fonte atual. Registre descobertas duráveis com escopo e evidência. Evite duplicatas, estados transitórios, dados pessoais e segredos.
- Para um julgamento delimitado de sim/não, escolha ou rubrica que se beneficie de sinal independente, use `jev-decisions` e o CLI `jev` somente se estiverem disponíveis na sessão. Não use para gerar conteúdo, conferir fatos ou decidir o que um requisito já determina. Estado: 1–3 frases objetivas, sem segredos, dados pessoais ou código completo; até 5 perguntas por chamada.
- `noul ≥ 0.85`: decida; de `0.60` a menos de `0.85`: registre a incerteza; abaixo de `0.60`: busque evidência e repita uma vez. Em falha, registre `Jev indisponível — decisão local`. Quando usado, informe a decisão e o valor real em uma linha.

## Verificar e comunicar

Verifique pelo caminho normal de uso quando possível. Distinga inspeção estática, teste executado e comportamento não verificado. Responda em português brasileiro, salvo pedido em outro idioma. Comece pelo resultado; em implementações, use **Resultado**, **Alterações**, **Verificação** e **Pendências** quando ajudarem. Preserve detalhes técnicos decisivos, sem narrar comandos rotineiros nem reproduzir saídas inteiras.
## Validação Visual e Hot Reload (Jetpack Compose)

Este projeto é Android puro, sem target JVM/Desktop de Compose Multiplatform. Compose Hot Reload (`hotRunJvm`) e o servidor MCP `hotMcpServer` não se aplicam à configuração atual.

### Android CLI e previews headless

A Android CLI oficial está instalada (`android --version`: `1.1.16919734`) e `android init` foi executado na raiz para inicializar a skill oficial. Configure `ANDROID_HOME` para o SDK local (`C:\Users\Felipe CPD\AppData\Local\Android\Sdk`) se o ambiente de terminal ainda não o definir.

- Listar previews disponíveis: `android preview list`
- Renderizar preview em PNG + árvore de componentes (usando daemon para velocidade): `android preview render --fqn <pacote.ArquivoKt.NomeDoPreview> --daemon --component-tree -o /tmp/compose-previews`
- Inspecione o PNG abrindo a imagem gerada e confira o JSON de bounds/semântica ao lado. Use limites e nós para identificar desalinhamento, conteúdo cortado, textos inesperados e hierarquia semântica; ajuste a UI e renderize novamente.

### Regra de ouro

Sempre que criar ou modificar componentes de UI (`@Composable`), renderize o `@Preview` correspondente para validar layout, alinhamento, textos e árvore de componentes antes de finalizar a tarefa. Crie funções `@Preview` isoladas e representativas para novas telas, cobrindo estados vazio, carregando, erro e sucesso.

### Hot Reload (se aplicável)

Se futuramente o projeto ganhar target JVM/Desktop ou Compose Multiplatform com Hot Reload configurado, rode a aplicação com reload automático usando `./gradlew :hotRunJvm --autoReload` (ou a task equivalente exposta pelo plugin). Se `hotMcpServer` estiver habilitado no projeto/ambiente, use suas ferramentas MCP para capturar screenshots e ler logs de erro de UI.
