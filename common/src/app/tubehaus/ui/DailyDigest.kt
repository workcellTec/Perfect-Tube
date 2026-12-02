package app.tubehaus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tubehaus.engine.Sys
import app.tubehaus.engine.Video
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

// Perfect Tube: "Resumo do dia". At the top of Home, the new videos (the last day and a half, not watched,
// no Shorts) of the favourite channels (a heart on their page), as round pictures you open like stories.
// With no favourites picked yet, the subscribed channels you watch most stand in for them.

/** how far back "new" goes: since yesterday evening, roughly */
private const val DIGEST_SECONDS = 36 * 3600L

/** the videos already opened in the digest this time the app is open: their channel's ring goes grey */
private val digestSeen = mutableStateListOf<String>()

/** the favourites (subscribed or not), or the five subscribed channels with the highest learned affinity while none is picked */
private fun digestChannels(app: AppState): Pair<List<String>, Boolean> {
    val subs = app.store.lib.value.subs
    val picked = app.store.settings.value.favChannels
    if (picked.isNotEmpty()) return picked to true
    val taste = app.store.taste.value.ch
    return subs.keys.filter { (taste[it] ?: 0.0) > 0.0 }.sortedByDescending { taste[it] ?: 0.0 }.take(5) to false
}

@Composable
fun DailyDigest(app: AppState) {
    val set by app.store.settings.state.collectAsState()
    val lib by app.store.lib.state.collectAsState()
    if (!set.dailyDigest || set.subsFeedOff || lib.subs.isEmpty()) return
    val (chans, picked) = remember(set.favChannels, lib.subs.keys) { digestChannels(app) }
    if (chans.isEmpty()) return
    var videos by remember(chans) { mutableStateOf<List<Video>>(emptyList()) }
    LaunchedEffect(chans) {
        videos = coroutineScope { chans.map { cid -> async { app.feed.channel(cid) } }.awaitAll() }.flatten()
    }
    val watched = remember(lib.hist) { lib.hist.mapTo(HashSet()) { it.id } }
    val since = Sys.nowMs() / 1000 - DIGEST_SECONDS
    val items = remember(videos, watched) {
        videos.filter { it.publishedAt >= since && !it.short && it.id !in watched }
            .map { v -> if (v.avatar.isEmpty()) v.copy(avatar = lib.subs[v.channelId]?.thumb ?: "") else v }
            .sortedByDescending { it.publishedAt }.take(30)
    }
    if (items.isEmpty()) return
    // one bubble per channel, the newest upload first
    val byChannel = items.groupBy { it.channelId }
    var open by remember { mutableStateOf<Int?>(null) }
    val c = MaterialTheme.colorScheme
    // with no favourites picked yet: how to pick them is said once, in a small message, not on the row every time
    LaunchedEffect(picked) {
        if (!picked && !set.digestTipShown) {
            app.toast(tr("From the channels you watch most. Tap the heart on a channel's page to pick your favourites."))
            app.store.settings.update { it.copy(digestTipShown = true) }
        }
    }
    // no card: the title with the count and "Watch all" on one line, the channels' rings under it, a line below
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Today's digest"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(tr(if (picked) "{n} new videos from {c} favourite channels" else "{n} new videos from the channels you watch most")
                    .replace("{n}", "${items.size}").replace("{c}", "${byChannel.size}"),
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = { app.watch(items.first(), items) }, modifier = Modifier.padding(start = 10.dp).height(40.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent(accent)),
            ) {
                Icon(Sym.PlayArrow.fill, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("Watch all"), fontWeight = FontWeight.Bold)
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(byChannel.entries.toList(), key = { it.key }) { (cid, list) ->
                val left = list.count { it.id !in digestSeen }
                Column(
                    Modifier.width(74.dp).clip(RoundedCornerShape(12.dp)).clickable { open = items.indexOf(list.first()) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // red while something is still unseen, grey once all of it was opened
                    Box(Modifier.size(70.dp).border(3.dp, if (left > 0) accent else c.outline, CircleShape).padding(5.dp)) {
                        Avatar(list.first().avatar, 60)
                    }
                    Text(list.first().author.ifEmpty { lib.subs[cid]?.name ?: "" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    Text(when (left) { 0 -> tr("seen"); 1 -> tr("1 new"); else -> tr("{n} new").replace("{n}", "$left") },
                        style = MaterialTheme.typography.labelSmall, color = if (left > 0) accent.copy(alpha = 0.85f) else c.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 14.dp), color = c.outlineVariant.copy(alpha = 0.5f))
    }
    open?.let { start -> DigestStories(app, items, start) { open = null } }
}

/**
 * The digest's videos one after another, as stories: a bar per video on top, six seconds each (a tap on the
 * right goes on, on the left goes back), the picture big, and "Watch now" or "Watch later".
 */
@Composable
private fun DigestStories(app: AppState, items: List<Video>, start: Int, onClose: () -> Unit) {
    var i by remember { mutableStateOf(start.coerceIn(0, items.lastIndex)) }
    val lib by app.store.lib.state.collectAsState()
    val progress = remember { Animatable(0f) }
    val v = items[i]
    LaunchedEffect(v.id) { if (v.id !in digestSeen) digestSeen.add(v.id) }
    LaunchedEffect(i) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(6000, easing = LinearEasing))
        if (i < items.lastIndex) i++ else onClose()
    }
    val none = remember { MutableInteractionSource() }
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Black, contentColor = Color.White, dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items.indices.forEach { k ->
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                        val f = when { k < i -> 1f; k == i -> progress.value; else -> 0f }
                        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(v.avatar, 36, Modifier.clickable { onClose(); app.go(Screen.Channel(v.channelId, v.author)) })
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(v.author, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOf(if (v.publishedAt > 0) ago(v.publishedAt) else v.publishedText, tr("{a} of {b}").replace("{a}", "${i + 1}").replace("{b}", "${items.size}"))
                        .filter { it.isNotEmpty() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                }
                IconButton(onClick = onClose) { Icon(Sym.Close.fill, tr("Close"), tint = Color.White) }
            }
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                Column {
                    Img(v.thumbHigh.takeIf { !app.store.settings.value.hideThumbs } ?: "", Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)))
                    Text(v.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 14.dp))
                }
                // a tap on the left third goes back, anywhere else goes on, as stories do
                Row(Modifier.matchParentSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight().clickable(none, null) { if (i > 0) i-- })
                    Box(Modifier.weight(2f).fillMaxHeight().clickable(none, null) { if (i < items.lastIndex) i++ else onClose() })
                }
            }
            val saved = lib.wl.any { it.id == v.id }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onClose(); app.watch(v, items.drop(i)) }, modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent(accent)),
                ) {
                    Icon(Sym.PlayArrow.fill, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Watch now"), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { app.store.setInList("wl", v, !saved) }, modifier = Modifier.height(50.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                    Icon(if (saved) Sym.WatchLater.fill else Sym.WatchLater.outline, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (saved) tr("Saved") else tr("Watch later"))
                }
            }
        }
    }
}

/** On a channel's page: a heart that makes it a favourite, whose new videos open Home in "Today's digest". */
@Composable
fun FavoriteButton(app: AppState, cid: String) {
    if (cid.isEmpty()) return
    val on = cid in app.store.settings.state.collectAsState().value.favChannels
    val toggle = {
        app.store.settings.update { s -> s.copy(favChannels = if (on) s.favChannels - cid else s.favChannels + cid) }
        app.toast(tr(if (on) "Removed from favourites" else "Its new videos will open Home, in Today's digest"))
    }
    val content: @Composable () -> Unit = {
        Icon(if (on) Sym.Favorite.fill else Sym.Favorite.outline, null, Modifier.size(18.dp), tint = if (on) accent else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(tr("Favourite"))
    }
    if (on) FilledTonalButton(onClick = toggle, contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.height(36.dp)) { content() }
    else OutlinedButton(onClick = toggle, contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.height(36.dp)) { content() }
}
