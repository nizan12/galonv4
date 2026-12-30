package com.galonasrama.student.energy

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.util.lerp
import com.galonasrama.student.glass.GlassShape
import com.galonasrama.student.glass.GlassStyle
import com.galonasrama.student.glass.liquidGlassBodies
import com.galonasrama.student.glass.rememberGlassBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Searching by circling: a bright head draws a ring round the subject, the ring squares off into four
 * corners, and the machine says what it found. Tap to run it again. The picture is drawn, not a photo.
 */
@Composable
fun EnergyVisualSearch(modifier: Modifier = Modifier) {
    var run by remember { mutableIntStateOf(0) }
    val circle = remember { Animatable(0f) }
    val frame = remember { Animatable(0f) }
    var status by remember { mutableStateOf("Tap to circle") }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        circle.snapTo(0f)
        frame.snapTo(0f)
        status = "Circling…"
        circle.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        status = "Searching…"
        frame.animateTo(1f, spring(0.7f, 180f))
        kotlinx.coroutines.delay(1200)
        status = "Aurora borealis"
    }
    val picture = rememberGlassBackdrop()
    val lensStyle = GlassStyle.Droplet
    Box(
        modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(28.dp))
            .clickable(role = Role.Button, onClickLabel = "Search part of the picture") { run++ },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxSize().energyUnder(picture, Color(0xFF06181A))) {
            night()
            val middle = Offset(size.width / 2, size.height * 0.42f)
            val radius = size.height * 0.27f
            val drawn = circle.value
            val squared = frame.value
            // The ring: a tail that brightens up to its head, going a little more than once round.
            if (drawn > 0f && squared < 1f) {
                val head = -90f + drawn * 420f
                val tail = (head + 90f).coerceAtMost(250f)
                // One arc with a gradient that turns with the head, so the tail has no joints.
                rotate(head, middle) {
                    drawArc(
                        Brush.sweepGradient(
                            0f to Color.Transparent,
                            1f - tail / 360f to Color.Transparent,
                            1f to Color.White,
                            center = middle
                        ),
                        -tail, tail, false,
                        middle - Offset(radius, radius), Size(radius * 2, radius * 2),
                        alpha = (1f - squared).coerceIn(0f, 1f),
                        style = Stroke(4.dp.toPx())
                    )
                }
                val angle = head * (Math.PI / 180f).toFloat()
                val dot = middle + Offset(cos(angle), sin(angle)) * radius
                val faded = (1f - squared).coerceIn(0f, 1f)
                drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), dot, 22.dp.toPx()), 22.dp.toPx(), dot, faded)
                drawCircle(Color.White, 5.dp.toPx(), dot, faded)
            }
        }
        // A drop of glass leads the ring, then spreads into a pane over what was circled.
        Box(
            Modifier.fillMaxSize().liquidGlassBodies(
                picture,
                lensStyle,
                styleNow = {
                    val k = frame.value.coerceIn(0f, 1f)
                    lensStyle.copy(zoom = lerp(1.2f, 1.04f, k), refraction = lerp(lensStyle.refraction, 0.9f, k))
                }
            ) { area ->
                val middle = Offset(area.width / 2, area.height * 0.42f)
                val radius = area.height * 0.27f
                val drawn = circle.value
                val squared = frame.value
                val angle = (-90f + drawn * 420f) * (Math.PI / 180f).toFloat()
                // At rest it waits in the middle; circling, it rides the head of the ring.
                val out = ramp(drawn, 0f, 0.15f)
                val at = middle + Offset(cos(angle), sin(angle)) * (radius * out)
                val size = lerp(38.dp.toPx(), 30.dp.toPx(), out)
                val half = radius * (1.25f - 0.25f * squared)
                val rect = Rect(
                    lerp(at.x - size, middle.x - half * 1.15f, squared), lerp(at.y - size, middle.y - half, squared),
                    lerp(at.x + size, middle.x + half * 1.15f, squared), lerp(at.y + size, middle.y + half, squared)
                )
                listOf(GlassShape(rect, lerp(size, 14.dp.toPx(), squared.coerceIn(0f, 1f)), Color.White.copy(alpha = 0.04f)))
            }
        )
        Canvas(Modifier.fillMaxSize()) {
            val middle = Offset(size.width / 2, size.height * 0.42f)
            val radius = size.height * 0.27f
            val squared = frame.value
            if (squared > 0f) {
                val half = radius * (1.25f - 0.25f * squared)
                val arm = 30.dp.toPx()
                val bend = 14.dp.toPx()
                for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
                    val corner = middle + Offset(sx * half * 1.15f, sy * half)
                    val path = Path().apply {
                        moveTo(corner.x - sx * arm, corner.y)
                        lineTo(corner.x - sx * bend, corner.y)
                        quadraticTo(corner.x, corner.y, corner.x, corner.y - sy * bend)
                        lineTo(corner.x, corner.y - sy * arm)
                    }
                    drawPath(path, Color.White, squared.coerceIn(0f, 1f), Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
        CompositionLocalProvider(LocalEnergyBackdrop provides picture) {
            EnergyStatusPill(status, Modifier.padding(bottom = 16.dp))
        }
    }
}

/** A night sky with a green aurora over firs. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.night() {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF051B22), Color(0xFF0C3B3A), Color(0xFF06181A))))
    for ((x, strength) in listOf(0.3f to 0.55f, 0.52f to 0.8f, 0.72f to 0.45f)) {
        val at = Offset(size.width * x, size.height * 0.34f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3CF29A).copy(alpha = strength), Color.Transparent), at, size.height * 0.36f), size.height * 0.36f, at)
    }
    val trees = Path()
    var i = 0
    var x = -20f
    while (x < size.width + 20f) {
        val tall = size.height * (0.18f + 0.14f * kotlin.math.abs(sin(i * 2.3f)))
        val wide = tall * 0.42f
        val near = kotlin.math.abs(x / size.width - 0.5f) < 0.16f
        val top = size.height * 0.86f - if (near) tall * 0.4f else tall
        trees.moveTo(x - wide / 2, size.height * 0.9f)
        trees.lineTo(x, top)
        trees.lineTo(x + wide / 2, size.height * 0.9f)
        trees.close()
        x += wide * 0.7f
        i++
    }
    drawPath(trees, Color(0xFF031012))
    drawRoundRect(Color(0xFF031012), Offset(0f, size.height * 0.86f), Size(size.width, size.height * 0.14f), CornerRadius.Zero)
}
