package com.dashmap.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** The colours of the drawn map: night, or day for the sun. */
data class MapInk(val ground: Color, val low: Color, val street: Color, val water: Color, val park: Color, val route: Color)

/** A drawn street map with one route across it: still, so it costs nothing while it is looked at. */
@Composable
fun NightMap(ink: MapInk, modifier: Modifier = Modifier) = Canvas(modifier.fillMaxSize()) {
    drawRect(Brush.verticalGradient(listOf(ink.ground, ink.low)))
    val w = size.width
    val h = size.height
    glow(ink.water, Offset(w * 0.05f, h * 0.22f), w * 0.75f)
    glow(ink.park, Offset(w * 0.95f, h * 0.62f), w * 0.7f)
    streets(ink.street)
    // Behind the dial and behind the dock, where the glass bends it; off the screen beside the words.
    val route = Path().apply {
        moveTo(w * 0.04f, h * 1.02f)
        cubicTo(w * 0.10f, h * 0.84f, w * 0.80f, h * 0.90f, w * 1.10f, h * 0.70f)
        moveTo(w * 1.10f, h * 0.46f)
        cubicTo(w * 0.70f, h * 0.44f, w * 0.92f, h * 0.20f, w * 0.52f, h * 0.17f)
        cubicTo(w * 0.24f, h * 0.15f, w * 0.20f, h * 0.08f, w * 0.10f, -h * 0.02f)
    }
    route(route, ink.route, 1f)
}

/** A route: a line of light. */
internal fun DrawScope.route(path: Path, color: Color, strength: Float) {
    drawPath(path, color.copy(alpha = 0.14f * strength), style = Stroke(26.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, color.copy(alpha = 0.28f * strength), style = Stroke(13.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, color.copy(alpha = strength), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.glow(color: Color, at: Offset, radius: Float) =
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at, radius), radius, at)

internal fun DrawScope.streets(color: Color) = rotate(-24f) {
    val step = 54.dp.toPx()
    val far = size.height
    var n = 0
    var x = -far
    while (x < far * 2) {
        val wide = if (n % 4 == 0) 5.dp.toPx() else 1.5.dp.toPx()
        drawLine(color, Offset(x, -far), Offset(x, far * 2), wide)
        if (n % 3 != 1) drawLine(color, Offset(-far, x * 1.25f), Offset(far * 2, x * 1.25f), wide)
        x += step
        n++
    }
}
