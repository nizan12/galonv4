package com.galonasrama.student.glass

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.Icons
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.galonasrama.student.motion.Motion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Heights a sheet rests at, as shares of the screen. */
private const val Medium = 0.52f
private const val Large = 0.92f

/**
 * An iOS sheet: rises from the bottom on one spring, rests at a medium or large detent, follows the
 * finger and keeps its speed when let go. At medium it is glass, dense enough that nothing behind competes with the words; at large it is
 * solid, because a full page of text needs a steady ground.
 *
 * It lives in the same window as the page (not a Dialog), so it can refract what is behind it.
 * [onProgress] reports 0..1 for how far the page behind should step back.
 */
@Composable
fun LiquidSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: GlassBackdrop,
    title: String,
    onProgress: (Float) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    // Shown share of the screen height.
    val shown = remember { Animatable(0f, Motion.Fine) }
    var present by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(visible) {
        if (visible) {
            present = true
            shown.animateTo(Medium, Motion.sheet())
        } else if (present) {
            shown.animateTo(0f, Motion.sheet())
            present = false
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { (shown.value / Medium).coerceIn(0f, 1f) }.collect { onProgress(it) }
    }
    if (!present) return

    PredictiveBackHandler(enabled = visible) { events ->
        val start = shown.value
        try {
            events.collect { shown.snapTo(start * (1f - 0.12f * it.progress)) }
            onDismiss()
        } catch (e: CancellationException) {
            scope.launch { shown.animateTo(start, Motion.sheet()) }
            throw e
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenHeight = maxHeight
        val screen = with(LocalDensity.current) { screenHeight.toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = 0.32f * (shown.value / Medium).coerceIn(0f, 1f)) }
                // A sheet on its way out lets taps through, so it can be called back at once.
                .then(if (visible) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } } else Modifier)
        )
        val solid = MaterialTheme.colorScheme.surfaceContainerLow
        // The sheet's own surface, kept apart so the glass button on it has the sheet to bend.
        val surface = rememberGlassBackdrop()
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, ((Large - shown.value) * screen).roundToInt()) }
                // A tablet gets a sheet in the middle, not one stretched from edge to edge.
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .height(screenHeight * Large)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        val next = shown.value - delta / screen
                        // Past the top detent the sheet resists.
                        val damped = if (next > Large) shown.value - delta / screen * 0.15f else next
                        scope.launch { shown.snapTo(damped) }
                    },
                    onDragStopped = { velocity ->
                        // Where a flick would carry it, then the nearest resting height to that.
                        val projected = shown.value - velocity / screen * 0.18f
                        val target = listOf(0f, Medium, Large).minBy { abs(it - projected) }
                        if (target == 0f) {
                            onDismiss()
                        } else {
                            shown.animateTo(target, Motion.sheet(), initialVelocity = -velocity / screen)
                        }
                    }
                )
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics {
                    paneTitle = title
                    dismiss { onDismiss(); true }
                }
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .glassBackdrop(surface, Color.Transparent)
                    .liquidGlass(backdrop, 32.dp, solid.copy(alpha = 0.98f), GlassStyle.Frosted)
                    .drawBehind {
                        val t = ((shown.value - Medium) / (Large - Medium)).coerceIn(0f, 1f)
                        drawRoundRect(solid.copy(alpha = t), cornerRadius = CornerRadius(32.dp.toPx()))
                    }
            )
            Column {
            // Grabber: shows the sheet can be dragged; a tap switches detent.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            scope.launch {
                                shown.animateTo(if (shown.value > (Medium + Large) / 2) Medium else Large, Motion.sheet())
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(36.dp, 5.dp)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), CircleShape)
                )
            }
            // Title in the middle of the sheet, the way out at its right.
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp)) {
                Text(
                    title,
                    Modifier.align(Alignment.Center).padding(horizontal = 60.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                GlassIconButton(Icons.Rounded.Close, "Close", surface, Modifier.align(Alignment.CenterEnd)) { onDismiss() }
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).navigationBarsPadding()) { content() }
            }
        }
    }
}
