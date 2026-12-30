package com.galonasrama.student.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * What lies behind the glass. Android has no backdrop filter, so the content is recorded into a
 * [GraphicsLayer] and each piece of glass replays the part under itself through a shader.
 *
 * Rule: a piece of glass must never be a child of the content that records its own backdrop.
 */
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var coordinates: LayoutCoordinates? = null
    internal var position by mutableStateOf(Offset.Zero)

    /** What glass sees where nothing was recorded, such as past the edge of the screen. */
    internal var fill = Color.Transparent
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Records this composable as the source that glass samples. [background] fills transparent areas. */
fun Modifier.glassBackdrop(backdrop: GlassBackdrop, background: Color): Modifier = this
    .onGloballyPositioned {
        backdrop.coordinates = it
        backdrop.position = it.positionInWindow()
    }
    .drawWithContent {
        backdrop.fill = background
        backdrop.layer.record {
            drawRect(background)
            this@drawWithContent.drawContent()
        }
        drawLayer(backdrop.layer)
    }

/** Where the backdrop's top left lies, seen from [own]. Call from a draw scope. */
internal fun GlassBackdrop.offsetFrom(own: LayoutCoordinates?, ownPosition: Offset): Offset {
    // Read on every path: coordinates are not state, so this is what redraws when content moves.
    val moved = position - ownPosition
    val source = coordinates
    return if (source?.isAttached == true && own?.isAttached == true) {
        own.localPositionOf(source, Offset.Zero)
    } else {
        moved
    }
}

@Composable
fun isLightSurface(): Boolean = MaterialTheme.colorScheme.background.luminance() >= 0.5f

/** One glass body, in the pixels of the surface that draws it. */
class GlassShape(val rect: Rect, val radius: Float, val tint: Color)

/** The optical recipe. See the skill's liquid-glass reference for what each number does. */
data class GlassStyle(
    val blur: Dp = 1.dp,
    /** Depth of the curved rim. */
    val bevel: Dp = 20.dp,
    /** How hard the rim bends what is underneath, as a multiple of [bevel]. */
    val refraction: Float = 1.4f,
    /** How far red and blue split apart at the rim. */
    val dispersion: Float = 0.08f,
    val saturation: Float = 1.35f,
    /** Magnification of the middle; 1 is flat glass, above 1 is a lens. */
    val zoom: Float = 1f
) {
    companion object {
        /** Clear: bars and buttons over content. */
        val Regular = GlassStyle()

        /** Bars with labels: a trace of blur; their tint is what keeps the labels readable. */
        val Bar = GlassStyle(blur = 3.dp)

        /** For surfaces that carry text, such as sheets and menus. */
        val Frosted = GlassStyle(blur = 10.dp, bevel = 18.dp, refraction = 0.9f, dispersion = 0.03f)

        /** The droplet that lifts off a control under the finger. */
        val Lens = GlassStyle(blur = 0.dp, bevel = 14.dp, refraction = 1.1f, dispersion = 0.12f, zoom = 1.18f)

        /**
         * A droplet larger than the control it lifts off, over bars and tracks: it bends at the rim
         * hard enough to read as a lens.
         */
        val Droplet = Lens.copy(blur = 0.dp, bevel = 18.dp, refraction = -0.45f, zoom = 1.18f)
    }
}

const val MaxGlassShapes = 4

/**
 * Draws up to [MaxGlassShapes] rounded bodies as one liquid surface: bodies closer than the merge
 * distance flow together. Android 13+ gets the full shader; older versions a translucent fill.
 */
class LiquidGlassRenderer(private val light: Boolean) {
    private val shader: Any? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(LIQUID_GLASS_AGSL) else null

    fun DrawScope.draw(
        backdrop: GlassBackdrop,
        layer: GraphicsLayer,
        backdropOffset: Offset,
        shapes: List<GlassShape>,
        style: GlassStyle = GlassStyle.Regular,
        merge: Float = 1f,
        /** A droplet over a control: it casts a shade below itself. */
        lifted: Boolean = false,
        /**
         * How far a droplet has risen. Its zoom, bend, rim and shade all grow from nothing with this,
         * so at 0 it is exactly what lies under it and can rise and settle without fading.
         */
        lift: Float = 1f,
        /** How far the glass has set into a flat painted body, and the line around that body. */
        solid: Float = 0f,
        line: Color = Color.Transparent
    ) {
        if (size.width < 1f || size.height < 1f || shapes.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawLiquid(backdrop, layer, backdropOffset, shapes, style, merge, lifted, lift, solid, line)
        } else {
            shapes.forEach {
                drawRoundRect(
                    color = if (lifted) Color.White.copy(alpha = 0.3f) else it.tint.copy(alpha = maxOf(it.tint.alpha, 0.92f)),
                    topLeft = it.rect.topLeft,
                    size = it.rect.size,
                    cornerRadius = CornerRadius(it.radius)
                )
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun DrawScope.drawLiquid(
        backdrop: GlassBackdrop,
        layer: GraphicsLayer,
        backdropOffset: Offset,
        shapes: List<GlassShape>,
        style: GlassStyle,
        merge: Float,
        lifted: Boolean,
        lift: Float,
        solid: Float,
        line: Color
    ) {
        val runtime = shader as RuntimeShader
        val rects = FloatArray(MaxGlassShapes * 4)
        val radii = FloatArray(MaxGlassShapes)
        val tints = FloatArray(MaxGlassShapes * 4)
        shapes.take(MaxGlassShapes).forEachIndexed { i, s ->
            rects[i * 4] = s.rect.center.x
            rects[i * 4 + 1] = s.rect.center.y
            rects[i * 4 + 2] = s.rect.width / 2f
            rects[i * 4 + 3] = s.rect.height / 2f
            radii[i] = minOf(s.radius, s.rect.minDimension / 2f)
            tints[i * 4] = s.tint.red
            tints[i * 4 + 1] = s.tint.green
            tints[i * 4 + 2] = s.tint.blue
            tints[i * 4 + 3] = s.tint.alpha
        }
        // A body cannot have a rim deeper than the body itself.
        val bevel = minOf(style.bevel.toPx(), shapes.maxOf { it.rect.minDimension } * 0.36f).coerceAtLeast(1f)

        runtime.setFloatUniform("uSize", size.width, size.height)
        runtime.setFloatUniform("uDensity", density)
        runtime.setFloatUniform("uBevel", bevel)
        runtime.setFloatUniform("uBend", bevel * style.refraction * if (light) 0.6f else 1f)
        runtime.setFloatUniform("uDispersion", if (lifted) 0f else style.dispersion * if (light) 0.4f else 1f)
        runtime.setFloatUniform("uSaturation", style.saturation)
        runtime.setFloatUniform("uZoom", style.zoom)
        runtime.setFloatUniform("uLight", if (light) 1f else 0f)
        runtime.setFloatUniform("uMerge", maxOf(merge, 1f))
        runtime.setFloatUniform("uShade", if (lifted) 1f else 0f)
        runtime.setFloatUniform("uLift", lift)
        runtime.setFloatUniform("uSolid", solid)
        runtime.setFloatUniform("uLine", line.red, line.green, line.blue, line.alpha)
        runtime.setFloatUniform("uRect", rects)
        runtime.setFloatUniform("uRadius", radii)
        runtime.setFloatUniform("uTint", tints)
        runtime.setFloatUniform("uFill", backdrop.fill.red, backdrop.fill.green, backdrop.fill.blue)

        // Uniforms are copied when the effect is created, so it is rebuilt on every draw.
        val radius = style.blur.toPx().coerceAtLeast(0.5f)
        layer.renderEffect = RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(runtime, "content"),
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        ).asComposeRenderEffect()
        layer.record(size = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) {
            translate(backdropOffset.x, backdropOffset.y) { drawLayer(backdrop.layer) }
        }
        drawLayer(layer)
    }
}

/**
 * How much the glass frosts, as a multiple of a style's blur. It follows the same setting as the
 * tint: nothing at clear, the style as written by default, five times that at fully tinted.
 */
@Composable
fun frostAmount(): Float {
    val o = LocalGlassOpacity.current.coerceIn(0f, 1f)
    return if (o < 0.5f) o * 2f else 1f + (o - 0.5f) * 8f
}

/** Gives a composable a glass body. It must paint no background of its own. */
@Composable
fun Modifier.liquidGlass(
    backdrop: GlassBackdrop,
    cornerRadius: Dp,
    tint: Color,
    style: GlassStyle = GlassStyle.Regular,
    light: Boolean = isLightSurface(),
    /** Read while drawing. Give the animated value of a transform applied around this glass. */
    moving: () -> Float = { 0f }
): Modifier = liquidGlassBodies(backdrop, style, light, moving) { size ->
    listOf(GlassShape(Rect(Offset.Zero, size), cornerRadius.toPx(), tint))
}

/** [liquidGlass] for a body whose corners differ: overlapping [bodies] are one piece of glass. */
@Composable
fun Modifier.liquidGlassBodies(
    backdrop: GlassBackdrop,
    style: GlassStyle = GlassStyle.Regular,
    light: Boolean = isLightSurface(),
    moving: () -> Float = { 0f },
    /** How near two bodies must be to flow together, in pixels. */
    merge: Density.() -> Float = { 1f },
    /** The recipe of this moment, for glass that turns from one kind into another. Read while drawing. */
    styleNow: (() -> GlassStyle)? = null,
    /** For glass setting into a painted body: how far it has, and its line. Read while drawing. */
    paint: (() -> Pair<Float, Color>)? = null,
    bodies: Density.(Size) -> List<GlassShape>
): Modifier {
    val renderer = remember(light) { LiquidGlassRenderer(light) }
    val layer = rememberGraphicsLayer()
    val frost = frostAmount()
    // The button a menu may grow out of, if this glass is that button's.
    var anchor by remember { mutableStateOf<MenuAnchor?>(null) }
    var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var position by remember { mutableStateOf(Offset.Zero) }
    return this
        .modifierLocalConsumer { anchor = ModifierLocalMenuAnchor.current }
        .onGloballyPositioned { own = it; position = it.positionInWindow() }
        .drawWithContent {
            moving()
            val shapes = bodies(size)
            val now = styleNow?.invoke() ?: style
            val shownStyle = now.copy(blur = now.blur * frost)
            val (solid, line) = paint?.invoke() ?: (0f to Color.Transparent)
            with(renderer) {
                draw(backdrop, layer, backdrop.offsetFrom(own, position), shapes, shownStyle, merge(), solid = solid, line = line)
            }
            // A button's glass tells its anchor what it is made of and keeps what lies on it apart,
            // so the menu can start as the very same glass with the same marks.
            val button = anchor
            val marks = button?.marks
            if (marks != null) {
                button.tint = shapes.first().tint
                button.style = style
                marks.record { this@drawWithContent.drawContent() }
                drawLayer(marks)
            } else {
                drawContent()
            }
        }
}

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uDensity;
uniform float uBevel;
uniform float uBend;
uniform float uDispersion;
uniform float uSaturation;
uniform float uZoom;
uniform float uLight;
uniform float uMerge;
uniform float uShade;
uniform float uLift;
uniform float uSolid;
uniform float4 uLine;
uniform float4 uRect[4];
uniform float uRadius[4];
uniform float4 uTint[4];
uniform float3 uFill;

// Signed distance to a rounded box: negative inside. r = (centre, half size).
float roundBox(float2 p, float4 r, float radius) {
    float2 q = abs(p - r.xy) - r.zw + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

// Smooth union: two distances closer than reach melt into one outline.
float melt(float d, float next, float reach) {
    float h = clamp(0.5 + 0.5 * (next - d) / reach, 0.0, 1.0);
    return mix(next, d, h) - reach * h * (1.0 - h);
}

float field(float2 p) {
    float d = 100000.0;
    for (int i = 0; i < 4; i++) {
        if (uRect[i].z > 0.5) d = melt(d, roundBox(p, uRect[i], uRadius[i]), uMerge);
    }
    return d;
}

float3 sampleAt(float2 p) {
    // Premultiplied: what was never drawn is filled in, or a lens reaching off the screen shows black.
    float4 c = float4(content.eval(clamp(p, float2(0.5), uSize - 0.5)));
    return c.rgb + uFill * (1.0 - c.a);
}

half4 main(float2 xy) {
    float d = field(xy);
    // A lifted droplet throws a soft shade just below itself.
    float shade = 0.0;
    if (uShade > 0.5) shade = 0.08 * uLift * exp(-max(field(xy - float2(0.0, 2.0 * uDensity)), 0.0) / (2.0 * uDensity));
    if (d > 1.0) return half4(0.0, 0.0, 0.0, shade);

    float4 tint = float4(0.0);
    float2 weighted = float2(0.0);
    float total = 0.0001;
    for (int i = 0; i < 4; i++) {
        if (uRect[i].z > 0.5) {
            float w = exp(-max(roundBox(xy, uRect[i], uRadius[i]), 0.0) / (3.0 * uDensity));
            tint += uTint[i] * w;
            weighted += uRect[i].xy * w;
            total += w;
        }
    }
    tint /= total;
    float2 centre = weighted / total;

    float2 n = float2(0.0);
    float edge = 0.0;
    if (d > -uBevel) {
        float2 e = float2(1.5, 0.0);
        float2 g = float2(field(xy + e.xy) - field(xy - e.xy), field(xy + e.yx) - field(xy - e.yx));
        n = g / max(length(g), 0.0001);
        edge = 1.0 - clamp(-d / uBevel, 0.0, 1.0);
    }

    // The rim is a quarter circle in section, so the bend climbs steeply towards the very edge.
    float2 bend = -n * (1.0 - sqrt(max(1.0 - edge * edge, 0.0))) * uBend * uLift;
    // Paint does not bend: left on, the edge of whatever lies behind shows as a line across the body.
    bend *= max(0.0, 1.0 - 2.5 * uSolid);
    // A lifted droplet magnifies its middle only. Magnified out to the rim, it would sample nothing but
    // the bar it grew out of, and what lies above and below the bar would never show in it.
    float zoom = mix(1.0, mix(uZoom, 1.0, uShade * edge), uLift);
    float2 at = centre + (xy - centre) / zoom;
    float3 color = float3(
        sampleAt(at + bend * (1.0 + uDispersion)).r,
        sampleAt(at + bend).g,
        sampleAt(at + bend * (1.0 - uDispersion)).b);

    float3 plain = color;

    // Vibrancy, then the body's own colour.
    float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
    color = mix(float3(luma), color, uSaturation * (1.0 + 0.3 * uShade));
    color *= 1.0 + 0.28 * uShade * (1.0 - uLight);
    color = mix(color, float3(1.0), 0.14 * uLight * (1.0 - uShade));
    color = mix(color, tint.rgb, tint.a);

    // Specular rim, brightest where it faces the light at the top left and opposite it.
    float facing = abs(dot(n, normalize(float2(-0.55, -0.83))));
    float rim = 1.0 - smoothstep(0.0, 1.2 * uDensity, -d);
    float rimAlpha = mix(0.46, 0.85, uLight);
    color += float3(rimAlpha * (rim * (0.2 + 0.8 * facing * facing) + edge * edge * edge * 0.08) * (1.0 - 0.8 * uShade * uLight));
    color += float3(0.16 * uShade * (1.0 - uLight) * rim);

    // On a light theme a white edge vanishes, so a fine slate line draws the outline.
    float line = 1.0 - smoothstep(0.8 * uDensity, 1.6 * uDensity, -d);
    color = mix(color, float3(0.39, 0.45, 0.55), 0.45 * uLight * line * (1.0 - 0.55 * uShade));

    // A hair of shade at the very edge, outside the highlight, lifts the body off dark content.
    float outer = 1.0 - smoothstep(0.3 * uDensity, 0.9 * uDensity, -d);
    color = mix(color, float3(0.0), 0.40 * (1.0 - uLight) * outer);

    color = mix(plain, color, uLift);

    // Setting into a button that is not glass: its flat fill, and its own line along the outline.
    float3 flat_ = mix(sampleAt(xy), tint.rgb, tint.a);
    float inside = 1.0 - smoothstep(uDensity - 0.6, uDensity + 0.6, -d);
    flat_ = mix(flat_, uLine.rgb, uLine.a * inside);
    color = mix(color, flat_, uSolid);

    float cover = 1.0 - smoothstep(-1.0, 1.0, d);
    return half4(half3(clamp(color, 0.0, 1.0) * cover), cover + shade * (1.0 - cover));
}
"""
