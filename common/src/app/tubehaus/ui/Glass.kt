package app.tubehaus.ui

import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
        top = if (on) room!!.top else 0.dp,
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
