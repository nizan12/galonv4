package com.galonasrama.student.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Nothing here yet, or something went wrong: what it is, what to do, and the button that does it. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    error: Boolean = false,
    onAction: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val hue = if (error) scheme.error else scheme.primary
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(64.dp).background(hue.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, Modifier.size(30.dp), tint = hue) }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text, style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        if (action != null) SoftButton(onClick = onAction, style = SoftButtonStyle.Tonal) { Text(action) }
    }
}

/** The shape of something on its way, with a light passing over it. */
@Composable
fun Skeleton(modifier: Modifier, shape: Shape = CircleShape) {
    val scheme = MaterialTheme.colorScheme
    val at by rememberInfiniteTransition(label = "skeleton").animateFloat(
        -1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "sweep"
    )
    val light = scheme.onSurface.copy(alpha = 0.08f)
    Box(
        modifier.clip(shape).background(scheme.surfaceContainerHigh).drawWithContent {
            val x = size.width * at
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, light, Color.Transparent),
                    Offset(x - size.width / 2, 0f), Offset(x + size.width / 2, size.height)
                )
            )
        }
    )
}

/** A list row that has not arrived: the same height and places as the real one. */
@Composable
fun SkeletonRow(first: Boolean, last: Boolean) {
    SoftCard(Modifier.fillMaxWidth(), shape = listShape(first, last)) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp).height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Skeleton(Modifier.size(44.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                Skeleton(Modifier.fillMaxWidth(0.55f).height(14.dp))
                Skeleton(Modifier.fillMaxWidth(0.8f).height(12.dp))
            }
        }
    }
}
