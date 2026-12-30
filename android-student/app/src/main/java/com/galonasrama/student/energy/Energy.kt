package com.galonasrama.student.energy

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/*
 * "Energy": light that says a machine is listening, thinking or answering, and then gets out of the way.
 * The rules, from design.google/library/google-ai-era-visual-identity and .../gemini-ai-visual-design:
 * gradients have a sharp leading edge and a diffuse tail; colours shift hue as they brighten; surfaces
 * stay neutral. Colours and timings here were read off the launch film by eye; no tokens are published.
 */

/** Each colour with its brighter neighbour, so a blend never passes through mud. */
object EnergyColor {
    val Blue = Color(0xFF3186FF)
    val Cyan = Color(0xFF34D0F5)
    val Green = Color(0xFF0EBC5F)
    val Lime = Color(0xFF9BE04A)
    val Yellow = Color(0xFFFFC700)
    val Orange = Color(0xFFFF7A2A)
    val Red = Color(0xFFFC413D)
    val Pink = Color(0xFFF4609F)
    val Violet = Color(0xFF9B72F2)

    /** Once around the wheel; first and last match. */
    val Wheel = listOf(Blue, Cyan, Green, Lime, Yellow, Orange, Red, Pink, Violet, Blue)

    /** The wheel at [at], in turns. */
    fun at(at: Float): Color {
        val x = (at - kotlin.math.floor(at)) * (Wheel.size - 1)
        val i = x.toInt().coerceAtMost(Wheel.size - 2)
        return androidx.compose.ui.graphics.lerp(Wheel[i], Wheel[i + 1], x - i)
    }
}

private const val WHEEL = """
half3 wheel(float t) {
    float x = fract(t) * 5.0;
    half3 blue = half3(0.19, 0.53, 1.0);
    half3 green = half3(0.05, 0.74, 0.37);
    half3 yellow = half3(1.0, 0.78, 0.0);
    half3 red = half3(0.99, 0.25, 0.24);
    half3 violet = half3(0.72, 0.40, 0.90);
    if (x < 1.0) return mix(blue, green, smoothstep(0.0, 1.0, x));
    if (x < 2.0) return mix(green, yellow, smoothstep(0.0, 1.0, x - 1.0));
    if (x < 3.0) return mix(yellow, red, smoothstep(0.0, 1.0, x - 2.0));
    if (x < 4.0) return mix(red, violet, smoothstep(0.0, 1.0, x - 3.0));
    return mix(violet, blue, smoothstep(0.0, 1.0, x - 4.0));
}
float noise(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5; }
"""

/** Light rising from the bottom edge; its colours travel sideways. */
private const val AURORA = WHEEL + """
uniform float2 size;
uniform float shift;
uniform float power;
uniform float reach;
uniform float spread;
uniform float bowl;
half4 main(float2 p) {
    float x = p.x / size.x;
    float up = (size.y - p.y) / (size.y * max(reach, 0.01));
    up *= 1.0 + 0.22 * sin(x * 5.0 + shift * 9.0);
    up *= 1.0 - bowl * 0.45 * (x * 2.0 - 1.0) * (x * 2.0 - 1.0);
    float a = clamp(exp(-pow(max(up, 0.0), 1.35) * 2.6) * power, 0.0, 1.0);
    half3 c = wheel(x * spread + shift);
    a = clamp(a + noise(p) / 160.0 * step(0.004, a), 0.0, 1.0);
    return half4(c * a, a);
}
"""

/**
 * A stretch of light lying on the outline of a capsule, thinning to nothing at both ends. Places are
 * fractions of the way round, clockwise: 0 the left cap, 0.25 top, 0.5 the right cap, 0.75 bottom.
 */
private const val COMET = WHEEL + """
uniform float4 box;
uniform float at;
uniform float ahead;
uniform float behind;
uniform float hue;
uniform float power;
uniform float soft;
uniform float unit;
half4 main(float2 p) {
    float r = (box.w - box.y) * 0.5;
    float xl = box.x + r;
    float xr = box.z - r;
    float cy = box.y + r;
    float span = max(xr - xl, 0.0);
    float quarter = 1.5707963 * r;
    float total = 2.0 * span + 4.0 * quarter;
    float u; float d; bool inside;
    if (p.x < xl) {
        float2 v = p - float2(xl, cy);
        float a = atan(-v.y, -v.x);
        u = a >= 0.0 ? a * r : total + a * r;
        d = abs(length(v) - r); inside = length(v) < r;
    } else if (p.x > xr) {
        float2 v = p - float2(xr, cy);
        u = quarter + span + (atan(v.y, v.x) + 1.5707963) * r;
        d = abs(length(v) - r); inside = length(v) < r;
    } else {
        bool top = p.y < cy;
        u = top ? quarter + p.x - xl : 3.0 * quarter + span + xr - p.x;
        d = abs(p.y - (top ? box.y : box.w)); inside = p.y > box.y && p.y < box.w;
    }
    float delta = fract(u / total - at + 0.5) - 0.5;
    float side = delta > 0.0 ? delta / max(ahead, 0.001) : -delta / max(behind, 0.001);
    // Flat at the tips and at the crest, so neither end of the light shows an edge.
    float fade = smoothstep(0.0, 1.0, 1.0 - side);
    // A stretch that is short, just born or nearly gone, is faint all over: no bright stub is left.
    float body = smoothstep(0.0, 0.42, ahead + behind - 0.07);
    float w = unit * (0.8 + 3.4 * fade);
    float core = exp(-(d * d) / (w * w));
    float halo = exp(-d / (unit * soft * (4.0 + 12.0 * fade))) * (inside ? 0.7 : 0.72);
    // Gone before it reaches the edge of what it is drawn in.
    halo *= 1.0 - smoothstep(7.0 * unit * soft, 16.0 * unit * soft, d);
    float a = clamp((core + halo) * fade * power * body, 0.0, 1.0);
    half3 col = wheel(hue - delta * 1.4);
    col = mix(col, half3(1.0), core * fade * 0.28);
    a = clamp(a + noise(p) / 180.0 * step(0.004, a), 0.0, 1.0);
    return half4(col * a, a);
}
"""

/** Light pooled against the inside of a rounded shape, strongest where the lamp points. */
private const val RIM = WHEEL + """
uniform float2 size;
uniform float radius;
uniform float lamp;
uniform float hue;
uniform float spread;
uniform float power;
uniform float depth;
half4 main(float2 p) {
    float2 q = p - size * 0.5;
    float2 k = abs(q) - size * 0.5 + radius;
    float sd = length(max(k, 0.0)) + min(max(k.x, k.y), 0.0) - radius;
    if (sd > 0.5) return half4(0.0);
    // Not normalised: a unit direction jumps at the centre and draws a point there.
    float facing = clamp(dot(q / (size * 0.5), float2(cos(lamp), sin(lamp))) * 0.5 + 0.5, 0.0, 1.0);
    float weight = 0.18 + 0.82 * pow(facing, 3.0);
    // The nearer of two edges, blended: a hard minimum leaves creases along the diagonals.
    float2 edge = size * 0.5 - abs(q);
    float blend = depth * 1.4;
    float inward = -blend * log(exp(-edge.x / blend) + exp(-edge.y / blend));
    float glow = exp(-max(min(inward, -sd), 0.0) / (depth * (0.35 + weight)));
    float a = clamp(glow * weight * power * 1.25, 0.0, 1.0) * clamp(0.5 - sd, 0.0, 1.0);
    float turn = atan(q.y / size.y, q.x / size.x) / 6.2831853;
    // Less than the whole wheel is mirrored, so it has no seam where the angle wraps.
    half3 col = wheel(hue + (spread > 0.99 ? turn : abs(turn) * 2.0) * spread);
    col = mix(col, half3(1.0), pow(glow, 6.0) * facing * 0.4);
    return half4(col * a, a);
}
"""

/**
 * Light along the whole edge of the screen, all of it at once, as an assistant that has been called.
 * Its colours keep moving round and its thickness swells here and there.
 */
private const val HALO = WHEEL + """
uniform float2 size;
uniform float radius;
uniform float time;
uniform float power;
uniform float depth;
half4 main(float2 p) {
    float2 q = p - size * 0.5;
    float2 k = abs(q) - size * 0.5 + radius;
    float sd = length(max(k, 0.0)) + min(max(k.x, k.y), 0.0) - radius;
    float inside = max(-sd, 0.0);
    float turn = atan(q.y / size.y, q.x / size.x) / 6.2831853;
    float round = turn * 6.2831853;
    // Whole numbers of waves round the screen, so there is no seam where the angle wraps.
    float wave = 0.5 * sin(round * 3.0 + time * 2.1) + 0.5 * sin(round * 5.0 - time * 1.4);
    float reach = depth * (1.0 + 0.45 * wave);
    float bloom = exp(-inside / reach);
    float line = exp(-inside * inside / (reach * reach * 0.07));
    half3 col = wheel(turn + time * 0.14 + 0.07 * wave);
    col = mix(col, half3(1.0), line * 0.28);
    float a = clamp((bloom * 0.72 + line * 0.85) * power, 0.0, 1.0);
    a = clamp(a + noise(p) / 160.0 * step(0.004, a), 0.0, 1.0);
    return half4(col * a, a);
}
"""

private val Shaders = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** The shader programs, compiled once per place that draws them. */
class EnergyPaint internal constructor() {
    private val aurora = if (Shaders) Program(AURORA) else null
    private val comet = if (Shaders) Program(COMET) else null
    private val rim = if (Shaders) Program(RIM) else null
    private val halo = if (Shaders) Program(HALO) else null

    /** [radius] is the corner of the screen; [depth] how far in the light reaches. */
    fun DrawScope.halo(time: Float, power: Float, radius: Float, depth: Float) {
        if (power <= 0.001f) return
        val program = halo
        if (program != null && Build.VERSION.SDK_INT >= 33) {
            drawRect(program.brush {
                setFloatUniform("size", size.width, size.height)
                setFloatUniform("radius", radius)
                setFloatUniform("time", time)
                setFloatUniform("power", power)
                setFloatUniform("depth", depth)
            })
        } else {
            val wide = 3.dp.toPx()
            drawRoundRect(
                Brush.sweepGradient(EnergyColor.Wheel), Offset(wide / 2, wide / 2), Size(size.width - wide, size.height - wide),
                CornerRadius(radius), style = Stroke(wide), alpha = power.coerceIn(0f, 1f)
            )
        }
    }

    fun DrawScope.aurora(shift: Float, power: Float, reach: Float = 0.45f, spread: Float = 0.72f, bowl: Float = 0f) {
        if (power <= 0.001f) return
        val program = aurora
        if (program != null && Build.VERSION.SDK_INT >= 33) {
            drawRect(program.brush {
                setFloatUniform("size", size.width, size.height)
                setFloatUniform("shift", shift)
                setFloatUniform("power", power)
                setFloatUniform("reach", reach)
                setFloatUniform("spread", spread)
                setFloatUniform("bowl", bowl)
            })
        } else {
            val colors = List(5) { EnergyColor.at(it / 4f * spread + shift) }
            val top = size.height * (1f - reach * 1.6f)
            for (i in 0 until 12) {
                drawRect(
                    Brush.horizontalGradient(colors),
                    Offset(0f, top + (size.height - top) * i / 12f),
                    Size(size.width, size.height - top - (size.height - top) * i / 12f),
                    alpha = (power * 0.13f).coerceIn(0f, 1f)
                )
            }
        }
    }

    /**
     * [capsule] is the pill being outlined; [at], [ahead] and [behind] are fractions of its outline
     * (see the shader). [soft] widens the bloom. It draws past the bounds by up to 24 dp.
     */
    fun DrawScope.comet(capsule: Rect, at: Float, ahead: Float, behind: Float, hue: Float, power: Float = 1f, soft: Float = 1f) {
        if (power <= 0.001f || ahead + behind <= 0.002f) return
        val program = comet
        if (program != null && Build.VERSION.SDK_INT >= 33) {
            val pad = 24.dp.toPx()
            drawRect(program.brush {
                setFloatUniform("box", capsule.left, capsule.top, capsule.right, capsule.bottom)
                setFloatUniform("at", at - kotlin.math.floor(at))
                setFloatUniform("ahead", ahead.coerceIn(0f, 0.49f))
                setFloatUniform("behind", behind.coerceIn(0f, 0.49f))
                setFloatUniform("hue", hue)
                setFloatUniform("power", power)
                setFloatUniform("soft", soft)
                setFloatUniform("unit", density)
            }, Offset(-pad, -pad), Size(size.width + pad * 2, size.height + pad * 2))
        } else {
            val corner = CornerRadius(capsule.height / 2)
            drawRoundRect(
                Brush.verticalGradient(listOf(EnergyColor.Blue, EnergyColor.Green, EnergyColor.Red), capsule.top, capsule.bottom),
                capsule.topLeft, capsule.size, corner, style = Stroke(2.dp.toPx()), alpha = power.coerceIn(0f, 1f)
            )
        }
    }

    /** [lamp] is where the light pools, in radians: 0 right, π/2 down. */
    fun DrawScope.rim(lamp: Float, hue: Float, spread: Float, power: Float, radius: Float = size.minDimension / 2, depth: Float = 9.dp.toPx()) {
        if (power <= 0.001f) return
        val program = rim
        if (program != null && Build.VERSION.SDK_INT >= 33) {
            drawRect(program.brush {
                setFloatUniform("size", size.width, size.height)
                setFloatUniform("radius", radius)
                setFloatUniform("lamp", lamp)
                setFloatUniform("hue", hue)
                setFloatUniform("spread", spread)
                setFloatUniform("power", power)
                setFloatUniform("depth", depth)
            })
        } else {
            drawRoundRect(
                EnergyColor.at(hue), cornerRadius = CornerRadius(radius),
                style = Stroke(2.dp.toPx()), alpha = power.coerceIn(0f, 1f)
            )
        }
    }
}

@Composable
fun rememberEnergyPaint(): EnergyPaint = remember { EnergyPaint() }

private class Program(source: String) {
    private val shader: Any = create(source)

    @RequiresApi(33)
    private fun brushOf() = ShaderBrush(shader as RuntimeShader)

    // A new brush each time, so the draw layer sees that the uniforms moved.
    @RequiresApi(33)
    fun brush(set: RuntimeShader.() -> Unit): ShaderBrush {
        (shader as RuntimeShader).set()
        return brushOf()
    }

    private companion object {
        fun create(source: String): Any =
            if (Build.VERSION.SDK_INT >= 33) RuntimeShader(source) else Unit
    }
}
