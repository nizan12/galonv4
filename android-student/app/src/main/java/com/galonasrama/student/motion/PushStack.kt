package com.galonasrama.student.motion

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import com.galonasrama.student.ui.SmoothShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.abs
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.BackEventCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * [from] names the [ZoomSource] the screen grows out of. Without it, [modal] routes rise from the
 * bottom and the rest push in from the side.
 */
data class Route(val key: String, val modal: Boolean = false, val from: String? = null)

@Stable
class Navigator internal constructor(initial: List<Route>, private val scope: CoroutineScope) {
    var stack by mutableStateOf(initial)
        private set

    /** How far the top screen is from its resting place: 0 shown, 1 gone. */
    internal val away = Animatable(0f, Motion.Fine)

    /** How far a back gesture holds a zoomed screen, 0..1, and which way the finger leans it. */
    internal val peek = Animatable(0f, Motion.Fine)
    internal var peekSide = 0f
    internal var peekDrag = 0f

    /** The cards that can open into a screen, and the box all screens are laid in. */
    internal val anchors = HashMap<String, ZoomAnchor>()
    internal var root: LayoutCoordinates? = null

    /** True while the screen on top is the one that grew out of [id]. */
    internal fun isZooming(id: String) = stack.last().from == id

    // A tap or a back press never waits for a transition: it cuts the one under way short. Dropping it
    // instead left a card that lit up under the finger and then did nothing.
    private var motion: Job? = null
    private var leaving = false

    /** Stops the transition under way; a screen already on its way out is gone at once. */
    internal fun settle() {
        motion?.cancel()
        if (leaving) {
            leaving = false
            stack = stack.dropLast(1)
        }
    }

    fun push(route: Route) {
        if (!leaving && stack.last() == route) return
        settle()
        if (stack.last() == route) return
        motion = scope.launch {
            peek.snapTo(0f)
            away.snapTo(1f)
            stack = stack + route
            // Composing a new screen takes longer than a frame. Let it finish off screen first, or
            // the spring's clock runs on meanwhile and the slide starts with a jump.
            withFrameNanos {}
            withFrameNanos {}
            away.animateTo(0f, if (route.from != null) Motion.grow() else Motion.push())
        }
    }

    fun pop() {
        val cut = leaving
        settle()
        motion = scope.launch {
            if (cut) away.snapTo(0f)
            leave()
        }
    }

    /** Finishes a back gesture from wherever the finger left the screen. */
    internal fun finishPop() {
        motion?.cancel()
        motion = scope.launch { leave() }
    }

    private suspend fun leave() {
        if (stack.size < 2) {
            away.animateTo(0f, Motion.push())
            return
        }
        leaving = true
        away.animateTo(1f, if (stack.last().from != null) Motion.shrink() else Motion.push())
        leaving = false
        stack = stack.dropLast(1)
        away.snapTo(0f)
        peek.snapTo(0f)
    }
}

@Composable
fun rememberNavigator(start: String): Navigator {
    val scope = rememberCoroutineScope()
    return rememberSaveable(
        saver = listSaver(
            save = { nav -> nav.stack.map { (if (it.modal) "^" else "") + it.key + (it.from?.let { from -> "~$from" } ?: "") } },
            restore = { saved ->
                Navigator(
                    saved.map {
                        val body = it.removePrefix("^")
                        Route(body.substringBefore('~'), it.startsWith("^"), body.substringAfter('~', "").ifEmpty { null })
                    },
                    scope
                )
            }
        )
    ) { Navigator(listOf(Route(start)), scope) }
}

/**
 * The iOS push: the new screen slides over from the right while the one beneath drifts a third of
 * the way left and dims. The system back gesture drives the same animation with the finger, and
 * letting go either finishes it or springs it back. Modal routes do the same from the bottom.
 */
@Composable
fun PushStack(navigator: Navigator, modifier: Modifier = Modifier, screen: @Composable (String) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val stack = navigator.stack
    val top = stack.last()

    PredictiveBackHandler(enabled = stack.size > 1) { events ->
        try {
            navigator.settle()
            var startY = Float.NaN
            events.collect {
                if (navigator.stack.last().from == null) {
                    navigator.away.snapTo(it.progress * 0.9f)
                } else {
                    // A zoomed screen is held, not yet sent home: it flies to its card on release.
                    if (startY.isNaN()) startY = it.touchY
                    navigator.peekSide = if (it.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                    navigator.peekDrag = it.touchY - startY
                    navigator.peek.snapTo(it.progress)
                }
            }
            // Runs on the navigator's scope: popping disables this handler, which would cancel it.
            navigator.finishPop()
        } catch (e: CancellationException) {
            scope.launch { navigator.away.animateTo(0f, Motion.push()) }
            scope.launch { navigator.peek.animateTo(0f, Motion.push()) }
            throw e
        }
    }

    Box(modifier.fillMaxSize().onGloballyPositioned { navigator.root = it }) {
        // Only the top screen and the one under it are ever composed.
        stack.takeLast(2).forEach { route ->
            val isTop = route == top
            // The dimming is its own layer: drawn on the screen beneath, it would redraw that whole
            // screen, glass and all, on every frame.
            if (isTop && stack.size > 1) {
                key("scrim") {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = 0.18f * (1f - navigator.away.value.coerceIn(0f, 1f))
                            }
                            .background(Color.Black)
                    )
                }
            }
            key(route.key) {
                if (route.from != null) {
                    ZoomedScreen(navigator, route, isTop) {
                        saved.SaveableStateProvider(route.key) { screen(route.key) }
                    }
                } else Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val away = navigator.away.value
                            // While it moves, a screen is one cached picture that only slides.
                            compositingStrategy =
                                if (away > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                            // A screen wholly covered is not drawn.
                            if (!isTop && away == 0f && navigator.peek.value == 0f) alpha = 0f
                            // Under a zoomed screen nothing moves: its card must stay put.
                            if (isTop) {
                                if (route.modal) translationY = away * size.height
                                else translationX = away * size.width
                                if (stack.size > 1 && away > 0f) shadowElevation = 24.dp.toPx()
                            } else if (top.from != null) {
                                compositingStrategy = CompositingStrategy.Auto
                            } else if (top.modal) {
                                val scale = 0.93f + 0.07f * away
                                scaleX = scale
                                scaleY = scale
                            } else {
                                translationX = -(1f - away) * size.width * 0.3f
                            }
                        }
                        .background(MaterialTheme.colorScheme.background)
                        // The screen on top takes every touch; none fall through.
                        .pointerInput(Unit) {}
                ) {
                    saved.SaveableStateProvider(route.key) { screen(route.key) }
                }
            }
        }
    }
}

/**
 * A screen that grew out of a card: a window on it that runs from the whole display to the card's
 * rect, the screen scaled to the window's width inside it, and the card's picture at the far end.
 */
@Composable
private fun ZoomedScreen(navigator: Navigator, route: Route, isTop: Boolean, content: @Composable () -> Unit) {
    val zoom = remember(navigator, route) { ZoomScreen(navigator, route.from!!) }
    val background = MaterialTheme.colorScheme.background
    val card = MaterialTheme.colorScheme.surfaceContainer
    val edge = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    fun moving() = isTop && (navigator.away.value != 0f || navigator.peek.value != 0f)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (!moving()) return@graphicsLayer
                val away = navigator.away.value
                val window = zoom.window(size)
                val open = 32.dp.toPx()
                // Square again as it comes to rest, so the spring's long tail shows no corners.
                val rounded = ramp(abs(away) + navigator.peek.value, 0f, 0.06f)
                val radius = lerp(open * rounded, 22.dp.toPx(), away.coerceIn(0f, 1f))
                clip = true
                shape = object : Shape {
                    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
                        Outline.Generic(density.squircle(window, radius, layoutDirection))
                }
                if (zoom.card() == null) alpha = 1f - ramp(away, 0.4f, 1f)
            }
            .drawWithContent {
                if (!moving()) {
                    drawRect(background)
                    drawContent()
                    return@drawWithContent
                }
                val away = navigator.away.value
                val window = zoom.window(size)
                val near = away.coerceIn(0f, 1f)
                // The same squircle as the card, so nothing changes shape when one hands over to the other.
                val round = lerp(32.dp.toPx(), 22.dp.toPx(), near)
                // The window turns into the card's surface early, so the card's picture sits on its
                // own colour and only what is written on it shows.
                drawRect(lerp(background, card, ramp(away, 0f, 0.4f)))
                val picture = zoom.anchor?.picture?.takeIf { !it.isReleased && zoom.card() != null }
                // Only at the very end: earlier it shows as a second card inside the window, under the title.
                val alpha = ramp(away, 0.82f, 1f)
                if (picture != null && alpha > 0f && picture.size.width > 0) {
                    picture.alpha = alpha
                    // Drawn where the card is and at its size, never moved or scaled: the window closes
                    // onto it. Scaled with the window, the card's words would swell and shrink.
                    val at = zoom.card()!!.topLeft
                    val rim = 2.dp.toPx()
                    val inside = squircle(
                        Rect(at.x + rim, at.y + rim, at.x + picture.size.width - rim, at.y + picture.size.height - rim),
                        22.dp.toPx() - rim, layoutDirection
                    )
                    clipPath(inside) { translate(at.x, at.y) { drawLayer(picture) } }
                }
                // Last: the travelling parts must stay above the card's picture.
                drawContent()
                drawPath(
                    squircle(window, round, layoutDirection),
                    edge.copy(alpha = edge.alpha * ramp(away, 0f, 0.8f)), style = Stroke(2.dp.toPx())
                )
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!moving()) return@graphicsLayer
                    val window = zoom.window(size)
                    val s = window.width / size.width
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = window.left
                    translationY = window.top
                    scaleX = s
                    scaleY = s
                }
                // The screen takes every touch on itself; beside it, the page below is live again.
                .pointerInput(Unit) {}
                .onGloballyPositioned { zoom.coordinates = it }
        ) {
            CompositionLocalProvider(LocalZoom provides remember(zoom) { ZoomSide.Screen(zoom) }) { content() }
        }
    }
}

private fun Density.squircle(rect: Rect, radius: Float, direction: LayoutDirection): Path {
    val outline = SmoothShape(radius.toDp()).createOutline(rect.size, direction, this) as Outline.Generic
    return outline.path.apply { translate(rect.topLeft) }
}

