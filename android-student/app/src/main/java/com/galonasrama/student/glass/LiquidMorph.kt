package com.galonasrama.student.glass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** One glass body of a [LiquidMorph]: where it rests in the group and what it carries. */
class MorphBody(
    val x: Dp,
    val width: Dp,
    val y: Dp = 0.dp,
    val height: Dp = 48.dp,
    val corner: Dp = height / 2,
    val content: @Composable () -> Unit
)

/** A shader draws four bodies at most; three leaves them room to neck into one another. */
private const val Bodies = 3

/** Side by side bodies covering this much of their height are one outline, to within a hair. */
private const val Fuse = 0.75f

private fun overlap(a: Rect, b: Rect): Float = minOf(a.right, b.right) - maxOf(a.left, b.left)

private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

private class Change(var from: Int, var to: Int)

/**
 * Glass that changes what it is: a button that splits into three, a bar that takes another set of
 * actions, a menu card that draws itself up into a column of icons. All bodies are one liquid, so
 * they part and join through a neck. Each entry of [states] lists the bodies of one state, one to
 * three of them; a body with no partner in the next state flows into the last one there.
 *
 * While it changes, the glass flashes towards white, the old contents blur away and the new come
 * into focus.
 */
@Composable
fun LiquidMorph(
    states: List<List<MorphBody>>,
    state: Int,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    fun bodyOf(s: Int, slot: Int) = states[s][minOf(slot, states[s].lastIndex)]
    fun rectOf(body: MorphBody) = with(density) {
        Rect(Offset(body.x.toPx(), body.y.toPx()), Size(body.width.toPx(), body.height.toPx()))
    }

    val change = remember { Change(state, state) }
    if (change.to != state) {
        change.from = change.to
        change.to = state
    }
    val from = change.from
    // A new one for each state, so the first frame of a change already reads 0.
    val progress = remember(state) { Animatable(if (from == state) 1f else 0f) }
    val rects = remember { List(Bodies) { Animatable(rectOf(bodyOf(state, it)), Rect.VectorConverter) } }
    val corners = remember { List(Bodies) { Animatable(with(density) { bodyOf(state, it).corner.toPx() }) } }
    // Like a menu leaving its button: the glass first draws in towards a drop, then lets go. Kept
    // apart from [progress] so a change of mind half way carries on from where the glass is.
    val pinch = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (from != state) {
            launch {
                pinch.animateTo(1f, tween(120))
                // A little under damped: it lands a touch past its size and settles.
                pinch.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 230f, visibilityThreshold = 0.002f))
            }
        }
        launch { progress.animateTo(1f, tween(460, easing = LinearEasing)) }
        repeat(Bodies) { slot ->
            val body = bodyOf(state, slot)
            launch { rects[slot].animateTo(rectOf(body), spring(dampingRatio = 0.76f, stiffness = 300f)) }
            launch { corners[slot].animateTo(with(density) { body.corner.toPx() }, spring(1f, 300f)) }
        }
    }

    val tint = glassTint()
    // A body as it is drawn now: smaller, drawn towards the middle of the group, and rounder.
    fun body(slot: Int): Pair<Rect, Float> {
        val rect = rects[slot].value
        val p = pinch.value
        if (p == 0f) return rect to corners[slot].value
        var all = rects[0].value
        for (other in 1 until Bodies) all = all.let {
            val r = rects[other].value
            Rect(minOf(it.left, r.left), minOf(it.top, r.top), maxOf(it.right, r.right), maxOf(it.bottom, r.bottom))
        }
        val centre = all.center + (rect.center - all.center) * (1f - 0.36f * p)
        val width = rect.width * (1f - 0.34f * p)
        val height = rect.height * (1f - 0.22f * p)
        val round = minOf(width, height) / 2f
        val corner = androidx.compose.ui.util.lerp(minOf(corners[slot].value, round), round, p.coerceIn(0f, 1f))
        return Rect(centre.x - width / 2f, centre.y - height / 2f, centre.x + width / 2f, centre.y + height / 2f) to corner
    }
    // Bodies lying well over one another are drawn as one. Melted together they would swell, and
    // the bend at their rims would run across the middle of the pair.
    fun fused(): List<Pair<Rect, Float>> {
        val all = MutableList(Bodies) { body(it) }
        var i = 0
        while (i < all.size) {
            var j = i + 1
            while (j < all.size) {
                val a = all[i].first
                val b = all[j].first
                val low = minOf(a.height, b.height)
                if (overlap(a, b) >= low * Fuse && abs(a.center.y - b.center.y) < low / 4f) {
                    all[i] = Rect(
                        minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)
                    ) to maxOf(all[i].second, all[j].second)
                    all.removeAt(j)
                    j = i + 1
                } else {
                    j++
                }
            }
            i++
        }
        return all
    }
    fun shapes(color: Color) = fused().map { GlassShape(it.first, it.second, color) }
    // Wide while things move, so parting bodies stretch a neck; clean outlines at rest.
    // It comes on gently, or the body would jump outwards as the change begins. Bodies still lying
    // over one another get less of it, down to none where they become one: melted at full reach the
    // pair would bulge.
    val merge: Density.() -> Float = {
        val t = progress.value
        val bodies = fused()
        var apart = 1f
        for (i in bodies.indices) for (j in i + 1 until bodies.size) {
            val a = bodies[i].first
            val b = bodies[j].first
            val full = minOf(a.height, b.height) * Fuse
            if (full > 0f) apart = minOf(apart, 1f - smooth(overlap(a, b) / full))
        }
        1.dp.toPx() + 24.dp.toPx() * apart * smooth(t / 0.2f) * (1f - smooth((t - 0.45f) / 0.55f))
    }
    // The lens wells up as the change begins and is gone when it lands, easing out: cut off while
    // still strong, what it bends would jump.
    val lift = {
        val t = progress.value
        smooth(t / 0.25f) * (1f - smooth((t - 0.35f) / 0.65f))
    }
    val flash = MaterialTheme.colorScheme.surfaceContainerLowest
    val lens = rememberContentLens()
    Box(
        modifier.liquidGlassBodies(backdrop, GlassStyle.Bar, merge = merge) {
            val lit = sin(PI.toFloat() * progress.value.coerceIn(0f, 1f))
            val color = lerp(tint, Color(flash.red, flash.green, flash.blue, 0.97f), lit * 0.45f)
            shapes(color)
        }
    ) {
        // Only what lies on the glass goes through the lens; the glass stays as it is.
        Box(
            Modifier.matchParentSize().graphicsLayer {
                // Shallow: these bodies are small, and a deep bend drags an icon out into a black blot.
                // No swell in the middle: words would grow under it and snap back as it left.
                renderEffect = lens.effect(this, fused(), lift(), deep = 14.dp, strength = 1.4f, swell = 0f)
                    ?.asComposeRenderEffect()
            }
        ) {
        @Composable
        fun contents(s: Int, arriving: Boolean) {
            states[s].forEachIndexed { slot, body ->
                key(s, slot) {
                    Box(
                        Modifier
                            .offset {
                                val c = body(slot).first.center
                                IntOffset(
                                    (c.x - body.width.toPx() / 2f).roundToInt(),
                                    (c.y - body.height.toPx() / 2f).roundToInt()
                                )
                            }
                            .requiredSize(body.width, body.height)
                            .graphicsLayer {
                                val t = progress.value
                                val shown = if (arriving) smooth((t - 0.3f) / 0.5f) else 1f - smooth(t / 0.45f)
                                alpha = shown
                                // Near their own size, not squeezed: the glass closes in over them
                                // and the lens bends what reaches its rim. By time, not by the size of
                                // the glass, whose springs overshoot and would set words trembling.
                                val grow = if (arriving) 0.9f + 0.1f * smooth((t - 0.3f) / 0.7f) else 1f - 0.14f * smooth(t / 0.45f)
                                scaleX = grow
                                scaleY = grow
                                val blur = (1f - shown) * 7.dp.toPx()
                                renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blur > 0.5f) {
                                    BlurEffect(blur, blur, TileMode.Decal)
                                } else {
                                    null
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) { body.content() }
                }
            }
        }
        // The old contents go first and take no more taps once they have gone.
        if (from != state && progress.value < 0.46f) contents(from, arriving = false)
        contents(state, arriving = true)
        }
    }
}
