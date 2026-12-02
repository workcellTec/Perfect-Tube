package app.tubehaus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
    return Color.hsl(hueOf(c), sat.coerceIn(0.55f, 0.9f), if (darkPage) 0.62f else 0.38f)
}

/** a colour's hue, 0 to 360 (0 for a grey) */
internal fun hueOf(c: Color): Float {
    val max = maxOf(c.red, c.green, c.blue)
    val min = minOf(c.red, c.green, c.blue)
    val d = max - min
    return when {
        d == 0f -> 0f
        max == c.red -> 60f * ((c.green - c.blue) / d).mod(6f)
        max == c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }.coerceIn(0f, 359.9f)
}

/**
 * The page's colours in shades of the channel's [seed] hue, as Perfect Music takes its palette from the cover:
 * the background, the bars and cards, the menus, the soft fills and the grey text all lean to it, dark on a
 * dark page and light on a light one, so the text keeps its contrast. [k] fades it in and out (0: as it was).
 */
internal fun ColorScheme.tonedBy(seed: Color, k: Float): ColorScheme {
    if (k <= 0f) return this
    val hue = hueOf(seed)
    fun t(s: Float, l: Float) = Color.hsl(hue, s, l)
    fun Color.toward(o: Color) = lerp(this, o, k.coerceAtMost(1f))
    return if (background.luminance() < 0.5f) copy(
        background = background.toward(t(0.30f, 0.055f)),
        surface = surface.toward(t(0.30f, 0.055f)),
        surfaceContainerLowest = surfaceContainerLowest.toward(t(0.28f, 0.04f)),
        surfaceContainerLow = surfaceContainerLow.toward(t(0.26f, 0.08f)),
        surfaceContainer = surfaceContainer.toward(t(0.26f, 0.10f)),
        surfaceContainerHigh = surfaceContainerHigh.toward(t(0.26f, 0.14f)),
        surfaceContainerHighest = surfaceContainerHighest.toward(t(0.26f, 0.18f)),
        surfaceVariant = surfaceVariant.toward(t(0.26f, 0.17f)),
        secondaryContainer = secondaryContainer.toward(t(0.40f, 0.24f)),
        onSecondaryContainer = onSecondaryContainer.toward(t(0.85f, 0.88f)),
        onSurfaceVariant = onSurfaceVariant.toward(t(0.20f, 0.74f)),
        outlineVariant = outlineVariant.toward(t(0.22f, 0.22f)),
    ) else copy(
        background = background.toward(t(0.45f, 0.975f)),
        surface = surface.toward(t(0.45f, 0.975f)),
        surfaceContainerLowest = surfaceContainerLowest.toward(t(0.45f, 0.99f)),
        surfaceContainerLow = surfaceContainerLow.toward(t(0.40f, 0.95f)),
        surfaceContainer = surfaceContainer.toward(t(0.40f, 0.93f)),
        surfaceContainerHigh = surfaceContainerHigh.toward(t(0.38f, 0.91f)),
        surfaceContainerHighest = surfaceContainerHighest.toward(t(0.36f, 0.88f)),
        surfaceVariant = surfaceVariant.toward(t(0.36f, 0.89f)),
        secondaryContainer = secondaryContainer.toward(t(0.60f, 0.86f)),
        onSecondaryContainer = onSecondaryContainer.toward(t(0.60f, 0.16f)),
        onSurfaceVariant = onSurfaceVariant.toward(t(0.18f, 0.34f)),
        outlineVariant = outlineVariant.toward(t(0.25f, 0.80f)),
    )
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
 * buttons (Subscribe), and in its shades the background, bars, cards and menus (Perfect Tube), faded in
 * and out as the page comes and goes.
 */
@Composable
fun PageTint(app: AppState, content: @Composable () -> Unit) {
    val want = app.pageAccent
    val base = accent
    val shown by animateColorAsState(want ?: base, tween(Motion.LONG), label = "pageAccent")
    // how far the channel's shades have come in: 1 on its page, back to 0 as it goes
    val deep by animateFloatAsState(if (want != null) 1f else 0f, tween(Motion.LONG), label = "pageShades")
    // the last channel colour, so its shades fade out in that colour (not in the red coming back)
    val last = remember { mutableStateOf<Color?>(null) }
    val seed = want ?: last.value
    SideEffect { if (want != null) last.value = want }
    val tinted = want != null || shown != base || deep > 0f
    val scheme = MaterialTheme.colorScheme
    val toned = seed?.let { scheme.tonedBy(it, deep) } ?: scheme
    // Android: the strip under the status bar is outside the app; it takes the page's background too
    SideEffect { app.pageBg = if (tinted && deep > 0f) toned.background else null }
    // the same tree with or without a colour, so nothing under it starts over when a channel opens or closes
    MaterialTheme(
        colorScheme = if (tinted) toned.copy(primary = shown, onPrimary = onAccent(shown)) else scheme,
        typography = MaterialTheme.typography, shapes = MaterialTheme.shapes,
    ) {
        CompositionLocalProvider(LocalAccent provides if (tinted) shown else null, content = content)
    }
}
