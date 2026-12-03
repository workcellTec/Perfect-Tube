package app.tubehaus.ui

// Perfect Tube: traduções PT-BR próprias do fork. O tr() consulta este mapa antes do mapa PT do TubeHaus
// (Strings.kt), então aqui entram os textos que o TubeHaus ainda não traduziu e as correções das traduções dele.
// Fica num arquivo separado para as atualizações do TubeHaus não darem conflito. Para ver o que falta:
// python3 tools/pt-br-faltando.py

internal val PT_BR by lazy { mapOf(
    // Configurações: atalhos no cartão da conta
    "Update app" to "Atualizar app",
    "Logs and records" to "Logs e registros",
    "Looking for a new version…" to "Procurando versão nova…",
    "TubeHaus is up to date" to "O Perfect Tube está atualizado",
    // Tela Você: esconder as playlists
    "Playlists on You" to "Playlists na tela Você",
    "Watch later, Liked videos and your playlists on the You page. Nothing is deleted" to "Assistir mais tarde, Vídeos marcados com gostei e suas playlists na tela Você. Nada é apagado",
    "Hide" to "Esconder",
    "Playlists hidden. To show them again: Settings → Display & theme → Playlists on You" to "Playlists escondidas. Para mostrar de novo: Configurações → Tela e tema → Playlists na tela Você",
    // Configurações: Feeds e foco
    "Fade watched videos" to "Esmaecer vídeos assistidos",
    "In Subscriptions, videos you've watched are drawn faded" to "Em Inscrições, os vídeos que você já assistiu ficam esmaecidos",
    "Group feeds: last 30 days" to "Grupos: últimos 30 dias",
    "A subscription group shows the last 30 days instead of 7" to "Um grupo de inscrições mostra os últimos 30 dias em vez de 7",
    "Each channel's newest video from the last 30 days, if you haven't watched it" to "O vídeo mais novo de cada canal nos últimos 30 dias, se você ainda não assistiu",

    // Configurações: aparência
    "Design" to "Visual",
    "TubeHaus 1.5" to "Moderno",
    "Classic" to "Clássico",
    "Big cards" to "Cards grandes",
    "Glass" to "Vidro",
    "Default" to "Padrão",
    "Lyrics position" to "Posição da letra",

    // Configurações: player
    "Leaving the video page" to "Ao sair da página do vídeo",
    "Pause when leaving the video page" to "Pausar ao sair da página do vídeo",
    "No mini player: the video pauses" to "Sem miniplayer: o vídeo pausa",
    "Stop when leaving the video page" to "Parar ao sair da página do vídeo",
    "No mini player: the video closes" to "Sem miniplayer: o vídeo fecha",
    "Theater mode" to "Modo cinema",
    "The video across the window, everything else under it (T)" to "O vídeo ocupa a largura da janela e o resto fica embaixo (T)",
    "Video at a glance" to "Resumo do vídeo",
    "A summary, key moments and chapters made on this device from the captions" to "Um resumo, os momentos principais e capítulos feitos neste aparelho a partir das legendas",
    "Playback method" to "Método de reprodução",

    // Configurações: dados e bem-estar
    "Don't learn from what I watch" to "Não aprender com o que eu assisto",
    "History stays, but nothing goes into what TubeHaus learned about you" to "O histórico continua, mas nada entra no que o TubeHaus aprendeu sobre você",
    "Kids mode" to "Modo infantil",
    "Only the channels you pick, a daily time limit, and a PIN to leave it" to "Só os canais que você escolher, um limite de tempo por dia e um PIN para sair",

    // Atalhos de teclado
    "Keyboard shortcuts" to "Atalhos de teclado",
    "Play / pause" to "Reproduzir / pausar",
    "Back / forward 10 s" to "Voltar / avançar 10 s",
    "Back / forward 5 s" to "Voltar / avançar 5 s",
    "Slower / faster" to "Mais devagar / mais rápido",
    "Next / previous video" to "Vídeo seguinte / anterior",
    "Jump to 0–90%" to "Ir para 0–90%",
    "Refresh the page" to "Atualizar a página",
    "Full screen window" to "Janela em tela cheia",
    "Back / forward" to "Voltar / avançar",
    "Middle click" to "Clique do meio",
    "Open a video in a new window" to "Abrir um vídeo em nova janela",

    // Servidor e login pelo navegador
    "Or, for single sign-on (Authentik, ...) or to type nothing here:" to "Ou, para login único (Authentik, ...) ou para não digitar nada aqui:",
    "Sign in with the browser" to "Entrar pelo navegador",
    "Sign in on the page that opened and press Allow. On a TV, open this on your phone:" to "Entre na página que abriu e toque em Permitir. Numa TV, abra isto no celular:",
    "Code" to "Código",
    "app" to "app",
    "Nobody pressed Allow in time. Try again" to "Ninguém tocou em Permitir a tempo. Tente de novo",
    "This server has no accounts, or is older than 1.6.5: use the user name and password" to "Este servidor não tem contas ou é anterior à 1.6.5: use o usuário e a senha",
    "The server didn't answer" to "O servidor não respondeu",
    "The server sent something unreadable" to "O servidor mandou uma resposta ilegível",
    "The server didn't accept the login (Settings → Server)" to "O servidor não aceitou o login (Configurações → Servidor)",
    "The server says too many requests. Try again in a little while" to "O servidor diz que houve pedidos demais. Tente de novo daqui a pouco",
    "The server is busy right now. Try again in a few minutes" to "O servidor está ocupado agora. Tente de novo em alguns minutos",
    "The server has no HLS for this video" to "O servidor não tem HLS para este vídeo",
    "This video is unavailable" to "Este vídeo não está disponível",
    "No server" to "Nenhum servidor",
    "YouTube's answer arrived cut off" to "A resposta do YouTube chegou cortada",

    // Dispositivos próximos
    "Nearby devices" to "Dispositivos próximos",
    "Find TubeHaus on your other devices on this Wi-Fi: carry on watching, send videos, use this as a remote" to "Encontra o TubeHaus nos seus outros aparelhos neste Wi-Fi: continue assistindo, envie vídeos e use este como controle remoto",
    "Forget allowed devices" to "Esquecer dispositivos permitidos",
    "Devices allowed to control this one: {n}" to "Dispositivos que podem controlar este: {n}",
    "Allow {d}?" to "Permitir {d}?",
    "This device on your Wi-Fi wants to play videos and control the player here. Allow it from now on?" to "Este aparelho no seu Wi-Fi quer reproduzir vídeos e controlar o player aqui. Permitir daqui em diante?",
    "Allow" to "Permitir",
    "Don't allow" to "Não permitir",
    "Sent to {d}" to "Enviado para {d}",
    "Play on another device" to "Reproduzir em outro aparelho",
    "Other device" to "Outro aparelho",
    "No other TubeHaus found on this Wi-Fi. Open TubeHaus there and turn on Nearby devices in its settings." to "Nenhum outro TubeHaus encontrado neste Wi-Fi. Abra o TubeHaus no outro aparelho e ative Dispositivos próximos nas configurações dele.",
    "This device isn't answering. Is TubeHaus open on it, with Nearby devices on?" to "Este aparelho não está respondendo. O TubeHaus está aberto nele, com Dispositivos próximos ativado?",
    "Not found" to "Não encontrado",
    "Nothing is playing there." to "Nada está tocando lá.",
    "Nothing playing" to "Nada tocando",
    "Play or pause" to "Reproduzir ou pausar",
    "Remote" to "Controle",
    "Use as remote" to "Usar como controle",
    "Watch here" to "Assistir aqui",
    "Phone" to "Celular",

    // Modo infantil
    "Kids mode is on" to "Modo infantil ativado",
    "Only the {n} chosen channels can be watched." to "Só os {n} canais escolhidos podem ser assistidos.",
    "Today: {t} of {m} minutes" to "Hoje: {t} de {m} minutos",
    "Turn off kids mode" to "Desativar modo infantil",
    "Only videos from the channels you pick can be watched. Music, Shorts and comments are hidden, and Settings needs the PIN." to "Só os vídeos dos canais que você escolher podem ser assistidos. Música, Shorts e comentários ficam ocultos, e as Configurações pedem o PIN.",
    "Subscribe to the channels first, then pick them here." to "Inscreva-se nos canais primeiro e depois escolha-os aqui.",
    "Daily limit" to "Limite diário",
    "PIN (4 to 8 digits)" to "PIN (4 a 8 dígitos)",
    "Turn on" to "Ativar",
    "Not in kids mode" to "Fora do modo infantil",
    "This channel isn't one of the channels picked for kids mode." to "Este canal não está entre os canais escolhidos para o modo infantil.",
    "This video isn't from a channel picked for kids mode." to "Este vídeo não é de um canal escolhido para o modo infantil.",
    "That's all for today: the watch time for kids mode is used up." to "Por hoje é só: o tempo do modo infantil acabou.",

    // Perfis e PIN
    "PIN" to "PIN",
    "PIN again" to "Repita o PIN",
    "Wrong PIN" to "PIN errado",

    // Início
    "Good morning" to "Bom dia",
    "Good afternoon" to "Boa tarde",
    "Good evening" to "Boa noite",
    "Still up?" to "Ainda por aí?",
    "You've watched {t} today" to "Você assistiu {t} hoje",
    "Here's what's new for you" to "Veja as novidades para você",
    "New from your subscriptions" to "Novidades das suas inscrições",
    "More like what you watched" to "Mais do que você assistiu",
    "Channels you might like" to "Canais que você pode curtir",
    "For you" to "Para você",
    "Picked for “{t}”" to "Escolhidos para “{t}”",
    "More for you" to "Mais para você",
    "Your interests" to "Seus interesses",
    "Today's pick" to "Destaque do dia",

    // Resumo do vídeo
    "This video at a glance" to "Resumo deste vídeo",
    "Made on this device from the captions" to "Feito neste aparelho a partir das legendas",
    "Tap to see the key moments and search inside the video" to "Toque para ver os momentos principais e pesquisar dentro do vídeo",
    "Key moments" to "Momentos principais",
    "Less" to "Menos",
    "Find in this video" to "Pesquisar neste vídeo",
    "Not said in this video" to "Não é dito neste vídeo",
    "Said {n} times" to "Dito {n} vezes",
    "Made {n} chapters for this video: the seek bar shows them" to "{n} capítulos criados para este vídeo: a barra de progresso mostra",

    // Comentários
    "incl. replies" to "com respostas",
    "Translate" to "Traduzir",
    "Translating…" to "Traduzindo…",
    "Show original" to "Ver original",
    "This comment is in your language already" to "Este comentário já está no seu idioma",
    "Couldn't translate this comment" to "Não foi possível traduzir este comentário",
    "Add this language in System Settings → General → Language & Region → Translation Languages" to "Adicione este idioma em Ajustes → Geral → Idioma e Região → Idiomas de Tradução",

    // Música
    "Music home" to "Início da música",
    "Late-night music" to "Música para a madrugada",
    "Afternoon music" to "Música para a tarde",
    "Music for tonight" to "Música para esta noite",
    "Based on ‘{0}’" to "Com base em ‘{0}’",
    "Liked songs" to "Músicas curtidas",
    "Listen again" to "Ouvir de novo",
    "Albums and artists you opened" to "Álbuns e artistas que você abriu",
    "Find a song you want to hear" to "Encontre uma música que você quer ouvir",
    "Albums and artists come from YouTube Music, and songs play sound only. The lyrics come along too." to "Álbuns e artistas vêm do YouTube Music, e as músicas tocam só o áudio. A letra vem junto.",
    "Music videos on YouTube" to "Clipes no YouTube",
    "Popular music videos, new releases and live performances" to "Clipes populares, lançamentos e apresentações ao vivo",
    "Next songs" to "Próximas músicas",
    "Save song for offline" to "Salvar música para ouvir offline",
    "Removed from downloads" to "Removida dos downloads",

    // Downloads e salvamento automático
    "Save new videos" to "Salvar vídeos novos",
    "Saving new videos" to "Salvando vídeos novos",
    "New videos from this channel will be saved to watch offline" to "Os vídeos novos deste canal serão salvos para assistir offline",
    "New videos won't be saved anymore" to "Os vídeos novos não serão mais salvos",
    "Save as one file" to "Salvar como um arquivo",
    "Saving as one file..." to "Salvando como um arquivo...",
    "Saved: " to "Salvo: ",
    "Couldn't put it into one file." to "Não foi possível juntar em um arquivo.",

    // Correções de traduções do TubeHaus
    "Largest" to "Muito grande",
    "At the bottom" to "Embaixo",
    "Saved for offline: {t}" to "Salvo para assistir offline: {t}",
    "Quick picks" to "Seleções rápidas",
    "The TubeHaus name and house at the top" to "O nome e o logo do TubeHaus no topo",

    // Configurações: redesenho
    "Watching" to "Assistir",
    "Content" to "Conteúdo",
    "Account & data" to "Conta e dados",
    "More settings" to "Mais configurações",
    "Advanced" to "Avançado",
    "Tap to collapse" to "Toque para recolher",
    "{n} rare options, collapsed" to "{n} opções raras, recolhidas",
    "Rare options. Change them only if something isn't working well." to "Opções raras. Mude só se algo não estiver funcionando bem.",
    "Restore this category's defaults" to "Restaurar o padrão desta categoria",
    "Defaults restored" to "Padrão restaurado",
    "Collapse" to "Recolher",
    "Expand" to "Expandir",
    // Configurações: Player, bloqueio do YouTube ("Sign in to confirm you're not a bot")
    "Use my Google account when YouTube blocks" to "Usar minha conta Google quando o YouTube bloquear",
    "Only when every other way is asked to sign in on this network. It usually works, but it is traffic from an unofficial app on your account: YouTube may warn, limit or suspend it. Turn it off to keep the account out of the player." to
        "Só quando todos os outros jeitos pedirem login nesta rede. Costuma funcionar, mas é tráfego de um app não oficial na sua conta: o YouTube pode avisar, limitar ou suspender a conta. Desligue para o player nunca usar a conta.",
    "YouTube is blocking this network and refused your Google account too. Its answer:" to "O YouTube está bloqueando esta rede e também recusou pela sua conta Google. A resposta dele:",
    "Connect a Google account first." to "Conecte uma conta Google antes.",
    "Player diagnostics" to "Diagnóstico do player",
    "Each try to load a video: the way, YouTube's answer, the network and IPv4 or IPv6" to "Cada tentativa de abrir um vídeo: o jeito usado, a resposta do YouTube, a rede e se foi IPv4 ou IPv6",
    "Nothing yet: play a video and come back." to "Nada ainda: abra um vídeo e volte aqui.",

    // Novas telas: Resumo do dia, Favorito, Tema por canal, tela Você
    "Today's digest" to "Resumo do dia",
    "{n} new videos from {c} favourite channels" to "{n} vídeos novos de {c} canais favoritos",
    "{n} new videos from the channels you watch most" to "{n} vídeos novos dos canais que você mais assiste",
    "Watch all" to "Assistir tudo",
    "1 new" to "1 novo",
    "{n} new" to "{n} novos",
    "seen" to "visto",
    "From the channels you watch most. Tap the heart on a channel's page to pick your favourites." to
        "Dos canais que você mais assiste. Toque no coração na página de um canal para escolher seus favoritos.",
    "Watch now" to "Assistir agora",
    "Saved" to "Salvo",
    "Favourite" to "Favorito",
    "Removed from favourites" to "Removido dos favoritos",
    "Its new videos will open Home, in Today's digest" to "Os vídeos novos dele vão abrir o Início, no Resumo do dia",
    "New videos from your favourite channels at the top of Home" to "Vídeos novos dos seus canais favoritos no topo do Início",
    "Channel colours" to "Tema por canal",
    "A channel's page takes the colours of its banner" to "O fundo, as barras, o mini player e os menus ficam com as cores do banner do canal",
    "Frosted glass" to "Vidro fosco",
    "Matte cards" to "Cartão fosco",
    "Later" to "Ver depois",
    "In the queue" to "Na fila",
    "In this list" to "Nesta lista",
    "Less of this" to "Menos disso",
    "video or channel" to "vídeo ou canal",
    "Each video is a card in a soft colour taken from its picture" to "Cada vídeo vira um cartão com uma cor fosca tirada da própria capa",
    "The bars, the mini player, messages and menus show the page blurred behind them" to
        "As barras, o mini player, os avisos e os menus mostram a página desfocada atrás deles",
    "Switch account" to "Trocar conta",

    // Rodada 5
    "Continuing from {t}" to "Continuando de {t}",
    "From the start" to "Do início",
    "App icon" to "Ícone do app",
    "Red" to "Vermelho",
    "The new icon shows on the home screen in a moment. With themed icons on, it takes the wallpaper's colours" to "O novo ícone aparece na tela inicial em instantes. Com os ícones com tema ligados, ele pega as cores do papel de parede",

    // Textos em constantes (o pt-br-faltando.py só acha literais dentro de tr())
    BOT_CHECK to "O YouTube está bloqueando esta rede (pede login). Espere uns minutos e tente de novo, ou use outra rede. Detalhes em Configurações → Player → Diagnóstico do player.",
    KIDS_TIME_UP to "Por hoje é só: o tempo de vídeo do modo infantil acabou.",
) }
