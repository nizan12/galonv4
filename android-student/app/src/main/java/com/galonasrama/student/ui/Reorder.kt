package com.galonasrama.student.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * Rows put in order by their handles. The one held lifts and stays under the finger; the others
 * slide out of its way. For a short list: every row is composed, and all are 72 dp tall.
 */
@Composable
fun <T : Any> ReorderList(
    items: List<T>,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (item: T, handle: @Composable () -> Unit) -> Unit
) {
    val rowHeight = 72.dp
    val gap = 4.dp
    val step = with(LocalDensity.current) { (rowHeight + gap).toPx() }
    val haptics = LocalHapticFeedback.current
    var held by remember { mutableStateOf<T?>(null) }
    var top by remember { mutableFloatStateOf(0f) }
    val order by rememberUpdatedState(items)
    val move by rememberUpdatedState(onMove)

    Box(modifier.fillMaxWidth().height((rowHeight + gap) * items.size - gap)) {
        items.forEach { item ->
            key(item) {
                val index = items.indexOf(item)
                val on = held == item
                val slot by animateIntAsState((index * step).roundToInt(), spring(0.8f, 500f), label = "slot")
                val lift by animateDpAsState(if (on) 10.dp else 0.dp, label = "lift")
                val handle: @Composable () -> Unit = {
                    Icon(
                        Icons.Rounded.DragHandle, "Reorder",
                        Modifier
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Move up") {
                                        val i = order.indexOf(item)
                                        if (i > 0) move(i, i - 1)
                                        true
                                    },
                                    CustomAccessibilityAction("Move down") {
                                        val i = order.indexOf(item)
                                        if (i < order.lastIndex) move(i, i + 1)
                                        true
                                    }
                                )
                            }
                            .pointerInput(item, step) {
                                detectDragGestures(
                                    onDragStart = {
                                        top = order.indexOf(item) * step
                                        held = item
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = { held = null },
                                    onDragCancel = { held = null }
                                ) { change, drag ->
                                    change.consume()
                                    top = (top + drag.y).coerceIn(0f, step * order.lastIndex)
                                    val from = order.indexOf(item)
                                    val to = (top / step).roundToInt()
                                    if (to != from) move(from, to)
                                }
                            },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    Modifier
                        .zIndex(if (on) 1f else 0f)
                        .offset { IntOffset(0, if (on) top.roundToInt() else slot) }
                        .graphicsLayer {
                            shadowElevation = lift.toPx()
                            shape = SmoothShape(22.dp)
                            scaleX = 1f + lift.value / 500f
                            scaleY = scaleX
                        }
                        .fillMaxWidth()
                        .height(rowHeight),
                    propagateMinConstraints = true
                ) { row(item, handle) }
            }
        }
    }
}
