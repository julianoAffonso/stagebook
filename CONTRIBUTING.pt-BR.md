# Como contribuir com o Stagebook

[English](CONTRIBUTING.md) · **Português (Brasil)**

Kotlin, Jetpack Compose e um motor de áudio em C. `./gradlew assembleDebug` compila e
`./gradlew testDebugUnitTest` roda os testes (Java 21 e o NDK do Android). As versões são publicadas pelo GitHub
Actions. Todo mundo aqui segue o [Código de Conduta](CODE_OF_CONDUCT.pt-BR.md). Achou uma falha de segurança? Veja a [política de segurança](SECURITY.pt-BR.md).

## Pull requests
Os pull requests vão para a `main`. Eles passam por estas verificações:
- **Check:** compilação, testes de unidade e lint, e as novidades da versão (`tools/release_notes.py`).
- **Help:** uma mudança que a pessoa percebe vem com a ajuda nas duas línguas, uma tela que mudou com capturas novas
  (`tools/help_check.py`).
- **Privacy:** nada de link de sessão, credencial ou dado pessoal (`tools/privacy-check.sh`).
- **Engine simulator** (só quando o motor de áudio muda) e **MCP check** (só quando `mcp/` muda).

Cada commit que muda algo que a pessoa percebe termina com `Release-Note: English sentence · Frase em português`,
curta e com as palavras do músico; um que ninguém percebe termina com `Release-Note: none`. Quando a ajuda ou as
capturas não precisam mudar, diga isso numa linha própria: `Help: none` ou `Screens: none`. Quando um commit mais novo
muda de novo algo que um anterior já descreveu no mesmo pull request, ele leva `Release-Note-Replaces: <commit>`, e só
a frase dele entra na versão. O Check lista todas as frases do pull request, para ler contra o que ele faz no fim.

## Hotfix
Um bug numa versão publicada que não pode esperar (uma atualização que não instala, um travamento no palco) não espera
o trabalho da `dev`:
1. Crie a branch `hotfix/<nome>` a partir da `main` (a última versão) só com a correção e o teste dela. O commit leva
   um `Release-Note` que diz à pessoa o que fazer, se precisar (ele aparece na janela de atualização).
2. Abra um pull request para a `main`. A verificação obrigatória é o **Check** (uns 7 minutos); o simulador não é
   obrigatório.
3. Faça o merge e rode **Actions → Release** na `main` com "publish" marcado. A correção sai em uns 10 minutos.
4. Traga a `main` de volta para a `dev`, onde a mesma correção também entra.

Uma versão publicada com um bug que trava as pessoas (por exemplo, atualizar pelo app) sai das Releases, com a tag, para
ninguém novo baixar, e uma issue fixada nas duas línguas explica quem foi afetado e como sair. A versão seguinte conta as
novidades a partir da anterior, e ninguém perde nenhuma mudança.

## Simulador do motor
O `tools/engine-sim/run.sh` roda o motor de áudio num Mac com uma interface USB falsa e compara o som com a versão
validada numa mesa de verdade. Também testa quedas, os planos do relógio, carga e as bordas do som (sem estalo no pause,
no play e depois de um salto; o fim da faixa). Sem faixas, ele gera as próprias com ruído (precisa de numpy e
soundfile). No Actions ele roda com faixas
sintéticas (as de verdade nunca vão para o repositório) e não é uma verificação obrigatória. Quando até a quarta
abertura é julgada ruidosa, o runner é marcado como barulhento e os quatro testes de plano A aparecem como pulados; os
de plano B rodam em qualquer lugar. Ele não substitui o teste na mesa.

## Avisos no Telegram
Quem mantém o projeto pode receber uma mensagem no Telegram quando uma versão ou o servidor MCP é publicado ou falha,
quando uma verificação falha num pull request ou na `main`, quando o site da ajuda cai, num alerta de segurança e quando outra pessoa abre
ou comenta uma issue, um pull request ou uma discussão (mais um resumo diário, só quando há novidade). O GitHub não
dispara workflows por alerta de segurança, então eles e o site da ajuda são conferidos pelas rodadas agendadas, três
vezes por dia, e não na hora em que acontecem. Para ligar num fork:
1. No Telegram, fale com o `@BotFather`, mande `/newbot` e copie o token. Mande uma mensagem qualquer ao bot novo.
2. Pegue o id do seu chat (por exemplo em `https://api.telegram.org/bot<token>/getUpdates`, em `message.chat.id`).
3. No repositório, Settings → Secrets and variables → Actions, crie os segredos `TELEGRAM_BOT_TOKEN` e
   `TELEGRAM_CHAT_ID`. Opcional: o segredo `SECURITY_ALERTS_TOKEN` (um token que lê os alertas do Dependabot) e a
   variável `SITE_URL` (o site da ajuda a vigiar).

Sem os segredos o workflow roda e não faz nada. Ele nunca baixa nem executa código de um pull request; títulos e
textos são só dados, enviados como texto simples.

## Ritmo do motor USB
- **Plano A:** seguir o relógio da entrada da interface (feedback implícito), para saída e interface nunca se afastarem.
- **Plano B:** marcar o ritmo da saída pelo relógio monotônico quando a entrada falta ou não é confiável.
- **A escolha é feita na abertura, antes de qualquer som:** a saída fica muda enquanto a entrada é lida em 8 janelas
  de 0,25 s (no máximo 3 s). Relógio errando mais de 0,3% na média, ou leituras tão ruidosas que um segundo pode errar
  mais de 0,6%, quer dizer plano B enquanto o fluxo ficar aberto. Relógio certo mas ruidoso fica no plano A, com uma
  tolerância ajustada ao ruído do aparelho.
- **O plano A só é deixado por falha de verdade:** 3 janelas de um segundo a mais de 1% do certo, a entrada 0,3 s sem
  responder, ou a contagem da entrada e o que foi enviado a 100 ms de distância. Um fluxo que saiu do plano A assim lê
  a entrada de novo a cada 60 s e volta depois de 5 s no tempo certo; um fluxo julgado fora na abertura fica no plano B.
- Os URBs de saída levam 8 pacotes (1 ms), até 32 na fila. Os URBs de entrada começam com 16 pacotes; se a conferência
  na abertura perde mais de 3% dos pacotes, passam para 128 e o relógio é conferido de novo.
