package app.tubehaus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

// Perfect Tube: "Vidro fosco". On a phone the bottom bar, the mini player, the top bar, the messages and the
// video's ⋮ menu show the page blurred behind them (Haze: Android 12 and newer blur; older ones get the same
// colour almost opaque instead). The page is the source (Shell: hazeSource) and, on a phone, glass or not, runs under the bars; a list that
// fills the page keeps its own room for them ([BarRoom]), any other page keeps the bars' room around it as before.
// Settings → Appearance turns it off.

/** how strongly the page behind is blurred (approved on the mockup: 34) */
val GLASS_BLUR: Dp = 34.dp

/** the page's blur, on a phone with Frosted glass on; null everywhere else (no glass: the old solid colours) */
val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * the open video page's blur, for the player's settings menu (a phone with Frosted glass on): the page under
 * the video is its source. The picture itself is drawn by Android apart and doesn't show in it
 */
val LocalPlayerHaze = staticCompositionLocalOf<HazeState?> { null }

/** the bars' room on a page that runs under them; null when the page doesn't */
val LocalBarRoom = staticCompositionLocalOf<BarRoom?> { null }

/**
 * The room the top bar and the bottom bars take over the page. A list that fills the whole page claims it
 * (adds it to its own padding, so its first and last rows can scroll clear of the bars while the rest passes
 * under them); while nothing claims it, Shell keeps that room around the page, as before the glass.
 */
class BarRoom {
    var top by mutableStateOf(0.dp)
    var bottom by mutableStateOf(0.dp)
    /** Perfect Tube: a page's own bar of glass over its list (the Search box), under the top one */
    var head by mutableStateOf(0.dp)
    /** the page's height in px, to tell whether a list fills it */
    var pageHeight by mutableIntStateOf(0)
    var claims by mutableIntStateOf(0)
    val claimed: Boolean get() = claims > 0
}

/** what a list as tall as the page does to run under the bars: [watch] goes on it, [top] and [bottom] into its padding */
class UnderBars(val top: Dp, val bottom: Dp, val watch: Modifier)

/**
 * For a page's main list: once it is as tall as the page it claims the bars' room ([BarRoom]) and adds it to
 * its own padding; any other list (one under a header, a short one) leaves it to the page, and gets 0.
 */
@Composable
fun rememberUnderBars(): UnderBars {
    val room = LocalBarRoom.current
    var h by remember { mutableIntStateOf(-1) }
    val fills = room != null && room.pageHeight > 0 && kotlin.math.abs(h - room.pageHeight) <= 1
    if (room != null && fills) DisposableEffect(room) { room.claims++; onDispose { room.claims-- } }
    val on = room != null && fills && room.claimed
    return UnderBars(
        top = if (on) room!!.top + room.head else 0.dp,
        bottom = if (on) room!!.bottom else 0.dp,
        watch = Modifier.onSizeChanged { h = it.height },
    )
}

/**
 * A see-through surface in [tint]: the page behind blurred, [alpha] of the colour over it. Without glass
 * (setting off, a tablet, a computer, a TV) it is the plain colour, as before.
 */
@Composable
fun Modifier.glass(tint: Color, alpha: Float = 0.58f, blur: Dp = GLASS_BLUR, haze: HazeState? = LocalHaze.current): Modifier {
    if (haze == null) return this.background(tint)
    val page = androidx.compose.material3.MaterialTheme.colorScheme.background
    return this.hazeEffect(
        haze,
        HazeStyle(
            backgroundColor = page,
            tint = HazeTint(tint.copy(alpha = alpha)),
            blurRadius = blur,
            noiseFactor = 0f,
            // Android 11 and older: no blur, the colour almost opaque so the text stays readable
            fallbackTint = HazeTint(tint.copy(alpha = 0.94f)),
        ),
    )
}

/** the thin light line along a glass bar's edge, which keeps it apart from the page passing under it */
@Composable
fun Modifier.glassEdge(top: Boolean): Modifier {
    if (LocalHaze.current == null) return this
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val line = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    return this.drawBehind {
        val y = if (top) 0f else size.height - 1f
        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
    }
}

/** how far the top bar's glass runs on below the bar, fading out, so it has no edge (round 4: "esfuma") */
val TOP_FADE: Dp = 28.dp

/**
 * Draws this piece [extra] taller than it takes, and dissolves its lower part into nothing: solid down to most of
 * its own height, then fading until the end of [extra]. For the top bar's glass, which so ends without a line
 */
fun Modifier.fadeBottom(extra: Dp): Modifier = this
    .layout { m, c ->
        val e = extra.roundToPx()
        val p = m.measure(if (c.hasBoundedHeight) c.copy(minHeight = c.minHeight + e, maxHeight = c.maxHeight + e) else c)
        layout(p.width, (p.height - e).coerceAtLeast(0)) { p.place(0, 0) }
    }
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = extra.toPx()
        if (size.height <= e) return@drawWithContent
        val solid = (size.height - e) * 0.72f / size.height
        drawRect(Brush.verticalGradient(0f to Color.Black, solid to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

/** the page [page] tells the Shell its leading video's picture, for the glow behind it (round 4: "capa") */
@Composable
fun LeadVideo(app: AppState, page: Screen, thumb: String?) = androidx.compose.runtime.SideEffect {
    if (!thumb.isNullOrEmpty() && app.featured != page to thumb) app.featured = page to thumb
}

/**
 * The colour a video's glass takes: [base] with a touch of the video's channel (its picture, else the video's
 * own), as the player's settings menu. Without the glass, [base] as it is
 */
@Composable
fun rememberVideoTint(v: app.tubehaus.engine.Video?, base: Color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer): Color {
    // both asked for every time, as in rememberPictureGlass
    val face = rememberBannerAccent(v?.avatar)
    val picture = rememberBannerAccent(v?.thumb)
    if ((LocalHaze.current ?: LocalPlayerHaze.current) == null) return base
    return androidx.compose.ui.graphics.lerp(base, face ?: picture ?: accent, 0.3f)
}

/**
 * Perfect Tube: the panels over a playing picture (full screen's controls, Shorts' buttons and channel), which
 * Android draws apart, so it can't be blurred: a see-through dark with a touch of the video's colour, a light rim
 * around ([pictureRim]). Frosted glass off: the plain dark shade
 */
@Composable
fun rememberPictureGlass(app: AppState, v: app.tubehaus.engine.Video?): Color {
    // both asked for every time, never one inside an expression: a composable called only some of the time from an
    // elvis left Compose's record of the page wrong, and the Shorts page, reused as it scrolls, crashed on it
    val face = rememberBannerAccent(v?.avatar)
    val picture = rememberBannerAccent(v?.thumb)
    if (!app.store.settings.value.glass) return Color(0x80000000)
    return androidx.compose.ui.graphics.lerp(Color(0xFF101014), face ?: picture ?: accent, 0.22f).copy(alpha = 0.6f)
}

/** the thin light rim of a panel over the picture */
val pictureRim = Color.White.copy(alpha = 0.14f)

/**
 * A sheet from the bottom in frosted glass: clear itself, the page (or, on the video page, the page under the
 * video) blurred behind its own panel in [tint], which carries the handle and runs down under the navigation
 * bar. Without the glass it is the plain sheet in [tint], as before.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismissRequest: () -> Unit,
    tint: Color = androidx.compose.material3.BottomSheetDefaults.ContainerColor,
    alpha: Float = 0.66f,
    skipPartiallyExpanded: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.material3.BottomSheetDefaults.ExpandedShape,
    contentColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
    handle: Boolean = true,
    haze: HazeState? = LocalHaze.current ?: LocalPlayerHaze.current,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val state = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)
    if (haze == null) androidx.compose.material3.ModalBottomSheet(onDismissRequest, sheetState = state, shape = shape,
        containerColor = tint, contentColor = contentColor,
        dragHandle = if (handle) ({ androidx.compose.material3.BottomSheetDefaults.DragHandle() }) else null, content = content)
    else androidx.compose.material3.ModalBottomSheet(
        onDismissRequest, sheetState = state, shape = shape,
        containerColor = Color.Transparent, contentColor = contentColor, dragHandle = null,
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
    ) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().glass(tint, alpha = alpha, blur = GLASS_BLUR * 1.4f, haze = haze).navigationBarsPadding()) {
            if (handle) androidx.compose.material3.BottomSheetDefaults.DragHandle(Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally))
            content()
        }
    }
}
