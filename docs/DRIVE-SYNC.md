# Sincronização com Google Drive

O NOUS usa a Drive API v3 com o escopo `drive.appdata`. Cada artigo tem um ID estável. Versões de texto ficam em `<id>-<sha256>.md`, imagens locais em arquivos binários por hash e alterações em `<id>-<operação>.json`. O registro JSON só é publicado depois dos arquivos que referencia. O Room mantém a biblioteca e a fila de envio, inclusive sem conexão.

## Configuração do APK

- No projeto Google Cloud do NOUS, habilite a Google Drive API e configure o público e a tela de consentimento OAuth. Se o app estiver em teste, inclua a conta usada na validação.
- Cadastre um cliente OAuth Android para `com.felipeserver.nous_readitlater` com o SHA-1 do certificado que assinou o APK distribuído. `apksigner verify --print-certs app-debug.apk` mostra o SHA-1 público.
- No mesmo projeto, crie um cliente OAuth do tipo aplicativo da Web e forneça o ID público dele em `NOUS_GOOGLE_WEB_CLIENT_ID`, por variável de ambiente ou propriedade Gradle na VM. O Android não precisa do segredo desse cliente.
- Sem esse ID, os ajustes exibem o estado de configuração pendente e a biblioteca funciona localmente. Um APK assinado com outro certificado exige o cliente Android correspondente.

## Validação

Conecte a mesma conta de teste em duas instalações. Salve um artigo, avance no leitor e arquive-o na primeira. Na segunda, sincronize e confira que o artigo, a posição e as imagens já salvas voltam a funcionar offline. Desligue a rede de uma instalação, exclua o artigo na outra e sincronize as duas depois de reconectar. A exclusão deve prevalecer sobre operações antigas.

Os testes de instrumentação usam bancos isolados e um transporte de teste para verificar persistência, conflitos, retomada após falha de envio e restauração sem gravar no Drive da pessoa que roda os testes.
