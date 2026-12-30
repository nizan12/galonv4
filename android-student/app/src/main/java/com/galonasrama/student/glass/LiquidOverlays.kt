package com.galonasrama.student.glass

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.modifier.modifierLocalConsumer
import androidx.compose.ui.modifier.modifierLocalOf
import androidx.compose.ui.modifier.modifierLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.galonasrama.student.motion.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Material's floating surfaces in their glass form: dropdown menu -> LiquidMenu, alert dialog ->
 * LiquidAlert, snackbar -> LiquidToast, and the action sheet.
 *
 * Glass must be drawn outside the content its backdrop records. A screen provides an OverlayHost and
 * places GlassOverlayLayer above its content; anything inside the content hands its floating part up.
 */

class OverlayHost {
    internal val entries = mutableStateListOf<OverlayEntry>()
}

internal class OverlayEntry {
    var content by mutableStateOf<@Composable BoxScope.(GlassBackdrop) -> Unit>({})
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost?> { null }

@Composable
fun GlassOverlayLayer(host: OverlayHost, backdrop: GlassBackdrop) {
    host.entries.forEach { entry ->
        key(entry) { Box(Modifier.fillMaxSize()) { entry.content.invoke(this, backdrop) } }
    }
}

@Composable
internal fun GlassOverlay(content: @Composable BoxScope.(GlassBackdrop) -> Unit) {
    val host = LocalOverlayHost.current ?: return
    val entry = remember { OverlayEntry() }
    SideEffect { entry.content = content }
    DisposableEffect(host) {
        host.entries.add(entry)
        onDispose { host.entries.remove(entry) }
    }
}

internal typealias Shown = Animatable<Float, AnimationVector1D>

/**
 * 0 when gone, 1 when shown; the overlay stays composed until it has finished leaving. Opening from
 * [anchor] gives the button a small bounce.
 */
@Composable
private fun Presence(
    visible: Boolean,
    anchor: MenuAnchor? = null,
    overlay: @Composable BoxScope.(GlassBackdrop, Shown) -> Unit
) {
    val shown = remember { Animatable(0f, Motion.Fine) }
    var present by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    LaunchedEffect(visible) {
        // About 3 dp of give, with no bounce.
        val speed = with(density) { 150.dp.toPx() }
        if (visible) {
            present = true
            anchor?.bounce?.snapTo(0f)
            if (anchor != null) launch {
                // The card has to be placed before the direction is known.
                withFrameNanos { }
                withFrameNanos { }
                anchor.shove(anchor.away * -speed)
            }
            // The first frames compose the card and ready the shaders, and are slow. Started before
            // them, the spring would be past the drop by the time anything showed.
            withFrameNanos { }
            withFrameNanos { }
            // Lands a little past its size, then settles, like a drop of water.
            shown.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 210f, visibilityThreshold = Motion.Fine))
        } else if (present) {
            // A button with a body bounces as it takes the drop in. A bare word has no body to squash,
            // so it is only nudged.
            if (anchor != null) launch {
                // A body starts giving the moment the drop touches it, while the drop is still sinking
                // in; started once the drop has settled, there is a dead stop before the bounce.
                snapshotFlow { shown.value }.first { it <= if (anchor.bare) 0.3f else 0.52f }
                if (anchor.bare) anchor.shove(anchor.away * speed) else anchor.land()
            }
            // One spring home for every card, with a touch of give as it becomes its button again.
            shown.animateTo(
                0f,
                if (anchor != null && !anchor.bare) {
                    spring(dampingRatio = 0.8f, stiffness = 190f, visibilityThreshold = Motion.Fine)
                } else {
                    spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = Motion.Fine)
                }
            )
            present = false
        }
    }
    val latest by rememberUpdatedState(overlay)
    if (present) GlassOverlay { backdrop -> latest(backdrop, shown) }
}

@Composable
private fun Scrim(shown: Shown, strength: Float, live: Boolean, onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = strength * shown.value.coerceIn(0f, 1f)) }
            .then(if (live) Modifier.pointerInput(Unit) { detectTapGestures { dismiss() } } else Modifier)
    )
}

@Composable
private fun frost(): Color = glassFill(MaterialTheme.colorScheme.surfaceContainer, 0.66f)

/**
 * Where a menu grows from. Attach [Modifier.menuAnchor] to the button that opens it. Set [bare] when
 * that is a word or an icon with no body of its own.
 */
class MenuAnchor(internal val bare: Boolean = false) {
    internal var bounds by mutableStateOf(Rect.Zero)
    /** Progress of the glass this button opened, while there is one. */
    internal var morph by mutableStateOf<Shown?>(null)
    /** How far the button is knocked off its place. The glass starts from the same spot. */
    internal val nudge = Animatable(Offset.Zero, Offset.VectorConverter)
    /** Unit vector from the open card to the button: the way a returning card pushes it. */
    internal var away = Offset(0f, -1f)
    /** The button's own drawing, replayed on the glass while the two trade places. */
    internal var face: GraphicsLayer? = null
    /** For a button of glass: the words and icons alone, and what its glass is made of. */
    internal var marks: GraphicsLayer? = null
    internal var tint = Color.Unspecified
    internal var style: GlassStyle? = null

    /** Glass of its own hands over to the menu's glass at once; anything else is replayed on it. */
    internal val glassy get() = style != null

    /** For a button that is not glass: the paint the morphing body takes on, and its words or icon. */
    internal var skin: AnchorSkin? = null
    internal var label: GraphicsLayer? = null

    /** While a card folds back into a button that is not glass, the overlay draws that button. */
    internal var folding by mutableStateOf(false)

    /** How squashed the button is from taking the drop in: swings about 0 and dies away. */
    internal val bounce = Animatable(0f)

    /** The give of a switch thumb let go: wide and low, then tall, then still. */
    internal suspend fun land() {
        bounce.animateTo(0f, spring(dampingRatio = 0.38f, stiffness = 520f, visibilityThreshold = 0.001f), initialVelocity = 5f)
    }

    /** Applies the bounce to a layer that holds the button, about [pivot] in that layer. */
    internal fun GraphicsLayerScope.landing(pivot: Offset) {
        val b = bounce.value
        if (b == 0f || size.width < 1f || size.height < 1f) return
        val give = b * 48.dp.toPx()
        transformOrigin = TransformOrigin(pivot.x / size.width, pivot.y / size.height)
        scaleX = 1f + give / bounds.width.coerceAtLeast(1f)
        scaleY = 1f - give * 0.7f / bounds.height.coerceAtLeast(1f)
        // Carried a little on past its place by the weight that arrived.
        translationX = away.x * b * 16.dp.toPx()
        translationY = away.y * b * 16.dp.toPx()
    }

    /**
     * [landing] for a body of glass, as geometry. A transform on the layer of the glass would move
     * what is seen through it as well, far from [pivot] by a long way.
     */
    internal fun Density.landed(rect: Rect, pivot: Offset): Rect {
        val b = bounce.value
        if (b == 0f) return rect
        val give = b * 48.dp.toPx()
        val sx = 1f + give / bounds.width.coerceAtLeast(1f)
        val sy = 1f - give * 0.7f / bounds.height.coerceAtLeast(1f)
        val by = away * (b * 16.dp.toPx())
        return Rect(
            pivot.x + (rect.left - pivot.x) * sx + by.x, pivot.y + (rect.top - pivot.y) * sy + by.y,
            pivot.x + (rect.right - pivot.x) * sx + by.x, pivot.y + (rect.bottom - pivot.y) * sy + by.y
        )
    }

    internal suspend fun shove(velocity: Offset) {
        nudge.animateTo(Offset.Zero, spring(1f, 260f, Offset(0.2f, 0.2f)), initialVelocity = velocity)
    }
}

@Composable
fun Modifier.menuAnchor(anchor: MenuAnchor): Modifier {
    val face = rememberGraphicsLayer()
    val marks = rememberGraphicsLayer()
    SideEffect {
        anchor.face = face
        anchor.marks = marks
    }
    return this
        .modifierLocalProvider(ModifierLocalMenuAnchor) { anchor }
        .onGloballyPositioned { anchor.bounds = it.boundsInWindow() }
        .graphicsLayer { with(anchor) { landing(Offset(size.width / 2f, size.height / 2f)) } }
        .graphicsLayer {
            translationX = anchor.nudge.value.x
            translationY = anchor.nudge.value.y
        }
        .drawWithContent {
            face.record { this@drawWithContent.drawContent() }
            // One of the two draws it, never both: twice over, a line or a word comes out darker.
            val hand = if (anchor.glassy || anchor.folding) Unmoved else Handoff * 0.85f
            if ((anchor.morph?.value ?: 0f) <= hand) drawLayer(face)
        }
}

/** What a painted button is made of: its fill, and the line around it. */
internal data class AnchorSkin(
    val fill: Color,
    val line: Color,
    /** The painted height, where the touch target around it is taller. */
    val height: Dp = Dp.Unspecified
)

/** Goes after the modifier holding [menuAnchor]: tells the anchor how its button is painted. */
internal fun Modifier.anchorSkin(fill: Color, line: Color, height: Dp = Dp.Unspecified): Modifier =
    modifierLocalConsumer { ModifierLocalMenuAnchor.current?.skin = AnchorSkin(fill, line, height) }

/** On a painted button's words or icon: keeps them apart, so they can ride the morph on their own. */
@Composable
internal fun Modifier.anchorLabel(): Modifier {
    val layer = rememberGraphicsLayer()
    var anchor by remember { mutableStateOf<MenuAnchor?>(null) }
    return this
        .modifierLocalConsumer { anchor = ModifierLocalMenuAnchor.current }
        .drawWithContent {
            val held = anchor
            if (held == null) {
                drawContent()
            } else {
                layer.record { this@drawWithContent.drawContent() }
                held.label = layer
                drawLayer(layer)
            }
        }
}

/** The anchor a button's glass reports to. */
internal val ModifierLocalMenuAnchor = modifierLocalOf<MenuAnchor?> { null }

/** Trades the button for the glass it opens, and back. */
@Composable
private fun Take(anchor: MenuAnchor, shown: Shown) {
    DisposableEffect(anchor, shown) {
        anchor.morph = shown
        onDispose { if (anchor.morph === shown) anchor.morph = null }
    }
}

/** A menu that opens over its button: the button itself swells into it, and it folds back. */
@Composable
fun LiquidMenu(
    visible: Boolean,
    anchor: MenuAnchor,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val body by rememberUpdatedState(content)
    val dismiss by rememberUpdatedState(onDismiss)
    // A tall menu stops under the status bar.
    val status = WindowInsets.statusBars
    Presence(visible, anchor) { backdrop, shown ->
        BackHandler(visible) { dismiss() }
        Scrim(shown, 0.08f, visible) { dismiss() }
        Take(anchor, shown)
        GlassMorph(
            backdrop, shown,
            source = { anchor.bounds },
            anchor = anchor,
            live = visible,
            onAgain = { dismiss() },
            corner = 34.dp,
            tint = frost(),
            place = { card, screen, from ->
                val edge = 12.dp.roundToPx()
                // A button in the middle opens in the middle; one to a side opens from that side.
                val x = when {
                    abs(from.center.x - screen.width / 2f) < screen.width * 0.12f -> from.center.x - card.width / 2f
                    from.center.x > screen.width / 2 -> from.right - card.width
                    else -> from.left
                }
                val above = from.top + card.height > screen.height - edge * 4
                val y = if (above) from.bottom - card.height else from.top
                val top = maxOf(edge, status.getTop(this))
                IntOffset(
                    x.roundToInt().coerceIn(edge, maxOf(edge, screen.width - card.width - edge)),
                    y.roundToInt().coerceIn(top, maxOf(top, screen.height - card.height - edge))
                )
            }
        ) {
            Column(Modifier.width(280.dp).padding(vertical = 10.dp), content = { body() })
        }
    }
}

/**
 * A sheet that grows out of the button that asked for it and folds back into it: the menu's morph,
 * come to rest along the bottom of the screen in the colour of a [LiquidSheet].
 */
@Composable
fun LiquidPopover(
    visible: Boolean,
    anchor: MenuAnchor,
    onDismiss: () -> Unit,
    corner: Dp = 36.dp,
    /** Drawn over everything while the sheet is there; it is given how open the sheet is. */
    over: @Composable (shown: () -> Float) -> Unit = {},
    content: @Composable () -> Unit
) {
    val body by rememberUpdatedState(content)
    val dismiss by rememberUpdatedState(onDismiss)
    val top by rememberUpdatedState(over)
    val bars = WindowInsets.navigationBars
    Presence(visible, anchor) { backdrop, shown ->
        BackHandler(visible) { dismiss() }
        Scrim(shown, 0.32f, visible) { dismiss() }
        Take(anchor, shown)
        GlassMorph(
            backdrop, shown,
            source = { anchor.bounds },
            anchor = anchor,
            live = visible,
            corner = corner,
            tint = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.98f),
            place = { card, screen, _ ->
                IntOffset((screen.width - card.width) / 2, screen.height - card.height - bars.getBottom(this) - 10.dp.roundToPx())
            }
        ) {
            Box(
                Modifier
                    // As wide as the screen allows, with a margin to float in.
                    .layout { measurable, constraints ->
                        val wide = minOf(constraints.maxWidth - 20.dp.roundToPx(), 560.dp.roundToPx())
                        val placed = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                        layout(wide, placed.height) { placed.place(0, 0) }
                    }
                    // A tap on the card is not a tap outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
            ) { body() }
        }
        top { shown.value }
    }
}

/** What a row of a menu does under a finger: a capsule lights up inset from the card, and ripples. */
@Composable
private fun Modifier.menuPress(shape: Shape, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    // At once on the way in, and it lingers on the way out so a quick tap is still seen.
    val lit by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 60 else 260), label = "lit")
    val wash = MaterialTheme.colorScheme.onSurface
    return clip(shape)
        .drawBehind { drawRect(wash, alpha = 0.12f * lit) }
        .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
}

/**
 * One row of a menu: its icon, its words with an optional second line, and a [chevron] where it leads
 * on. A [checked] row shows a tick where the icon would be, or at the end when it has an icon.
 */
@Composable
fun LiquidMenuItem(
    text: String,
    icon: ImageVector? = null,
    checked: Boolean = false,
    destructive: Boolean = false,
    subtitle: String? = null,
    chevron: Boolean = false,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (destructive) scheme.error else scheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .menuPress(RoundedCornerShape(50), onClick)
            .heightIn(min = if (subtitle == null) 48.dp else 60.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(22.dp)) {
            if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = ink)
            else if (checked) Icon(Icons.Rounded.Check, "Selected", Modifier.size(22.dp), tint = ink)
        }
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = ink)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
        }
        if (checked && icon != null) Icon(Icons.Rounded.Check, "Selected", Modifier.size(20.dp), tint = ink)
        if (chevron) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(22.dp), tint = ink)
    }
}

class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** The few things reached for most: side by side at the top of a menu, icon over word. */
@Composable
fun LiquidMenuActions(actions: List<MenuAction>) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        actions.forEach { action ->
            Column(
                Modifier.weight(1f).menuPress(RoundedCornerShape(24.dp), action.onClick).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(action.icon, null, Modifier.size(24.dp), tint = ink)
                Text(action.label, style = MaterialTheme.typography.bodySmall, color = ink, maxLines = 1)
            }
        }
    }
}

/** A hairline between groups of a menu, stopping short of the card's sides. */
@Composable
fun LiquidMenuDivider() = HorizontalDivider(
    Modifier.padding(horizontal = 26.dp, vertical = 8.dp),
    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
)

@Composable
private fun Capsule(text: String, fill: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val corner = pressCorner(source, 24.dp, 12.dp)
    // A pale fill on a pale card has no edge of its own.
    val line = if (fill.alpha < 1f) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(corner))
            .drawBehind { drawRect(fill) }
            .border(1.dp, line, RoundedCornerShape(corner))
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = ink) }
}

/** A short decision that stops the flow: a glass card, centred, two capsules. */
@Composable
fun LiquidAlert(
    visible: Boolean,
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    cancel: String = "Cancel",
    /** The button that asked. Given, the alert grows out of it instead of fading in. */
    anchor: MenuAnchor? = null
) {
    val yes by rememberUpdatedState(onConfirm)
    val no by rememberUpdatedState(onDismiss)
    Presence(visible, anchor) { backdrop, shown ->
        BackHandler(visible) { no() }
        // A tap outside an alert does nothing: it asks for an answer.
        Scrim(shown, 0.3f, visible) {}
        val scheme = MaterialTheme.colorScheme
        val words: @Composable () -> Unit = {
            Column(
                Modifier.semantics { paneTitle = title }.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Capsule(cancel, scheme.onSurface.copy(alpha = 0.09f), scheme.onSurface, Modifier.weight(1f)) { no() }
                    Capsule(
                        confirm,
                        if (destructive) scheme.error else scheme.primary,
                        if (destructive) scheme.onError else scheme.onPrimary,
                        Modifier.weight(1f)
                    ) { yes() }
                }
            }
        }
        if (anchor != null) {
            Take(anchor, shown)
            GlassMorph(
                backdrop, shown,
                source = { anchor.bounds },
                anchor = anchor,
                live = visible,
                corner = 34.dp,
                tint = frost(),
                place = { card, screen, _ -> IntOffset((screen.width - card.width) / 2, (screen.height - card.height) / 2) }
            ) { Box(Modifier.width(312.dp)) { words() } }
        } else {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .widthIn(max = 320.dp)
                    .graphicsLayer {
                        scaleX = 1.14f - 0.14f * shown.value
                        scaleY = 1.14f - 0.14f * shown.value
                        alpha = shown.value.coerceIn(0f, 1f)
                    }
                    .liquidGlass(backdrop, 34.dp, frost(), GlassStyle.Frosted, moving = { shown.value })
            ) { words() }
        }
    }
}

class SheetAction(val label: String, val destructive: Boolean = false, val onClick: () -> Unit)

/**
 * Choices with Cancel set apart, rising from the bottom. Given the [anchor] that asked, they open over
 * that button instead, and a tap outside is the cancel.
 */
@Composable
fun LiquidActionSheet(
    visible: Boolean,
    title: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
    anchor: MenuAnchor? = null
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val choices by rememberUpdatedState(actions)
    Presence(visible, anchor) { backdrop, shown ->
        BackHandler(visible) { dismiss() }
        Scrim(shown, if (anchor != null) 0.12f else 0.3f, visible) { dismiss() }
        val scheme = MaterialTheme.colorScheme
        val list: @Composable ColumnScope.() -> Unit = {
            Text(
                title, Modifier.fillMaxWidth().padding(14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
            choices.forEach { action ->
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = scheme.outlineVariant.copy(alpha = 0.4f))
                Box(
                    Modifier.fillMaxWidth().height(56.dp).clickable(role = Role.Button) {
                        action.onClick()
                        dismiss()
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        action.label, style = MaterialTheme.typography.titleMedium,
                        color = if (action.destructive) scheme.error else scheme.primary
                    )
                }
            }
        }
        if (anchor != null) {
            Take(anchor, shown)
            GlassMorph(
                backdrop, shown,
                source = { anchor.bounds },
                anchor = anchor,
                live = visible,
                onAgain = { dismiss() },
                corner = 30.dp,
                tint = frost(),
                place = { card, screen, from ->
                    val edge = 12.dp.roundToPx()
                    val x = if (from.center.x > screen.width / 2) from.right - card.width else from.left
                    IntOffset(
                        x.roundToInt().coerceIn(edge, maxOf(edge, screen.width - card.width - edge)),
                        (from.bottom - card.height).roundToInt()
                            .coerceIn(edge * 4, maxOf(edge * 4, screen.height - card.height - edge))
                    )
                }
            ) { Column(Modifier.width(280.dp), content = list) }
            return@Presence
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { translationY = (1f - shown.value) * (size.height + 80.dp.toPx()) }
                .navigationBarsPadding()
                .padding(10.dp)
                .semantics { paneTitle = title },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().liquidGlass(backdrop, 30.dp, frost(), GlassStyle.Frosted, moving = { shown.value }),
                content = list
            )
            Box(
                Modifier.fillMaxWidth().height(56.dp)
                    .liquidGlass(
                        backdrop, 28.dp, glassFill(scheme.surfaceContainer, 0.9f), GlassStyle.Frosted,
                        moving = { shown.value }
                    )
                    .clip(CircleShape).clickable(role = Role.Button) { dismiss() },
                contentAlignment = Alignment.Center
            ) { Text("Cancel", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface) }
        }
    }
}

/** A banner that swells out of a drop at the top, as from the Dynamic Island, and leaves by itself. */
@Composable
fun LiquidToast(
    visible: Boolean,
    message: String,
    onDismiss: () -> Unit,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val act by rememberUpdatedState(onAction)
    LaunchedEffect(visible) {
        if (visible) {
            delay(3200)
            dismiss()
        }
    }
    val top = WindowInsets.statusBars
    Presence(visible) { backdrop, shown ->
        val scheme = MaterialTheme.colorScheme
        GlassMorph(
            backdrop, shown,
            source = { screen ->
                val w = 96.dp.toPx()
                val y = top.getTop(this).toFloat()
                Rect((screen.width - w) / 2f, y, (screen.width + w) / 2f, y + 24.dp.toPx())
            },
            live = visible,
            corner = 28.dp,
            tint = frost(),
            place = { card, screen, _ -> IntOffset((screen.width - card.width) / 2, top.getTop(this) + 8.dp.roundToPx()) }
        ) {
            Row(
                Modifier.widthIn(max = 380.dp).fillMaxWidth(0.92f).height(56.dp).padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                if (action != null) {
                    Capsule(action, scheme.primary, scheme.onPrimary, Modifier.width(112.dp)) {
                        act()
                        dismiss()
                    }
                }
            }
        }
    }
}
