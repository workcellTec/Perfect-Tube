# Perfect Tube

Fork pessoal do [TubeHaus](https://github.com/biolend83/tubehaus), de biolend83, distribuído sob a mesma licença
**AGPL-3.0** (arquivo `LICENSE`). O app Android vem da branch `android-app` do TubeHaus; o Perfect Tube vive na
branch `perfect-tube` deste repositório.

- **APK mais recente:** https://github.com/workcellTec/Perfect-Tube/releases/download/latest/PerfectTube.apk
- **Pacote:** `io.github.workcelltec.perfecttube` (instala ao lado do TubeHaus)

## Customizações em relação ao TubeHaus

Cada item diz onde está a mudança, para conferir depois de cada atualização.

| O quê | Onde |
|---|---|
| Pacote e nome do app (`Perfect Tube`, e `Perfect Tube-test` no build de teste) | `android/build.gradle.kts` |
| Nome nos textos: `tr()` troca TubeHaus por `APP_NAME`, menos nos textos sobre o servidor TubeHaus | `common/src/app/tubehaus/ui/Strings.kt` |
| Nome fora do `tr()`: logo, abertura, TV, Android Auto, Novidades, avatar do perfil, OPML, User-Agent das letras | `ui/App.kt`, `ui/TvApp.kt`, `android/.../Car.kt`, `ui/WhatsNew.kt`, `ui/LibraryScreens.kt`, `data/Transfer.kt`, `engine/Lyrics.kt` |
| Logo do app (`PerfectTubeMark`, segue a cor de destaque do tema) no lugar da casa (`HouseMark`) | `ui/App.kt`, `ui/TvApp.kt` |
| Ícone adaptativo, monocromático, de notificação, cor de fundo e banner da TV | `android/src/main/res/drawable/ic_launcher_fg.xml`, `ic_launcher_mono.xml`, `ic_notification.xml`, `values/ic_launcher_colors.xml`, `drawable-xhdpi/tv_banner.png` |
| Tela Sobre: versão e código-fonte do fork, crédito "Baseado no TubeHaus, de biolend83 · AGPL-3.0" | `ui/SettingsScreen.kt` |
| Atualizações pelas releases do fork (`FORK_URL`, tags `perfect-v`, versão com 4 partes, notas "Novidades") | `engine/Remote.kt`, `ui/AppState.kt`, `ui/WhatsNew.kt` |
| Lista de clientes do YouTube (`clients.json`) continua vindo do TubeHaus | `engine/Remote.kt` (`CLIENTS_URL`, não mudar) |
| Sem convite do Discord e sem aviso de estrela no GitHub | `ui/App.kt`, `ui/AppState.kt`, `ui/Playback.kt`, `ui/Cast.kt` |
| Build e publicação do APK | `.github/workflows/perfect-tube.yml` |
| Aviso semanal de versão nova do TubeHaus | `.github/workflows/perfect-tube-upstream.yml` |

Os nomes internos do código (`app.tubehaus.*`) e os workflows do TubeHaus ficam como estão, para o merge ser simples.
Os workflows do TubeHaus não rodam aqui: só disparam nas branches dele e em tags `app-v*`.

## Build e assinatura

O workflow `perfect-tube.yml` roda a cada push na `perfect-tube`:

1. Versão `<versão do TubeHaus>.<número da build>` (ex.: `2.5.0.12`) e versionCode `versionCode do TubeHaus × 10000 + build`.
2. Assina com a chave fixa dos Secrets `PERFECT_TUBE_KEYSTORE_BASE64`, `PERFECT_TUBE_KEYSTORE_PASSWORD` e,
   opcional, `PERFECT_TUBE_KEY_ALIAS` (padrão `perfecttube`). Sem eles, usa a chave de debug do cache do Actions.
3. Publica `PerfectTube.apk` na release `latest` e cria a release `perfect-v<versão>` com as notas em
   "### Novidades" (o app mostra essa seção). Guarda as 5 últimas.

Trocar a chave obriga a desinstalar o app uma vez. Nunca coloque a keystore nem senhas no repositório.

## Atualizar a partir do TubeHaus

Quando o workflow semanal avisar (issue "TubeHaus X disponível") ou quando quiser:

1. Trazer a branch do TubeHaus e mesclar na `perfect-tube`:
   ```sh
   git remote add upstream https://github.com/biolend83/tubehaus   # só na primeira vez
   git fetch upstream android-app
   git checkout perfect-tube
   git merge upstream/android-app
   ```
2. Resolver conflitos mantendo o lado do TubeHaus e reaplicando só a customização da tabela acima.
   Os pontos que mais conflitam: `Strings.kt` (função `tr`), `App.kt` (logo e abertura), `SettingsScreen.kt` (Sobre)
   e `Remote.kt` (URLs, tag e `version()`).
3. Conferir que nada voltou:
   ```sh
   grep -rn "biolend83" common/src android/src --include=*.kt   # só CLIENTS_URL, o crédito na tela Sobre e o link do aviso legal
   grep -rn 'Where("app-v"\|= "app-v"\|HouseMark\|inviteToDiscordSoon\|starNote' common/src android/src --include=*.kt   # nada
   grep -n "applicationId" android/build.gradle.kts            # io.github.workcelltec.perfecttube
   ```
   Textos novos do TubeHaus com o nome dentro de `tr()` já saem como Perfect Tube; nomes fora do `tr()` precisam de `APP_NAME`.
4. Fazer o push da `perfect-tube` (commit em português). O CI compila; ele é a verificação da build.

Não faça push na branch `android-app` deste fork: ela dispara o `build.yml` do TubeHaus (Windows, Mac e Linux).
