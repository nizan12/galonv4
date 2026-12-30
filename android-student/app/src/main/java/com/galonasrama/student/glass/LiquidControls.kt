package com.galonasrama.student.glass

import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How far a travelling droplet is drawn out by its own speed, 0 to 1. Call it while drawing.
 *
 * The speed is not observed, the value is: reading it draws every frame of the animation, so the
 * droplet eases back as it slows. A droplet placed by something else (the pages) would otherwise
 * stop being redrawn with the pages, part way, and rest drawn out.
 */
internal fun stretchOf(at: Animatable<Float, *>): Float {
    at.value
    return if (at.isRunning) (abs(at.velocity) / 14f).coerceAtMost(1f) else 0f
}

/** False for the copy of a switcher's items drawn on its solid pill; true for the copy on bare glass. */
val LocalLensHeld = compositionLocalOf { false }

/** 0 is ultra clear, 1 is fully tinted, 0.5 the default. Provide it from the app's settings. */
val LocalGlassOpacity = compositionLocalOf { 0.5f }

/** A glass body's colour at the user's chosen opacity; [base] is its alpha at the default. */
@Composable
fun glassFill(color: Color, base: Float): Color {
    val o = LocalGlassOpacity.current.coerceIn(0f, 1f)
    val alpha = if (o < 0.5f) base * (0.2f + 1.6f * o) else base + (0.94f - base) * (o - 0.5f) * 2f
    return color.copy(alpha = alpha)
}

/**
 * The tint of clear glass: the Material surface colour. With little frost under it, the tint alone
 * has to keep icons and labels legible over dark or busy content, so light glass is nearly white.
 */
@Composable
fun glassTint(): Color = with(MaterialTheme.colorScheme) {
    if (isLightSurface()) glassFill(surfaceContainerLowest, 0.74f) else glassFill(surfaceContainerHigh, 0.56f)
}

/** A round glass button for a floating bar: back, close, theme, more. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val corner = pressCorner(source, 24.dp)
    Box(
        modifier
            .size(48.dp)
            .liquidTouch(RoundedCornerShape(corner))
            .liquidGlass(backdrop, corner, glassTint())
            .clip(RoundedCornerShape(corner))
            .clickable(source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface) }
}

/** A glass capsule button. [tint] colours the body for the one primary action on screen. */
@Composable
fun GlassButton(
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = glassTint(),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val corner = pressCorner(source, 26.dp)
    Row(
        modifier
            .height(52.dp)
            .liquidTouch(RoundedCornerShape(corner))
            .liquidGlass(backdrop, corner, tint)
            .clip(RoundedCornerShape(corner))
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

/**
 * The droplet switcher, used for the floating tab bar and for segmented choices. A tap sends the
 * droplet across on a spring, stretched by its own speed. Holding lifts it into a glass lens that
 * rides under the finger and magnifies what it passes; letting go picks the choice beneath.
 *
 * The lens samples a recording of the page behind with the capsule and labels over it.
 *
 * With pages that can be swiped, give [position] (the pager's page plus its offset, read while
 * drawing) so the droplet travels with the swipe, and [onDrag] so the pages follow a held droplet.
 */
@Composable
fun LiquidSwitcher(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    vertical: Boolean = false,
    cornerRadius: Dp = height / 2,
    position: (() -> Float)? = null,
    onDrag: (suspend (Float) -> Unit)? = null,
    item: @Composable (index: Int, selected: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selectedIndex)
    val at = remember { Animatable(selectedIndex.toFloat(), 0.001f) }
    var held by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(
        if (held) 1f else 0f,
        if (held) spring(dampingRatio = 0.6f, stiffness = 380f) else spring(dampingRatio = 1f, stiffness = 700f),
        visibilityThreshold = 0.001f,
        label = "lift"
    )
    LaunchedEffect(selectedIndex, held) {
        if (!held) at.animateTo(selectedIndex.toFloat(), spring(dampingRatio = 0.8f, stiffness = 300f))
    }

    val place by rememberUpdatedState(position)
    val drag by rememberUpdatedState(onDrag)
    LaunchedEffect(held) {
        if (held) snapshotFlow { at.value }.collect { drag?.invoke(it) }
    }

    val own = rememberGlassBackdrop()
    val dropColor = MaterialTheme.colorScheme.primary
    val inset = 5.dp

    // Where the droplet is, read in the draw phase so motion never recomposes.
    fun Density.drop(size: Size): Rect {
        val pad = inset.toPx()
        val main = if (vertical) size.height else size.width
        val cross = if (vertical) size.width else size.height
        val slot = (main - pad * 2) / count
        val raised = lift.coerceAtLeast(0f)
        val rest = cross - pad * 2
        val here = if (held) at.value else place?.invoke() ?: at.value
        val stretch = stretchOf(at)
        val along = slot * (1f + 0.3f * stretch) + 18.dp.toPx() * raised
        val across = rest * (1f - 0.1f * stretch) + minOf(rest * 0.6f, 30.dp.toPx()) * raised
        val c = pad + slot * (here + 0.5f)
        return if (vertical) {
            Rect(Offset(size.width / 2f - across / 2f, c - along / 2f), Size(across, along))
        } else {
            Rect(Offset(c - along / 2f, size.height / 2f - across / 2f), Size(along, across))
        }
    }

    // In a rounded column the droplet follows the column's corners; in a capsule it is a capsule.
    fun Density.dropRadius(d: Rect): Float =
        if (vertical) minOf((cornerRadius - inset).toPx(), d.minDimension / 2f) else d.minDimension / 2f

    // The items are laid out twice: in their own ink on the glass, and again in the pill's ink, clipped
    // to the pill. The pill's colour fades as the lens rises and settles; the ink changes over once, half
    // way, because ink that faded too would pass through the colour of its ground and vanish.
    val cells: @Composable (Modifier, Boolean) -> Unit = { cell, onPill ->
        repeat(count) { i ->
            Box(
                cell.then(
                    if (onPill) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier
                            .semantics { selected = i == current }
                            // For accessibility services; touches are handled by the gesture above.
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) { select(i) }
                    }
                ),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalLensHeld provides !onPill) { item(i, onPill || i == current) }
            }
        }
    }
    val row: @Composable (Boolean) -> Unit = { onPill ->
        if (vertical) {
            Column(Modifier.fillMaxSize().padding(vertical = inset)) { cells(Modifier.weight(1f).fillMaxWidth(), onPill) }
        } else {
            Row(Modifier.fillMaxSize().padding(horizontal = inset)) { cells(Modifier.weight(1f).fillMaxHeight(), onPill) }
        }
    }

    Box(
        modifier
            .height(height)
            // The bar itself gives under a held finger; only the droplet inside it is kept calm.
            .liquidTug(vertical)
            .pointerInput(count, vertical) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pad = inset.toPx()
                    val slot = ((if (vertical) size.height else size.width) - pad * 2) / count
                    fun under(x: Float) = ((x - pad) / slot - 0.5f).coerceIn(0f, count - 1f)
                    fun along(o: Offset) = if (vertical) o.y else o.x
                    var x = along(down.position)
                    var travelled = 0f
                    // Pick the droplet up where the pages have it, which may be part way across.
                    place?.let { here -> scope.launch { at.snapTo(here()) } }
                    fun follow() {
                        scope.launch { at.animateTo(under(x), spring(dampingRatio = 0.8f, stiffness = 700f)) }
                    }
                    val hold = scope.launch {
                        delay(150)
                        held = true
                        follow()
                    }
                    val released = drag(down.id) { change ->
                        x = along(change.position)
                        travelled += abs(along(change.positionChange()))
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
        // Capsule, resting droplet and labels: this is what the lifted lens looks through.
        Box(
            Modifier
                .fillMaxSize()
                .lensSourceOver(own, backdrop)
                .liquidGlass(backdrop, cornerRadius, glassTint(), GlassStyle.Bar)
        ) {
            row(false)
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val p = drop(size)
                    val solid = (1f - lift).coerceIn(0f, 1f)
                    val round = CornerRadius(dropRadius(p))
                    drawRoundRect(dropColor.copy(alpha = solid), p.topLeft, p.size, round)
                    if (solid > 0.55f) clipPath(Path().apply { addRoundRect(RoundRect(p, round)) }) { this@drawWithContent.drawContent() }
                }
            ) { row(true) }
        }
        // The lens, drawn over everything, and past the capsule's edge.
        LiquidLens(own, { lift }, bleed = 24.dp, style = GlassStyle.Droplet) { size ->
            val d = drop(size)
            LensShape(d, dropRadius(d))
        }
    }
}

/**
 * Two glass bodies that are one liquid: drag the round one and a neck stretches towards the
 * capsule, then they part. A small demonstration of the smooth union in the shader.
 */
@Composable
fun LiquidMerge(backdrop: GlassBackdrop, icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val shift = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val light = isLightSurface()
    val renderer = remember(light) { LiquidGlassRenderer(light) }
    val layer = rememberGraphicsLayer()
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var position by remember { mutableStateOf(Offset.Zero) }
    val tint = glassTint()

    BoxWithConstraints(modifier.fillMaxWidth().height(160.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates = it; position = it.positionInWindow() }
                .drawBehind {
                    val h = 64.dp.toPx()
                    val pill = Rect(Offset(12.dp.toPx(), (size.height - h) / 2f), Size(size.width * 0.52f, h))
                    val ball = Rect(Offset(size.width - h - 24.dp.toPx(), pill.top) + shift.value, Size(h, h))
                    with(renderer) {
                        draw(
                            backdrop,
                            layer,
                            backdrop.offsetFrom(coordinates, position),
                            listOf(GlassShape(pill, h / 2f, tint), GlassShape(ball, h / 2f, tint)),
                            merge = 36.dp.toPx()
                        )
                    }
                }
        )
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(maxWidth * 0.52f, 64.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall) }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp)
                .offset { IntOffset(shift.value.x.roundToInt(), shift.value.y.roundToInt()) }
                .size(64.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        drag(down.id) { change ->
                            val moved = change.positionChange()
                            change.consume()
                            scope.launch { shift.snapTo(shift.value + moved) }
                        }
                        scope.launch { shift.animateTo(Offset.Zero, spring(dampingRatio = 0.65f, stiffness = 300f)) }
                    }
                },
            contentAlignment = Alignment.Center
        ) { Icon(icon, "Swipe", tint = MaterialTheme.colorScheme.onSurface) }
    }
}
