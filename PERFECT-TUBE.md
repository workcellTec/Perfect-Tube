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
| Tradução PT-BR completa: mapa `PT_BR`, consultado pelo `tr()` antes do `PT` do TubeHaus | `ui/PtBr.kt`, linha `"pt" ->` de `tr()` em `ui/Strings.kt` |
| Textos que estavam fora do `tr()`: nome "Phone" dos Dispositivos próximos e erros de reprodução | `ui/Nearby.kt` (`myName`), `ui/Playback.kt` (`else -> e.message?.let { tr(it) }`) |
| Verificador de textos sem tradução (roda no CI e aparece no resumo da build, sem travar) | `tools/pt-br-faltando.py` |
| Conta Google (só leitura): login, sessão criptografada, sincronização e mistura no Início | `common/src/app/tubehaus/account/*`, `ui/AccountSettings.kt`, `android/.../GoogleLogin.kt` (seção abaixo) |
| Bloqueio "Sign in to confirm you're not a bot": pausa anti-bloqueio sem pré-carga (porte do #184 do servidor), diagnóstico do player e conta Google no player em todo vídeo (Safari HLS com PO token do BotGuard e o "n" do caminho da playlist resolvido pelo `Cipher.manifest`, como no yt-dlp #15602, depois TV; ligada, `playerAccountOff` desliga). Com a conta conectada ela vai primeiro (`YouTube.stream` → `account`, prazo `ACCOUNT_MS` de 10 s); só quando ela falha ou passa do prazo o vídeo segue pelos clientes sem conta (`device`), e se os dois recusam a resposta da conta é o erro mostrado (`loginMessage`). O "n" da playlist tem prazo de 10 s (`N_MS`); o `WebSolver` lê o player com o `fastpre.js`. O Diagnóstico mostra o tempo de cada caminho e por qual o vídeo tocou ("tocou pela conta Google (Safari)"). O `mint` do BotGuard foi acrescentado à mão em `common/sabr/page-src.mjs` e no `sabr-lite.js` (o build do lite não é reproduzível byte a byte: dependências transitivas mudam); o `sabr-page.js` foi refeito com `node buildpage.mjs`. Sem forçar IPv4/IPv6: misturava os tipos e dava 403 no googlevideo | `engine/BotWall.kt`, `engine/PlayerLog.kt`, `engine/Net.kt` (EventListener), `engine/YouTube.kt` (`stream`/`device`/`clients`/`account`/`safari`), `engine/SabrHost.kt` (`mint`), `engine/Cipher.kt` (`manifest`), `common/sabr/*` (`__thSabr.mint`), `ui/Streams.kt`, `ui/Playback.kt` (`PlayerLog.opened`, `loginMessage`), `android/.../AndroidPlayer.kt` (`PlayerLog.started`), `ui/ShortsScreen.kt` (`ahead`), `ui/SettingsScreen.kt`, `data/Library.kt` (`playerAccountOff`), `android/.../TubeApp.kt` (`watchNetwork`) |
| Abertura: a logo se monta (placas caem, play salta, barra enche) e o nome sobe (`OpeningIntro`, parâmetro `build` de `PerfectTubeMark`) | `ui/App.kt` |
| Tema por canal: cor do banner como destaque do app todo enquanto o canal está na frente, e em tons dela o fundo, as barras, os cartões, os menus e a faixa da barra de status (`tonedBy`, `app.pageBg`); o chip escolhido na cor do canal (`LocalAccent`, `app.pageAccent`, `PageTint` em volta das telas, `ChannelTint` no canal; chave em Aparência) | `ui/ChannelTheme.kt`, `ui/Theme.kt` (`accent`, `accentSoft`), `ui/AppState.kt`, `ui/App.kt`, `ui/ChannelScreens.kt`, `ui/Components.kt` (`Chip`), `ui/SettingsScreen.kt`, `data/Library.kt` (`channelTheme`), `android/.../MainActivity.kt` (`pageBg`) |
| Vidro fosco (celular): a página passa por baixo das barras, desfocada (34dp) na barra de baixo, no topo, no mini player, nos avisos e no menu ⋮ do vídeo; Android 11 e anteriores ficam com a cor quase opaca. Biblioteca Haze 1.6.10 (Apache 2.0). Listas da altura da página reservam o espaço das barras (`BarRoom`, `rememberUnderBars`); as outras telas continuam com o espaço em volta. Chave em Aparência | `ui/Glass.kt`, `ui/App.kt` (`Shell`, `PhoneBar`, avisos), `ui/WatchScreen.kt` (mini player), `ui/Components.kt` (`ItemGrid`, `Refreshable`, `VideoSheet`, `Chip`), `ui/Home2.kt`, `ui/SettingsScreen.kt`, `data/Library.kt` (`glass`), `android/build.gradle.kts`, `desktop/build.gradle.kts` |
| Inscrições: Gerenciar e Atualizar como botões redondos ao lado da busca (antes numa linha própria, com um vão à esquerda) | `ui/LibraryScreens.kt` (`SubsScreen`) |
| Resumo do dia no Início (vídeos novos dos favoritos, como histórias) e botão Favorito no canal; chave em Feeds e foco | `ui/DailyDigest.kt`, `ui/HomeScreen.kt`, `ui/ChannelScreens.kt`, `ui/SettingsScreen.kt`, `data/Library.kt` (`favChannels`, `dailyDigest`) |
| Tela do vídeo: botões em pílulas de 36dp, capítulos em pílulas sob o vídeo, descrição em cartão que expande também no celular; prévia da barra maior (232dp) | `ui/WatchScreen.kt` (`Actions`, `Chip`, `ChapterPills`, `Info`), `ui/PlayerControls.kt` (`SeekBar`) |
| Tela Você: foto e nome da conta Google em cima, atalhos em pílulas (Trocar conta, Conta Google, Sincronizar, Configurações) | `ui/LibraryScreens.kt` (`YouPage`, `YouPill`) |
| Build e publicação do APK (PRs para a perfect-tube só compilam) | `.github/workflows/perfect-tube.yml` |
| Aviso semanal de versão nova do TubeHaus | `.github/workflows/perfect-tube-upstream.yml` |

Os nomes internos do código (`app.tubehaus.*`) e os workflows do TubeHaus ficam como estão, para o merge ser simples.
Os workflows do TubeHaus não rodam aqui: só disparam nas branches dele e em tags `app-v*`.

## Tradução PT-BR

O texto em inglês é a chave da tradução: `tr("Fade watched videos")`. No português, o `tr()` procura primeiro no
`PT_BR` (`ui/PtBr.kt`, só do Perfect Tube), depois no `PT` do TubeHaus (`ui/Strings.kt`), e por último mostra o inglês.

- **Texto novo na interface:** sempre `tr("texto em inglês")`, e a tradução vai no `PtBr.kt`.
- **Tradução do TubeHaus de que não gostou:** repita a mesma chave no `PtBr.kt` com o texto novo; ela vale no lugar da dele.
- **Ver o que falta:** `python3 tools/pt-br-faltando.py`. O CI roda o mesmo script e lista o resultado no resumo da build.
  Ele também avisa quando uma entrada do `PtBr.kt` não é mais usada (o TubeHaus mudou o texto em inglês): aí é só trocar a chave.
- O nome TubeHaus dentro das traduções vira Perfect Tube sozinho (função `tr`), menos nos textos sobre o servidor.
- Textos guardados em constante (`BOT_CHECK`, `KIDS_TIME_UP`) o script não enxerga: a tradução usa a constante como chave
  no `PtBr.kt` (`BOT_CHECK to "..."`). Se o TubeHaus criar outra, procure com `grep -rn 'const val [A-Z_]* = "' common/src`.
- Os textos da conta Google ficam em `account/AccountText.kt`, fora do `PtBr.kt`.
- Num arquivo de tela, nunca escreva `app.tubehaus.<pacote>.X` dentro de uma função que tem a variável `app`:
  o Kotlin lê como membro dela e a build quebra. Importe a classe.

## Conta Google

Login pela página do próprio Google numa WebView (`GoogleLoginActivity`). O app guarda os cookies de `*.youtube.com`
criptografados com a Android Keystore em `people/<pessoa>/google-account.bin`, e só os manda para `www.youtube.com` e
`music.youtube.com`, nas chamadas `InnerTube.call(..., signed = true)` das listas da conta e do player: com a conta conectada, **todo vídeo
vai primeiro pela conta** (ver a tabela, bloqueio "Sign in to confirm you're not a bot").
A sessão não entra em backup, exportação nem no servidor TubeHaus.

Com "Refletir no YouTube" ligado (fase 2, `account/AccountWrite.kt`), cada mudança de um toque também vai para a conta:
inscrever, curtir e "não gostei", Assistir mais tarde, as playlists que vieram da conta (chave `YT<id>`) e o histórico
(um vídeo assistido por 30 s, por uma chamada `player` assinada à parte, só para o endereço de registro). Uma fila
por pessoa (`people/<pessoa>/google-account-queue.json`), 5 s de espera para o "Desfazer", um pedido por vez, no
máximo 60 por hora. Mudanças em massa (importações, "Remove watched videos", "Unsubscribe from all") não vão.

**YouTube Music à parte** (chave "Separar o YouTube Music", ligada por padrão; escolhas do Brendon em 2026-12-02:
esconder de vez, maioria + mover na mão, tirar das curtidas e do histórico). A conta não diz onde uma playlist foi
criada, então `AccountSync.musicTypes` pergunta ao YouTube Music (WEB_REMIX assinado) o `musicVideoType` de cada faixa:
- playlist com 60% ou mais de ATV/OMV é de música: fica fora do app (`AccountPrefs.musicLists`, id -> nome) e não é
  baixada. Decidida uma vez; as de vídeo com 5+ faixas ficam em `videoLists`. "Mover para Música" no menu da playlist
  e "Mostrar no app" em Conta Google mudam isso. Nada vai para o YouTube (sem `mirror`);
- curtidas: as faixas ATV de `VLLM` (e canais "- Topic") saem de "Vídeos marcados com gostei" e vão para as curtidas
  da aba Música (`MusicData.liked`); clipes ficam nos vídeos;
- histórico: as faixas ATV de `FEmusic_history` (e canais "- Topic") não entram nem ensinam o gosto.
Só mexe no que veio da conta (`Known`). Sem resposta do YouTube Music, nada é separado naquela vez. Desligar a chave
traz as playlists de volta; curtidas e histórico já separados ficam onde estão.

Pontos de ligação no código do TubeHaus (reaplicar depois de um merge, se sumirem):

| Onde | O quê |
|---|---|
| `engine/InnerTube.kt` | `signer` e o parâmetro `signed` de `call()` |
| `ui/Platform.kt`, `android/.../TubeApp.kt` | `val account: AccountHost?` (Android fora da TV) |
| `android/src/main/AndroidManifest.xml` | atividade `.GoogleLoginActivity` |
| `ui/AppState.kt` | `val account` e `rec.account` |
| `ui/App.kt` | `app.account.syncSoon()` na abertura |
| `data/Store.kt` | `mirror` e as chamadas dele em `subscribe`, `likeSong`, `setInList` (parâmetro `toAccount`), `renamePlaylist`, `deletePlaylist` |
| `ui/Playback.kt` | `accountMs`: aos 30 s, `app.account.watched(v)` |
| `ui/LibraryScreens.kt` | "Criar também na conta", "Só no app", "Mover para Música" e o aviso ao apagar; `toAccount = false` em "Remove watched videos" |
| `rec/Recommend.kt` | `account`, `fromAccount()` e `mix()` no `home()` |
| `ui/Home2.kt` | título da prateleira `"acct"` |
| `ui/HomeScreen.kt` | `AccountExpiredBanner(app)` |
| `ui/SettingsScreen.kt` | grupo "Conta Google" em Seus dados, linha de `HomeMixItems` em Feeds e foco, e `Note`, `SItem`, `Toggle`, `Seg` como `internal` |

## Build e assinatura

O workflow `perfect-tube.yml` roda a cada push na `perfect-tube`:

1. Versão `<versão do TubeHaus>.<número da build>` (ex.: `2.5.0.12`) e versionCode `versionCode do TubeHaus × 10000 + build`.
2. Assina com a chave fixa dos Secrets `PERFECT_TUBE_KEYSTORE_BASE64`, `PERFECT_TUBE_KEYSTORE_PASSWORD` e,
   opcional, `PERFECT_TUBE_KEY_ALIAS` (padrão `perfecttube`). Sem eles, usa a chave de debug do cache do Actions.
3. Publica `PerfectTube.apk` na release `latest` e cria a release `perfect-v<versão>` com as notas em
   "### Novidades" (o app mostra essa seção no aviso de atualização). Guarda as 5 últimas.

### Notas de versão

`tools/notas-da-versao.py` monta as Novidades a partir dos commits do push. Por isso, cada commit (ou o
título e a descrição do PR, no squash) é escrito para quem usa o app, em português:

```
Título curto do que mudou para o usuário

- Um item por mudança que dá para ver ou sentir no app.
  Linhas continuadas com dois espaços na frente viram parte do mesmo item.
```

O título vira um item em negrito, os itens "- " viram subitens. "(#N)" e linhas de assinatura saem.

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
   Os pontos que mais conflitam: `Strings.kt` (função `tr`, inclusive a linha `"pt" -> PT_BR[s] ?: PT[s] ?: s`), `App.kt` (logo e abertura), `SettingsScreen.kt` (Sobre e conta Google)
   e `Remote.kt` (URLs, tag e `version()`).
3. Conferir que nada voltou:
   ```sh
   grep -rn "biolend83" common/src android/src --include=*.kt   # só CLIENTS_URL, o crédito na tela Sobre e o link do aviso legal
   grep -rn 'Where("app-v"\|= "app-v"\|HouseMark\|inviteToDiscordSoon\|starNote' common/src android/src --include=*.kt   # nada
   grep -n "applicationId" android/build.gradle.kts            # io.github.workcelltec.perfecttube
   ```
   Textos novos do TubeHaus com o nome dentro de `tr()` já saem como Perfect Tube; nomes fora do `tr()` precisam de `APP_NAME`.
   Rodar `python3 tools/pt-br-faltando.py` e traduzir no `PtBr.kt` o que ele listar.
4. Fazer o push da `perfect-tube` (commit em português). O CI compila; ele é a verificação da build.

Não faça push na branch `android-app` deste fork: ela dispara o `build.yml` do TubeHaus (Windows, Mac e Linux).
