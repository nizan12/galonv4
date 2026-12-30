package com.galonasrama.student.glass

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Resisted travel: follows the finger at first, then gives less and less, never past [max]. */
fun rubber(distance: Float, max: Float): Float =
    sign(distance) * max * (1f - 1f / (abs(distance) / max * 0.55f + 1f))

/** A press this long is a hold: from then on the finger pulls the control about. */
private const val HoldMillis = 150L

/**
 * The bounce of a held control. Once held (or dragged along itself) the whole body follows the finger
 * on a rubber band, its leading end a little further so it stretches, and springs home when let go.
 * Nothing is consumed, so the control's own drag keeps working; a plain button passes [grab] to take
 * the held finger from the click and the list. Put it first, around the control's own gesture.
 */
@Composable
fun Modifier.liquidTug(
    vertical: Boolean = false,
    maxX: Dp = 14.dp,
    maxY: Dp = 12.dp,
    grab: Boolean = false
): Modifier {
    val scope = rememberCoroutineScope()
    val tug = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    return this
        // Read outside the layer it moves, so the control's own motion never feeds back into the finger.
        .pointerInput(vertical, maxX, maxY, grab) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var held = false
                try {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val moved = change.position - down.position
                        if (!held) {
                            held = change.uptimeMillis - down.uptimeMillis >= HoldMillis
                            if (!held) {
                                if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                                // Across the control before the hold, it is the page scrolling.
                                val along = if (vertical) abs(moved.y) > abs(moved.x) else abs(moved.x) > abs(moved.y)
                                if (!along) break
                                held = true
                            }
                        }
                        if (grab && moved.getDistance() > viewConfiguration.touchSlop) change.consume()
                        val to = Offset(rubber(moved.x, maxX.toPx()), rubber(moved.y, maxY.toPx()))
                        scope.launch { tug.animateTo(to, spring(dampingRatio = 0.75f, stiffness = 700f)) }
                    }
                } finally {
                    scope.launch { tug.animateTo(Offset.Zero, spring(dampingRatio = 0.62f, stiffness = 500f)) }
                }
            }
        }
        .graphicsLayer {
            val t = tug.value
            val wide = size.width >= size.height
            val long = if (wide) size.width else size.height
            val short = if (wide) size.height else size.width
            val pulled = abs(if (wide) t.x else t.y)
            // The end it is pulled towards travels all the way, the other a quarter of it.
            val stretch = 1f + pulled * 0.75f / long.coerceAtLeast(1f)
            val squeeze = 1f - pulled * 0.24f / short.coerceAtLeast(1f)
            translationX = if (wide) t.x * 0.625f else t.x
            translationY = if (wide) t.y else t.y * 0.625f
            scaleX = if (wide) stretch else squeeze
            scaleY = if (wide) squeeze else stretch
        }
}

/**
 * The liquid answer to a touch: light wells up under the finger, the control leans after it on a
 * rubber band and swells a little, then springs home. Nothing is consumed, so clicks still work.
 * Place it before the modifier that paints the body.
 */
@Composable
fun Modifier.liquidTouch(shape: Shape = CircleShape, pull: Boolean = true): Modifier {
    val scope = rememberCoroutineScope()
    val light = remember { Animatable(0f) }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    return this
        .pointerInput(pull) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                finger = down.position
                scope.launch { light.animateTo(1f, tween(90)) }
                try {
                    var held = false
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.isConsumed) break
                        finger = change.position
                        val travel = change.position - down.position
                        // Moving off before the hold is a scroll, which is left alone. After it the
                        // control has the finger: it follows, and the click and the list let go.
                        if (!held) {
                            held = change.uptimeMillis - down.uptimeMillis >= HoldMillis
                            if (!held && travel.getDistance() > viewConfiguration.touchSlop) break
                        }
                        if (held && pull && travel.getDistance() > viewConfiguration.touchSlop) {
                            change.consume()
                            val max = 12.dp.toPx()
                            scope.launch { offset.snapTo(Offset(rubber(travel.x, max), rubber(travel.y, max))) }
                        }
                    }
                } finally {
                    scope.launch { light.animateTo(0f, tween(260)) }
                    scope.launch { offset.animateTo(Offset.Zero, spring(dampingRatio = 0.62f, stiffness = 500f)) }
                }
            }
        }
        .graphicsLayer {
            translationX = offset.value.x
            translationY = offset.value.y
            val swell = if (pull) 1f + 0.05f * light.value else 1f
            scaleX = swell
            scaleY = swell
        }
        .drawWithContent {
            drawContent()
            if (light.value > 0.001f) {
                val radius = maxOf(size.height * 1.3f, 56.dp.toPx())
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(outline, Color.White.copy(alpha = 0.16f * light.value))
                drawOutline(
                    outline = outline,
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.22f * light.value), Color.Transparent),
                        center = finger,
                        radius = radius
                    )
                )
            }
        }
}

/** Material's press morph for glass: the corner goes from a pill to a rounded rectangle and back. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pressCorner(source: InteractionSource, rest: Dp, pressed: Dp = rest * 0.5f): Dp {
    val down by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        if (down) pressed else rest, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner"
    )
    return corner.coerceAtLeast(0.dp)
}
