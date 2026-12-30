@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.galonasrama.student.ui

import com.galonasrama.student.glass.anchorLabel
import com.galonasrama.student.glass.anchorSkin
import com.galonasrama.student.glass.liquidTug
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

enum class SoftButtonStyle {
    /** The one main action: filled with the primary colour. */
    Primary,

    /** Everything else: the card colour with the soft line. */
    Neutral,

    /** A wash of primary, between the two. */
    Tonal,

    /** Line only. */
    Outline
}

/** The rim of a filled button: a light line, as glass catches it. */
@Composable
private fun rimOf(style: SoftButtonStyle): BorderStroke = when (style) {
    SoftButtonStyle.Primary -> BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
    SoftButtonStyle.Tonal -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    else -> softBorder()
}

private fun BorderStroke.colour(): Color = (brush as? SolidColor)?.value ?: Color.Transparent

/**
 * No ripple: the change of shape and the give already answer a press. A ripple also sticks on a button
 * whose press opens a menu over it, and leaves it a shade off its own colour.
 */
@Composable
private fun Still(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)

/** The Material button: a bordered pill that morphs to a rounded rectangle while pressed. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: SoftButtonStyle = SoftButtonStyle.Primary,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val (container, ink) = when (style) {
        SoftButtonStyle.Primary -> scheme.primary to scheme.onPrimary
        SoftButtonStyle.Neutral -> scheme.surfaceContainerHigh to scheme.onSurface
        SoftButtonStyle.Tonal -> scheme.primaryContainer to scheme.onPrimaryContainer
        SoftButtonStyle.Outline -> Color.Transparent to scheme.onSurface
    }
    val rim = rimOf(style)
    Still { Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier.anchorSkin(container, rim.colour(), height = 44.dp)
            .liquidTug(maxX = 10.dp, maxY = 8.dp, grab = true).heightIn(min = 44.dp),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = ink),
        border = rim,
        interactionSource = interactionSource
    ) {
        Row(Modifier.anchorLabel(), Arrangement.Center, Alignment.CenterVertically, content)
    } }
}

/** A round bordered icon button for the content layer. In floating chrome use GlassIconButton. */
@Composable
fun SoftIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    style: SoftButtonStyle = SoftButtonStyle.Neutral,
    onClick: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val (container, ink) = when (style) {
        SoftButtonStyle.Primary -> scheme.primary to scheme.onPrimary
        SoftButtonStyle.Tonal -> scheme.primaryContainer to scheme.onPrimaryContainer
        SoftButtonStyle.Neutral -> scheme.surfaceContainerHigh to scheme.onSurface
        SoftButtonStyle.Outline -> Color.Transparent to scheme.onSurface
    }
    val rim = rimOf(style)
    Still { OutlinedIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.anchorSkin(container, rim.colour())
            .liquidTug(maxX = 8.dp, maxY = 8.dp, grab = true).size(48.dp),
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = container, contentColor = ink),
        border = rim
    ) { Icon(icon, description, Modifier.anchorLabel().size(22.dp)) } }
}
