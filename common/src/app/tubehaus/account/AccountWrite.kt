package app.tubehaus.account

import app.tubehaus.data.Store
import app.tubehaus.data.storeJson
import app.tubehaus.engine.Clients
import app.tubehaus.engine.HttpError
import app.tubehaus.engine.InnerTube
import app.tubehaus.engine.Net
import app.tubehaus.engine.Sys
import app.tubehaus.engine.YtError
import app.tubehaus.engine.at
import app.tubehaus.engine.readTextOrNull
import app.tubehaus.engine.str
import app.tubehaus.engine.writeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random

// Perfect Tube: a fase 2 da conta Google. Com "Refletir no YouTube" ligado, o que a pessoa faz no app com um
// toque (inscrever, curtir, "não gostei", Assistir mais tarde, as playlists que vieram da conta) e os vídeos
// que ela assiste também vão para a conta.
// - Uma fila por pessoa, gravada (people/<id>/google-account-queue.json): sem internet, ou com o app fechado,
//   nada se perde. Só guarda ids e nomes de playlist, nada da sessão.
// - Cada item tem uma chave (sub:<canal>, rate:<vídeo>, pl:<playlist>:<vídeo>): tocar de novo troca o pedido
//   que ainda não saiu, e o "Desfazer" antes de sair cancela tudo.
// - Um pedido espera 5 s e sai um por vez, 1,5 s entre eles, no máximo 60 por hora: o ritmo de uma pessoa no
//   site. Mudança em massa nunca entra (Store.setInList com toAccount = false, importações, sincronização).
// - As chamadas são as do site (InnerTube WEB, assinadas como na fase 1). O player continua sem a conta: o
//   histórico usa um pedido à parte, só para o YouTube registrar que o vídeo foi assistido.

/** Um pedido na fila. [value]: "1"/"0" (inscrever, pôr na playlist), LIKE/DISLIKE/NONE, ou o nome novo. */
@Serializable
internal data class WriteOp(
    val key: String,
    val kind: String,
    val id: String = "",
    /** a playlist no YouTube, sem "VL" ("WL" é o Assistir mais tarde) */
    val list: String = "",
    val value: String = "",
    /** quando pode sair, em ms */
    val due: Long = 0,
    val tries: Int = 0,
)

internal class AccountWrite(private val account: GoogleAccount, private val scope: CoroutineScope) {
    private enum class Res { OK, REFUSED, RETRY, BUSY, EXPIRED }

    // Tudo aqui roda no escopo do app (a thread principal): a fila não precisa de trava.
    private var person: String? = null
    private var queue: List<WriteOp> = emptyList()
    private var job: Job? = null
    /** a chave do pedido que está saindo agora */
    private var inFlight: String? = null
    /** quando saiu cada pedido da última hora */
    private val sent = ArrayDeque<Long>()

    private fun file(id: String) = account.folder(id) / "google-account-queue.json"
    private val serializer = ListSerializer(WriteOp.serializer())

    /** a fila de quem usa o app agora (a pessoa do aparelho pode ter mudado) */
    fun load(): Boolean {
        val id = account.person ?: return false
        if (person == id) return true
        queue = runCatching { file(id).readTextOrNull()?.let { storeJson.decodeFromString(serializer, it) } }.getOrNull() ?: emptyList()
        person = id
        account.setPending(queue.size)
        return true
    }

    private fun save() {
        val id = person ?: return
        runCatching { file(id).writeText(storeJson.encodeToString(serializer, queue)) }
        account.setPending(queue.size)
    }

    /** Uma mudança do app (Store.mirror, ou o player para o histórico). Entra na fila se a pessoa quer esse tipo na conta. */
    fun change(kind: String, id: String, on: Boolean, list: String) {
        if (!account.signedIn || !load()) return
        val p = account.prefsNow()
        if (!p.write || account.blocked(kind)) return
        val v = if (on) "1" else "0"
        val op = when (kind) {
            "sub" -> WriteOp("sub:$id", "sub", id, value = v).takeIf { p.wSubs }
            "like" -> WriteOp("rate:$id", "rate", id, value = if (on) "LIKE" else "NONE").takeIf { p.wRates }
            "dislike" -> WriteOp("rate:$id", "rate", id, value = if (on) "DISLIKE" else "NONE").takeIf { p.wRates }
            "wl" -> WriteOp("pl:WL:$id", "pl", id, "WL", v).takeIf { p.wWl }
            "pl" -> accountList(list, p)?.let { WriteOp("pl:$it:$id", "pl", id, it, v) }
            "plname" -> accountList(list, p)?.let { WriteOp("plname:$it", "plname", list = it, value = id) }
            "pldel" -> accountList(list, p)?.let { WriteOp("pldel:$it", "pldel", list = it) }
            "hist" -> WriteOp("hist:$id", "hist", id).takeIf { p.wHist }
            else -> null
        } ?: return
        if (op.id.isEmpty() && op.list.isEmpty()) return
        val old = queue.firstOrNull { it.key == op.key }
        queue = queue.filter { it.key != op.key && !(op.kind == "pldel" && it.list == op.list) }
        // o contrário de um pedido que ainda não saiu (o "Desfazer"): a conta já está como estava
        val undo = old != null && old.tries == 0 && old.key != inFlight && old.kind == op.kind && (op.kind == "sub" || op.kind == "pl") && old.value != op.value
        if (!undo) queue = queue + op.copy(due = Sys.nowMs() + WAIT_MS)
        save()
        kick()
    }

    /** a playlist do YouTube por trás de uma do app: só as que vieram da conta e que ela aceita mudar */
    private fun accountList(key: String, p: AccountPrefs): String? {
        if (!p.wPl || !key.startsWith(AccountSync.KEY_PREFIX)) return null
        return key.removePrefix(AccountSync.KEY_PREFIX).takeIf { it.isNotEmpty() && it !in p.readOnly }
    }

    private fun allowed(op: WriteOp, p: AccountPrefs): Boolean = p.write && !account.blocked(op.kind) && when (op.kind) {
        "sub" -> p.wSubs
        "rate" -> p.wRates
        "pl" -> if (op.list == "WL") p.wWl else p.wPl && op.list !in p.readOnly
        "plname", "pldel" -> p.wPl && op.list !in p.readOnly
        "hist" -> p.wHist
        else -> false
    }

    /** esvazia a fila de quem usa o app agora (saiu da conta, ou entrou com outra) */
    fun clear() {
        if (!load()) return
        queue = emptyList()
        save()
    }

    /** começa a mandar o que está na fila, se já não está mandando */
    fun kick() {
        if (job?.isActive == true) return
        job = scope.launch { drain() }
    }

    private suspend fun drain() {
        while (true) {
            if (!account.signedIn || !load() || queue.isEmpty()) return
            val p = account.prefsNow()
            val now = Sys.nowMs()
            while (sent.isNotEmpty() && now - sent.first() > HOUR_MS) sent.removeFirst()
            val next = queue.minBy { it.due }
            if (!allowed(next, p)) { queue = queue - next; save(); continue }
            var wait = next.due - now
            if (sent.size >= PER_HOUR) wait = maxOf(wait, sent.first() + HOUR_MS - now)
            if (wait > 0) { delay(wait.coerceAtMost(60_000)); continue }
            val who = person
            inFlight = next.key
            val res = try { send(next) } finally { inFlight = null }
            sent.addLast(Sys.nowMs())
            // a pessoa mudou no meio: o pedido continua na fila dela e sai quando ela voltar (repetir é seguro)
            if (who != account.person || who != person) continue
            when (res) {
                Res.OK -> { queue = queue.filter { it.key != next.key || it.due != next.due }; save(); account.written(next) }
                Res.REFUSED -> { queue = queue.filter { it.key != next.key || it.due != next.due }; save(); account.refused(next) }
                Res.RETRY -> {
                    val later = Sys.nowMs() + RETRY_MS[next.tries.coerceAtMost(RETRY_MS.size - 1)]
                    queue = queue.map { if (it == next) it.copy(due = later, tries = it.tries + 1) else it }
                    save()
                }
                Res.BUSY -> { val later = Sys.nowMs() + HOUR_MS; queue = queue.map { it.copy(due = maxOf(it.due, later)) }; save() }
                // a fila fica guardada: entrar de novo na mesma conta continua de onde parou
                Res.EXPIRED -> { account.expire(); return }
            }
            delay(GAP_MS)
        }
    }

    private suspend fun call(endpoint: String, body: Map<String, Any?>): JsonElement = InnerTube.call(endpoint, body, signed = true)

    private suspend fun edit(list: String, action: JsonElement): JsonElement =
        call("browse/edit_playlist", mapOf("playlistId" to list, "actions" to JsonArray(listOf(action))))

    private suspend fun send(op: WriteOp): Res = try {
        val d = when (op.kind) {
            "sub" -> call(if (op.value == "1") "subscription/subscribe" else "subscription/unsubscribe",
                mapOf("channelIds" to JsonArray(listOf(JsonPrimitive(op.id)))))
            "rate" -> call(when (op.value) { "LIKE" -> "like/like"; "DISLIKE" -> "like/dislike"; else -> "like/removelike" },
                mapOf("target" to buildJsonObject { put("videoId", op.id) }))
            "pl" -> edit(op.list, buildJsonObject {
                if (op.value == "1") { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", op.id) }
                else { put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID"); put("removedVideoId", op.id) }
            })
            "plname" -> edit(op.list, buildJsonObject { put("action", "ACTION_SET_PLAYLIST_NAME"); put("playlistName", op.value) })
            "pldel" -> call("playlist/delete", mapOf("playlistId" to op.list))
            "hist" -> return history(op.id)
            else -> return Res.REFUSED
        }
        val status = d.at("status").str
        when {
            AccountSync.loggedOut(d) -> Res.EXPIRED
            // a playlist respondeu, mas não aceitou (não é da pessoa, ou o vídeo não existe mais)
            status != null && status != "STATUS_SUCCEEDED" -> Res.REFUSED
            else -> Res.OK
        }
    } catch (e: YtError) {
        if (e.kind == YtError.Kind.LOGIN) Res.EXPIRED else byCode(Regex("answered (\\d{3})").find(e.message.orEmpty())?.groupValues?.get(1)?.toIntOrNull())
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Res.RETRY
    }

    /** 401: a sessão acabou; 429: devagar; outro 4xx: o YouTube não aceita esse pedido; o resto: tenta depois */
    private fun byCode(code: Int?): Res = when {
        code == 401 -> Res.EXPIRED
        code == 429 -> Res.BUSY
        code != null && code in 400..499 -> Res.REFUSED
        else -> Res.RETRY
    }

    /**
     * Registra no histórico da conta um vídeo assistido: pede ao YouTube, como a conta, o endereço de registro
     * da reprodução (o mesmo que o player do site chama) e o chama. Nenhum stream sai daqui: o player do app
     * continua sem a conta.
     */
    private suspend fun history(id: String): Res {
        val d = try {
            call("player", mapOf("videoId" to id, "contentCheckOk" to true, "racyCheckOk" to true))
        } catch (e: YtError) {
            return if (e.kind == YtError.Kind.LOGIN) Res.EXPIRED else byCode(Regex("answered (\\d{3})").find(e.message.orEmpty())?.groupValues?.get(1)?.toIntOrNull())
        }
        if (AccountSync.loggedOut(d)) return Res.EXPIRED
        val base = d.at("playbackTracking.videostatsPlaybackUrl.baseUrl").str ?: return Res.REFUSED
        // o endereço vem em s.youtube.com; o mesmo caminho responde em www.youtube.com, o único host que leva a sessão
        val url = base.replaceFirst("https://s.youtube.com/", "https://www.youtube.com/")
        if (!url.startsWith("https://www.youtube.com/api/stats/")) return Res.REFUSED
        val headers = account.signedHeaders(Clients.WEB) ?: return Res.EXPIRED
        return try {
            Net.get("$url${if ('?' in url) '&' else '?'}ver=2&c=WEB&cver=${Clients.WEB.version}&cpn=${cpn()}", headers + ("User-Agent" to Clients.WEB.userAgent))
            Res.OK
        } catch (e: HttpError) {
            byCode(e.code)
        } catch (e: okio.IOException) {
            Res.RETRY
        }
    }

    /** o número de reprodução que o player do site sorteia (16 letras) */
    private fun cpn(): String {
        val abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        return (1..16).map { abc[Random.nextInt(abc.length)] }.joinToString("")
    }

    /**
     * "Criar também na conta": a playlist do app vira uma playlist privada no YouTube, e passa a ser uma das que
     * vieram da conta (as mudanças seguintes vão para lá). [done] recebe "" ou o erro para mostrar.
     */
    fun create(store: Store, key: String, done: (String) -> Unit) {
        scope.launch {
            val pl = store.lib.value.playlists[key]
            if (pl == null || key.startsWith(AccountSync.KEY_PREFIX) || !account.signedIn) { done(AccountText.t("Couldn't create the playlist on your account. Try again.")); return@launch }
            val ids = pl.items.map { it.id }.filter { it.isNotEmpty() }.distinct()
            val first = ids.take(CREATE_IDS)
            val d = try {
                call("playlist/create", mapOf("title" to pl.title.ifBlank { "Perfect Tube" }, "privacyStatus" to "PRIVATE",
                    "videoIds" to JsonArray(first.map { JsonPrimitive(it) })))
            } catch (e: YtError) {
                done(AccountText.t(if (e.kind == YtError.Kind.NETWORK) "No connection to YouTube. Try again." else "Couldn't create the playlist on your account. Try again."))
                return@launch
            }
            if (AccountSync.loggedOut(d)) { account.expire(); done(AccountText.t("Google ended your account's session. Sign in again.")); return@launch }
            val id = d.at("playlistId").str
            if (id.isNullOrEmpty()) { done(AccountText.t("Couldn't create the playlist on your account. Try again.")); return@launch }
            val newKey = AccountSync.KEY_PREFIX + id
            store.renamePlaylistId(key, newKey)
            account.knowPlaylist(id, first)
            // o que passou do limite de uma chamada vai pela fila, no ritmo de sempre
            for (rest in ids.drop(CREATE_IDS)) change("pl", rest, true, newKey)
            done("")
        }
    }

    companion object {
        private const val WAIT_MS = 5_000L
        private const val GAP_MS = 1_500L
        private const val PER_HOUR = 60
        private const val HOUR_MS = 3_600_000L
        private val RETRY_MS = longArrayOf(60_000L, 300_000L, 1_800_000L)
        /** quantos vídeos vão na própria criação da playlist */
        private const val CREATE_IDS = 200
    }
}
