package com.dashmap.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The picture behind the glass, recorded once a frame it changes; each piece of glass bends its own part of it. */
val LocalBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }

/** Records what this draws as the picture behind the glass. */
fun Modifier.backdrop(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * A piece of glass with round corners: the backdrop blurred a little and bent at the rim, a [tint] that keeps the words readable, and light on
 * the edge. Android 13 and newer bend, 12 only blurs, older ones show the tint, made stronger. Never one glass on another.
 */
@Composable
fun Modifier.glass(radius: Dp, tint: Color, rim: Color = Color.White, blur: Float = BLUR): Modifier {
    val behind = LocalBackdrop.current
    val pane = rememberGraphicsLayer()
    var at by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(radius)
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val lens = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Lens(blur) else null }
    val fill = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) tint else tint.copy(alpha = OLD_ALPHA)
    return this
        .onGloballyPositioned { at = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            if (behind != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pane.renderEffect = when {
                    lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> lens.effect(size, radiusPx, density)
                    else -> RenderEffect.createBlurEffect(blur * density, blur * density, Shader.TileMode.CLAMP)
                }.asComposeRenderEffect()
                pane.record { translate(-at.x, -at.y) { drawLayer(behind) } }
                drawLayer(pane)
            }
            drawRect(fill)
            drawRect(Brush.verticalGradient(listOf(rim.copy(alpha = SHEEN), Color.Transparent), endY = size.height / 2))
        }
        .border(1.dp, Brush.linearGradient(listOf(rim.copy(alpha = RIM), rim.copy(alpha = RIM_LOW), rim.copy(alpha = RIM_BACK))), shape)
}

private const val BLUR = 10f
private const val OLD_ALPHA = 0.92f
private const val SHEEN = 0.10f
private const val RIM = 0.55f
private const val RIM_LOW = 0.06f
private const val RIM_BACK = 0.28f

/** The bend of the rim, on the graphics chip. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class Lens(private val soft: Float) {
    private val shader = RuntimeShader(BEND)
    private var size = Size.Unspecified
    private var made: RenderEffect? = null

    fun effect(now: Size, radius: Float, density: Float): RenderEffect {
        made?.takeIf { size == now }?.let { return it }
        size = now
        shader.setFloatUniform("size", now.width, now.height)
        shader.setFloatUniform("radius", minOf(radius, now.minDimension / 2))
        shader.setFloatUniform("depth", DEPTH * density)
        val blur = RenderEffect.createBlurEffect(soft * density, soft * density, Shader.TileMode.CLAMP)
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), blur).also { made = it }
    }

    private companion object {
        const val DEPTH = 22f

        const val BEND = """
            uniform shader content;
            uniform float2 size;
            uniform float radius;
            uniform float depth;

            float edge(float2 p) {
                float2 q = abs(p) - size * 0.5 + radius;
                return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
            }

            half4 main(float2 xy) {
                float2 p = xy - size * 0.5;
                float d = edge(p);
                float t = clamp(1.0 + d / depth, 0.0, 1.0);
                float2 n = float2(edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)), edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));
                n = n / max(length(n), 0.001);
                float2 bend = -n * (1.0 - sqrt(max(1.0 - t * t, 0.0))) * depth * 1.8;
                half4 c = content.eval(xy + bend);
                c.r = content.eval(xy + bend * 1.12).r;
                c.b = content.eval(xy + bend * 0.88).b;
                float light = pow(t, 5.0) * max(dot(n, normalize(float2(-0.6, -0.8))), 0.0) * 0.35;
                return half4(c.rgb + half3(light), 1.0);
            }
        """
    }
}
