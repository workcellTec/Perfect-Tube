package app.tubehaus.engine

import kotlinx.coroutines.CancellationException
import kotlin.concurrent.Volatile

/**
 * Perfect Tube: o diagnóstico do player (Configurações → Player). Cada tentativa de pegar um vídeo, com o cliente,
 * a resposta do YouTube, a rede e o tipo de endereço (IPv4/IPv6) em uso. Só fica na memória, nunca sai do aparelho
 * sozinho: a pessoa copia quando quer mandar.
 */
object PlayerLog {
    private const val MAX = 150
    private val lines = ArrayDeque<String>()
    private val clock = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT)

    /** o nome da rede atual ("Wi-Fi", "dados móveis"); posto pelo app */
    @Volatile var network: () -> String = { "" }

    fun note(text: String) = add(text)

    /** a tentativa de [client] para [id], anotada com o resultado e quanto ela levou */
    suspend fun <T> track(id: String, client: String, block: suspend () -> T): T {
        val began = Sys.nowMs()
        fun took() = "em ${seconds(Sys.nowMs() - began)}"
        return try {
            block().also { add("$id · $client · OK ${took()}") }
        } catch (e: CancellationException) {
            // parada de fora (prazo da conta, vídeo trocado): sem esta linha a tentativa some do Diagnóstico
            add("$id · $client · parado ${took()}")
            throw e
        } catch (e: YtError) {
            add("$id · $client · ${label(e)} (${took()})")
            throw e
        } catch (e: Exception) {
            add("$id · $client · erro: ${e.message?.take(MESSAGE)} (${took()})")
            throw e
        }
    }

    private fun label(e: YtError): String = when (e.kind) {
        YtError.Kind.LOGIN -> "PEDIU LOGIN"
        YtError.Kind.AGE -> "restrição de idade"
        YtError.Kind.UNAVAILABLE -> "indisponível"
        YtError.Kind.NETWORK -> "sem conexão"
        YtError.Kind.OTHER -> "erro"
    } + ": " + (e.message ?: "").take(MESSAGE)

    /** o motivo inteiro de uma recusa (as três tentativas do Safari pela conta passam de 120 letras) */
    private const val MESSAGE = 400

    /** quando cada vídeo foi aberto pela pessoa, até ele começar a tocar ([started]) */
    private val openedAt = HashMap<String, Long>()

    /** a pessoa abriu [id] (não conta as pré-cargas) */
    fun opened(id: String) {
        synchronized(openedAt) {
            if (openedAt.size > 20) openedAt.clear()
            openedAt[id] = Sys.nowMs()
        }
    }

    /**
     * [id] mostrou o primeiro quadro (ou começou o som): por qual caminho tocou (a conta ou um cliente sem conta) e o
     * tempo desde a abertura, separado em achar os links (até [loadedAt], quando o player recebeu o vídeo) e o player
     * abrir; uma vez por abertura
     */
    fun started(id: String, client: String, loadedAt: Long) {
        val at = synchronized(openedAt) { openedAt.remove(id) } ?: return
        val now = Sys.nowMs()
        val links = (loadedAt - at).coerceAtLeast(0)
        val way = when (client) {
            YouTube.ACCOUNT_WEB -> "pela conta Google (Safari)"
            YouTube.ACCOUNT -> "pela conta Google (TV)"
            else -> "sem conta ($client)"
        }
        add("$id · tocou $way: primeiro quadro em ${seconds(now - at)} (links ${seconds(links)}, player ${seconds(now - at - links)})")
    }

    private fun seconds(ms: Long) = "${ms / 1000},${ms % 1000 / 100} s"

    private fun add(text: String) {
        val net = runCatching { network() }.getOrDefault("")
        val line = synchronized(clock) { clock.format(java.util.Date(Sys.nowMs())) } + " [" + listOf(net, Net.familyLabel()).filter { it.isNotEmpty() }.joinToString(" · ") + "] " + text
        synchronized(lines) {
            lines.addLast(line)
            while (lines.size > MAX) lines.removeFirst()
        }
    }

    /** tudo, do mais antigo ao mais novo */
    fun text(): String = synchronized(lines) { lines.joinToString("\n") }

    fun clear() = synchronized(lines) { lines.clear() }
}
