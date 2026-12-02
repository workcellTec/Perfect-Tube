package app.tubehaus.account

import app.tubehaus.data.Meta
import app.tubehaus.data.PlaylistData
import app.tubehaus.data.SongMeta
import app.tubehaus.data.Store
import app.tubehaus.data.Sub
import app.tubehaus.data.meta
import app.tubehaus.engine.Channel
import app.tubehaus.engine.Clients
import app.tubehaus.engine.InnerTube
import app.tubehaus.engine.Item
import app.tubehaus.engine.Playlist
import app.tubehaus.engine.Sys
import app.tubehaus.engine.Video
import app.tubehaus.engine.YtError
import app.tubehaus.engine.at
import app.tubehaus.engine.bestImage
import app.tubehaus.engine.bool
import app.tubehaus.engine.continuationOf
import app.tubehaus.engine.findAll
import app.tubehaus.engine.findFirst
import app.tubehaus.engine.parseItems
import app.tubehaus.engine.str
import app.tubehaus.engine.text
import app.tubehaus.rec.Learn
import kotlinx.serialization.json.JsonElement
import kotlin.concurrent.Volatile

// Perfect Tube: lê as listas da conta Google e junta na biblioteca do app, sem nunca apagar nada local.
// O que já veio da conta fica em Known: a próxima vez só entra o que é novo na conta, então o que a pessoa
// tirou no app (um canal, um vídeo do histórico) não volta sozinho.

internal object AccountSync {
    private const val MAX_SUBS_PAGES = 20
    private const val MAX_LIST_PAGES = 10
    private const val MAX_PLAYLISTS = 50
    private const val MAX_PLAYLIST_PAGES = 5
    private const val FIRST_HIST_PAGES = 10
    private const val HIST_PAGES = 3
    private const val LIST_CAP = 5000
    private const val HIST_CAP = 3000
    /** quantos vídeos novos do histórico e das curtidas ensinam o gosto por vez (o resto só entra na lista) */
    private const val LEARN_CAP = 150

    /** o YouTube respondeu como visitante: a sessão acabou (ou nunca valeu) */
    fun loggedOut(d: JsonElement?): Boolean = d.at("responseContext.mainAppWebResponseContext.loggedOut").bool

    private class Expired : Exception()

    private suspend fun browse(body: Map<String, Any?>): JsonElement {
        val d = try {
            InnerTube.call("browse", body, signed = true)
        } catch (e: YtError) {
            // 401: os cookies não valem mais
            if (e.message?.contains("401") == true || e.kind == YtError.Kind.LOGIN) throw Expired()
            throw e
        }
        if (loggedOut(d)) throw Expired()
        return d
    }

    /** a página e as seguintes (até [pages]); [stop]: para de buscar quando a página tem algo já conhecido */
    private suspend fun items(browseId: String, pages: Int, stop: ((List<Item>) -> Boolean)? = null): List<Item> {
        val out = ArrayList<Item>()
        var d = browse(mapOf("browseId" to browseId))
        var root: JsonElement? = d.at("contents")
        var n = 0
        while (true) {
            val page = parseItems(root)
            out += page
            n++
            if (n >= pages || (stop != null && stop(page))) break
            val token = continuationOf(root) ?: break
            d = browse(mapOf("continuation" to token))
            root = d.at("onResponseReceivedActions") ?: d.at("onResponseReceivedEndpoints") ?: d.at("continuationContents")
        }
        return out
    }

    private suspend fun videos(browseId: String, pages: Int, stop: ((List<Video>) -> Boolean)? = null): List<Video> =
        items(browseId, pages, stop?.let { s -> { p: List<Item> -> s(p.filterIsInstance<Video>()) } })
            .filterIsInstance<Video>().filter { it.id.isNotEmpty() }.distinctBy { it.id }

    /**
     * Os tipos das faixas de uma lista no YouTube Music (id do vídeo -> MUSIC_VIDEO_TYPE_...): ATV é a faixa de
     * um álbum, OMV o clipe oficial, UGC um vídeo comum. É o que separa o YouTube Music, porque a conta não diz
     * onde uma playlist foi criada. null quando o YouTube Music não respondeu como a conta: aí nada é separado
     * desta vez (e a sessão não é dada como expirada por isso: as chamadas do YouTube é que decidem).
     */
    private suspend fun musicTypes(browseId: String, pages: Int): Map<String, String>? {
        val out = LinkedHashMap<String, String>()
        suspend fun page(body: Map<String, Any?>): JsonElement? = try {
            val d = InnerTube.call("browse", body, Clients.MUSIC, signed = true)
            if (loggedOut(d)) { musicError = "YouTube Music respondeu sem a conta"; null } else d
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // só a mensagem do erro (nada da sessão), para o relatório da separação
            musicError = e.message?.take(120) ?: e::class.simpleName ?: "erro"
            null
        }
        var d = page(mapOf("browseId" to browseId)) ?: return null
        var n = 0
        while (true) {
            for (r in d.findAll("musicResponsiveListItemRenderer")) {
                val id = r.at("playlistItemData.videoId").str ?: r.findFirst("watchEndpoint").at("videoId").str ?: continue
                // o tipo vem no botão de tocar da capa ("overlay"), que a busca normal pula como ruído
                if (id !in out) out[id] = r.findFirst("musicVideoType", emptySet()).str ?: ""
            }
            if (++n >= pages) break
            val token = continuationOf(d) ?: d.findFirst("nextContinuationData").at("continuation").str ?: break
            // uma página seguinte que falha só encurta a lista
            d = page(mapOf("continuation" to token)) ?: break
        }
        return out
    }

    /** o último erro do YouTube Music nesta sincronização ("" sem erro); uma sincronização por vez (syncLock) */
    @Volatile private var musicError = ""

    /** o que o YouTube Music diz que é música (faixas e clipes oficiais) numa lista dele, ou vazio sem resposta */
    private fun musicIds(types: Map<String, String>?): Set<String> = types?.filterValues { it in MUSIC_TYPES }?.keys.orEmpty()

    /** "N itens (A faixas, B clipes, C vídeos)" de uma lista do YouTube Music, para o relatório */
    private fun count(types: Map<String, String>?): String {
        if (types == null) return "sem resposta" + if (musicError.isNotEmpty()) " ($musicError)" else ""
        val v = types.values
        return "${v.size} itens: ${v.count { it == ATV }} faixas, ${v.count { it != ATV && it in MUSIC_TYPES }} clipes, ${v.count { it !in MUSIC_TYPES }} outros"
    }

    /** um vídeo que é música: está numa lista do YouTube Music como faixa ou clipe, ou é de um canal "Artista - Topic" */
    private fun song(id: String, author: String, songs: Set<String>) = id in songs || TOPIC.containsMatchIn(author)

    /** a playlist é de música: a maior parte são faixas e clipes oficiais */
    private fun musicList(types: Collection<String>): Boolean =
        types.isNotEmpty() && types.count { it in MUSIC_TYPES } >= types.size * MUSIC_SHARE

    /** os canais inscritos: channelRenderer, ou (formato novo) cartões cujo id é de canal */
    private suspend fun subscriptions(): List<Channel> {
        val d = browse(mapOf("browseId" to "FEchannels"))
        val all = ArrayList<Channel>()
        var root: JsonElement? = d.at("contents")
        var n = 0
        while (true) {
            all += parseItems(root).filterIsInstance<Channel>()
            // formato novo: lockupViewModel com contentId de canal (o parser os vê como playlist)
            root?.findAll("lockupViewModel")?.forEach { l ->
                val id = l.at("contentId").str ?: return@forEach
                if (UC.matches(id)) all += Channel(id, l.at("metadata.lockupMetadataViewModel.title").text ?: "", bestImage(l.at("contentImage")), "", "")
            }
            if (++n >= MAX_SUBS_PAGES) break
            val token = continuationOf(root) ?: break
            val c = browse(mapOf("continuation" to token))
            root = c.at("onResponseReceivedActions") ?: c.at("onResponseReceivedEndpoints") ?: c.at("continuationContents")
        }
        return all.filter { UC.matches(it.id) }.distinctBy { it.id }
    }

    private val UC = Regex("UC[\\w-]{22}")

    /** a pessoa do aparelho mudou no meio: para sem gravar nada */
    private class PersonChanged : Exception()

    /**
     * Uma sincronização. Cada parte (inscrições, listas, playlists, histórico) é independente: uma que falha
     * não impede as outras, e o que já veio fica registrado a cada parte. Devolve "" ou o erro para a tela;
     * a sessão expirada é tratada aqui (a conta sai e o Início avisa).
     */
    suspend fun run(store: Store, account: GoogleAccount, prefs: AccountPrefs): String {
        val person = account.person
        var known = prefs.known
        val historyOff = store.settings.value.historyOff
        val learn = !store.settings.value.learnOff && !historyOff
        val failed = ArrayList<String>()
        // o relatório da separação do YouTube Music (Conta Google): o que veio, o que saiu, os erros
        val report = ArrayList<String>()
        musicError = ""
        fun same() { if (store.people.value.current != person) throw PersonChanged() }
        suspend fun part(name: String, on: Boolean, block: suspend () -> Unit) {
            if (!on) return
            try {
                block()
                account.saveKnown(person, known)
            } catch (e: Exception) {
                if (e is Expired || e is PersonChanged || e is kotlinx.coroutines.CancellationException) throw e
                failed += name
            }
        }
        try {
            part(AccountText.t("Subscriptions"), prefs.subs) {
                val chans = subscriptions()
                same()
                val old = known.subs.toSet()
                val t = Sys.nowMs() / 1000
                store.lib.update { l ->
                    val add = chans.filter { it.id !in old && it.id !in l.subs }
                    if (add.isEmpty()) l else l.copy(subs = l.subs + add.associate { it.id to Sub(it.name, it.avatar, t) })
                }
                // os nomes e fotos que faltavam nos que já estavam
                for (c in chans) if (c.id in store.lib.value.subs) store.updateSub(c.id, c.name, c.avatar)
                known = known.copy(subs = chans.map { it.id })
            }
            part(AccountText.t("Likes and Watch later"), prefs.lists) {
                val likes = videos("VLLL", MAX_LIST_PAGES)
                val wl = videos("VLWL", MAX_LIST_PAGES)
                // as músicas curtidas no YouTube Music: a conta as põe nos vídeos curtidos, aqui vão para a aba Música
                // (a lista "Músicas curtidas" do YouTube Music: faixas e clipes; um vídeo comum curtido não entra nela)
                val lm = if (prefs.music) musicTypes("VLLM", MAX_LIST_PAGES) else null
                // tudo dessa lista é música, menos o que ela mesma diz que é vídeo comum ou podcast
                val songs = lm?.filterValues { it != UGC && !it.contains("PODCAST") }?.keys.orEmpty()
                same()
                val oldLikes = known.likes.toSet()
                val oldWl = known.wl.toSet()
                val newLikes = likes.filter { it.id !in oldLikes }
                val newVideos = if (prefs.music) newLikes.filter { !song(it.id, it.author, songs) } else newLikes
                val newWl = wl.filter { it.id !in oldWl }
                var moved = emptyList<Meta>()
                store.lib.update { l ->
                    // as que vieram da conta antes desta separação também saem (só as que vieram da conta)
                    moved = if (prefs.music) l.likes.filter { it.id in oldLikes && song(it.id, it.author, songs) } else emptyList()
                    val out = moved.map { it.id }.toSet()
                    l.copy(
                        likes = prepend(if (out.isEmpty()) l.likes else l.likes.filter { it.id !in out }, newVideos),
                        // curtido na conta deixa de ser "não gostei" aqui
                        dislikes = if (newLikes.isEmpty()) l.dislikes else l.dislikes - newLikes.map { it.id }.toSet(),
                        wl = prepend(l.wl, newWl),
                    )
                }
                val videoIds = newVideos.map { it.id }.toSet()
                val newSongs = newLikes.filter { it.id !in videoIds }.map { SongMeta(it.id, it.title, it.author.replace(TOPIC, ""), it.channelId, len = it.lengthSec) } +
                    moved.map { SongMeta(it.id, it.title, it.author.replace(TOPIC, ""), it.authorId, len = it.len) }
                if (newSongs.isNotEmpty()) store.music.update { m ->
                    val have = m.liked.map { it.id }.toSet()
                    val add = newSongs.filter { it.id !in have }.distinctBy { it.id }
                    if (add.isEmpty()) m else m.copy(liked = (add + m.liked).take(LIST_CAP))
                }
                if (prefs.music) report += "Curtidas: Músicas curtidas do YouTube Music com ${count(lm)}; " +
                    "${newSongs.size} músicas saíram de Vídeos marcados com gostei (${moved.size} já estavam lá) e ${newVideos.size} vídeos novos entraram"
                if (learn) for (v in newVideos.take(LEARN_CAP)) if (v.channelId.startsWith("UC")) Learn.nudgeChannel(store, v.channelId, v.author, 1.0)
                known = known.copy(likes = likes.map { it.id }.take(LIST_CAP), wl = wl.map { it.id }.take(LIST_CAP))
            }
            part(AccountText.t("Playlists"), prefs.playlists) {
                val lists = items("FEplaylist_aggregation", 3).filterIsInstance<Playlist>()
                    .map { if (it.id.startsWith("VL")) it.copy(id = it.id.drop(2)) else it }
                    .filter { it.id.isNotEmpty() && it.id !in SKIP_LISTS && !it.id.startsWith("RD") }
                    .distinctBy { it.id }.take(MAX_PLAYLISTS)
                // YouTube Music à parte: a playlist de música fica fora (decidida uma vez; a pessoa pode mudar)
                val sep = prefs.music
                val decided = account.prefsNow()
                val music = HashMap<String, String>()
                val video = ArrayList<String>()
                val keep = if (!sep) lists else lists.filter { p ->
                    when (p.id) {
                        in decided.videoLists -> true
                        in decided.musicLists -> false
                        else -> {
                            // sem resposta do YouTube Music: fica no app e tenta de novo na próxima
                            val types = musicTypes("VL" + p.id, 1)
                            if (types == null) { report += "Playlist \"${p.title}\": ${count(null)}, fica no app"; return@filter true }
                            if (musicList(types.values)) {
                                report += "Playlist \"${p.title}\": ${count(types)}, de música, saiu do app"
                                music[p.id] = p.title.ifEmpty { "YouTube Music" }.take(150)
                                false
                            } else {
                                report += "Playlist \"${p.title}\": ${count(types)}, de vídeo, fica"
                                // poucas faixas ainda não dizem muito: decide de vez só com uma lista de verdade
                                if (types.size >= MIN_DECIDE) video += p.id
                                true
                            }
                        }
                    }
                }
                // uma playlist que não abre (privada de outra pessoa, apagada) fica de fora, as outras seguem
                val got = keep.mapNotNull { p ->
                    try { p to videos("VL" + p.id, MAX_PLAYLIST_PAGES) } catch (e: YtError) { if (e.kind == YtError.Kind.NETWORK) throw e else null }
                }
                same()
                account.classified(person, music, video)
                // as de música que estão fora agora (as de antes, as novas, as que a pessoa moveu no meio desta)
                val out = if (sep) account.prefsNow().musicLists.keys else emptySet()
                val t = Sys.nowMs() / 1000
                store.lib.update { l ->
                    val pls = l.playlists.toMutableMap()
                    for (id in out) pls.remove(KEY_PREFIX + id)
                    for ((p, vids) in got) {
                        if (p.id in out) continue
                        val key = KEY_PREFIX + p.id
                        val before = known.playlists[p.id]
                        val cur = pls[key]
                        when {
                            // apagada no app depois de vir da conta: não volta
                            cur == null && before != null -> {}
                            cur == null -> pls[key] = PlaylistData(p.title.ifEmpty { "YouTube" }.take(150), vids.map { it.meta() }.take(LIST_CAP), t)
                            else -> {
                                val seen = before.orEmpty().toSet()
                                val have = cur.items.map { it.id }.toSet()
                                val add = vids.filter { it.id !in seen && it.id !in have }.map { it.meta() }
                                if (add.isNotEmpty()) pls[key] = cur.copy(items = (cur.items + add).take(LIST_CAP), updated = t)
                            }
                        }
                    }
                    l.copy(playlists = pls)
                }
                // as que estão fora saem do Known: trazidas de volta, entram de novo inteiras
                known = known.copy(playlists = known.playlists + got.associate { (p, vids) -> p.id to vids.map { it.id }.take(LIST_CAP) } - out)
            }
            part(AccountText.t("History"), prefs.hist && !historyOff) {
                val old = known.hist.toSet()
                val first = old.isEmpty()
                // a primeira vez lê mais; depois para numa página que já é quase toda conhecida (um vídeo
                // revisto sobe para o topo do histórico, então um conhecido sozinho não basta para parar)
                val hist = videos("FEhistory", if (first) FIRST_HIST_PAGES else HIST_PAGES) { page ->
                    !first && page.isNotEmpty() && page.count { it.id in old } * 2 >= page.size
                }
                // o que se ouviu no YouTube Music também vai para o histórico da conta: as faixas ficam de fora
                val heard = if (prefs.music) musicTypes("FEmusic_history", if (first) FIRST_HIST_PAGES else HIST_PAGES) else null
                val songs = musicIds(heard)
                same()
                val fresh = hist.filter { it.id !in old && !it.short && !(prefs.music && song(it.id, it.author, songs)) }
                val t = Sys.nowMs() / 1000
                var added = emptyList<Video>()
                var removed = 0
                store.lib.update { l ->
                    // as faixas que vieram da conta antes desta separação também saem (só as que vieram da conta)
                    val kept = if (prefs.music) l.hist.filter { !(it.id in old && song(it.id, it.author, songs)) } else l.hist
                    removed = l.hist.size - kept.size
                    val have = kept.map { it.id }.toSet()
                    added = fresh.filter { it.id !in have }
                    if (added.isEmpty()) { if (kept.size == l.hist.size) l else l.copy(hist = kept) }
                    // a ordem da conta (mais recente primeiro), logo abaixo de agora
                    else l.copy(hist = (added.mapIndexed { i, v -> v.meta(t - i) } + kept).sortedByDescending { it.at }.take(HIST_CAP))
                }
                if (prefs.music) report += "Histórico: histórico do YouTube Music com ${count(heard)}; " +
                    "${hist.count { it.id !in old && !it.short } - fresh.size} músicas novas ficaram de fora, ${removed} que já estavam saíram"
                if (learn) for (v in added.take(LEARN_CAP)) Learn.learn(store, v, emptyList(), watched = 0.7 * LEN, length = LEN)
                known = known.copy(hist = (hist.map { it.id } + known.hist).distinct().take(HIST_CAP))
            }
            if (prefs.music && prefs.playlists) {
                val out = account.prefsNow().musicLists.size
                if (out > 0) report += "Playlists de música fora do app: $out"
            }
            if (failed.isNotEmpty()) report += "Não sincronizou: " + failed.joinToString(", ")
            account.syncDone(person, if (prefs.music) report.joinToString("\n") else null)
            clearHome()
            return if (failed.isEmpty()) "" else AccountText.t("Part of the account didn't sync: {p}. Try again later.").replace("{p}", failed.joinToString(", "))
        } catch (e: PersonChanged) {
            return ""
        } catch (e: Expired) {
            if (store.people.value.current == person) account.expire()
            return AccountText.t("Google ended your account's session. Sign in again.")
        }
    }

    /** um vídeo assistido "boa parte" quando não se sabe quanto (o histórico da conta não diz) */
    private const val LEN = 600.0

    /** a faixa de um álbum no YouTube Music (a música em si, não um clipe) */
    private const val ATV = "MUSIC_VIDEO_TYPE_ATV"

    /** um vídeo comum no YouTube Music */
    private const val UGC = "MUSIC_VIDEO_TYPE_UGC"

    /** o que conta como música numa playlist: faixas e clipes oficiais */
    private val MUSIC_TYPES = setOf(ATV, "MUSIC_VIDEO_TYPE_OMV", "MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC")

    /** a partir de quanto a playlist é de música (a maioria; a misturada vai pelo que tem mais) */
    private const val MUSIC_SHARE = 0.6

    /** com menos faixas que isso, uma playlist de vídeo é olhada de novo na próxima sincronização */
    private const val MIN_DECIDE = 5

    /** os canais que o YouTube faz para cada artista ("Artista - Topic"; o nome muda com o idioma) */
    private val TOPIC = Regex(" - (Topic|Tópico|Tema|Thema|Sujet)$")

    /** as listas que já são as curtidas e o Assistir mais tarde */
    private val SKIP_LISTS = setOf("LL", "WL", "LM")

    /** a chave na biblioteca de uma playlist que veio da conta ("YT" + o id no YouTube) */
    const val KEY_PREFIX = "YT"

    /** os novos primeiro (a conta os dá do mais recente), depois os que já estavam */
    private fun prepend(have: List<Meta>, add: List<Video>): List<Meta> {
        if (add.isEmpty()) return have
        val ids = have.map { it.id }.toSet()
        return (add.filter { it.id !in ids }.map { it.meta() } + have).take(LIST_CAP)
    }

    // ------------------------------------------------------------------ Início
    /** a pessoa do aparelho, quando foi buscado, os vídeos */
    @Volatile private var homeCache: Triple<String?, Long, List<Video>>? = null

    fun clearHome() { homeCache = null }

    /** o Início do YouTube para a conta (duas páginas), guardado por 30 minutos, só para a mesma pessoa */
    suspend fun home(account: GoogleAccount): List<Video> {
        val person = account.person
        homeCache?.let { (p, t, v) -> if (p == person && Sys.nowMs() / 1000 - t < 1800) return v }
        val list = try {
            videos("FEwhat_to_watch", 2).filter { !it.short && !it.members }
        } catch (e: Expired) {
            account.expire()
            emptyList()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            homeCache?.takeIf { it.first == person }?.third ?: emptyList()
        }
        if (list.isNotEmpty() && person == account.person) homeCache = Triple(person, Sys.nowMs() / 1000, list)
        return list
    }
}
