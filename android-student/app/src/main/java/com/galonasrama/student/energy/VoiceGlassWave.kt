package com.galonasrama.student.energy

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.LayoutCoordinates
import com.galonasrama.student.glass.GlassBackdrop
import com.galonasrama.student.glass.offsetFrom
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** What the voice wave is doing in this frame. Read while drawing, so motion never recomposes. */
internal class VoiceWaveState(
    /** Runs from 0 to 2π and around again. */
    val phase: Float,
    /** 0.15 at rest, up to 1 at the loudest. */
    val intensity: Float,
    /** Where the lower edge rests, measured from the top of the panel. */
    val rest: Dp = VoiceWaveRest,
    /** 0 for the full panel, 1 once it has gathered into the "done" droplet. */
    val morph: Float = 0f,
    /** 0 while the droplet hangs in place, 1 once it has flown off the top. */
    val lift: Float = 0f,
    /** The droplet's centre in pixels, measured from the top of the panel. */
    val dropY: Float = 0f,
    /** How far the droplet has stretched to each side to carry words, in pixels; 0 for the round droplet. */
    val pill: Float = 0f,
    /** Scales the droplet; it shrinks to nothing when the panel closes into the top corner. */
    val dropScale: Float = 1f
)

/**
 * The bottom of the voice panel as a body of water in liquid glass: solid behind the words, then a
 * smooth pool of colour lying on clear water, thick in the middle and thinning away to both sides.
 * The pool swells with the voice, and the lower edge bends what lies beneath like the navbar does.
 * Needs Android 13 and a backdrop to bend; [fallback] is drawn otherwise.
 */
@Composable
internal fun VoiceGlassWave(
    backdrop: GlassBackdrop?,
    wave: () -> VoiceWaveState,
    surfaceTop: Color,
    surfaceBottom: Color,
    ribbon: List<Color>,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    fallback: DrawScope.(VoiceWaveState) -> Unit
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val layer = rememberGraphicsLayer()
    val shader: Any? = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(VOICE_GLASS_AGSL) else null
    }

    Canvas(modifier.onGloballyPositioned { own = it; origin = it.positionInWindow() }) {
        val state = wave()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop != null) {
            drawVoiceGlass(
                shader as RuntimeShader, layer, backdrop, backdrop.offsetFrom(own, origin), state,
                surfaceTop, surfaceBottom, ribbon, isDark
            )
        } else {
            fallback(state)
        }
    }
}

/** The lower edge's resting depth while the words are short, how far it swings, and the room under it. */
internal val VoiceWaveRest = 290.dp
internal val VoiceWaveSwing = 20.dp
internal val VoiceWaveRoom = 90.dp
internal val VoiceDropRadius = 38.dp

/** How far up the droplet has travelled, in pixels. */
internal fun Density.voiceDropRise(state: VoiceWaveState): Float =
    state.lift * (state.dropY + VoiceDropRadius.toPx() + 30.dp.toPx())

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawVoiceGlass(
    shader: RuntimeShader,
    layer: GraphicsLayer,
    backdrop: GlassBackdrop,
    shift: Offset,
    state: VoiceWaveState,
    surfaceTop: Color,
    surfaceBottom: Color,
    ribbon: List<Color>,
    isDark: Boolean
) {
    shader.setFloatUniform("uSize", size.width, size.height)
    shader.setFloatUniform("uDensity", density)
    shader.setFloatUniform("uPhase", state.phase)
    shader.setFloatUniform("uSwing", VoiceWaveSwing.toPx() * state.intensity)
    shader.setFloatUniform("uVoice", ((state.intensity - 0.15f) / 0.85f).coerceIn(0f, 1f))
    shader.setFloatUniform("uRest", state.rest.toPx().coerceAtLeast(1f))
    shader.setFloatUniform("uLight", if (isDark) 0f else 1f)
    shader.setFloatUniform("uMorph", state.morph)
    shader.setFloatUniform("uLift", state.lift)
    shader.setFloatUniform("uDrop", size.width / 2f, state.dropY - voiceDropRise(state), VoiceDropRadius.toPx() * state.dropScale)
    shader.setFloatUniform("uExtra", state.pill * state.dropScale)
    shader.setFloatUniform("uTop", surfaceTop.red, surfaceTop.green, surfaceTop.blue)
    shader.setFloatUniform("uBottom", surfaceBottom.red, surfaceBottom.green, surfaceBottom.blue)
    shader.setFloatUniform(
        "uColor",
        FloatArray(15) { i -> ribbon[i / 3].let { if (i % 3 == 0) it.red else if (i % 3 == 1) it.green else it.blue } }
    )

    // Uniforms are copied when the effect is created, so it is rebuilt on every draw.
    // Barely soft, or there is nothing left for the lens to bend.
    val blurRadius = 1.5.dp.toPx()
    layer.renderEffect = RenderEffect.createChainEffect(
        RenderEffect.createRuntimeShaderEffect(shader, "content"),
        RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
    ).asComposeRenderEffect()

    layer.record { translate(shift.x, shift.y) { drawLayer(backdrop.layer) } }
    drawLayer(layer)
}

private const val VOICE_GLASS_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uDensity;
uniform float uPhase;
uniform float uSwing;
uniform float uVoice;
uniform float uRest;
uniform float uLight;
uniform float uMorph;
uniform float uLift;
uniform float3 uDrop;
uniform float uExtra;
uniform float3 uTop;
uniform float3 uBottom;
uniform float3 uColor[5];

// The panel and the droplet are one rounded box: its sides close in and its wavy lip curls round.
float shapeAt(float2 p) {
    float t = uMorph;
    float pad = 160.0 * uDensity;
    float f = 1.3 * 6.2831853 / uSize.x;
    float wave = uSwing * (0.7 * sin(p.x * f + uPhase) + 0.3 * cos(p.x * f * 1.85 - uPhase));
    float2 lo = mix(float2(-pad, -pad * 3.0), uDrop.xy - float2(uDrop.z + uExtra, uDrop.z), t);
    float2 hi = mix(float2(uSize.x + pad, uRest), uDrop.xy + float2(uDrop.z + uExtra, uDrop.z), t);
    // The lip hangs lowest in the middle, the way water sags.
    float sag = 22.0 * uDensity * (1.0 - sin(3.14159265 * clamp(p.x / uSize.x, 0.0, 1.0)));
    hi.y += (wave - sag) * max(1.0 - t, 0.0) * max(1.0 - t, 0.0);
    float2 halfSize = max((hi - lo) * 0.5, float2(1.0));
    float radius = min(halfSize.x, halfSize.y) * clamp(t, 0.0, 1.0);
    float2 q = abs(p - (lo + hi) * 0.5) - halfSize + radius;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

// The five colours as a closed wheel.
float3 wheel(float turn) {
    float at = fract(turn) * 5.0;
    float3 c = uColor[0];
    c = mix(c, uColor[1], clamp(at, 0.0, 1.0));
    c = mix(c, uColor[2], clamp(at - 1.0, 0.0, 1.0));
    c = mix(c, uColor[3], clamp(at - 2.0, 0.0, 1.0));
    c = mix(c, uColor[4], clamp(at - 3.0, 0.0, 1.0));
    return mix(c, uColor[0], clamp(at - 4.0, 0.0, 1.0));
}

float3 sampleAt(float2 p) {
    return float3(content.eval(clamp(p, float2(0.5), uSize - 0.5)).rgb);
}

half4 main(float2 xy) {
    float2 g = float2(
        shapeAt(xy + float2(2.0, 0.0)) - shapeAt(xy - float2(2.0, 0.0)),
        shapeAt(xy + float2(0.0, 2.0)) - shapeAt(xy - float2(0.0, 2.0))) / 4.0;
    float steep = max(length(g), 0.0001);
    float d = shapeAt(xy) / max(steep, 1.0);
    float2 n = g / steep;

    float t = clamp(uMorph, 0.0, 1.0);
    float round = smoothstep(0.35, 1.0, t);
    float fade = 1.0 - smoothstep(0.55, 1.0, uLift);
    float u = clamp(xy.x / uSize.x, 0.0, 1.0);
    // Everything about the panel's light tapers to nothing at both sides; the droplet's runs round.
    float taper = mix(pow(max(sin(3.14159265 * u), 0.0), 1.4), 1.0, round);
    float3 ringColor = wheel(atan(xy.y - uDrop.y, xy.x - uDrop.x) / 6.2831853 + uPhase / 3.14159265);

    // Ambient light spilling out under the glass, in the ribbon's own colours.
    float at = u * 4.0;
    float3 spillColor = uColor[0];
    spillColor = mix(spillColor, uColor[1], clamp(at, 0.0, 1.0));
    spillColor = mix(spillColor, uColor[2], clamp(at - 1.0, 0.0, 1.0));
    spillColor = mix(spillColor, uColor[3], clamp(at - 2.0, 0.0, 1.0));
    spillColor = mix(spillColor, uColor[4], clamp(at - 3.0, 0.0, 1.0));
    spillColor = mix(spillColor, ringColor, round);
    float spill = exp(-max(d, 0.0) / (16.0 * uDensity)) * taper * (0.14 + 0.36 * uVoice + 0.2 * round);
    if (d > 1.0) {
        return half4(half3(spillColor * spill), spill) * fade;
    }

    float depth = max(-d, 0.0);
    // How thick things are across the panel: nothing much at the sides, full in the middle.
    float lens = pow(max(sin(3.14159265 * u), 0.0), 1.5);

    // The same optics as the navbar's glass: a bead-of-water rim that bends and splits what passes
    // beneath, with its colour drawn up.
    float bevel = mix(46.0 * uDensity, uDrop.z, round);
    float rimness = 1.0 - clamp(depth / bevel, 0.0, 1.0);
    float2 bend = -n * (1.0 - sqrt(max(1.0 - rimness * rimness, 0.0))) * bevel * mix(2.3, 0.9, round);
    // The body of water magnifies a little what lies under it.
    bend += float2(uSize.x * 0.5 - xy.x, uRest - xy.y) * 0.07 * (1.0 - round) * smoothstep(0.0, bevel, depth);
    // The water's surface: it lies high over the lip in the middle and meets it at the sides,
    // and ripples with the voice.
    float ripple = (sin(u * 9.0 - uPhase * 2.0) * 0.65 + sin(u * 5.0 + uPhase) * 0.35)
        * (0.6 + 9.0 * uVoice) * uDensity * lens;
    float water = (22.0 + (34.0 + 36.0 * uVoice) * lens) * uDensity * (1.0 - t);
    float above = depth - water - ripple;

    float split = mix(0.10, 0.03, uLight);
    float3 color = float3(
        sampleAt(xy + bend * (1.0 + split)).r,
        sampleAt(xy + bend).g,
        sampleAt(xy + bend * (1.0 - split)).b);
    // What is seen through the water loses focus on its way up, so it melts into the solid
    // part instead of fading behind a veil.
    float soft = smoothstep(-44.0 * uDensity, 12.0 * uDensity, above) * 22.0 * uDensity * (1.0 - round);
    if (soft > 0.5) {
        float3 sum = float3(0.0);
        for (int i = 0; i < 24; i++) {
            float turn = float(i) * 2.39996;
            float reach = soft * sqrt((float(i) + 0.5) / 24.0);
            sum += sampleAt(xy + bend + float2(cos(turn), sin(turn)) * reach);
        }
        color = mix(color, sum / 24.0, smoothstep(0.5, 4.0 * uDensity, soft));
    }
    float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
    color = mix(float3(luma), color, 1.35);
    // Clear water, a touch brighter than the scrim around it.
    color = mix(color * 0.88 + 0.05, mix(color, float3(1.0), 0.1), uLight);

    // Opaque above the water; the change starts down inside it.
    float solid = smoothstep(0.0, 1.0, smoothstep(-34.0 * uDensity, 30.0 * uDensity, above));
    float3 surface = mix(uTop, uBottom, clamp(xy.y / uRest, 0.0, 1.0));
    color = mix(color, surface, mix(mix(0.05, 1.0, solid), 0.72, round));

    // The pool of light lying on the water, coloured from top to bottom like a band of prism.
    float thick = (1.5 + (4.5 + 17.0 * uVoice) * lens) * uDensity;
    float v = above / thick;
    float tone = v + 0.55 * sin(u * 6.0 + uPhase) * lens;
    float3 pool = mix(uColor[2], uColor[3], smoothstep(-1.1, -0.35, tone));
    pool = mix(pool, uColor[4], smoothstep(-0.55, -0.05, tone) * 0.5);
    pool = mix(pool, uColor[1], smoothstep(-0.05, 0.6, tone));
    pool = mix(pool, uColor[0], smoothstep(0.55, 1.2, tone));
    float white = (v - 0.05) / 0.42;
    pool = mix(pool, float3(1.0), exp(-white * white) * lens * (0.55 + 0.35 * uVoice) * (1.0 - 0.75 * uLight));
    float spread = v > 0.0 ? v : v * 0.8;
    float poolCover = exp(-spread * spread * 1.1) * (0.35 + 0.65 * lens) * min(taper * 3.0, 1.0);
    color = mix(color, pool, clamp(poolCover * (0.9 + 0.1 * uVoice), 0.0, 0.95) * mix(1.0, 0.7, uLight) * (1.0 - round));

    // Its light sinking into the water, and caught again along the bottom of the glass.
    float sunk = exp(-max(-above, 0.0) / (20.0 * uDensity)) * step(above, 0.0);
    float caught = (depth - 7.0 * uDensity) / (7.0 * uDensity);
    float3 below = mix(uColor[3], uColor[2], smoothstep(0.3, 0.7, u));
    below = mix(uColor[1], below, smoothstep(0.1, 0.45, u));
    color += (below * sunk * 0.20 + spillColor * exp(-caught * caught) * 0.16)
        * lens * (0.6 + 0.6 * uVoice) * (1.0 - round) * (1.0 - 0.6 * uLight);

    // Done: the colours run round the droplet instead.
    float ringAt = (depth - 4.0 * uDensity) / (4.5 * uDensity);
    color = mix(color, ringColor, clamp(0.9 * exp(-ringAt * ringAt), 0.0, 0.85) * round);

    // The navbar's rim: light caught from above, a faint inner glow, a hairline of shade.
    float facing = abs(dot(n, normalize(float2(-0.55, -0.83))));
    float rim = 1.0 - smoothstep(0.0, 1.2 * uDensity, depth);
    float ends = mix(0.3 + 0.7 * lens, 1.0, round);
    color += float3(rim * (0.18 + 0.42 * facing * facing) + rimness * rimness * rimness * 0.08)
        * ends * (1.0 - 0.6 * uLight);
    color = mix(color, float3(0.39, 0.45, 0.55), rim * 0.4 * uLight * ends);

    float cover = 1.0 - smoothstep(-1.0, 1.0, d);
    float3 outside = spillColor * spill;
    return half4(
        half3(clamp(color, 0.0, 1.0) * cover + outside * (1.0 - cover)),
        cover + spill * (1.0 - cover)) * fade;
}
"""
