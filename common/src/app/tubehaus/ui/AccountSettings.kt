package app.tubehaus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tubehaus.account.AccountText.t
import app.tubehaus.engine.Sys

// Perfect Tube: as telas da conta Google (mockups aprovados em 2026-12-02: fase 1 e, para "Levar para a conta",
// a fase 2). A conta fica em Configurações → Seus dados; a mistura do Início em Feeds e foco; o aviso de sessão
// expirada no topo do Início; "Criar também na conta" no menu da playlist.

/** Seus dados → Conta Google: entrar, ou a conta conectada com o que trazer dela e Sair */
@Composable
internal fun GoogleAccountItems(app: AppState) {
    val acc = app.account
    LaunchedEffect(Unit) { acc.refreshView() }
    val v by acc.view.collectAsState()
    val historyOff = app.store.settings.state.collectAsState().value.historyOff
    var busy by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var confirmWrite by remember { mutableStateOf(false) }
    var musicOut by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    // uma coluna só: a linha das Configurações (Segment) é uma Box, que empilharia as partes umas sobre as outras
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!v.signedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(c.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Icon(Sym.Person.outline, null, Modifier.size(22.dp), tint = c.onSurfaceVariant)
                    }
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(t("No account connected"), style = MaterialTheme.typography.titleSmall)
                        Text(t("Sign in to bring your subscriptions, likes, playlists, history and YouTube's recommendations."),
                            fontSize = 13.sp, lineHeight = 19.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                Button(
                    onClick = {
                        busy = true
                        acc.signIn { err -> busy = false; if (err.isNotEmpty()) app.toast(err) else { app.toast(t("Account connected")); HomeCtl.changed() } }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.onSurface, contentColor = c.surface),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = c.surface)
                    else Text(t("Sign in with your Google account"), fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Sym.Lock.outline, null, Modifier.size(18.dp).padding(top = 1.dp), tint = c.onSurfaceVariant)
                    Text(t("You type your password on Google's page; the app never sees it. The session stays encrypted on this device and is only sent to YouTube."),
                        fontSize = 13.sp, lineHeight = 19.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
                }
                if (v.prefs.expired) Text(t("Google ended your account's session. Sign in again."), fontSize = 13.sp, color = c.error)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                        Text(v.name.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (v.photo.isNotEmpty()) Img(v.photo, Modifier.size(52.dp).clip(CircleShape))
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(v.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (v.email.isNotEmpty()) Text(v.email, fontSize = 13.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(syncLine(v.syncing, v.prefs.lastSync), fontSize = 13.sp, color = if (v.error.isEmpty()) accent else c.error, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                if (v.error.isNotEmpty()) Text(v.error, fontSize = 13.sp, color = c.error)
                OutlinedButton(onClick = { acc.syncNow() }, enabled = !v.syncing, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                    if (v.syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(t("Sync now"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (v.signedIn) {
            Text(t("Bring from the account"), color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 4.dp))
            Toggle(t("Subscriptions"), t("Added to the ones in the app"), v.prefs.subs) { b -> acc.updatePrefs { it.copy(subs = b) } }
            Toggle(t("Likes and Watch later"), t("They become lists in the Library"), v.prefs.lists) { b -> acc.updatePrefs { it.copy(lists = b) } }
            Toggle(t("Playlists"), t("Yours and the ones you saved"), v.prefs.playlists) { b -> acc.updatePrefs { it.copy(playlists = b) } }
            Toggle(t("Keep YouTube Music apart"), t("Music playlists stay out, and songs leave Liked videos and History"), v.prefs.music) { b -> acc.setMusicApart(b) }
            // o que a última sincronização separou: mostra se a separação rodou e o que o YouTube Music respondeu
            if (v.prefs.music && v.prefs.musicReport.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer {
                Text(t("Last separation:") + "\n" + v.prefs.musicReport, fontSize = 12.sp, lineHeight = 17.sp, color = c.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (v.prefs.music && v.prefs.musicLists.isNotEmpty()) TextButton(onClick = { musicOut = true }, modifier = Modifier.padding(start = 8.dp)) {
                Text(t("{n} music playlists left out").replace("{n}", "${v.prefs.musicLists.size}"), fontWeight = FontWeight.SemiBold)
            }
            Toggle(t("History"), if (historyOff) t("Off while the app's watch history is paused") else t("Teaches the app's recommendations"),
                v.prefs.hist && !historyOff, enabled = !historyOff) { b -> acc.updatePrefs { it.copy(hist = b) } }
            Toggle(t("YouTube's recommendations"), t("They go into Home, as set in Feeds & focus"), v.prefs.home) { b ->
                acc.updatePrefs { it.copy(home = b) }; HomeCtl.changed()
            }
            Text(t("Take to the account"), color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
            Toggle(t("Reflect on YouTube"), t("What you do in the app also changes on your account"), v.prefs.write) { b ->
                if (b) confirmWrite = true else acc.setWrite(false)
            }
            if (v.prefs.write) {
                Toggle(t("Subscriptions"), t("Subscribe and unsubscribe"), v.prefs.wSubs) { b -> acc.updatePrefs { it.copy(wSubs = b) } }
                Toggle(t("Likes and \"Dislike\""), t("Videos, Shorts and songs"), v.prefs.wRates) { b -> acc.updatePrefs { it.copy(wRates = b) } }
                Toggle(tr("Watch later"), t("Save and remove"), v.prefs.wWl) { b -> acc.updatePrefs { it.copy(wWl = b) } }
                Toggle(t("Playlists"), t("Only yours that are on the account"), v.prefs.wPl) { b -> acc.updatePrefs { it.copy(wPl = b) } }
                Toggle(t("History"), if (historyOff) t("Off while the app's watch history is paused") else t("A video watched for 30 s goes into the account's history"),
                    v.prefs.wHist && !historyOff, enabled = !historyOff) { b -> acc.updatePrefs { it.copy(wHist = b) } }
                if (v.pending > 0) Text(t("{n} changes waiting to go to the account").replace("{n}", "${v.pending}"),
                    fontSize = 13.sp, color = Color(0xFFE8C26A), modifier = Modifier.padding(start = 20.dp, top = 4.dp))
                if (v.prefs.refused > 0) Text(t("{n} changes weren't accepted by YouTube").replace("{n}", "${v.prefs.refused}"),
                    fontSize = 13.sp, color = c.error, modifier = Modifier.padding(start = 20.dp, top = 4.dp))
            }
            Note(if (v.prefs.write) t("Each change goes to the account a few seconds later (time for \"Undo\"). \"Unsubscribe from all\" and imports stay in the app only. Videos keep playing without the account.")
                else t("The app only reads the account. Nothing you do here changes anything on YouTube, and videos play without the account."))
            TextButton(onClick = { leaving = true }, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)) {
                Text(t("Sign out of the account"), color = c.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (confirmWrite) AlertDialog(
        onDismissRequest = { confirmWrite = false },
        title = { Text(t("Reflect on YouTube?")) },
        text = { Text(t("From now on, subscribing, likes, \"Dislike\", Watch later, your playlists and the history also change on your YouTube account.") + "\n\n" +
            t("What is already in the app isn't sent, and bulk changes stay here. YouTube may find changes made by apps that aren't its own odd; the app sends them at a person's pace to avoid that.")) },
        confirmButton = { TextButton(onClick = { confirmWrite = false; acc.setWrite(true) }) { Text(t("Turn on")) } },
        dismissButton = { TextButton(onClick = { confirmWrite = false }) { Text(t("Not now")) } },
    )
    if (musicOut) AlertDialog(
        onDismissRequest = { musicOut = false },
        title = { Text(t("Music playlists left out")) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(t("They stay on your account and in YouTube Music. \"Show in the app\" brings one back with the video playlists."),
                    fontSize = 13.sp, lineHeight = 19.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                for ((id, name) in v.prefs.musicLists.entries.sortedBy { it.value.lowercase() }) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { acc.showMusicList(id) }) { Text(t("Show in the app")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { musicOut = false }) { Text(tr("Close")) } },
    )
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text(t("Sign out of the account?")) },
        text = { Text(t("The session is deleted from this device. What already came from the account stays in your library.")) },
        confirmButton = { TextButton(onClick = { leaving = false; acc.signOut(); HomeCtl.changed() }) { Text(t("Sign out")) } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text(tr("Cancel")) } },
    )
}

/**
 * O topo das Configurações no celular, como o perfil no topo das configurações do Android: a conta, que abre
 * Seus dados, e três atalhos (sincronizar, o que trazer, trocar de conta). Sem conta, o convite para entrar.
 */
@Composable
internal fun AccountCard(app: AppState) {
    val acc = app.account
    LaunchedEffect(Unit) { acc.refreshView() }
    val v by acc.view.collectAsState()
    if (!v.available) return
    var busy by remember { mutableStateOf(false) }
    var switching by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    val open = { app.go(Screen.SettingsPage("data")) }
    val signIn = {
        busy = true
        acc.signIn { err -> busy = false; if (err.isNotEmpty()) app.toast(err) else { app.toast(t("Account connected")); HomeCtl.changed() } }
    }
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp).fillMaxWidth().clip(shape).background(c.surfaceContainer)) {
        if (!v.signedIn) {
            Row(Modifier.fillMaxWidth().tvClickable(shape) { if (!busy) signIn() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(c.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    else Icon(Sym.Person.outline, null, Modifier.size(26.dp), tint = c.onSurfaceVariant)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(t("Sign in with your Google account"), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (v.prefs.expired) t("Google ended your account's session. Sign in again.") else t("Bring your subscriptions, playlists and history"),
                        fontSize = 13.sp, color = if (v.prefs.expired) c.error else c.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
            }
            AppShortcuts(app) { logs = true }
            return@Column
        }
        Row(Modifier.fillMaxWidth().tvClickable(shape, onClick = open).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            // a foto num anel da cor do app
            Box(Modifier.size(64.dp).border(3.dp, accent, CircleShape).padding(5.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center) {
                Text(v.name.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (v.photo.isNotEmpty()) Img(v.photo, Modifier.size(54.dp).clip(CircleShape))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(v.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(v.handle, t("Google account")).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 13.sp, color = c.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ok = v.error.isEmpty()
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (ok) Color(0xFF3CCF7F) else c.error))
                    Text(if (ok) syncLine(v.syncing, v.prefs.lastSync) else v.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = if (ok) Color(0xFF7EE2A8) else c.error, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Icon(Sym.ChevronRight.outline, null, tint = c.onSurfaceVariant)
        }
        androidx.compose.material3.HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.5f))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val line = @Composable { Box(Modifier.width(1.dp).fillMaxHeight().background(c.outlineVariant.copy(alpha = 0.5f))) }
            Shortcut(t("Sync"), { if (!v.syncing) acc.syncNow() }) {
                if (v.syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Sym.Replay.outline, null, Modifier.size(20.dp))
            }
            line()
            Shortcut(t("What to bring"), open) { Icon(Sym.Download.outline, null, Modifier.size(20.dp)) }
            line()
            Shortcut(t("Switch account"), { switching = true }) { Icon(Sym.SwapVert.outline, null, Modifier.size(20.dp)) }
        }
        AppShortcuts(app) { logs = true }
    }
    if (logs) LogsDialog(app) { logs = false }
    if (switching) AlertDialog(
        onDismissRequest = { switching = false },
        title = { Text(t("Switch account?")) },
        text = { Text(t("This account's session is deleted from this device and Google's page opens to sign in with another one. What already came from the account stays in your library.")) },
        confirmButton = { TextButton(onClick = { switching = false; acc.signOut(); HomeCtl.changed(); signIn() }) { Text(t("Switch")) } },
        dismissButton = { TextButton(onClick = { switching = false }) { Text(tr("Cancel")) } },
    )
}

/** a segunda fileira do cartão (3 + 2): procurar versão nova e os logs para compartilhar */
@Composable
private fun AppShortcuts(app: AppState, openLogs: () -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.HorizontalDivider(color = c.outlineVariant.copy(alpha = 0.5f))
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Shortcut(tr("Update app"), { app.toast(tr("Looking for a new version…")); app.checkForUpdates(now = true, quiet = false) }) { Icon(Sym.Bolt.outline, null, Modifier.size(20.dp)) }
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.outlineVariant.copy(alpha = 0.5f)))
        Shortcut(tr("Logs and records"), openLogs) { Icon(Sym.Transcript.outline, null, Modifier.size(20.dp)) }
    }
}

/** um dos atalhos sob a conta: o ícone e o nome, um terço da largura */
@Composable
private fun androidx.compose.foundation.layout.RowScope.Shortcut(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(Modifier.weight(1f).tvClickable(RoundedCornerShape(0.dp), onClick = onClick).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { icon() }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

/** "Conectada · sincronizada há 5 min" */
private fun syncLine(syncing: Boolean, last: Long): String {
    if (syncing) return t("Syncing…")
    if (last == 0L) return t("Connected")
    val min = ((Sys.nowMs() / 1000 - last) / 60).coerceAtLeast(0)
    val ago = when {
        min < 1 -> t("just now")
        min < 60 -> t("{n} min ago").replace("{n}", "$min")
        min < 48 * 60 -> t("{n} h ago").replace("{n}", "${min / 60}")
        else -> t("{n} days ago").replace("{n}", "${min / 1440}")
    }
    return t("Connected · synced {ago}").replace("{ago}", ago)
}

/** Feeds e foco → Recomendações do Início: do app, misturar ou da conta (só com conta e a opção ligada) */
@Composable
internal fun HomeMixItems(app: AppState) {
    val acc = app.account
    LaunchedEffect(Unit) { acc.refreshView() }
    val v by acc.view.collectAsState()
    if (!v.signedIn || !v.prefs.home) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(t("Home recommendations"), style = MaterialTheme.typography.titleSmall)
            Text(if (!v.signedIn) t("Sign in with your Google account in Your data to mix YouTube's recommendations into Home.")
                else t("YouTube's recommendations are turned off in Your data → Google account."),
                fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Seg(t("Home recommendations"), "${v.prefs.homeMode}",
            listOf("0" to t("From the app"), "1" to t("Mix"), "2" to t("From the account"))) { k ->
            acc.updatePrefs { it.copy(homeMode = k.toInt()) }; HomeCtl.changed()
        }
        if (v.prefs.homeMode == 1) {
            var share by remember(v.prefs.homeShare) { mutableFloatStateOf(v.prefs.homeShare.toFloat()) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("From the app"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("${share.toInt()}% " + t("from the account"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(t("From the account"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(share, { share = it }, Modifier.padding(horizontal = 16.dp), valueRange = 10f..90f, steps = 7,
                onValueChangeFinished = { acc.updatePrefs { it.copy(homeShare = share.toInt()) }; HomeCtl.changed() })
        }
        Note(when (v.prefs.homeMode) {
            0 -> t("Home uses only the app's own recommendations.")
            2 -> t("Home shows what YouTube recommends for your account; when those run out, the app's own come after.")
            else -> t("Mix alternates the app's suggestions with the ones YouTube makes for your account, without repeating a video.")
        })
    }
}

/** no topo do Início: a sessão do Google acabou (o app segue sem a conta) */
@Composable
fun AccountExpiredBanner(app: AppState) {
    val v by app.account.view.collectAsState()
    if (!v.available || v.signedIn || !v.prefs.expired || v.prefs.expiredHidden) return
    val phone = LocalCompact.current
    val warn = Color(0xFFF5C451)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = if (phone) 12.dp else 0.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp))
            .background(warn.copy(alpha = 0.12f)).border(1.dp, warn.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Sym.Info.outline, null, Modifier.size(20.dp), tint = warn)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(t("Google ended your account's session. The app keeps working without it."), fontSize = 14.sp, lineHeight = 20.sp)
            Row(Modifier.padding(top = 8.dp)) {
                Button(onClick = {
                    app.account.signIn { err -> if (err.isNotEmpty()) app.toast(err) else { app.toast(t("Account connected")); HomeCtl.changed() } }
                }, colors = ButtonDefaults.buttonColors(containerColor = warn, contentColor = Color(0xFF1A1400))) { Text(t("Sign in again"), fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { app.account.updatePrefs { it.copy(expiredHidden = true) } }) { Text(t("Not now")) }
            }
        }
    }
}
