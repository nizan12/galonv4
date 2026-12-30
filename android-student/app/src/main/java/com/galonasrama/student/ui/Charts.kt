package com.galonasrama.student.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * One series over named steps, as bars or a line. The number and its unit stand above; touch or
 * drag across to read another step.
 */
@Composable
fun SeriesChart(
    values: List<Float>,
    labels: List<String>,
    unit: String,
    modifier: Modifier = Modifier,
    line: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    if (values.isEmpty()) {
        Text("No data to show yet.", modifier, color = scheme.onSurfaceVariant)
        return
    }
    var picked by remember(values.size) { mutableIntStateOf(values.lastIndex) }
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, spring(0.85f, 90f)) }
    val top = values.max().coerceAtLeast(1f)
    val primary = scheme.primary
    val quiet = scheme.primary.copy(alpha = 0.3f)
    val rule = scheme.outlineVariant.copy(alpha = 0.5f)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("%,.0f".format(values[picked]), style = MaterialTheme.typography.headlineMedium)
            Text(
                "$unit, ${labels[picked]}",
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .semantics {
                    contentDescription = values.indices.joinToString { "${labels[it]} ${values[it].toInt()} $unit" }
                }
                .pointerInput(values.size) {
                    awaitEachGesture {
                        fun pick(x: Float) {
                            picked = (x / size.width * values.size).toInt().coerceIn(0, values.lastIndex)
                        }
                        val down = awaitFirstDown()
                        pick(down.position.x)
                        horizontalDrag(down.id) {
                            pick(it.position.x)
                            it.consume()
                        }
                    }
                }
        ) {
            val cell = size.width / values.size
            fun x(i: Int) = cell * (i + 0.5f)
            fun y(i: Int) = size.height - (size.height - 8.dp.toPx()) * values[i] / top * grown.value
            drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (line) {
                val path = Path().apply {
                    values.indices.forEach { if (it == 0) moveTo(x(0), y(0)) else lineTo(x(it), y(it)) }
                }
                val under = Path().apply {
                    addPath(path)
                    lineTo(x(values.lastIndex), size.height)
                    lineTo(x(0), size.height)
                    close()
                }
                drawPath(under, Brush.verticalGradient(listOf(primary.copy(alpha = 0.28f), Color.Transparent)))
                drawPath(path, primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawLine(rule, Offset(x(picked), 0f), Offset(x(picked), size.height), 1.dp.toPx())
                drawCircle(primary, 6.dp.toPx(), Offset(x(picked), y(picked)))
            } else {
                val wide = minOf(cell * 0.6f, 36.dp.toPx())
                values.indices.forEach {
                    val tall = (size.height - y(it)).coerceAtLeast(wide / 2)
                    drawRoundRect(
                        if (it == picked) primary else quiet,
                        Offset(x(it) - wide / 2, size.height - tall), Size(wide, tall), CornerRadius(wide / 3)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, label ->
                Text(
                    label, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (i == picked) scheme.onSurface else scheme.onSurfaceVariant
                )
            }
        }
    }
}
