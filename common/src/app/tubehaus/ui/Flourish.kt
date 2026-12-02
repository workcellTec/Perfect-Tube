package app.tubehaus.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Perfect Tube: small flourishes chosen in round 5 of the design review.

private const val SPARKS = 14
private val SPARK_REACH = 26.dp
private val SPARK_R = 2.6.dp
private val SPARK_DEEP = Color(0xFFFF2D46)
private val SPARK_LIGHT = Color(0xFFFFD0D6)

/**
 * Liking: red sparks fly out from the button and fade ("confete"), when [on] turns true (not when it shows
 * already liked). [x] where across the button they start (its middle when null); drawn past its edges.
 */
@Composable
fun Modifier.likeBurst(on: Boolean, x: Dp? = null): Modifier {
    val t = remember { Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !was) { t.snapTo(0f); t.animateTo(1f, tween(620, easing = CubicBezierEasing(0.1f, 0.8f, 0.3f, 1f))) }
        was = on
    }
    return this.drawWithContent {
        drawContent()
        val p = t.value
        if (p >= 1f) return@drawWithContent
        val c = Offset(x?.toPx() ?: (size.width / 2f), size.height / 2f)
        val reach = SPARK_REACH.toPx()
        val r = SPARK_R.toPx() * (1f - 0.4f * p)
        for (i in 0 until SPARKS) {
            val a = i * (2 * PI / SPARKS) + 0.2
            val d = reach * (0.35f + 0.65f * p)
            drawCircle(if (i % 2 == 0) SPARK_DEEP else SPARK_LIGHT, r, Offset(c.x + (cos(a) * d).toFloat(), c.y + (sin(a) * d).toFloat()), alpha = 1f - p)
        }
    }
}
