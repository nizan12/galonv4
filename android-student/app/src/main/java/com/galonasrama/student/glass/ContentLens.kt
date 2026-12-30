package com.galonasrama.student.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A lens for what lies on glass that is changing shape: words and icons swell in the middle of their
 * body and bend at its rim, as under the droplet of the tab bar. The glass itself is left alone.
 *
 * Use [effect] as the render effect of a layer holding the contents only.
 */
internal class ContentLens {
    private val shader: Any? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(CONTENT_LENS_AGSL) else null

    /**
     * [bodies] are rounded boxes with their corner radius, in the pixels of the layer. [lift] is 0 at
     * rest, where there is no effect, and 1 at the strongest. Android 13+ only.
     */
    fun effect(
        density: Density,
        bodies: List<Pair<Rect, Float>>,
        lift: Float,
        /** How far in from the rim the bend reaches, and how hard it bends. */
        deep: Dp = 22.dp,
        strength: Float = 1f,
        /** How much the middle swells. Words that are to be read should not: set 0. */
        swell: Float = 0.2f
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || lift < 0.02f || bodies.isEmpty()) return null
        val runtime = shader as RuntimeShader
        val rects = FloatArray(MaxGlassShapes * 4)
        val radii = FloatArray(MaxGlassShapes)
        bodies.take(MaxGlassShapes).forEachIndexed { i, (rect, radius) ->
            rects[i * 4] = rect.center.x
            rects[i * 4 + 1] = rect.center.y
            rects[i * 4 + 2] = rect.width / 2f
            rects[i * 4 + 3] = rect.height / 2f
            radii[i] = minOf(radius, rect.minDimension / 2f)
        }
        runtime.setFloatUniform("uRect", rects)
        runtime.setFloatUniform("uRadius", radii)
        runtime.setFloatUniform("uDeep", with(density) { deep.toPx() })
        runtime.setFloatUniform("uStrength", strength)
        runtime.setFloatUniform("uLift", lift.coerceAtMost(1f))
        runtime.setFloatUniform("uSwell", swell)
        // Uniforms are copied here, so the effect is made anew for every change.
        return RenderEffect.createRuntimeShaderEffect(runtime, "content")
    }
}

@Composable
internal fun rememberContentLens(): ContentLens = remember { ContentLens() }

private const val CONTENT_LENS_AGSL = """
uniform shader content;
uniform float4 uRect[4];
uniform float uRadius[4];
uniform float uDeep;
uniform float uStrength;
uniform float uLift;
uniform float uSwell;

float roundBox(float2 p, float4 r, float radius) {
    float2 q = abs(p - r.xy) - r.zw + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

half4 main(float2 xy) {
    float d = 100000.0;
    float4 body = float4(0.0);
    float radius = 0.0;
    for (int i = 0; i < 4; i++) {
        if (uRect[i].z > 0.5) {
            float own = roundBox(xy, uRect[i], uRadius[i]);
            if (own < d) { d = own; body = uRect[i]; radius = uRadius[i]; }
        }
    }
    // Nothing lies off the glass. Handing the input on instead smears its edge pixels across the screen.
    if (d >= 1.0) return half4(0.0);

    float small = min(body.z, body.w);
    float bevel = min(uDeep, small * 0.8);
    float edge = 1.0 - clamp(-d / bevel, 0.0, 1.0);
    // Magnified about the spine of the body, so a long bar does not push its ends apart.
    float2 spine = body.xy + clamp(xy - body.xy, small - body.zw, body.zw - small);
    float zoom = 1.0 + uSwell * uLift * (1.0 - edge * edge);
    float2 at = spine + (xy - spine) / zoom;

    float2 e = float2(1.5, 0.0);
    float2 g = float2(
        roundBox(xy + e.xy, body, radius) - roundBox(xy - e.xy, body, radius),
        roundBox(xy + e.yx, body, radius) - roundBox(xy - e.yx, body, radius));
    float2 n = g / max(length(g), 0.0001);
    float2 bend = -n * edge * edge * bevel * 0.42 * uStrength * uLift;

    // No colour split here: on words and filled buttons it reads as a yellow or rainbow fringe.
    return content.eval(at + bend);
}
"""
