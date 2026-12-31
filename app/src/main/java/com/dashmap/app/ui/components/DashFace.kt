package com.dashmap.app.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** "Remove animations" is on in Android: states change at once and nothing loops. */
fun motionOff(): Boolean = !ValueAnimator.areAnimatorsEnabled()

private const val START = 135f
private const val FULL = 270f
private const val PULSE_MS = 2800
private const val WAVES = 3
private const val DRAW_MS = 650
private const val DIM = 0.25f

/**
 * The bike's round dash in small, the arrow of the app's icon at its centre. The arrow never moves: while [busy] waves go out from it, and when the map is [on]
 * the streets light up, the route draws itself from the arrow and the ring closes.
 */
@Composable
fun DashFace(ink: MapInk, lit: Color, quiet: Color, busy: Boolean, on: Boolean, bad: Boolean, modifier: Modifier = Modifier) {
    val still = motionOff()
    val shown by animateFloatAsState(if (on) 1f else 0f, tween(if (still) 0 else DRAW_MS, easing = FastOutSlowInEasing), label = "map")
    // Only while connecting: nothing moves, and nothing is drawn again, in the other states.
    val wave = if (busy && !still) {
        rememberInfiniteTransition(label = "scan").animateFloat(0f, 1f, infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing), RepeatMode.Restart), label = "wave")
    } else {
        null
    }
    Canvas(modifier.fillMaxSize().padding(12.dp).clip(CircleShape)) {
        drawRect(ink.ground.copy(alpha = DIM + (1f - DIM) * shown))
        streets(ink.street.copy(alpha = ink.street.alpha * (DIM + (1f - DIM) * shown)))
        if (shown > 0f) route(ahead(shown), ink.route, 1f)
        if (busy) waves(wave?.value, lit)
        ring(shown, busy, bad, lit, quiet)
        arrow(if (on || busy) ink.route else if (bad) lit else quiet, ink.ground)
    }
}

/** The first [part] of the way from the arrow to the edge. */
private fun DrawScope.ahead(part: Float): Path {
    val w = size.width
    val whole = Path().apply {
        moveTo(w * 0.5f, w * 0.5f)
        cubicTo(w * 0.5f, w * 0.30f, w * 0.72f, w * 0.38f, w * 0.72f, w * 0.20f)
        lineTo(w * 0.72f, 0f)
    }
    val measure = PathMeasure().apply { setPath(whole, false) }
    return Path().also { measure.getSegment(0f, measure.length * part, it, true) }
}

private fun DrawScope.waves(at: Float?, color: Color) {
    val far = size.minDimension / 2
    repeat(WAVES) { n ->
        // Standing still, three rings say the same as the moving ones.
        val t = LinearOutSlowInEasing.transform(((at ?: 0f) + (n + if (at == null) 0.5f else 0f) / WAVES) % 1f)
        drawCircle(color.copy(alpha = 0.55f * (1f - t)), far * (0.22f + 0.70f * t), style = Stroke(2.5.dp.toPx()))
    }
}

private fun DrawScope.ring(shown: Float, busy: Boolean, bad: Boolean, lit: Color, quiet: Color) {
    val wide = 6.dp.toPx()
    val inset = 12.dp.toPx()
    val box = Size(size.width - inset * 2, size.height - inset * 2)
    val stroke = Stroke(wide, cap = StrokeCap.Round)
    if (!busy) drawArc(quiet.copy(alpha = 0.25f), START, FULL, false, Offset(inset, inset), box, style = stroke)
    val sweep = if (bad) FULL else FULL * shown
    if (sweep > 0f && !busy) drawArc(lit, START, sweep, false, Offset(inset, inset), box, style = stroke)
}

private fun DrawScope.arrow(color: Color, edge: Color) {
    val u = size.minDimension / 100f
    fun x(v: Float) = size.width / 2 + v * u
    fun y(v: Float) = size.height / 2 + v * u
    val shape = Path().apply {
        moveTo(x(0f), y(-13f))
        lineTo(x(10f), y(12f))
        lineTo(x(0f), y(7.5f))
        lineTo(x(-10f), y(12f))
        close()
    }
    drawPath(shape, edge, style = Stroke(7f * u, join = StrokeJoin.Round))
    drawPath(shape, color, style = Stroke(3f * u, join = StrokeJoin.Round))
    drawPath(shape, color, style = Fill)
}
