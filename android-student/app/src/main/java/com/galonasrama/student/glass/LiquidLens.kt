package com.galonasrama.student.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The droplet that lifts off a control under the finger, the same one the tab bar uses:
 * record the control with [lensSource], then lay a [LiquidLens] over it.
 */

/** Where a lens sits, in the pixels of the control under it, and its corner radius. */
class LensShape(val rect: Rect, val radius: Float = rect.minDimension / 2f)

/**
 * 0 at rest, 1 lifted, on the tab bar's springs. A quick tap still lifts most of the way,
 * so the droplet is seen. Read the result while drawing.
 */
@Composable
fun rememberLift(held: Boolean): () -> Float {
    val lift = remember { Animatable(0f, 0.001f) }
    LaunchedEffect(held) {
        if (held) {
            lift.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 380f))
        } else {
            if (lift.value > 0.001f && lift.value < 0.7f) lift.animateTo(0.7f, spring(1f, 1200f))
            lift.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f))
        }
    }
    return { lift.value }
}

/**
 * Records a control for its lens while drawing it as usual. [under] is the colour of the surface the
 * control lies on; it is painted into the recording only, a margin past the control, so the droplet
 * looks through an unbroken surface the way the tab bar's looks through its capsule.
 */
fun Modifier.lensSource(source: GlassBackdrop, under: Color): Modifier = this
    .onGloballyPositioned {
        source.coordinates = it
        source.position = it.positionInWindow()
    }
    .drawWithContent {
        // Measured out here: asking the recording scope for density recurses without end.
        val margin = 32.dp.toPx()
        source.fill = under
        source.layer.record {
            drawRect(under, Offset(-margin, -margin), Size(size.width + margin * 2, size.height + margin * 2))
            this@drawWithContent.drawContent()
        }
        drawContent()
    }

/**
 * [lensSource] for a control that floats over content: what lies past it is the [page] itself, not
 * one colour, so the part of the lens hanging outside shows the page.
 */
fun Modifier.lensSourceOver(source: GlassBackdrop, page: GlassBackdrop): Modifier = this
    .onGloballyPositioned {
        source.coordinates = it
        source.position = it.positionInWindow()
    }
    .drawWithContent {
        val shift = page.offsetFrom(source.coordinates, source.position)
        source.fill = page.fill
        source.layer.record {
            translate(shift.x, shift.y) { drawLayer(page.layer) }
            this@drawWithContent.drawContent()
        }
        drawContent()
    }

/** Lays the lens over the control. It may grow up to [bleed] past the control's edges. */
@Composable
fun BoxScope.LiquidLens(
    source: GlassBackdrop,
    lift: () -> Float,
    bleed: Dp = 16.dp,
    style: GlassStyle = GlassStyle.Lens,
    shape: Density.(control: Size) -> LensShape
) {
    val light = isLightSurface()
    val renderer = remember(light) { LiquidGlassRenderer(light) }
    val layer = rememberGraphicsLayer()
    val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.06f)
    var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var position by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
                val b = bleed.roundToPx()
                val placeable = measurable.measure(
                    Constraints.fixed(constraints.maxWidth + b * 2, constraints.maxHeight + b * 2)
                )
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-b, -b) }
            }
            .onGloballyPositioned { own = it; position = it.positionInWindow() }
            .drawBehind {
                val glassy = lift().coerceIn(0f, 1f)
                if (glassy < 0.02f) return@drawBehind
                val b = bleed.roundToPx().toFloat()
                val at = shape(Size(size.width - b * 2, size.height - b * 2))
                // The optics carry the motion. Fading a magnified copy over the control would show it twice,
                // so alpha only covers the first sliver, where the two still coincide.
                layer.alpha = (glassy / 0.15f).coerceAtMost(1f)
                with(renderer) {
                    draw(
                        source,
                        layer,
                        source.offsetFrom(own, position),
                        listOf(GlassShape(at.rect.translate(b, b), at.radius, tint)),
                        style,
                        lifted = true,
                        lift = glassy
                    )
                }
            }
    )
}

/** A lens that wells up over a small control while it is pressed; [show] lifts it without a press. */
@Composable
fun LensPress(
    pressed: InteractionSource?,
    modifier: Modifier = Modifier,
    under: Color = MaterialTheme.colorScheme.surfaceContainer,
    grow: Dp = 7.dp,
    show: Boolean = false,
    content: @Composable () -> Unit
) {
    val source = rememberGlassBackdrop()
    val down = pressed?.collectIsPressedAsState()?.value == true
    val lift = rememberLift(down || show)
    Box(modifier.liquidTug(maxX = 6.dp, maxY = 5.dp, grab = true)) {
        Box(Modifier.lensSource(source, under)) { content() }
        // Bent gently: small marks sit right in the rim, and a hard bend smears them into a thick ring.
        LiquidLens(source, lift, style = GlassStyle.Lens.copy(refraction = 0.25f, zoom = 1.12f)) { size ->
            val g = grow.toPx() * lift()
            LensShape(Rect(-g, -g, size.width + g, size.height + g))
        }
    }
}
