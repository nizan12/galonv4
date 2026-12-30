package com.galonasrama.student.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp

/*
 * A card that becomes the screen. The card (ZoomSource) stays where it is and is hidden; the new
 * screen starts in the card's place and size and grows to the window, and back into the card.
 * Parts named with zoomShared travel from their spot on the card to their spot on the screen.
 */

/** A card that can open into a screen: where it is, its picture, and its named parts. */
internal class ZoomAnchor {
    var coordinates: LayoutCoordinates? = null
    var picture: GraphicsLayer? = null
    var origin = Offset.Zero
    // Measured at layout, not while drawing: a pressed card is swollen for a moment, and positions
    // read then drift as the swell eases, which shows as text moving on its own.
    val parts = mutableStateMapOf<String, Rect>()
    /** Each part drawn on the card, for the screen's twin to turn into before it lands. */
    val drawings = HashMap<String, GraphicsLayer>()
}

/** The screen that is growing out of a card, or shrinking into it. */
@Stable
internal class ZoomScreen(val navigator: Navigator, val id: String) {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)
    val anchor: ZoomAnchor? get() = navigator.anchors[id]

    /** Where the card is, in the stack's own coordinates; null when it is not on the page. */
    fun card(): Rect? {
        val root = navigator.root?.takeIf { it.isAttached } ?: return null
        val card = anchor?.coordinates?.takeIf { it.isAttached } ?: return null
        return Rect(root.localPositionOf(card, Offset.Zero), card.size.toSize())
    }

    /** The screen while the back gesture holds it: a little smaller, leaning with the finger. */
    fun held(size: Size): Rect {
        val g = navigator.peek.value
        val scale = 1f - 0.14f * g
        val w = size.width * scale
        val h = size.height * scale
        val x = (size.width - w) / 2f + navigator.peekSide * size.width * 0.04f * g
        val y = (size.height - h) / 2f + (navigator.peekDrag * 0.12f).coerceIn(-size.height * 0.05f, size.height * 0.05f) * g
        return Rect(Offset(x, y), Size(w, h))
    }

    /** The window the screen is seen through now. */
    fun window(size: Size): Rect {
        val away = navigator.away.value
        val from = held(size)
        // Without its card (scrolled away) it shrinks to the middle and fades.
        val to = card() ?: Rect(Offset(size.width * 0.1f, size.height * 0.1f), Size(size.width * 0.8f, size.height * 0.8f))
        return lerp(from, to, away)
    }
}

internal sealed interface ZoomSide {
    class Card(val anchor: ZoomAnchor, val id: String, val navigator: Navigator) : ZoomSide
    class Screen(val zoom: ZoomScreen) : ZoomSide
}

internal val LocalZoom = compositionLocalOf<ZoomSide?> { null }

/** 0 below [from], 1 above [to], eased between. */
internal fun ramp(x: Float, from: Float, to: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Wraps the card that opens with `navigator.push(Route(key, from = id))`. [id] names this card,
 * so two cards that lead to the same screen need two ids.
 */
@Composable
fun ZoomSource(navigator: Navigator, id: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val anchor = remember(navigator, id) { ZoomAnchor().also { navigator.anchors[id] = it } }
    val picture = rememberGraphicsLayer()
    anchor.picture = picture
    Box(
        modifier
            .onGloballyPositioned { anchor.coordinates = it; anchor.origin = it.positionInRoot() }
            .drawWithContent {
                // Recorded even while hidden: the screen borrows this picture at the card's end.
                picture.record { this@drawWithContent.drawContent() }
                if (navigator.stack.none { it.from == id }) {
                    picture.alpha = 1f
                    drawLayer(picture)
                }
            },
        propagateMinConstraints = true
    ) {
        val side = remember(anchor) { ZoomSide.Card(anchor, id, navigator) }
        CompositionLocalProvider(LocalZoom provides side) { content() }
    }
}

/** A part both the card and the screen have (the icon, the title): it travels between them. */
fun Modifier.zoomShared(name: String): Modifier = composed {
    when (val side = LocalZoom.current) {
        null -> Modifier
        is ZoomSide.Card -> {
            val drawing = rememberGraphicsLayer()
            side.anchor.drawings[name] = drawing
            Modifier
                .onGloballyPositioned { side.anchor.parts[name] = Rect(it.positionInRoot(), it.size.toSize()) }
                // Outside what is recorded: hidden here, the recording stays whole for the screen.
                .graphicsLayer { alpha = if (side.navigator.stack.any { it.from == side.id }) 0f else 1f }
                .drawWithContent {
                    drawing.record { this@drawWithContent.drawContent() }
                    drawing.alpha = 1f
                    drawLayer(drawing)
                }
        }
        is ZoomSide.Screen -> {
            val zoom = side.zoom
            val own = remember { mutableStateOf<LayoutCoordinates?>(null) }
            val mine = rememberGraphicsLayer()
            Modifier
                .onGloballyPositioned { own.value = it }
                .graphicsLayer {
                    val navigator = zoom.navigator
                    val away = navigator.away.value
                    val moving = navigator.isZooming(zoom.id) && (away != 0f || navigator.peek.value != 0f)
                    val screen = zoom.coordinates?.takeIf { it.isAttached }
                    val here = own.value?.takeIf { it.isAttached }
                    val card = zoom.card()
                    val anchor = zoom.anchor
                    val there = anchor?.parts?.get(name)
                    if (!moving || screen == null || here == null || card == null || anchor == null || there == null) return@graphicsLayer

                    // Both ends in window terms, then back into the shrunken screen this part sits in.
                    val full = screen.size.toSize()
                    val window = zoom.window(full)
                    val held = zoom.held(full)
                    val s = window.width / full.width
                    val s0 = held.width / full.width
                    // Where the part is drawn, which a layer of its own (a collapsed title) may have
                    // moved and resized: [k] is that resize.
                    val at = screen.localPositionOf(here, Offset.Zero)
                    val far = screen.localPositionOf(here, Offset(here.size.width.toFloat(), here.size.height.toFloat()))
                    val k = (far.x - at.x) / here.size.width
                    if (k <= 0f) return@graphicsLayer
                    val half = Offset(here.size.width / 2f, here.size.height / 2f)
                    // One straight line from its place in the header to its place on the card, and one
                    // straight change of size, both on the window's own clock. Anything else (a curve,
                    // a size tied to the window's width) passes its target and comes back: a bounce.
                    val start = held.topLeft + (at + far) / 2f * s0
                    val end = card.topLeft + (there.center - anchor.origin)
                    val x = lerp(start.x, end.x, away)
                    val y = lerp(start.y, end.y, away)
                    // By width: the same words at two type sizes differ in width exactly as in size,
                    // while their line heights do not.
                    val scale = lerp(s0 * k, there.width / here.size.width, away) / s / k
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = ((x - window.left) / s - at.x) / k - half.x * scale
                    translationY = ((y - window.top) / s - at.y) / k - half.y * scale
                    scaleX = scale
                    scaleY = scale
                }
                // Near the card the header's text turns into the card's own, while both still move:
                // swapped at the landing instead, the difference between two type sizes ticks.
                .drawWithContent {
                    val navigator = zoom.navigator
                    val card = zoom.anchor?.drawings?.get(name)?.takeIf { !it.isReleased && it.size.width > 0 }
                    val t = if (card != null && navigator.isZooming(zoom.id)) ramp(navigator.away.value, 0.45f, 0.85f) else 0f
                    if (card == null || t == 0f) {
                        drawContent()
                        return@drawWithContent
                    }
                    mine.record { this@drawWithContent.drawContent() }
                    mine.alpha = 1f - t
                    drawLayer(mine)
                    card.alpha = t
                    val fit = size.width / card.size.width
                    withTransform({
                        translate(0f, (size.height - card.size.height * fit) / 2f)
                        scale(fit, fit, Offset.Zero)
                    }) { drawLayer(card) }
                }
        }
    }
}

/** Everything on the screen that the card does not have: it fades in as the screen grows. */
fun Modifier.zoomContent(): Modifier = composed {
    val zoom = (LocalZoom.current as? ZoomSide.Screen)?.zoom ?: return@composed Modifier
    Modifier.graphicsLayer {
        alpha = if (zoom.navigator.isZooming(zoom.id)) 1f - ramp(zoom.navigator.away.value, 0f, 0.55f) else 1f
    }
}
