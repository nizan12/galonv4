package com.galonasrama.student.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.liquidTouch

/**
 * A rectangle whose corners ease into its sides (a squircle). A plain rounded corner jumps from
 * straight to curved; this one starts bending earlier, over about half as much again as [radius].
 */
data class SmoothShape(private val radius: Dp, private val bottom: Dp = radius) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        // The length of side each corner takes, and how close its handles sit to the true corner.
        val p = with(density) { minOf(radius.toPx() * 1.528f, size.minDimension / 2f) }
        val q = with(density) { minOf(bottom.toPx() * 1.528f, size.minDimension / 2f) }
        val k = p * 0.18f
        val j = q * 0.18f
        val w = size.width
        val h = size.height
        return Outline.Generic(
            Path().apply {
                moveTo(p, 0f)
                lineTo(w - p, 0f)
                cubicTo(w - k, 0f, w, k, w, p)
                lineTo(w, h - q)
                cubicTo(w, h - j, w - j, h, w - q, h)
                lineTo(q, h)
                cubicTo(j, h, 0f, h - j, 0f, h - q)
                lineTo(0f, p)
                cubicTo(0f, k, k, 0f, p, 0f)
                close()
            }
        )
    }
}

/** The one line that draws every solid surface apart from the page. */
@Composable
fun softBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

/** Corners of a row in a grouped block: round outside, nearly square where two rows meet. */
fun listShape(first: Boolean, last: Boolean): Shape = SmoothShape(if (first) 22.dp else 6.dp, if (last) 22.dp else 6.dp)

/** A bordered squircle card. With [onClick] light wells up under the finger. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = SmoothShape(22.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    val body: @Composable () -> Unit = { Column(content = content) }
    if (onClick == null) {
        Surface(modifier = modifier, shape = shape, color = color, border = softBorder(), content = body)
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.liquidTouch(shape, pull = false),
            shape = shape,
            color = color,
            border = softBorder(),
            content = body
        )
    }
}

/** A section's name over its block, with something small at the end such as a count or a pill. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        trailing?.invoke()
    }
}

/** Rows that nearly touch and read as one block. */
@Composable
fun GroupedList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), content = content)
}

/** One row of a [GroupedList]: leading mark, title over a quieter line, something at the end. */
@Composable
fun ListRow(
    title: String,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false
) {
    val fill = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
    SoftCard(modifier.fillMaxWidth(), onClick, LocalRowShape.current ?: listShape(first, last), fill) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/** An icon on a wash of its own colour: the leading mark of rows and tiles. */
@Composable
fun IconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier, shape: Shape = SmoothShape(13.dp)) {
    Box(
        modifier.size(44.dp).clip(shape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, Modifier.size(22.dp), tint = color) }
}
