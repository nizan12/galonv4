package com.galonasrama.student.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.liquidTug

private val Shape = SmoothShape(18.dp)
private val Inset = 22.dp

/** The label on the line is the resting one drawn smaller: 16 sp becomes 12 sp. */
private const val Small = 0.75f

/**
 * A field on its own, outside a form group: the label rests inside it and rides up into the line on a
 * spring, opening a gap there. An optional [suffix] names the unit and [helper] explains underneath.
 */
@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "",
    helper: String = "",
    error: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val scheme = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val up by animateFloatAsState(
        if (focused || value.isNotEmpty()) 1f else 0f,
        spring(dampingRatio = 0.72f, stiffness = 500f), label = "label"
    )
    val accent = if (error) scheme.error else scheme.primary
    val line by animateColorAsState(if (focused || error) accent else scheme.outlineVariant, label = "line")
    val weight by animateDpAsState(if (focused || error) 2.dp else 1.dp, label = "weight")
    var labelWidth by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Room above the line for the half of the label that stands over it.
        Box(Modifier.padding(top = 8.dp).liquidTug(maxX = 8.dp, maxY = 6.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value,
                onValueChange,
                Modifier.fillMaxWidth().semantics {
                    contentDescription = if (suffix.isEmpty()) label else "$label, $suffix"
                    if (error) error(helper)
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(accent),
                singleLine = true,
                keyboardOptions = keyboardOptions,
                interactionSource = source,
                decorationBox = { field ->
                    Row(
                        Modifier
                            .heightIn(min = 56.dp)
                            .onSizeChanged { height = it.height }
                            .drawBehind {
                                val stroke = weight.toPx()
                                // The gap opens from the middle outwards, only as the label gets near the line.
                                val full = labelWidth * Small + 8.dp.toPx()
                                val open = full * ((up - 0.5f) * 2f).coerceIn(0f, 1f)
                                val start = Inset.toPx() - 4.dp.toPx() + (full - open) / 2
                                val left = if (rtl) size.width - start - open else start
                                val inner = size.copy(size.width - stroke, size.height - stroke)
                                clipRect(left, -stroke, left + open, stroke * 2, ClipOp.Difference) {
                                    translate(stroke / 2, stroke / 2) {
                                        drawOutline(Shape.createOutline(inner, layoutDirection, this), line, style = Stroke(stroke))
                                    }
                                }
                            }
                            .padding(horizontal = Inset),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) { field() }
                        if (suffix.isNotEmpty()) {
                            Text(
                                suffix,
                                Modifier.graphicsLayer { alpha = up.coerceIn(0f, 1f) }.clearAndSetSemantics {},
                                style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
            Text(
                label,
                Modifier
                    .padding(start = Inset)
                    .onSizeChanged { labelWidth = it.width }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                        scaleX = 1f - (1f - Small) * up
                        scaleY = scaleX
                        translationY = -height / 2f * up
                    }
                    .clearAndSetSemantics {},
                style = MaterialTheme.typography.bodyLarge,
                color = if (error) scheme.error else if (focused) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (helper.isNotEmpty()) {
            Text(
                helper, Modifier.padding(horizontal = Inset),
                style = MaterialTheme.typography.bodySmall,
                color = if (error) scheme.error else scheme.onSurfaceVariant
            )
        }
    }
}
