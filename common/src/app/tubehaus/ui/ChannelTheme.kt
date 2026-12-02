package app.tubehaus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity

// Perfect Tube: "Tema por canal". A channel's page (and the bars around it) takes the colour of its banner
// while it is the page in front; leaving it brings the red back. Settings → Appearance turns it off.

/** banner address → its colour (null: a grey or black-and-white banner, which keeps the red) */
private val bannerCache = mutableMapOf<String, Color?>()

/**
 * The banner's most vivid colour: drawn tiny, its pixels sorted into twelve hue slices weighted by how
 * vivid they are, the heaviest slice averaged. Averaging everything would turn a blue-and-orange banner brown.
 * null while it loads, and for a banner with too little colour.
 */
@Composable
fun rememberBannerAccent(url: String?): Color? {
    val u = url.orEmpty()
    var known by remember(u) { mutableStateOf(u in bannerCache) }
    var got by remember(u) { mutableStateOf(bannerCache[u]) }
    if (u.isNotEmpty() && !known) {
        val ctx = coil3.compose.LocalPlatformContext.current
        val plat = LocalPlatform.current
        val req = remember(u) { coil3.request.ImageRequest.Builder(ctx).let { plat.readableImage(it) }.data(u).size(48, 8).memoryCacheKey("$u#accent").build() }
        val painter = coil3.compose.rememberAsyncImagePainter(req)
        val ps by painter.state.collectAsState()
        val density = LocalDensity.current
        LaunchedEffect(ps) {
            val p = (ps as? coil3.compose.AsyncImagePainter.State.Success)?.painter ?: return@LaunchedEffect
            val w = 32
            val h = 8
            val bmp = androidx.compose.ui.graphics.ImageBitmap(w, h)
            val px = IntArray(w * h)
            // a picture that cannot be read keeps the red, never takes the app down
            val c = try {
                androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(density, androidx.compose.ui.unit.LayoutDirection.Ltr,
                    androidx.compose.ui.graphics.Canvas(bmp), androidx.compose.ui.geometry.Size(w.toFloat(), h.toFloat())) { with(p) { draw(size) } }
                bmp.readPixels(px)
                vividOf(px)
            } catch (e: Throwable) { null }
            bannerCache[u] = c
            got = c
            known = true
        }
    }
    return got
}

/** the heaviest of twelve hue slices (vivid, not dark pixels count most), or null when under 3% of the picture has colour */
internal fun vividOf(px: IntArray): Color? {
    val weight = DoubleArray(12)
    val rs = DoubleArray(12); val gs = DoubleArray(12); val bs = DoubleArray(12)
    for (x in px) {
        val r = (x shr 16 and 255) / 255.0; val g = (x shr 8 and 255) / 255.0; val b = (x and 255) / 255.0
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
        val sat = if (mx > 0) (mx - mn) / mx else 0.0
        if (sat < 0.25 || mx < 0.18) continue
        val d = mx - mn
        val hue = when (mx) {
            r -> 60 * (((g - b) / d) % 6 + 6) % 360
            g -> 60 * ((b - r) / d + 2)
            else -> 60 * ((r - g) / d + 4)
        }
        val slice = (hue / 30).toInt().coerceIn(0, 11)
        val k = sat * sat * mx
        weight[slice] += k; rs[slice] += r * k; gs[slice] += g * k; bs[slice] += b * k
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: return null
    if (weight[best] < px.size * 0.03) return null
    val k = weight[best]
    return Color((rs[best] / k).toFloat(), (gs[best] / k).toFloat(), (bs[best] / k).toFloat())
}

/**
 * The banner colour made into an accent the page can use: its hue, vivid, light on a dark page and
 * deep on a light one, so text and switches in it stay readable on either.
 */
internal fun accentFrom(c: Color, darkPage: Boolean): Color {
    val max = maxOf(c.red, c.green, c.blue)
    val min = minOf(c.red, c.green, c.blue)
    val d = max - min
    val l = (max + min) / 2f
    val sat = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
    val hue = when {
        d == 0f -> 0f
        max == c.red -> 60f * ((c.green - c.blue) / d).mod(6f)
        max == c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }.coerceIn(0f, 359.9f)
    return Color.hsl(hue, sat.coerceIn(0.55f, 0.9f), if (darkPage) 0.62f else 0.38f)
}

/** text on the accent: black on a light one, white on a deep one */
internal fun onAccent(c: Color): Color = if (c.luminance() > 0.35f) Color.Black else Color.White

/**
 * Shown by a channel page: while this channel is the page in front, the app takes its banner's colour.
 * Another page in front (a video, a channel opened from it), or the page closing, gives the red back.
 */
@Composable
fun ChannelTint(app: AppState, id: String, banner: String?) {
    val on = app.store.settings.state.collectAsState().value.channelTheme
    val found = rememberBannerAccent(if (on) banner else null)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tint = found?.takeIf { on }?.let { accentFrom(it, dark) }
    val front = (app.current as? Screen.Channel)?.id == id
    DisposableEffect(tint, front) {
        if (front) app.pageAccent = tint
        onDispose { if (front && app.pageAccent == tint) app.pageAccent = null }
    }
}

/**
 * Around the whole app: the page's colour, if it has one, as the accent and as the colour of the main
 * buttons (Subscribe), faded in and out as the page comes and goes.
 */
@Composable
fun PageTint(app: AppState, content: @Composable () -> Unit) {
    val want = app.pageAccent
    val base = accent
    val shown by animateColorAsState(want ?: base, tween(Motion.LONG), label = "pageAccent")
    val tinted = want != null || shown != base
    val scheme = MaterialTheme.colorScheme
    // the same tree with or without a colour, so nothing under it starts over when a channel opens or closes
    MaterialTheme(
        colorScheme = if (tinted) scheme.copy(primary = shown, onPrimary = onAccent(shown)) else scheme,
        typography = MaterialTheme.typography, shapes = MaterialTheme.shapes,
    ) {
        CompositionLocalProvider(LocalAccent provides if (tinted) shown else null, content = content)
    }
}
