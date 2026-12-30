package com.galonasrama.student.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Hues = listOf(
    Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6), Color(0xFFF43F5E), Color(0xFF06B6D4)
)

private fun initials(name: String) =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

/** A person without a picture: initials on a colour that is always theirs, a dot when they are there. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp, online: Boolean = false) {
    val hue = Hues[name.hashCode().mod(Hues.size)]
    val surface = MaterialTheme.colorScheme.surfaceContainer
    Box(
        modifier.size(size).clearAndSetSemantics { contentDescription = if (online) "$name, active" else name }
    ) {
        Box(
            Modifier.size(size).background(lerp(surface, hue, 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                initials(name),
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
                color = lerp(MaterialTheme.colorScheme.onSurface, hue, 0.35f)
            )
        }
        if (online) Box(
            Modifier.align(Alignment.BottomEnd).size(size * 0.3f)
                .background(Color(0xFF22C55E), CircleShape).border(2.dp, surface, CircleShape)
        )
    }
}

/** Several people in the room of two or three; the rest are counted. */
@Composable
fun AvatarStack(names: List<String>, modifier: Modifier = Modifier, max: Int = 4, size: Dp = 40.dp) {
    val ring = MaterialTheme.colorScheme.surfaceContainer
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(-size * 0.28f)) {
        names.take(max).forEach { Avatar(it, Modifier.border(2.dp, ring, CircleShape), size) }
        if (names.size > max) Box(
            Modifier.size(size).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                .border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center
        ) { Text("+${names.size - max}", style = MaterialTheme.typography.labelMedium) }
    }
}
