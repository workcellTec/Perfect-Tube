package app.tubehaus.android

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.tubehaus.account.AccountHost
import app.tubehaus.account.AccountText.t
import app.tubehaus.account.Login
import app.tubehaus.ui.Sym
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Perfect Tube: o login da conta Google no Android (receita do Perfect Music).
// - A página do próprio Google abre numa WebView: a pessoa digita e-mail, senha e 2FA lá; o app não vê a senha.
// - Quando a página chega logada ao YouTube, lemos os cookies de *.youtube.com e o contexto da página, e
//   APAGAMOS os cookies da WebView na hora: as outras WebViews do app (o SABR, o solver) usam o mesmo
//   CookieManager e não podem tocar vídeo como a conta.
// - A sessão é guardada criptografada com AES-GCM, chave no Android Keystore (não sai do aparelho e não vai
//   em backup; o app já tem allowBackup=false).

class AndroidAccountHost(private val app: Context, private val activity: () -> Activity?) : AccountHost {
    init {
        // o app fechou no meio de um login: os cookies dele podem ter ficado na WebView; limpa
        if (marker().exists()) { clearWebSession(); marker().delete() }
    }

    private fun marker() = File(app.filesDir, "google-login-open")

    override fun signIn(done: (Login?) -> Unit) {
        // um login por vez; um anterior que ficou sem resposta é dado como cancelado
        GoogleLoginActivity.pending?.invoke(null)
        GoogleLoginActivity.pending = { login ->
            GoogleLoginActivity.pending = null
            clearWebSession(); marker().delete()
            done(login)
        }
        marker().createNewFile()
        val from: Context = activity() ?: app
        from.startActivity(Intent(from, GoogleLoginActivity::class.java).apply { if (from !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    override fun forgetWeb() = clearWebSession()

    // ------------------------------------------------------------------ criptografia
    private val alias = "perfecttube-google-account"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build())
        return gen.generateKey()
    }

    /** iv (12 bytes) + texto cifrado com a etiqueta do GCM */
    override fun seal(plain: ByteArray): ByteArray? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        c.iv + c.doFinal(plain)
    }.getOrNull()

    override fun unseal(sealed: ByteArray): ByteArray? = runCatching {
        if (sealed.size <= 12) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, 12))
        c.doFinal(sealed, 12, sealed.size - 12)
    }.getOrNull()

    companion object {
        /** os cookies e o armazenamento das páginas da WebView, de todos os sites */
        fun clearWebSession() {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
    }
}

class GoogleLoginActivity : ComponentActivity() {
    companion object {
        /** quem espera o resultado (AndroidAccountHost.signIn); chamado uma vez só */
        @Volatile var pending: ((Login?) -> Unit)? = null

        private const val START = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F"
        private val LOGIN_COOKIES = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

        /** o contexto da página do YouTube logada, como JSON (lido do ytcfg; sem expor nada à página) */
        private const val CONTEXT_JS = "(function(){try{var c=window.ytcfg;var g=function(k){try{return c&&c.get?c.get(k):(c&&c.data_?c.data_[k]:undefined)}catch(e){return undefined}};" +
            "return JSON.stringify({v:g('VISITOR_DATA')||'',d:g('DATASYNC_ID')||'',s:String(g('SESSION_INDEX')==null?'':g('SESSION_INDEX')),l:g('LOGGED_IN')===true})}catch(e){return '{}'}})()"
    }

    private var web: WebView? = null
    private var finished = false
    /** já está conferindo de segundo em segundo (uma conferência por vez) */
    private var polling = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // sessão limpa: sem conta de outra pessoa nem cookies antigos
        AndroidAccountHost.clearWebSession()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (!closeOnYoutube()) web?.takeIf { it.canGoBack() }?.goBack() ?: finishWith(null) }
        })
        setContent {
            androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (!closeOnYoutube()) finishWith(null) }) { Icon(Sym.Close.outline, t("Cancel"), tint = Color.White) }
                        Column(Modifier.padding(start = 4.dp)) {
                            Text(t("Sign in with your Google account"), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("accounts.google.com", color = Color(0xFFA8ACB3), fontSize = 12.sp)
                        }
                    }
                    Text(
                        t("This is Google's own page. Use your email, password and 2-step verification as usual. Perfect Tube never sees the password."),
                        color = Color(0xFFC4C7CC), fontSize = 13.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B1C1E)).padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                    AndroidView(
                        factory = { ctx -> makeWebView(ctx).also { web = it; it.loadUrl(START) } },
                        modifier = Modifier.fillMaxSize().padding(16.dp).clip(RoundedCornerShape(16.dp)),
                        onRelease = { it.stopLoading(); it.destroy(); if (web === it) web = null },
                    )
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWebView(ctx: Context) = WebView(ctx).apply {
        setBackgroundColor(AColor.WHITE)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        // o Google recusa o login em WebViews que se anunciam como tal ("; wv"); o resto do agente fica igual
        settings.userAgentString = settings.userAgentString.replace("; wv)", ")")
        CookieManager.getInstance().setAcceptCookie(true)
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme?.lowercase()
                // só páginas web; intent:// e outros esquemas (abrir o app do YouTube...) ficam bloqueados
                return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                if (youtube(url)) check(view)
            }

            // o YouTube no celular (m.youtube.com) troca de página sem recarregar: onPageFinished nem sempre vem
            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                if (youtube(url)) check(view)
            }
        }
    }

    private fun youtube(url: String?): Boolean {
        val host = url?.let { runCatching { Uri.parse(it).host?.lowercase() }.getOrNull() } ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com")
    }

    /**
     * A página do YouTube abriu: confere os cookies e lê o contexto. Enquanto a página for do YouTube e o login
     * não estiver pronto, confere de novo a cada segundo (os cookies chegam aos poucos). A sessão é conferida de
     * verdade depois, no YouTube (GoogleAccount.finishSignIn).
     */
    private fun check(view: WebView) {
        if (finished || polling) return
        val cookie = cookies(view.url)
        if (cookie == null || !signedIn(cookie)) {
            polling = true
            view.postDelayed({ polling = false; if (!finished && youtube(view.url)) check(view) }, 1000)
            return
        }
        finishFrom(view, cookie)
    }

    private fun signedIn(cookie: String) = LOGIN_COOKIES.any { has(cookie, it) }

    /**
     * O X ou o voltar numa página do YouTube: se a conta já entrou, termina o login em vez de cancelar; se não,
     * avisa que o Google não terminou (em vez de "Login cancelado"). Fora do YouTube: false, o fluxo normal.
     */
    private fun closeOnYoutube(): Boolean {
        val view = web ?: return false
        if (finished || !youtube(view.url)) return false
        val cookie = cookies(view.url)
        if (cookie != null && signedIn(cookie)) finishFrom(view, cookie) else finishWith(Login(""))
        return true
    }

    private fun finishFrom(view: WebView, cookie: String) {
        // a página ocupada pode demorar a responder ao script: sem o contexto, o login segue (o YouTube completa)
        view.postDelayed({ if (!finished) finishWith(Login(cookie)) }, 3000)
        view.evaluateJavascript(CONTEXT_JS) { raw ->
            if (finished) return@evaluateJavascript
            val ctx = runCatching {
                // o resultado vem como string JSON de uma string JSON
                val inner = Json.parseToJsonElement(raw).jsonPrimitive.contentOrNull ?: "{}"
                Json.parseToJsonElement(inner) as? JsonObject
            }.getOrNull()
            fun f(k: String) = ctx?.get(k)?.jsonPrimitive?.contentOrNull.orEmpty()
            finishWith(Login(cookie, visitor = f("v"), dataSyncId = f("d"), authUser = f("s").toIntOrNull() ?: 0))
        }
    }

    /** os cookies de www.youtube.com, youtube.com e da página aberta (m.youtube.com no celular) juntos, sem repetir nome */
    private fun cookies(page: String?): String? {
        val cm = CookieManager.getInstance()
        cm.flush()
        val parts = LinkedHashMap<String, String>()
        val here = page?.takeIf { youtube(it) }?.let { runCatching { Uri.parse(it).host }.getOrNull() }?.let { "https://$it" }
        for (u in listOfNotNull("https://www.youtube.com", "https://youtube.com", here).distinct()) {
            cm.getCookie(u)?.split(';')?.forEach { p ->
                val i = p.indexOf('=')
                if (i > 0) parts.putIfAbsent(p.substring(0, i).trim(), p.substring(i + 1).trim())
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.entries?.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun has(cookie: String, name: String) = cookie.split(';').any { p ->
        val i = p.indexOf('='); i > 0 && p.substring(0, i).trim() == name && p.substring(i + 1).isNotBlank()
    }

    private fun finishWith(login: Login?) {
        if (finished) return
        finished = true
        web?.stopLoading()
        val cb = pending
        pending = null
        // limpa antes de qualquer outra WebView do app voltar a usar o CookieManager
        AndroidAccountHost.clearWebSession()
        cb?.invoke(login)
        finish()
    }

    override fun onDestroy() {
        // fechado sem terminar (o sistema matou a tela, a pessoa saiu pelo menu de apps)
        if (!finished && isFinishing) finishWith(null)
        super.onDestroy()
    }
}
