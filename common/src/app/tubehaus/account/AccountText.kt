package app.tubehaus.account

import app.tubehaus.ui.L
import app.tubehaus.ui.tr

// Perfect Tube: os textos da conta Google. Ficam aqui, fora do Strings.kt do TubeHaus, para o merge com o
// upstream não mexer neles. Português do Brasil; nos outros idiomas, a tradução do app quando houver, senão
// o inglês.

object AccountText {
    fun t(s: String): String = if (L.lang == "pt") PT[s] ?: tr(s) else tr(s)

    private val PT = mapOf(
        "Account connected" to "Conta conectada",
        "Bring your subscriptions, playlists and history" to "Traga inscrições, playlists e histórico",
        "Sync" to "Sincronizar",
        "What to bring" to "O que trazer",
        "Switch account" to "Trocar conta",
        "Switch account?" to "Trocar de conta?",
        "This account's session is deleted from this device and Google's page opens to sign in with another one. What already came from the account stays in your library." to
            "A sessão desta conta sai deste aparelho e a página do Google abre para você entrar com outra. O que já veio da conta continua na sua biblioteca.",
        "Switch" to "Trocar",
        "Added to the ones in the app" to "Somadas às do app",
        "Bring from the account" to "Trazer da conta",
        "Connected · synced {ago}" to "Conectada · sincronizada {ago}",
        "Connected" to "Conectada",
        "Couldn't sync with your account. Try again later." to "Não deu para sincronizar com a sua conta. Tente mais tarde.",
        "From the account" to "Da conta",
        "From the app" to "Do app",
        "From your YouTube account" to "Da sua conta do YouTube",
        "Google account" to "Conta Google",
        "Google didn't finish the sign-in. Try again." to "O Google não terminou o login. Tente de novo.",
        "Google ended your account's session. Sign in again." to "O Google encerrou a sessão da sua conta. Entre de novo.",
        "Google ended your account's session. The app keeps working without it." to "O Google encerrou a sessão da sua conta. O app continua funcionando sem ela.",
        "History" to "Histórico",
        "Home recommendations" to "Recomendações do Início",
        "Home shows what YouTube recommends for your account; when those run out, the app's own come after." to
            "O Início mostra o que o YouTube recomenda para a sua conta; quando acabam, vêm as do app.",
        "Home uses only the app's own recommendations." to "O Início usa só as recomendações do próprio app.",
        "Likes and Watch later" to "Curtidas e Assistir mais tarde",
        "Keep YouTube Music apart" to "Separar o YouTube Music",
        "Music playlists stay out, and songs leave Liked videos and History" to "Playlists de música ficam de fora, e as músicas saem das curtidas e do histórico",
        "{n} music playlists left out" to "{n} playlists de música de fora",
        "Music playlists left out" to "Playlists de música de fora",
        "They stay on your account and in YouTube Music. \"Show in the app\" brings one back with the video playlists." to
            "Elas continuam na sua conta e no YouTube Music. \"Mostrar no app\" traz uma de volta junto com as playlists de vídeo.",
        "Show in the app" to "Mostrar no app",
        "Last separation:" to "Última separação:",
        "Move to Music" to "Mover para Música",
        "It leaves the app; it stays on your account and in YouTube Music" to "Sai do app; continua na sua conta e no YouTube Music",
        "Moved to Music. To bring it back: Settings → Google account" to "Movida para Música. Para trazer de volta: Configurações → Conta Google",
        "Mix alternates the app's suggestions with the ones YouTube makes for your account, without repeating a video." to
            "Misturar intercala as sugestões do app com as que o YouTube faz para a sua conta, sem repetir vídeo.",
        "Mix" to "Misturar",
        "No account connected" to "Sem conta conectada",
        "No connection to YouTube. Try again." to "Sem conexão com o YouTube. Tente de novo.",
        "Not available on this device" to "Não disponível neste aparelho",
        "Not now" to "Agora não",
        "Off while the app's watch history is paused" to "Desligado enquanto o histórico do app está pausado",
        "Playlists" to "Playlists",
        "Part of the account didn't sync: {p}. Try again later." to "Parte da conta não sincronizou: {p}. Tente mais tarde.",
        "Sign in again" to "Entrar de novo",
        "Sign in to bring your subscriptions, likes, playlists, history and YouTube's recommendations." to
            "Entre para trazer suas inscrições, curtidas, playlists, histórico e as recomendações do YouTube.",
        "Sign in with your Google account in Your data to mix YouTube's recommendations into Home." to
            "Entre com a conta Google em Seus dados para misturar as recomendações do YouTube no Início.",
        "Sign in with your Google account" to "Entrar com a conta Google",
        "Sign out of the account" to "Sair da conta",
        "Sign out of the account?" to "Sair da conta?",
        "Sign out" to "Sair",
        "Sign-in cancelled" to "Login cancelado",
        "Subscriptions" to "Inscrições",
        "Sync now" to "Sincronizar agora",
        "Syncing…" to "Sincronizando…",
        "Teaches the app's recommendations" to "Ensina as recomendações do app",
        "The app only reads the account. Nothing you do here changes anything on YouTube, and videos play without the account." to
            "O app só lê a conta. O que você faz aqui não muda nada no YouTube, e os vídeos tocam sem a conta.",
        "The session is deleted from this device. What already came from the account stays in your library." to
            "A sessão é apagada deste aparelho. O que já veio da conta continua na sua biblioteca.",
        "They become lists in the Library" to "Viram listas na Biblioteca",
        "They go into Home, as set in Feeds & focus" to "Entram no Início, conforme Feeds e foco",
        "This device couldn't keep the sign-in safely." to "Este aparelho não conseguiu guardar o login com segurança.",
        "You type your password on Google's page; the app never sees it. The session stays encrypted on this device and is only sent to YouTube." to
            "Você digita a senha na página do Google, o app não vê. A sessão fica criptografada neste aparelho e só é enviada ao YouTube.",
        "YouTube didn't accept the sign-in. Try again." to "O YouTube não aceitou o login. Tente de novo.",
        "YouTube's recommendations are turned off in Your data → Google account." to "As recomendações do YouTube estão desligadas em Seus dados → Conta Google.",
        "YouTube's recommendations" to "Recomendações do YouTube",
        "Your library" to "Sua biblioteca",
        "Yours and the ones you saved" to "As suas e as salvas",
        "from the account" to "da conta",
        "just now" to "agora há pouco",
        "{n} days ago" to "há {n} dias",
        "{n} h ago" to "há {n} h",
        "{n} min ago" to "há {n} min",
        // levar para a conta (fase 2)
        "Take to the account" to "Levar para a conta",
        "Reflect on YouTube" to "Refletir no YouTube",
        "Reflect on YouTube?" to "Refletir no YouTube?",
        "What you do in the app also changes on your account" to "O que você faz no app também muda na sua conta",
        "Subscribe and unsubscribe" to "Inscrever e cancelar",
        "Likes and \"Dislike\"" to "Curtidas e \"Não gostei\"",
        "Videos, Shorts and songs" to "Vídeos, Shorts e músicas",
        "Save and remove" to "Salvar e tirar",
        "Only yours that are on the account" to "Só as suas que estão na conta",
        "A video watched for 30 s goes into the account's history" to "Vídeo assistido por 30 s entra no histórico da conta",
        "{n} changes waiting to go to the account" to "{n} mudanças esperando para ir à conta",
        "{n} changes weren't accepted by YouTube" to "{n} mudanças não foram aceitas pelo YouTube",
        "Each change goes to the account a few seconds later (time for \"Undo\"). \"Unsubscribe from all\" and imports stay in the app only. Videos keep playing without the account." to
            "Cada mudança vai para a conta uns segundos depois (dá tempo do \"Desfazer\"). \"Cancelar todas as inscrições\" e as importações ficam só no app. Os vídeos continuam tocando sem a conta.",
        "From now on, subscribing, likes, \"Dislike\", Watch later, your playlists and the history also change on your YouTube account." to
            "Daqui pra frente, inscrever, curtir, \"não gostei\", Assistir mais tarde, as suas playlists e o histórico também mudam na sua conta do YouTube.",
        "What is already in the app isn't sent, and bulk changes stay here. YouTube may find changes made by apps that aren't its own odd; the app sends them at a person's pace to avoid that." to
            "O que já está no app não é enviado, e as mudanças em massa ficam só aqui. O YouTube pode estranhar mudanças feitas por apps que não são dele; o app manda no ritmo de uma pessoa para evitar isso.",
        "Turn on" to "Ligar",
        "Only in the app" to "Só no app",
        "Create on the account too" to "Criar também na conta",
        "It becomes a private playlist on YouTube, and changes go there" to "Vira uma playlist privada no YouTube, e as mudanças passam a ir para lá",
        "Created on your account" to "Criada na sua conta",
        "It's deleted from your YouTube account too." to "Ela também é apagada da sua conta do YouTube.",
        "Couldn't create the playlist on your account. Try again." to "Não deu para criar a playlist na sua conta. Tente de novo.",
        // a tela de login (Android)
        "This is Google's own page. Use your email, password and 2-step verification as usual. Perfect Tube never sees the password." to
            "Esta é a página do próprio Google. Use e-mail, senha e verificação em duas etapas como sempre. O Perfect Tube não vê a senha.",
        "Cancel" to "Cancelar",
    )
}
