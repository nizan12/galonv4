package com.galonasrama.student.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.galonasrama.student.motion.Motion
import kotlin.math.roundToInt

/**
 * A card that lifts when held: the page goes soft behind it and a menu grows from its edge. [menu]
 * is given the way to close. Needs an [OverlayHost], like [LiquidMenu].
 */
@Composable
fun LiquidContextMenu(
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var present by remember { mutableStateOf(false) }
    // True once the overlay has drawn its copy. The card hides only then, or it blinks for a frame.
    var lifted by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val shown = remember { Animatable(0f, Motion.Fine) }
    val picture = rememberGraphicsLayer()
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // Sinks while the finger waits for the hold to count.
    val sink = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        sink.animateTo(if (pressed) 0.96f else 1f, spring(0.8f, if (pressed) 90f else 500f))
    }
    LaunchedEffect(open) {
        if (open) {
            present = true
            shown.animateTo(1f, spring(0.72f, 380f))
        } else if (present) {
            shown.animateTo(0f, spring(1f, 500f))
            present = false
            lifted = false
        }
    }
    Box(
        modifier
            // The whole card, also the part a scrolling page has cut off.
            .onGloballyPositioned { bounds = Rect(it.positionInWindow(), it.size.toSize()) }
            .graphicsLayer {
                scaleX = sink.value
                scaleY = sink.value
            }
            .drawWithContent {
                picture.record { this@drawWithContent.drawContent() }
                if (!lifted) drawLayer(picture)
            }
            .combinedClickable(
                source, indication = null, onLongClickLabel = "Open menu",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    open = true
                },
                onClick = onClick
            ),
        propagateMinConstraints = true
    ) { content() }

    if (present) {
        val body by rememberUpdatedState(menu)
        GlassOverlay { backdrop ->
            BackHandler(open) { open = false }
            var origin by remember { mutableStateOf(Offset.Zero) }
            var area by remember { mutableStateOf(IntSize.Zero) }
            var card by remember { mutableStateOf(IntSize.Zero) }
            val density = LocalDensity.current
            val edge = with(density) { 24.dp.toPx() }
            val gap = with(density) { 10.dp.toPx() }
            val at = bounds.translate(-origin)
            // Card and menu have to fit together: the card moves up as far as the menu needs.
            val below = at.bottom + gap + card.height <= area.height - edge
            val above = !below && at.top - gap - card.height >= edge
            val rise = if (below || above) 0f else at.bottom + gap + card.height - (area.height - edge)
            val top = if (above) at.top - gap - card.height else at.bottom - rise + gap
            val left = (if (at.center.x > area.width / 2f) at.right - card.width else at.left)
                .coerceIn(edge, maxOf(edge, area.width - card.width - edge))
            Box(
                Modifier.fillMaxSize()
                    .onGloballyPositioned { origin = it.positionInWindow() }
                    .onSizeChanged { area = it }
                    .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { open = false } } else Modifier)
            )
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) }
                    .liquidGlass(backdrop, 0.dp, Color.Black.copy(alpha = 0.3f), GlassStyle.Frosted)
            )
            Box(
                Modifier
                    .size(with(density) { at.width.toDp() }, with(density) { at.height.toDp() })
                    .graphicsLayer {
                        val p = shown.value
                        translationX = at.left
                        translationY = at.top - rise * p
                        // From however far the finger has it pressed in, so lifting starts where it is.
                        scaleX = sink.value + (1.03f - sink.value) * p
                        scaleY = scaleX
                    }
                    .drawBehind {
                        // Not before the overlay knows where it is: the copy would be drawn astray.
                        if (area == IntSize.Zero) return@drawBehind
                        drawLayer(picture)
                        lifted = true
                    }
            )
            Box(
                Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .onSizeChanged { card = it }
                    .graphicsLayer {
                        val p = shown.value
                        transformOrigin = TransformOrigin(if (left < at.left - 1f) 1f else 0f, if (above) 1f else 0f)
                        scaleX = 0.4f + 0.6f * p
                        scaleY = scaleX
                        alpha = if (card == IntSize.Zero) 0f else (p * 1.6f).coerceIn(0f, 1f)
                    }
                    .liquidGlass(
                        backdrop, 28.dp, glassFill(MaterialTheme.colorScheme.surfaceContainer, 0.78f),
                        GlassStyle.Frosted, moving = { shown.value }
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(Modifier.width(260.dp).padding(vertical = 10.dp)) { body { open = false } }
            }
        }
    }
}
