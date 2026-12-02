package app.tubehaus.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile

/**
 * Perfect Tube: o "Sign in to confirm you're not a bot" em todos os clientes é um bloqueio do endereço IP. Uma rajada
 * de pedidos nessa hora (pré-carga, tentar de novo) é o que mantém o endereço marcado (o TubeHaus viu isso no servidor,
 * #184). Então, por um tempo depois de um bloqueio: nada de pré-carga, uma passada só pelos clientes, e um vídeo
 * recusado há pouco responde da memória. A pausa começa em 1 min e dobra a cada bloqueio seguido, até 30 min.
 * Trocar de rede (Wi-Fi ↔ dados) zera tudo ([reset]): é outro endereço.
 */
object BotWall {
    private const val REMEMBER_MS = 90_000L
    private const val MAX_WAIT_S = 1800L

    @Volatile private var until = 0L
    @Volatile private var hits = 0
    private val refused = ConcurrentHashMap<String, Pair<Long, YtError>>()

    /** em pausa: as pré-cargas não pedem nada */
    val on: Boolean get() = Sys.nowMs() < until

    /** a recusa de [id] de há pouco, para não pedir de novo ao YouTube na mesma hora */
    fun recent(id: String): YtError? = refused[id]?.takeIf { Sys.nowMs() - it.first < REMEMBER_MS }?.second

    /** todos os clientes pediram login para [id] */
    fun hit(id: String, e: YtError) {
        val wait = minOf(MAX_WAIT_S, 60L shl minOf(hits, 5))
        until = Sys.nowMs() + wait * 1000
        hits++
        if (refused.size > 200) refused.clear()
        refused[id] = Sys.nowMs() to e
        PlayerLog.note("bloqueio em todos os clientes: sem pré-carga por $wait s")
    }

    /** [id] tocou sem a conta: o endereço passou */
    fun ok(id: String) {
        refused.remove(id)
        if (hits == 0 && until == 0L) return
        hits = 0
        until = 0L
        PlayerLog.note("bloqueio acabou")
    }

    /** a rede mudou */
    fun reset() {
        refused.clear()
        if (hits == 0 && until == 0L) return
        hits = 0
        until = 0L
        PlayerLog.note("rede mudou: pausa anti-bloqueio zerada")
    }
}
