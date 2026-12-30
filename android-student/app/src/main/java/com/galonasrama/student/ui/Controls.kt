package com.galonasrama.student.ui

import androidx.compose.ui.unit.Density
import androidx.compose.ui.draw.drawBehind
import com.galonasrama.student.glass.stretchOf
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.liquidTug
import com.galonasrama.student.glass.GlassStyle
import com.galonasrama.student.glass.LensPress
import com.galonasrama.student.glass.LensShape
import com.galonasrama.student.glass.LiquidLens
import com.galonasrama.student.glass.lensSource
import com.galonasrama.student.glass.rememberGlassBackdrop
import com.galonasrama.student.glass.rememberLift
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Material's in-content controls with Apple forms. They sit in the content layer, so they are solid;
 * while held, a thumb or pill lifts into the same glass lens as the tab bar's droplet.
 * Colours all come from the Material colour scheme.
 */

/**
 * A thumb's colour, as the tab bar's pill has it: thinning evenly as the lens rises, back as it
 * settles. The thumb is the lens's own size all the way, so the two are one body going up and down.
 */
private fun thumbAlpha(lift: Float) = (1f - lift).coerceIn(0f, 1f)

/** A round shadow that fades with its thumb. Alpha is applied per draw, so nothing clips the tail. */
private fun Modifier.fadingShadow(elevation: Dp, opacity: () -> Float): Modifier = graphicsLayer {
    alpha = opacity()
    shadowElevation = elevation.toPx()
    shape = CircleShape
    clip = false
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/** Switch: a wide capsule whose thumb lifts into a lens while pressed, and can be dragged across. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val track by animateColorAsState(if (checked) scheme.primary else scheme.outlineVariant.copy(alpha = 0.55f), label = "track")
    val dragged by source.collectIsDraggedAsState()
    // Where the finger has carried the thumb, 0 to 1; null when it is not being dragged.
    var finger by remember { mutableStateOf<Float?>(null) }
    val at by animateFloatAsState(
        finger ?: if (checked) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 420f), 0.001f, label = "at"
    )
    val lift = rememberLift(pressed || dragged)
    val lens = rememberGlassBackdrop()
    val thumb = if (checked) scheme.onPrimary else Color.White
    val travel = with(LocalDensity.current) { 24.dp.toPx() }
    Box(
        modifier
            .liquidTug(maxX = 6.dp, maxY = 5.dp)
            .semantics { contentDescription = label }
            .toggleable(checked, source, indication = null, role = Role.Switch, onValueChange = onCheckedChange)
            .draggable(
                orientation = Orientation.Horizontal,
                interactionSource = source,
                state = rememberDraggableState { delta ->
                    finger = ((finger ?: 0f) + delta / travel).coerceIn(0f, 1f)
                },
                onDragStarted = { finger = if (checked) 1f else 0f },
                onDragStopped = {
                    val on = (finger ?: 0f) > 0.5f
                    finger = null
                    if (on != checked) onCheckedChange(on)
                }
            )
            .size(64.dp, 48.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.matchParentSize().lensSource(lens, scheme.surfaceContainer), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.size(64.dp, 30.dp).clip(CircleShape).background(track).border(softBorder(), CircleShape))
        }
        // A track this tall would flood the droplet. Drawn smaller in the middle and full size at the
        // rim, it shows the glass at its edges, as the slider's does, and the middle stays light.
        fun Density.drop(): Size {
            val up = lift().coerceAtLeast(0f)
            return Size(36.dp.toPx() + 18.dp.toPx() * up, 26.dp.toPx() + 14.dp.toPx() * up)
        }
        LiquidLens(lens, lift, style = GlassStyle.Lens.copy(refraction = 0.5f, zoom = 0.62f)) { size ->
            val (w, h) = drop()
            val x = 20.dp.toPx() + travel * at
            LensShape(Rect(Offset(x - w / 2f, (size.height - h) / 2f), Size(w, h)))
        }
        // Over the lens, which does not record it: under, it would stay hidden until the lens had gone.
        Box(
            Modifier
                .offset(x = 2.dp + 24.dp * at)
                .size(36.dp, 26.dp)
                .graphicsLayer {
                    val d = drop()
                    scaleX = d.width / size.width
                    scaleY = d.height / size.height
                }
                .fadingShadow(2.dp) { thumbAlpha(lift()) }
                .background(thumb, CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
        )
    }
}

/** Slider: a thin filled track and a capsule thumb that lifts into a lens. [steps] as Material. */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0
) {
    val scheme = MaterialTheme.colorScheme
    val change by rememberUpdatedState(onValueChange)
    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val span = range.endInclusive - range.start
    val share = ((value - range.start) / span).coerceIn(0f, 1f)
    fun valueAt(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        val snapped = if (steps > 0) (f * (steps + 1)).roundToInt() / (steps + 1f) else f
        return range.start + snapped * span
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .liquidTug(maxX = 8.dp, maxY = 6.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, range, steps)
                setProgress { change(it.coerceIn(range.start, range.endInclusive)); true }
            }
    ) {
        val thumbWidth = 38.dp
        val travel = maxWidth - thumbWidth
        val travelPx = with(LocalDensity.current) { travel.toPx() }
        val halfPx = with(LocalDensity.current) { thumbWidth.toPx() / 2f }
        // The finger's place along the travel, kept apart from the value so steps do not swallow drags.
        var finger by remember { mutableStateOf(0f) }
        val lift = rememberLift(held)
        val lens = rememberGlassBackdrop()
        // Where the thumb is drawn: on the tab bar's springs, close behind a finger and softer to rest.
        val at = remember { Animatable(share, 0.001f) }
        // Under a dragging finger it sits where the finger is: a spring restarted by every move never
        // gets under way, and the thumb would stand still until the finger did.
        LaunchedEffect(share, held, dragging) {
            if (dragging && steps == 0) at.snapTo(share)
            else at.animateTo(share, spring(dampingRatio = 0.8f, stiffness = if (held) 700f else 300f))
        }
        fun Density.drop(): Size {
            val up = lift().coerceAtLeast(0f)
            val stretch = stretchOf(at)
            return Size(
                thumbWidth.toPx() * (1f + 0.3f * stretch) + 18.dp.toPx() * up,
                24.dp.toPx() * (1f - 0.1f * stretch) + 16.dp.toPx() * up
            )
        }
        Box(
            Modifier
                .matchParentSize()
                // Lifted from the moment of touch. A scroll that takes the gesture changes nothing.
                .pointerInput(travelPx, range, steps) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        held = true
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (start != null) {
                            dragging = true
                            finger = (start.position.x - halfPx) / travelPx
                            change(valueAt(finger))
                            horizontalDrag(start.id) {
                                finger += it.positionChange().x / travelPx
                                it.consume()
                                change(valueAt(finger))
                            }
                        } else {
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && !up.pressed && !up.isConsumed) {
                                change(valueAt((up.position.x - halfPx) / travelPx))
                            }
                        }
                        dragging = false
                        held = false
                    }
                }
        )
        Box(Modifier.matchParentSize().lensSource(lens, scheme.surfaceContainer), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                    .background(scheme.outlineVariant.copy(alpha = 0.45f))
            ) {
                val fill = scheme.primary
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        drawRect(fill, size = Size(thumbWidth.toPx() / 2f + travelPx * at.value, size.height))
                    }
                )
            }
        }
        // A track this thin only reaches the rim if the rim bends hard; the middle stays flat.
        LiquidLens(lens, lift, bleed = 24.dp, style = GlassStyle.Lens.copy(refraction = 2.2f, zoom = 1f)) { size ->
            val (w, h) = drop()
            val x = halfPx + travelPx * at.value
            LensShape(Rect(Offset(x - w / 2f, (size.height - h) / 2f), Size(w, h)))
        }
        // Over the lens, which does not record it: under, it would stay hidden until the lens had gone.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((travelPx * at.value).roundToInt(), 0) }
                .size(thumbWidth, 24.dp)
                .graphicsLayer {
                    val d = drop()
                    scaleX = d.width / size.width
                    scaleY = d.height / size.height
                }
                .fadingShadow(3.dp) { thumbAlpha(lift()) }
                .background(Color.White, CircleShape)
        )
    }
}

/**
 * Segmented button, button group and text tabs: one track with a pill that slides to the choice.
 * Holding lifts the pill into a lens that rides under the finger, as on the tab bar.
 */
@Composable
fun GlassSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val select by rememberUpdatedState(onSelect)
    val count = options.size
    val at = remember { Animatable(selected.toFloat(), 0.001f) }
    var held by remember { mutableStateOf(false) }
    val lift = rememberLift(held)
    val lens = rememberGlassBackdrop()
    val pill = scheme.primary
    LaunchedEffect(selected, held) {
        if (!held) at.animateTo(selected.toFloat(), spring(dampingRatio = 0.8f, stiffness = 420f))
    }
    Box(
        modifier.fillMaxWidth().height(44.dp)
            .liquidTug(maxX = 8.dp, maxY = 6.dp)
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pad = 3.dp.toPx()
                    val slot = (size.width - pad * 2) / count
                    fun under(x: Float) = ((x - pad) / slot - 0.5f).coerceIn(0f, count - 1f)
                    var x = down.position.x
                    var travelled = 0f
                    fun follow() {
                        scope.launch { at.animateTo(under(x), spring(dampingRatio = 0.8f, stiffness = 700f)) }
                    }
                    val hold = scope.launch {
                        delay(100)
                        held = true
                        follow()
                    }
                    val released = drag(down.id) { change ->
                        x = change.position.x
                        travelled += abs(change.positionChange().x)
                        if (travelled > viewConfiguration.touchSlop) held = true
                        if (held) {
                            change.consume()
                            follow()
                        }
                    }
                    hold.cancel()
                    if (released) select(under(x).roundToInt())
                    held = false
                }
            }
    ) {
        Box(
            Modifier.matchParentSize().lensSource(lens, scheme.surfaceContainer).clip(CircleShape)
                .background(scheme.surfaceContainerHigh)
                .border(softBorder(), CircleShape).padding(3.dp)
        ) {
            // The labels twice: in grey and primary on the track, and in the pill's ink, clipped to the
            // pill. The pill fades as the lens rises; the ink changes over once, half way, so it never
            // passes through the colour of its ground.
            val labels: @Composable (Boolean) -> Unit = { onPill ->
                Row(Modifier.fillMaxSize()) {
                    options.forEachIndexed { i, name ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight().then(
                                if (onPill) {
                                    Modifier.clearAndSetSemantics {}
                                } else {
                                    Modifier
                                        .semantics { this.selected = i == selected }
                                        // For accessibility services; touches are handled by the gesture above.
                                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { select(i) }
                                }
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                name, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                                color = when {
                                    onPill -> scheme.onPrimary
                                    i == selected -> scheme.primary
                                    else -> scheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
            labels(false)
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val solid = (1f - lift()).coerceIn(0f, 1f)
                    val slot = size.width / count
                    val middle = Offset(slot * (at.value + 0.5f), size.height / 2f)
                    val half = Offset(slot, size.height) / 2f
                    val p = Rect(middle - half, middle + half)
                    val round = CornerRadius(p.minDimension / 2f)
                    drawRoundRect(pill.copy(alpha = solid), p.topLeft, p.size, round)
                    if (solid > 0.55f) clipPath(Path().apply { addRoundRect(RoundRect(p, round)) }) { this@drawWithContent.drawContent() }
                }
            ) { labels(true) }
        }
        LiquidLens(lens, lift, bleed = 24.dp, style = GlassStyle.Droplet) { size ->
            val pad = 3.dp.toPx()
            val slot = (size.width - pad * 2) / count
            val up = lift().coerceAtLeast(0f)
            val stretch = stretchOf(at)
            val w = slot * (1f + 0.25f * stretch) + 18.dp.toPx() * up
            val h = size.height - pad * 2 + 26.dp.toPx() * up
            val x = pad + slot * (at.value + 0.5f)
            LensShape(Rect(Offset(x - w / 2f, (size.height - h) / 2f), Size(w, h)))
        }
    }
}

/** Checkbox and radio button: a round mark, filled and ticked when chosen. */
@Composable
fun SelectMark(chosen: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (chosen) scheme.primary else Color.Transparent, label = "fill")
    // The row takes the touch, so the mark answers the change: it dips and springs back. No lens here,
    // a circle this small only looks smeared inside one.
    val size = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(chosen) }
    LaunchedEffect(chosen) {
        if (chosen != seen) {
            seen = chosen
            size.snapTo(0.8f)
            size.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
        }
    }
    Box(
        modifier.graphicsLayer { scaleX = size.value; scaleY = size.value }
            .size(26.dp).clip(CircleShape).background(fill)
            .border(1.5.dp, if (chosen) scheme.primary else scheme.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center
    ) { if (chosen) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = scheme.onPrimary) }
}

/** Minus and plus in one capsule, for small counts. */
@Composable
fun Stepper(value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, range: IntRange = 0..99) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.background(scheme.surfaceContainerHigh, CircleShape).border(softBorder(), CircleShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepKey(Icons.Rounded.Remove, "Decrease", value > range.first) { onValueChange(value - 1) }
        Box(Modifier.size(1.dp, 20.dp).background(scheme.outlineVariant))
        StepKey(Icons.Rounded.Add, "Add", value < range.last) { onValueChange(value + 1) }
    }
}

@Composable
private fun StepKey(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    LensPress(source, under = scheme.surfaceContainerHigh, grow = 4.dp) {
        Box(
            Modifier.size(52.dp, 40.dp).clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = scheme.onSurface) }
    }
}

/** Page control under a carousel: the current page is a longer pill. */
@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 18.dp else 7.dp, label = "dot")
            Box(
                Modifier.size(width, 7.dp).clip(CircleShape)
                    .background(if (i == current) scheme.primary else scheme.outlineVariant)
            )
        }
    }
}

/**
 * Two thumbs for a span. The one nearer the finger is taken and lifts into the lens; they push
 * against each other rather than cross.
 */
@Composable
fun GlassRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val scheme = MaterialTheme.colorScheme
    val change by rememberUpdatedState(onValueChange)
    val latest by rememberUpdatedState(value)
    var held by remember { mutableStateOf(-1) }
    val span = range.endInclusive - range.start
    fun share(v: Float) = ((v - range.start) / span).coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(44.dp).semantics {
            contentDescription = "$label, ${value.start.roundToInt()} to ${value.endInclusive.roundToInt()}"
        }
    ) {
        val thumbWidth = 38.dp
        val travel = maxWidth - thumbWidth
        val travelPx = with(LocalDensity.current) { travel.toPx() }
        val halfPx = with(LocalDensity.current) { thumbWidth.toPx() / 2f }
        val lifts = listOf(rememberLift(held == 0), rememberLift(held == 1))
        val lens = rememberGlassBackdrop()
        val shares = listOf(share(value.start), share(value.endInclusive))
        val at = remember { listOf(Animatable(shares[0], 0.001f), Animatable(shares[1], 0.001f)) }
        for (i in 0..1) LaunchedEffect(shares[i], held) {
            if (held == i) at[i].snapTo(shares[i])
            else at[i].animateTo(shares[i], spring(dampingRatio = 0.8f, stiffness = 300f))
        }
        fun Density.drop(i: Int): Size {
            val up = lifts[i]().coerceAtLeast(0f)
            val stretch = stretchOf(at[i])
            return Size(
                thumbWidth.toPx() * (1f + 0.3f * stretch) + 18.dp.toPx() * up,
                24.dp.toPx() * (1f - 0.1f * stretch) + 16.dp.toPx() * up
            )
        }
        Box(
            Modifier.matchParentSize().pointerInput(travelPx, range) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var finger = (down.position.x - halfPx) / travelPx
                    val low = share(latest.start)
                    val high = share(latest.endInclusive)
                    val i = if (abs(finger - low) < abs(finger - high) || finger < low) 0 else 1
                    fun put(f: Float) {
                        val v = range.start + f.coerceIn(0f, 1f) * span
                        change(
                            if (i == 0) minOf(v, latest.endInclusive)..latest.endInclusive
                            else latest.start..maxOf(v, latest.start)
                        )
                    }
                    held = i
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (start != null) {
                        finger = (start.position.x - halfPx) / travelPx
                        put(finger)
                        horizontalDrag(start.id) {
                            finger += it.positionChange().x / travelPx
                            it.consume()
                            put(finger)
                        }
                    } else {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && !up.pressed && !up.isConsumed) put(finger)
                    }
                    held = -1
                }
            }
        )
        Box(Modifier.matchParentSize().lensSource(lens, scheme.surfaceContainer), contentAlignment = Alignment.CenterStart) {
            val fill = scheme.primary
            val rest = scheme.outlineVariant.copy(alpha = 0.45f)
            Box(
                Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).drawBehind {
                    drawRect(rest)
                    val from = thumbWidth.toPx() / 2f + travelPx * at[0].value
                    val to = thumbWidth.toPx() / 2f + travelPx * at[1].value
                    drawRect(fill, Offset(from, 0f), Size((to - from).coerceAtLeast(0f), size.height))
                }
            )
        }
        for (i in 0..1) {
            LiquidLens(lens, lifts[i], bleed = 24.dp, style = GlassStyle.Lens.copy(refraction = 2.2f, zoom = 1f)) { size ->
                val (w, h) = drop(i)
                val x = halfPx + travelPx * at[i].value
                LensShape(Rect(Offset(x - w / 2f, (size.height - h) / 2f), Size(w, h)))
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((travelPx * at[i].value).roundToInt(), 0) }
                    .size(thumbWidth, 24.dp)
                    .graphicsLayer {
                        val d = drop(i)
                        scaleX = d.width / size.width
                        scaleY = d.height / size.height
                    }
                    .fadingShadow(3.dp) { thumbAlpha(lifts[i]()) }
                    .background(Color.White, CircleShape)
            )
        }
    }
}
