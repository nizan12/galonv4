package com.galonasrama.student.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Apple's "scroll edge effect": what passes under a bar is blurred most at the screen edge and
 * sharpens to nothing further in, under a thin tint, so there is no line where the bar begins.
 * [fromTop] false puts the strong end at the bottom. Below Android 13 only the tint fade is drawn.
 */
@Composable
fun ProgressiveBlurEdge(
    backdrop: GlassBackdrop,
    tint: Color,
    modifier: Modifier = Modifier,
    radius: Dp = 6.dp * frostAmount(),
    fromTop: Boolean = true
) {
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val colors = listOf(
        tint.copy(alpha = if (blur) 0.88f else 0.98f),
        tint.copy(alpha = if (blur) 0.58f else 0.85f),
        Color.Transparent
    )
    Box(
        modifier
            .then(if (blur) Modifier.progressiveBlur(backdrop, radius, fromTop) else Modifier)
            .background(Brush.verticalGradient(if (fromTop) colors else colors.reversed()))
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.progressiveBlur(backdrop: GlassBackdrop, radius: Dp, fromTop: Boolean): Modifier {
    val layer = rememberGraphicsLayer()
    var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var position by remember { mutableStateOf(Offset.Zero) }
    // Two passes, across then down, cost far less than one two-dimensional kernel.
    val across = remember { RuntimeShader(PROGRESSIVE_BLUR_AGSL) }
    val down = remember { RuntimeShader(PROGRESSIVE_BLUR_AGSL) }
    return this
        .onGloballyPositioned { own = it; position = it.positionInWindow() }
        .drawWithCache {
            listOf(across to Offset(1f, 0f), down to Offset(0f, 1f)).forEach { (shader, axis) ->
                shader.setFloatUniform("uSize", size.width, size.height)
                shader.setFloatUniform("uAxis", axis.x, axis.y)
                shader.setFloatUniform("uRadius", radius.toPx())
                shader.setFloatUniform("uFromTop", if (fromTop) 1f else 0f)
            }
            layer.renderEffect = RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(down, "content"),
                RenderEffect.createRuntimeShaderEffect(across, "content")
            ).asComposeRenderEffect()
            val area = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
            onDrawBehind {
                if (area.width == 0 || area.height == 0) return@onDrawBehind
                val shift = backdrop.offsetFrom(own, position)
                layer.record(size = area) {
                    translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
                }
                drawLayer(layer)
            }
        }
}

private const val PROGRESSIVE_BLUR_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float2 uAxis;
uniform float uRadius;
uniform float uFromTop;

half4 main(float2 xy) {
    // Outside the box the recorded page would be smeared onwards.
    if (xy.x < 0.0 || xy.y < 0.0 || xy.x > uSize.x || xy.y > uSize.y) return half4(0.0);
    float y = uFromTop > 0.5 ? xy.y : uSize.y - xy.y;
    float radius = uRadius * (1.0 - smoothstep(0.35 * uSize.y, uSize.y, y));
    if (radius < 0.5) return content.eval(xy);
    half4 sum = half4(0.0);
    float total = 0.0;
    for (int i = -8; i <= 8; i++) {
        float at = float(i) / 8.0;
        float weight = exp(-4.0 * at * at);
        sum += content.eval(clamp(xy + uAxis * at * radius, float2(0.5), uSize - 0.5)) * weight;
        total += weight;
    }
    return sum / total;
}
"""
