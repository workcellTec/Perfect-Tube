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

    /** a tentativa de [client] para [id], anotada com o resultado */
    suspend fun <T> track(id: String, client: String, block: suspend () -> T): T = try {
        block().also { add("$id · $client · OK") }
    } catch (e: CancellationException) {
        throw e
    } catch (e: YtError) {
        add("$id · $client · ${label(e)}")
        throw e
    } catch (e: Exception) {
        add("$id · $client · erro: ${e.message?.take(120)}")
        throw e
    }

    private fun label(e: YtError): String = when (e.kind) {
        YtError.Kind.LOGIN -> "PEDIU LOGIN"
        YtError.Kind.AGE -> "restrição de idade"
        YtError.Kind.UNAVAILABLE -> "indisponível"
        YtError.Kind.NETWORK -> "sem conexão"
        YtError.Kind.OTHER -> "erro"
    } + ": " + (e.message ?: "").take(120)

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
