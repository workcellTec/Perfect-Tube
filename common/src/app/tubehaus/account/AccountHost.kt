package app.tubehaus.account

// Perfect Tube: o que cada plataforma oferece para a conta Google. Só o Android tem (a tela de login é uma
// WebView e a sessão é criptografada com uma chave do Android Keystore); no computador e no iPad é null e a
// conta não aparece.

/** O que a página de login do Google entregou: os cookies de *.youtube.com e o contexto da página. */
data class Login(
    /** os cookies de *.youtube.com juntos, "nome=valor; nome=valor" */
    val cookie: String,
    /** o VISITOR_DATA da página do YouTube já logada */
    val visitor: String = "",
    /** o DATASYNC_ID ("<id da página>||<id do usuário>" numa conta de marca) */
    val dataSyncId: String = "",
    /** o SESSION_INDEX, a posição da conta entre as logadas no Google (X-Goog-AuthUser) */
    val authUser: Int = 0,
)

interface AccountHost {
    /** abre a página de login do Google; [done] recebe o login, ou null quando a pessoa desistiu */
    fun signIn(done: (Login?) -> Unit)

    /** apaga os cookies e o armazenamento da WebView de login (ao sair da conta) */
    fun forgetWeb()

    /** [plain] criptografado com a chave do aparelho; null quando não deu */
    fun seal(plain: ByteArray): ByteArray?

    /** o contrário de [seal]; null quando o arquivo não abre (outra chave, corrompido) */
    fun unseal(sealed: ByteArray): ByteArray?
}
