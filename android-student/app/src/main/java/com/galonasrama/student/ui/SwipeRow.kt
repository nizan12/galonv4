package com.galonasrama.student.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class RowAction(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

/** The corners a swiped list gives its row. [ListRow] takes it in place of its own. */
val LocalRowShape = compositionLocalOf<Shape?> { null }

/** How far one row is pulled aside, and how much of its place it still holds. */
@Stable
private class SwipeState(entering: Boolean) {
    val offset = Animatable(0f, 0.5f)
    val room = Animatable(if (entering) 0f else 1f)
    /** The distance that uncovers the buttons. */
    var open by mutableFloatStateOf(1f)
    /** Set as the row flies out: the buttons go with it, not after it. */
    var leaving by mutableStateOf(false)
    /** 0 in its block, 1 free of it: the row's corners and its neighbours' follow this. */
    val free by derivedStateOf { (abs(offset.value) / open).coerceIn(0f, 1f) }
}

/**
 * A grouped list whose rows slide aside to show round buttons. The pulled row rounds off into a card
 * of its own, and the rows it parts from round off where they meet it. Flicked or dragged most of the
 * way, a row does its last action: it flies out, the list closes up and the corners settle to the new
 * first and last. A screen reader is offered the same actions on the row itself.
 */
@Composable
fun <T : Any> SwipeList(
    items: List<T>,
    key: (T) -> Any,
    actions: (T) -> List<RowAction>,
    modifier: Modifier = Modifier,
    row: @Composable (T) -> Unit
) {
    val states = remember { HashMap<Any, SwipeState>() }
    val started = remember { booleanArrayOf(false) }
    val keys = items.map(key)
    states.keys.retainAll(keys.toSet())
    // A row that joins a list already on screen grows in.
    val rows = keys.map { states.getOrPut(it) { SwipeState(entering = started[0]) } }
    started[0] = true

    Column(modifier.fillMaxWidth()) {
        items.forEachIndexed { i, item ->
            key(keys[i]) {
                val above = rows.getOrNull(i - 1)
                val below = rows.getOrNull(i + 1)
                // Next to the end row, its leaving (or coming) makes this one the end.
                fun meets(other: SwipeState?, end: Boolean): Float = when {
                    other == null -> 1f
                    end -> maxOf(other.free, 1f - other.room.value)
                    else -> other.free * other.room.value
                }
                val own = rows[i]
                val top = maxOf(own.free, meets(above, i == 1))
                val bottom = maxOf(own.free, meets(below, i == items.size - 2))
                val shape = SmoothShape(lerp(6.dp, 22.dp, top), lerp(6.dp, 22.dp, bottom))
                SwipeRow(own, actions(item), last = i == items.lastIndex) {
                    CompositionLocalProvider(LocalRowShape provides shape) { row(item) }
                }
            }
        }
    }
}

@Composable
private fun SwipeRow(state: SwipeState, actions: List<RowAction>, last: Boolean, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val offset = state.offset
    val room = state.room
    val width = remember { floatArrayOf(1f) }
    // Where the finger has the row. Moves arrive faster than the animatable takes them.
    val pulled = remember { floatArrayOf(0f) }
    val open = with(density) { (64.dp * actions.size + 8.dp).toPx() }
    state.open = open
    val latest by rememberUpdatedState(actions)
    fun settle(to: Float, velocity: Float = 0f) = scope.launch {
        offset.animateTo(to, spring(dampingRatio = 0.82f, stiffness = 420f), initialVelocity = velocity)
    }
    fun far(at: Float) = -at > maxOf(width[0] * 0.55f, open * 1.2f)
    fun leave(action: RowAction, velocity: Float = 0f) = scope.launch {
        state.leaving = true
        // Well past its own width, so no corner of it is left in the page's margin.
        offset.animateTo(-width[0] * 1.25f, tween(180, easing = FastOutLinearInEasing), initialVelocity = velocity)
        room.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        action.onClick()
        // Still here two frames later: the action kept the row, so it comes back.
        withFrameNanos { }
        withFrameNanos { }
        offset.snapTo(0f)
        state.leaving = false
        room.animateTo(1f)
    }
    // Once, for a row that came in closed.
    LaunchedEffect(state) {
        if (room.value < 1f) room.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }

    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                clip = room.value < 1f
                alpha = room.value.coerceIn(0f, 1f)
            }
            // The gap under the row closes with it.
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints)
                val gap = if (last) 0 else 2.dp.roundToPx()
                layout(placed.width, ((placed.height + gap) * room.value).roundToInt()) { placed.place(0, 0) }
            }
            .onSizeChanged { width[0] = it.width.toFloat() }
            .semantics {
                customActions = actions.map { CustomAccessibilityAction(it.label) { it.onClick(); true } }
            }
    ) {
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEachIndexed { i, action ->
                Box(
                    Modifier.size(56.dp)
                        // Each button swells up as the row uncovers it, the outermost first.
                        .graphicsLayer {
                            val space = (-offset.value - 64.dp.toPx() * (actions.lastIndex - i)) / 64.dp.toPx()
                            val s = space.coerceIn(0f, 1f)
                            scaleX = 0.5f + 0.5f * s
                            scaleY = scaleX
                            val gone = (-offset.value - state.open) / (width[0] - state.open)
                            alpha = if (state.leaving) s * (1f - gone * 1.4f).coerceIn(0f, 1f) else s
                        }
                        .clip(CircleShape)
                        .background(action.color)
                        .clickable(onClickLabel = action.label) { leave(action) },
                    contentAlignment = Alignment.Center
                ) { Icon(action.icon, action.label, Modifier.size(24.dp), tint = Color.White) }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .draggable(
                    rememberDraggableState { delta ->
                        val was = far(pulled[0])
                        // Rightwards past rest it only gives a little.
                        val next = pulled[0] + if (pulled[0] + delta > 0f) delta * 0.2f else delta
                        pulled[0] = next
                        scope.launch { offset.snapTo(next) }
                        if (was != far(next)) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    Orientation.Horizontal,
                    onDragStarted = { pulled[0] = offset.value },
                    onDragStopped = { velocity ->
                        when {
                            // Where a flick would carry it counts, not only where the finger let go.
                            far(pulled[0] + velocity * 0.2f) -> leave(latest.last(), velocity)
                            pulled[0] + velocity * 0.15f < -open / 2 -> settle(-open, velocity)
                            else -> settle(0f, velocity)
                        }
                    }
                )
        ) { content() }
    }
}
