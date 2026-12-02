package app.tubehaus.account

import app.tubehaus.data.Store
import app.tubehaus.data.storeJson
import app.tubehaus.engine.Client
import app.tubehaus.engine.InnerTube
import app.tubehaus.engine.Sys
import app.tubehaus.engine.Video
import app.tubehaus.engine.YtError
import app.tubehaus.engine.at
import app.tubehaus.engine.bestImage
import app.tubehaus.engine.findFirst
import app.tubehaus.engine.hex
import app.tubehaus.engine.readTextOrNull
import app.tubehaus.engine.str
import app.tubehaus.engine.text
import app.tubehaus.engine.writeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import okio.FileSystem
import okio.Path
import kotlin.concurrent.Volatile

// Perfect Tube: a conta Google. Lê o que é da pessoa no YouTube (inscrições, curtidas, Assistir mais tarde,
// playlists, histórico e as recomendações do Início) e, com "Refletir no YouTube" ligado, leva para a conta o
// que ela faz no app (AccountWrite.kt). Mesma receita do Perfect Music: os cookies da página de login do Google
// e o cabeçalho SAPISIDHASH em cada chamada.
//
// Regras de segurança, todas aqui:
// - a sessão (cookies) fica num arquivo criptografado pela plataforma (AccountHost.seal), separado da
//   biblioteca, das configurações, das exportações e do servidor TubeHaus;
// - os cabeçalhos só saem para www.youtube.com e music.youtube.com, e só nas chamadas signed do InnerTube
//   (as listas da conta e as mudanças da fase 2). O player, o Cast, o "Por perto" e o resto continuam anônimos;
// - nada da sessão vai para log ou mensagem de erro.

/** A sessão guardada (criptografada) de uma pessoa do aparelho. */
@Serializable
internal data class Session(
    val cookie: String,
    val visitor: String = "",
    val dataSyncId: String = "",
    val authUser: Int = 0,
    val name: String = "",
    val email: String = "",
    val photo: String = "",
    val handle: String = "",
)

/** O que já veio da conta, para a próxima sincronização trazer só o novo (e não desfazer o que a pessoa apagou no app). */
@Serializable
data class Known(
    val subs: List<String> = emptyList(),
    val likes: List<String> = emptyList(),
    val wl: List<String> = emptyList(),
    val hist: List<String> = emptyList(),
    /** id da playlist no YouTube -> ids dos vídeos */
    val playlists: Map<String, List<String>> = emptyMap(),
)

/** As escolhas da tela Conta Google e o estado da sincronização (sem nada secreto). */
@Serializable
data class AccountPrefs(
    val subs: Boolean = true,
    /** curtidas e Assistir mais tarde */
    val lists: Boolean = true,
    val playlists: Boolean = true,
    val hist: Boolean = true,
    /** as recomendações do YouTube entram no Início */
    val home: Boolean = true,
    /** Início: 0 só do app, 1 misturar, 2 só da conta */
    val homeMode: Int = 1,
    /** na mistura, quanto do Início vem da conta, em % */
    val homeShare: Int = 50,
    /** última sincronização completa, em segundos */
    val lastSync: Long = 0,
    /** o YouTube disse que a sessão acabou */
    val expired: Boolean = false,
    /** o aviso de sessão expirada foi fechado com "Agora não" */
    val expiredHidden: Boolean = false,
    /** de qual conta é o [known] (o e-mail, ou o nome): entrar com outra conta começa do zero */
    val owner: String = "",
    val known: Known = Known(),
    /** "Refletir no YouTube": o que a pessoa faz no app vai para a conta (desligado até ela ligar) */
    val write: Boolean = false,
    val wSubs: Boolean = true,
    /** curtidas e "não gostei" */
    val wRates: Boolean = true,
    val wWl: Boolean = true,
    val wPl: Boolean = true,
    val wHist: Boolean = true,
    /** playlists da conta que o YouTube não deixou mudar (salvas de outra pessoa): não se tenta de novo */
    val readOnly: List<String> = emptyList(),
    /** quantas mudanças o YouTube recusou desde o último "Sincronizar agora" */
    val refused: Int = 0,
    /** "Separar o YouTube Music": playlists de música não entram, e as músicas saem das curtidas e do histórico */
    val music: Boolean = true,
    /** as playlists de música da conta que ficam fora do app: id no YouTube -> nome */
    val musicLists: Map<String, String> = emptyMap(),
    /** as playlists da conta que ficam no app sem perguntar de novo (decididas como de vídeo, ou trazidas de volta) */
    val videoLists: List<String> = emptyList(),
    /** o que a última sincronização separou do YouTube Music, em texto para a tela (e para achar o erro) */
    val musicReport: String = "",
    /** já houve uma sincronização com a separação ligada (a primeira não espera as 6 horas) */
    val musicSynced: Boolean = false,
)

/** O que as telas mostram. */
data class AccountView(
    val available: Boolean = false,
    val signedIn: Boolean = false,
    val name: String = "",
    val email: String = "",
    val photo: String = "",
    val handle: String = "",
    val syncing: Boolean = false,
    /** o erro da última tentativa (login ou sincronização), já em texto para a tela; "" sem erro */
    val error: String = "",
    val prefs: AccountPrefs = AccountPrefs(),
    /** mudanças esperando para ir à conta */
    val pending: Int = 0,
)

class GoogleAccount(
    private val store: Store,
    private val host: AccountHost?,
    private val dataDir: Path,
    private val scope: CoroutineScope,
) {
    private val _view = MutableStateFlow(AccountView(available = host != null))
    val view: StateFlow<AccountView> get() = _view

    /** a pessoa cujos arquivos estão carregados ("" a primeira); null antes de carregar */
    @Volatile private var loadedFor: String? = null
    @Volatile private var session: Session? = null
    private val syncLock = Mutex()
    private val writer = AccountWrite(this, scope)

    init {
        // o InnerTube pede os cabeçalhos aqui em cada chamada signed; a biblioteca avisa cada mudança de um toque
        if (host != null) {
            InnerTube.signer = ::headers
            store.mirror = writer::change
        }
    }

    // ------------------------------------------------------------------ arquivos da pessoa
    // Ficam na pasta da pessoa (a mesma de Store.folder), que não muda quando se troca de pessoa e que
    // Store.removePerson apaga inteira: quem sai do aparelho leva a sessão junto.
    internal fun folder(id: String) = dataDir / "people" / id.ifEmpty { "_first" }
    private fun sessionFile(id: String) = folder(id) / "google-account.bin"
    private fun prefsFile(id: String) = folder(id) / "google-account.json"

    /** carrega a sessão e as escolhas de quem usa o app agora (quando a pessoa mudou) */
    private fun ensureLoaded() {
        val id = store.people.value.current
        if (loadedFor == id) return
        session = readSession(id)
        val prefs = runCatching { prefsFile(id).readTextOrNull()?.let { storeJson.decodeFromString(AccountPrefs.serializer(), it) } }.getOrNull() ?: AccountPrefs()
        loadedFor = id
        publish(prefs, error = "")
        writer.load()
    }

    private fun readSession(id: String): Session? {
        val h = host ?: return null
        val f = sessionFile(id)
        return runCatching {
            if (!FileSystem.SYSTEM.exists(f)) return null
            val plain = h.unseal(FileSystem.SYSTEM.read(f) { readByteArray() }) ?: return null
            storeJson.decodeFromString(Session.serializer(), plain.decodeToString()).takeIf { it.cookie.isNotBlank() }
        }.getOrNull()
    }

    /** grava criptografado; false quando a plataforma não conseguiu criptografar (nada é gravado aberto) */
    private fun writeSession(id: String, s: Session): Boolean {
        val sealed = host?.seal(storeJson.encodeToString(Session.serializer(), s).encodeToByteArray()) ?: return false
        return runCatching {
            val f = sessionFile(id)
            f.parent?.let { FileSystem.SYSTEM.createDirectories(it) }
            val tmp = f.parent!! / "google-account.bin.tmp"
            FileSystem.SYSTEM.write(tmp) { write(sealed) }
            FileSystem.SYSTEM.atomicMove(tmp, f)
        }.isSuccess
    }

    private fun publish(prefs: AccountPrefs = _view.value.prefs, error: String = _view.value.error, syncing: Boolean = _view.value.syncing, pending: Int = _view.value.pending) {
        val s = session
        _view.value = AccountView(
            available = host != null, signedIn = s != null,
            name = s?.name.orEmpty(), email = s?.email.orEmpty(), photo = s?.photo.orEmpty(), handle = s?.handle.orEmpty(),
            syncing = syncing, error = error, prefs = prefs, pending = pending,
        )
    }

    /** muda as escolhas e grava (só da pessoa carregada) */
    fun updatePrefs(f: (AccountPrefs) -> AccountPrefs) {
        ensureLoaded()
        val id = loadedFor ?: return
        val p = f(_view.value.prefs)
        publish(p)
        runCatching { prefsFile(id).writeText(storeJson.encodeToString(AccountPrefs.serializer(), p)) }
    }

    /** a tela abriu, ou a pessoa mudou: mostra o estado de quem usa o app agora */
    fun refreshView() { ensureLoaded() }

    val signedIn: Boolean get() { ensureLoaded(); return session != null }

    // ------------------------------------------------------------------ cabeçalhos
    /**
     * Os cabeçalhos de uma chamada como a conta. Só para o site do próprio YouTube: qualquer outro host
     * recebe null e a chamada falha como "sem conta", em vez de levar o cookie para fora.
     */
    private fun headers(c: Client): Map<String, String>? = signedHeaders(c)

    internal fun signedHeaders(c: Client): Map<String, String>? {
        if (c.host != "www.youtube.com" && c.host != "music.youtube.com") return null
        ensureLoaded()
        val s = session ?: return null
        val origin = "https://${c.host}"
        val sapisid = sapisid(s.cookie) ?: return null
        val t = Sys.nowMs() / 1000
        return buildMap {
            put("Cookie", s.cookie)
            put("Authorization", "SAPISIDHASH ${t}_" + sha1("$t $sapisid $origin".encodeToByteArray()).hex())
            put("X-Goog-AuthUser", s.authUser.toString())
            put("X-Origin", origin)
            if (s.visitor.isNotBlank()) put("X-Goog-Visitor-Id", s.visitor)
            pageId(s.dataSyncId)?.let { put("X-Goog-PageId", it) }
        }
    }

    // ------------------------------------------------------------------ entrar e sair
    /** abre o login do Google; [done] recebe "" quando entrou, ou o erro para mostrar */
    fun signIn(done: (String) -> Unit) {
        val h = host ?: return done(AccountText.t("Not available on this device"))
        ensureLoaded()
        h.signIn { login ->
            if (login == null) { done(AccountText.t("Sign-in cancelled")); return@signIn }
            scope.launch { done(finishSignIn(login)) }
        }
    }

    /** confere o login no YouTube, guarda a sessão e já sincroniza; devolve "" ou o erro */
    private suspend fun finishSignIn(login: Login): String {
        val id = store.people.value.current
        // o YouTube no celular nem sempre grava LOGIN_INFO: basta o SAPISID, e a conta é conferida logo abaixo
        if (sapisid(login.cookie) == null) return AccountText.t("Google didn't finish the sign-in. Try again.")
        val before = session
        session = Session(cookie = login.cookie.trim(), visitor = login.visitor.trim(), dataSyncId = login.dataSyncId.trim(), authUser = login.authUser.coerceAtLeast(0))
        val checked = try {
            val d = InnerTube.call("account/account_menu", emptyMap(), signed = true)
            val head = d.findFirst("activeAccountHeaderRenderer")
            val name = head.at("accountName").text?.trim().orEmpty()
            if (head == null || name.isEmpty() || AccountSync.loggedOut(d)) null
            else session!!.copy(
                name = name,
                email = head.at("email").text?.trim().orEmpty(),
                handle = head.at("channelHandle").text?.trim().orEmpty(),
                photo = bestImage(head.at("accountPhoto")),
                dataSyncId = session!!.dataSyncId.ifEmpty { d.at("responseContext.mainAppWebResponseContext.datasyncId").str.orEmpty() },
            )
        } catch (e: YtError) {
            session = before
            return if (e.kind == YtError.Kind.NETWORK) AccountText.t("No connection to YouTube. Try again.") else AccountText.t("YouTube didn't accept the sign-in. Try again.")
        }
        if (checked == null) { session = before; return AccountText.t("YouTube didn't accept the sign-in. Try again.") }
        if (!writeSession(id, checked)) { session = before; return AccountText.t("This device couldn't keep the sign-in safely.") }
        session = checked
        // a mesma conta de antes (sair e entrar, sessão expirada) continua de onde parou, e o que a pessoa
        // tirou no app não volta; outra conta começa do zero
        val owner = checked.email.ifEmpty { checked.name }
        // o que esperava ir para outra conta não vai para esta
        if (_view.value.prefs.owner != owner) writer.clear()
        updatePrefs { p ->
            val same = p.owner == owner
            p.copy(expired = false, expiredHidden = false, owner = owner, lastSync = if (same) p.lastSync else 0, known = if (same) p.known else Known(),
                readOnly = if (same) p.readOnly else emptyList(), refused = 0,
                musicLists = if (same) p.musicLists else emptyMap(), videoLists = if (same) p.videoLists else emptyList())
        }
        publish(error = "")
        writer.kick()
        syncNow()
        return ""
    }

    /**
     * Sai da conta: apaga a sessão e os cookies da WebView. A biblioteca fica, e o registro do que já veio
     * da conta também (entrar de novo na mesma conta não traz de volta o que a pessoa tirou no app).
     */
    fun signOut() {
        ensureLoaded()
        val id = loadedFor ?: return
        writer.clear()
        session = null
        runCatching { FileSystem.SYSTEM.delete(sessionFile(id)) }
        host?.forgetWeb()
        AccountSync.clearHome()
        updatePrefs { it.copy(expired = false, expiredHidden = false) }
        publish(error = "")
    }

    /** o YouTube disse que a sessão acabou: a conta fica de fora até entrar de novo (a sessão é apagada) */
    internal fun expire() {
        val id = loadedFor ?: return
        session = null
        runCatching { FileSystem.SYSTEM.delete(sessionFile(id)) }
        AccountSync.clearHome()
        updatePrefs { it.copy(expired = true, expiredHidden = false) }
    }

    // ------------------------------------------------------------------ sincronização
    /** ao abrir o app: sincroniza se a última foi há mais de 6 horas */
    fun syncSoon() {
        ensureLoaded()
        if (session == null) return
        writer.kick()
        val p = _view.value.prefs
        // a separação do YouTube Music acabou de chegar: sincroniza já, sem esperar as 6 horas
        if (p.music && !p.musicSynced) { syncNow(); return }
        if (Sys.nowMs() / 1000 - p.lastSync < 6 * 3600) return
        syncNow()
    }

    /** "Sincronizar agora" (e logo depois de entrar); uma por vez (um toque durante outra é ignorado) */
    fun syncNow() {
        ensureLoaded()
        if (session == null) return
        if (_view.value.prefs.refused > 0) updatePrefs { it.copy(refused = 0) }
        writer.kick()
        scope.launch {
            if (!syncLock.tryLock()) return@launch
            try {
                val person = loadedFor
                publish(syncing = true, error = "")
                val err = try {
                    AccountSync.run(store, this@GoogleAccount, _view.value.prefs)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    AccountText.t("Couldn't sync with your account. Try again later.")
                }
                // a pessoa mudou no meio: o resultado era da outra, não mostra aqui
                if (person == loadedFor) publish(syncing = false, error = err) else publish(syncing = false)
            } finally { syncLock.unlock() }
        }
    }

    /** grava o que já veio da conta, a cada parte da sincronização (só se a pessoa continua a mesma) */
    internal fun saveKnown(person: String?, known: Known) {
        if (person != loadedFor) return
        updatePrefs { it.copy(known = known) }
    }

    /** a sincronização terminou (mesmo com alguma parte falhando) */
    internal fun syncDone(person: String?, musicReport: String?) {
        if (person != loadedFor) return
        updatePrefs { p ->
            p.copy(lastSync = Sys.nowMs() / 1000, expired = false,
                musicReport = musicReport ?: p.musicReport, musicSynced = p.musicSynced || musicReport != null)
        }
    }

    internal val person: String? get() = loadedFor

    // ------------------------------------------------------------------ YouTube Music à parte
    /** a sincronização separou playlists: [music] ficam fora do app, [video] ficam sem perguntar de novo */
    internal fun classified(person: String?, music: Map<String, String>, video: List<String>) {
        if (person != loadedFor || (music.isEmpty() && video.isEmpty())) return
        updatePrefs { p ->
            // o que a pessoa decidiu enquanto a sincronização rodava vale mais
            val m = music.filterKeys { it !in p.videoLists }
            p.copy(musicLists = p.musicLists + m, videoLists = (p.videoLists + video.filter { it !in p.musicLists }).distinct())
        }
    }

    /** "Mover para Música": a playlist [key] da conta sai do app (nada muda no YouTube) */
    fun hideMusicList(key: String) {
        if (!key.startsWith(AccountSync.KEY_PREFIX)) return
        val id = key.removePrefix(AccountSync.KEY_PREFIX)
        val title = store.lib.value.playlists[key]?.title ?: return
        // fora do Known também: trazida de volta, ela entra de novo inteira
        updatePrefs { p ->
            p.copy(musicLists = p.musicLists + (id to title), videoLists = p.videoLists - id, known = p.known.copy(playlists = p.known.playlists - id))
        }
        store.lib.update { l -> l.copy(playlists = l.playlists - key) }
    }

    /** "Mostrar no app": a playlist de música [id] volta na próxima sincronização, que já começa */
    fun showMusicList(id: String) {
        updatePrefs { p -> p.copy(musicLists = p.musicLists - id, videoLists = (p.videoLists + id).distinct()) }
        syncNow()
    }

    /** liga ou desliga "Separar o YouTube Music" e sincroniza: desligado, o que estava fora volta */
    fun setMusicApart(on: Boolean) {
        updatePrefs { it.copy(music = on) }
        syncNow()
    }

    // ------------------------------------------------------------------ levar para a conta (AccountWrite)
    internal fun prefsNow(): AccountPrefs { ensureLoaded(); return _view.value.prefs }

    internal fun setPending(n: Int) { if (_view.value.pending != n) publish(pending = n) }

    /** um pedido saiu: o que veio da conta passa a incluir (ou não) o item, para a sincronização não estranhar */
    internal fun written(op: WriteOp) {
        val on = op.value == "1"
        updatePrefs { p ->
            val k = p.known
            p.copy(known = when (op.kind) {
                "sub" -> k.copy(subs = if (on) (k.subs + op.id).distinct() else k.subs - op.id)
                "rate" -> k.copy(likes = if (op.value == "LIKE") (listOf(op.id) + k.likes).distinct() else k.likes - op.id)
                "pl" -> if (op.list == "WL") k.copy(wl = if (on) (listOf(op.id) + k.wl).distinct() else k.wl - op.id)
                    else k.playlists[op.list]?.let { ids -> k.copy(playlists = k.playlists + (op.list to if (on) (ids + op.id).distinct() else ids - op.id)) } ?: k
                "hist" -> k.copy(hist = (listOf(op.id) + k.hist).distinct().take(3000))
                else -> k
            })
        }
    }

    /** o YouTube recusou um pedido: conta para a tela; renomear ou apagar recusado marca a playlist como só leitura */
    internal fun refused(op: WriteOp) {
        if (op.kind == "hist") return
        updatePrefs { p ->
            p.copy(refused = p.refused + 1, readOnly = if (op.kind == "plname" || op.kind == "pldel") (p.readOnly + op.list).distinct() else p.readOnly)
        }
    }

    /** uma playlist que acabou de ser criada na conta já vem com estes vídeos */
    internal fun knowPlaylist(id: String, ids: List<String>) {
        updatePrefs { p -> p.copy(known = p.known.copy(playlists = p.known.playlists + (id to ids))) }
    }

    /** nada vai para a conta no modo infantil, nem o histórico com o histórico do app pausado */
    internal fun blocked(kind: String): Boolean {
        val s = store.settings.value
        return s.kids || (kind == "hist" && s.historyOff)
    }

    /** o player assistiu [v] por 30 segundos: entra no histórico da conta, se a pessoa quer */
    fun watched(v: Video) {
        if (host == null || v.id.isEmpty()) return
        writer.change("hist", v.id, true, "")
    }

    /** "Criar também na conta" aparece para playlists do app */
    fun canCreate(): Boolean { val p = prefsNow(); return session != null && p.write && p.wPl }

    /** "Criar também na conta": [done] recebe "" ou o erro */
    fun createPlaylist(key: String, done: (String) -> Unit) = writer.create(store, key, done)

    /** a playlist [key] da biblioteca muda também na conta */
    fun mirrors(key: String): Boolean {
        val p = prefsNow()
        return session != null && p.write && p.wPl && key.startsWith(AccountSync.KEY_PREFIX) && key.removePrefix(AccountSync.KEY_PREFIX) !in p.readOnly
    }

    /** liga "Refletir no YouTube" (depois da confirmação) ou desliga; desligar descarta o que esperava */
    fun setWrite(on: Boolean) {
        updatePrefs { it.copy(write = on) }
        if (on) writer.kick() else writer.clear()
    }

    // ------------------------------------------------------------------ Início
    /** as recomendações do YouTube para a conta, quando a pessoa quer elas no Início; vazio sem conta */
    suspend fun homeFeed(): List<Video> {
        ensureLoaded()
        val p = _view.value.prefs
        if (session == null || !p.home || p.homeMode == 0) return emptyList()
        return AccountSync.home(this)
    }

    /** como o Início usa a conta agora: 0 só do app, 1 misturar, 2 só da conta, e a parte da conta em % */
    fun homeMix(): Pair<Int, Int> {
        ensureLoaded()
        val p = _view.value.prefs
        if (session == null || !p.home) return 0 to 0
        return p.homeMode to p.homeShare.coerceIn(10, 90)
    }

    companion object {
        private val SAPISID_NAMES = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

        private fun cookies(cookie: String): Map<String, String> = cookie.split(';').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i).trim() to part.substring(i + 1).trim()
        }.toMap()

        internal fun sapisid(cookie: String): String? = cookies(cookie).let { m -> SAPISID_NAMES.firstNotNullOfOrNull { m[it]?.takeIf(String::isNotBlank) } }

        /** numa conta de marca o DATASYNC_ID é "<id da página>||<id do usuário>": a página vai em X-Goog-PageId */
        internal fun pageId(dataSyncId: String): String? {
            val i = dataSyncId.indexOf("||")
            if (i <= 0 || i + 2 >= dataSyncId.length) return null
            return dataSyncId.substring(0, i).trim().takeIf { it.isNotEmpty() }
        }
    }
}

/** SHA-1, pequeno e simples como o sha256 do DeArrow: o código comum não alcança o das plataformas */
internal fun sha1(msg: ByteArray): ByteArray {
    var h0 = 0x67452301; var h1 = -0x10325477; var h2 = -0x67452302; var h3 = 0x10325476; var h4 = -0x3c2d1e10
    val len = ((msg.size + 9 + 63) / 64) * 64
    val m = ByteArray(len)
    msg.copyInto(m)
    m[msg.size] = 0x80.toByte()
    val bits = msg.size.toLong() * 8
    for (i in 0 until 8) m[len - 1 - i] = (bits ushr (8 * i)).toByte()
    val w = IntArray(80)
    for (c in 0 until len step 64) {
        for (i in 0 until 16) {
            val o = c + 4 * i
            w[i] = ((m[o].toInt() and 255) shl 24) or ((m[o + 1].toInt() and 255) shl 16) or
                ((m[o + 2].toInt() and 255) shl 8) or (m[o + 3].toInt() and 255)
        }
        for (i in 16 until 80) w[i] = (w[i - 3] xor w[i - 8] xor w[i - 14] xor w[i - 16]).rotateLeft(1)
        var a = h0; var b = h1; var cc = h2; var d = h3; var e = h4
        for (i in 0 until 80) {
            val (f, k) = when {
                i < 20 -> ((b and cc) or (b.inv() and d)) to 0x5A827999
                i < 40 -> (b xor cc xor d) to 0x6ED9EBA1
                i < 60 -> ((b and cc) or (b and d) or (cc and d)) to -0x70e44324
                else -> (b xor cc xor d) to -0x359d3e2a
            }
            val t = a.rotateLeft(5) + f + e + k + w[i]
            e = d; d = cc; cc = b.rotateLeft(30); b = a; a = t
        }
        h0 += a; h1 += b; h2 += cc; h3 += d; h4 += e
    }
    val out = ByteArray(20)
    for ((i, h) in intArrayOf(h0, h1, h2, h3, h4).withIndex()) for (j in 0 until 4) out[4 * i + j] = (h ushr (24 - 8 * j)).toByte()
    return out
}
