package com.galonasrama.student.glass

import androidx.compose.ui.semantics.clearAndSetSemantics
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.lerp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/*
 * Material's navigation and action components in their glass form:
 * navigation bar -> LiquidTabBar, navigation rail -> LiquidRail, navigation drawer -> LiquidSidebar,
 * floating toolbar -> LiquidToolbar, search bar -> LiquidSearchField, FAB -> LiquidFab.
 */

/** One destination. [filled] is shown while selected, [icon] otherwise. */
class LiquidItem(val label: String, val icon: ImageVector, val filled: ImageVector = icon)

@Composable
private fun inkOf(selected: Boolean): Color = with(MaterialTheme.colorScheme) {
    when {
        !selected -> onSurface
        // On the solid pill; once the pill has turned into a lens the colour moves to the icon.
        LocalLensHeld.current -> primary
        else -> onPrimary
    }
}

/** The floating tab bar, with names under the icons or icons alone. */
@Composable
fun LiquidTabBar(
    items: List<LiquidItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    labels: Boolean = true,
    /** See [LiquidSwitcher]: set both when the places are pages that can be swiped. */
    position: (() -> Float)? = null,
    onDrag: (suspend (Float) -> Unit)? = null
) {
    LiquidSwitcher(
        items.size, selected, onSelect, backdrop, modifier, if (labels) 64.dp else 56.dp,
        position = position, onDrag = onDrag
    ) { i, on ->
        val item = items[i]
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                if (on) item.filled else item.icon,
                if (labels) null else item.label,
                Modifier.size(if (labels) 24.dp else 26.dp),
                tint = inkOf(on)
            )
            if (labels) Text(item.label, style = MaterialTheme.typography.labelSmall, color = inkOf(on), maxLines = 1)
        }
    }
}

/**
 * The tab bar that makes room for the page: [folded], it draws itself up into one round button that
 * holds the current place, and opens out again. A tap on the button calls [onExpand].
 */
@Composable
fun LiquidMinimizingTabBar(
    items: List<LiquidItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    folded: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    position: (() -> Float)? = null,
    onDrag: (suspend (Float) -> Unit)? = null
) {
    val fold = remember { Animatable(if (folded) 1f else 0f, 0.001f) }
    LaunchedEffect(folded) { fold.animateTo(if (folded) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 340f)) }
    // Fully open it is the real switcher, with its lens and drag.
    val open by remember { derivedStateOf { !folded && fold.value <= 0.001f } }
    BoxWithConstraints(modifier.height(64.dp), contentAlignment = Alignment.CenterStart) {
        if (open) {
            LiquidTabBar(items, selected, onSelect, backdrop, Modifier.fillMaxWidth(), position = position, onDrag = onDrag)
            return@BoxWithConstraints
        }
        val f = fold.value.coerceIn(0f, 1f)
        val scheme = MaterialTheme.colorScheme
        val inset = 5.dp
        val slot = (maxWidth - inset * 2) / items.size
        // The capsule draws in ahead of the rest, so nothing is left empty beside the chosen icon.
        val drawn = 1f - (1f - f) * (1f - f) * (1f - f)
        val width = lerp(maxWidth, 56.dp, drawn)
        val height = lerp(64.dp, 56.dp, f)
        val source = remember { MutableInteractionSource() }
        Box(
            Modifier
                .size(width, height)
                .liquidTouch(RoundedCornerShape(height / 2))
                .liquidGlass(backdrop, height / 2, glassTint(), GlassStyle.Bar)
                .clip(RoundedCornerShape(height / 2))
                .clickable(source, null, role = Role.Button, onClickLabel = "Open navigation", onClick = onExpand)
        ) {
            val overflow = Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
            val words = (1f - f * 4f).coerceIn(0f, 1f)
            val face: @Composable (Int, Color) -> Unit = { i, ink ->
                val item = items[i]
                Icon(if (i == selected) item.filled else item.icon, item.label, Modifier.size(24.dp), tint = ink)
                if (words > 0f) {
                    Box(Modifier.height(16.dp * (1f - drawn)).wrapContentSize(unbounded = true)) {
                        Text(
                            item.label, Modifier.graphicsLayer { alpha = words },
                            style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1
                        )
                    }
                }
            }
            // The chosen one heads straight for the corner where the round button will sit; the rest
            // drift off and blur away.
            val chosen = lerp(inset + slot * selected, (56.dp - slot) / 2, drawn)
            items.indices.forEach { i ->
                val on = i == selected
                Column(
                    overflow
                        .offset(x = if (on) chosen else inset + slot * i - slot * 0.5f * f)
                        .size(slot, height)
                        .graphicsLayer {
                            if (on) return@graphicsLayer
                            alpha = (1f - f * 2.2f).coerceIn(0f, 1f)
                            val blur = f * 14.dp.toPx()
                            renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blur > 0.5f) {
                                BlurEffect(blur, blur, TileMode.Decal)
                            } else {
                                null
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) { face(i, if (on) scheme.primary else scheme.onSurface) }
            }
            // The pill goes as it does under a held finger: its colour fades where it is, and the ink on
            // it changes over once, half way, because ink that faded too would vanish into its ground.
            val solid = 1f - (f / 0.45f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
            if (solid > 0f) {
                // No wider than the room either side of the icon, so it never spills past the capsule.
                val middle = chosen + slot / 2
                val pillWidth = min(slot, min(middle - inset, width - inset - middle) * 2).coerceAtLeast(0.dp)
                val pillHeight = height - inset * 2
                Box(
                    overflow
                        .offset(x = chosen + (slot - pillWidth) / 2, y = inset)
                        .size(pillWidth, pillHeight)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = solid))
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center
                ) {
                    if (solid > 0.55f) Column(
                        Modifier.wrapContentSize(unbounded = true).size(slot, height),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) { face(selected, scheme.onPrimary) }
                }
            }
        }
    }
}

enum class RailStyle(val width: Dp, val cell: Dp) { Icons(64.dp, 56.dp), Labelled(88.dp, 66.dp) }

/** A floating column of destinations for wide screens. */
@Composable
fun LiquidRail(
    items: List<LiquidItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    style: RailStyle = RailStyle.Icons
) {
    val labels = style == RailStyle.Labelled
    LiquidSwitcher(
        items.size, selected, onSelect, backdrop, modifier.width(style.width),
        height = style.cell * items.size + 10.dp, vertical = true, cornerRadius = 30.dp
    ) { i, on ->
        val item = items[i]
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(if (on) item.filled else item.icon, if (labels) null else item.label, Modifier.size(24.dp), tint = inkOf(on))
            if (labels) Text(item.label, style = MaterialTheme.typography.labelSmall, color = inkOf(on), maxLines = 1)
        }
    }
}

/** A rail that widens into a sidebar with names beside the icons. */
@Composable
fun LiquidSidebar(
    items: List<LiquidItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier
) {
    val width by animateDpAsState(
        if (expanded) 190.dp else 64.dp, spring(dampingRatio = 0.82f, stiffness = 380f), label = "sidebar"
    )
    // The names are wiped in from their first letter, one row after another, and leave all at once.
    val shown = animateFloatAsState(
        if (expanded) 1f else 0f,
        if (expanded) tween(460, delayMillis = 60) else tween(140),
        label = "names"
    )
    val named by remember { derivedStateOf { shown.value > 0.001f } }
    Column(modifier.width(width), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Centred over the collapsed rail, and in line with its icons when widened.
        GlassIconButton(
            Icons.Rounded.Menu, if (expanded) "Collapse" else "Expand", backdrop, Modifier.padding(start = 8.dp)
        ) {
            onExpandedChange(!expanded)
        }
        LiquidSwitcher(
            items.size, selected, onSelect, backdrop, Modifier.fillMaxWidth(),
            height = 52.dp * items.size + 10.dp, vertical = true, cornerRadius = 30.dp
        ) { i, on ->
            val item = items[i]
            // 20 dp in, the icon sits on the middle of the 64 dp rail, under the menu button.
            Row(Modifier.fillMaxWidth().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (on) item.filled else item.icon, if (expanded) null else item.label, Modifier.size(24.dp), tint = inkOf(on))
                if (expanded || named) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.label,
                        // Measured whole, so the rail's width never squeezes or cuts the name.
                        Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                            .wipeIn { ((shown.value - i * Lag) / (1f - Lag * (items.size - 1))).coerceIn(0f, 1f) },
                        style = MaterialTheme.typography.labelLarge, color = inkOf(on), maxLines = 1, softWrap = false
                    )
                }
            }
        }
    }
}

/** How far behind the row above each name of the sidebar starts. */
private const val Lag = 0.12f

/** Uncovers the content from its start edge behind a soft front, sliding it the last few dp home. */
private fun Modifier.wipeIn(progress: () -> Float): Modifier = this
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        translationX = -10.dp.toPx() * (1f - progress())
    }
    .drawWithContent {
        drawContent()
        val soft = 36.dp.toPx()
        val edge = (size.width + soft) * progress()
        drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = edge - soft, endX = edge),
            blendMode = BlendMode.DstIn
        )
    }

class ToolbarAction(val icon: ImageVector, val label: String, val on: Boolean = false, val onClick: () -> Unit)

/** A glass capsule of icon actions. An action that is on sits in a tinted circle. */
@Composable
fun LiquidToolbar(actions: List<ToolbarAction>, backdrop: GlassBackdrop, modifier: Modifier = Modifier) {
    Row(
        modifier.liquidTug(maxX = 10.dp, maxY = 8.dp, grab = true)
            .liquidGlass(backdrop, 28.dp, glassTint(), GlassStyle.Bar).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        actions.forEach { action ->
            val source = remember { MutableInteractionSource() }
            val corner = pressCorner(source, 24.dp, 12.dp)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(if (action.on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(source, indication = null, role = Role.Button, onClick = action.onClick),
                contentAlignment = Alignment.Center
            ) { Icon(action.icon, action.label, Modifier.size(22.dp), tint = inkOf(action.on)) }
        }
    }
}

/**
 * Buttons that sit together at the end of a header, read as one split pill: round outside, barely
 * rounded where they meet. A pressed one squares off its round end, as Material's buttons do.
 */
@Composable
fun GlassButtonGroup(actions: List<ToolbarAction>, backdrop: GlassBackdrop, modifier: Modifier = Modifier) {
    val join = 8.dp
    val tint = glassTint()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        actions.forEachIndexed { i, action ->
            val first = i == 0
            val last = i == actions.lastIndex
            val source = remember { MutableInteractionSource() }
            val outer = pressCorner(source, 24.dp, 12.dp)
            val start = if (first) outer else join
            val end = if (last) outer else join
            val shape = RoundedCornerShape(start, end, end, start)
            Box(
                Modifier
                    .size(48.dp)
                    .liquidTouch(shape)
                    .liquidGlassBodies(backdrop) { size ->
                        // One body carries the rounder side, a second squares off the other.
                        val r = maxOf(start, end).toPx()
                        val flat = minOf(start, end).toPx()
                        val half = size.width / 2f
                        val whole = GlassShape(Rect(0f, 0f, size.width, size.height), r, tint)
                        val side = when {
                            start > end -> Rect(half - flat, 0f, size.width, size.height)
                            end > start -> Rect(0f, 0f, half + flat, size.height)
                            else -> null
                        }
                        listOfNotNull(whole, side?.let { GlassShape(it, flat, tint) })
                    }
                    .clip(shape)
                    .clickable(source, indication = null, role = Role.Button, onClick = action.onClick),
                contentAlignment = Alignment.Center
            ) { Icon(action.icon, action.label, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

/** The floating action button as tinted glass; give [text] for the extended form. */
@Composable
fun LiquidFab(
    icon: ImageVector,
    description: String,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    text: String? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val corner = pressCorner(source, size / 2, size * 0.24f)
    Row(
        modifier
            .height(size)
            .widthIn(min = size)
            .liquidTouch(RoundedCornerShape(corner))
            .liquidGlass(backdrop, corner, glassFill(scheme.primary, 0.72f), GlassStyle.Bar)
            .clip(RoundedCornerShape(corner))
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (text == null) 0.dp else 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, description, Modifier.size(size * 0.43f), tint = scheme.onPrimary)
        if (text != null) Text(text, style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
    }
}

/** A glass search capsule. The clear mark appears once there is something to clear. */
@Composable
fun LiquidSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    placeholder: String = "Search"
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.height(52.dp).liquidGlass(backdrop, 26.dp, glassTint(), GlassStyle.Bar).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant)
        BasicTextField(
            query,
            onQueryChange,
            Modifier.weight(1f),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            singleLine = true,
            decorationBox = { field ->
                if (query.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                }
                field()
            }
        )
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Cancel, "Clear search",
                Modifier.clip(CircleShape).clickable { onQueryChange("") },
                tint = scheme.onSurfaceVariant
            )
        }
    }
}
