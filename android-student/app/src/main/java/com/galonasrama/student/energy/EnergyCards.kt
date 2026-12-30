package com.galonasrama.student.energy

import com.galonasrama.student.ui.softBorder
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.galonasrama.student.glass.isLightSurface
import com.galonasrama.student.glass.liquidTouch
import com.galonasrama.student.glass.liquidTug
import com.galonasrama.student.glass.rememberGlassBackdrop
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

internal val SendIcon: ImageVector get() = Icons.Rounded.ArrowUpward

private val Down = (PI / 2).toFloat()

/** A chip that offers the assistant: white, with a multicolour light under its edge. */
@Composable
fun EnergyAiChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val sweep: DrawScope.(Float, Float) -> Unit = { strength, soft ->
        val k = ((clock.floatValue % 3.4f) / 2.2f).coerceAtMost(1f)
        val light = Stretch(tail = ramp(k, 0.22f, 1f), head = ramp(k, 0f, 0.72f))
        with(paint) {
            comet(
                Rect(Offset.Zero, size), light.at, light.ahead, light.behind, 0.2f + k * 0.3f,
                power = strength * ramp(k, 0f, 0.22f) * (1f - ramp(k, 0.55f, 1f)),
                soft = soft
            )
        }
    }
    val under = rememberGlassBackdrop()
    val ground = energyGround(scheme.surfaceContainer)
    Box(modifier.liquidTug(maxX = 10.dp, maxY = 8.dp, grab = true), propagateMinConstraints = true) {
        // Every few seconds the light runs once round the chip, and the glass bends it as it passes.
        Box(Modifier.matchParentSize().energyUnder(under, ground).drawBehind {
            glassBed(Rect(Offset.Zero, size), size.height / 2, ground)
            sweep(1f, 1f)
        })
        Row(
            Modifier
                .height(48.dp)
                .energyGlass(under, 24.dp, MeltBase, meltStyle())
                .clip(CircleShape)
                .drawBehind { sweep(MeltPower, MeltSpread) }
                .liquidTouch()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(20.dp), tint = scheme.onSurface)
            Text(label, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, softWrap = false)
        }
    }
}

/** Says, in words, what the assistant is doing. A new line pushes the old one up. */
@Composable
fun EnergyStatusPill(status: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    // On a surface that can be looked through it is glass over that surface; alone, over its own light.
    val scene = LocalEnergyBackdrop.current
    val own = rememberGlassBackdrop()
    // The deep blue sinks into dark glass; its brighter neighbour reads on it.
    val blue = if (isLightSurface()) EnergyColor.Blue else Color(0xFF9CC4FF)
    val dense = if (isLightSurface()) 0.74f else 0.86f
    val ground = energyGround(scheme.surfaceContainer)
    Box(modifier, propagateMinConstraints = true) {
        if (scene == null) {
            Box(Modifier.matchParentSize().energyUnder(own, ground).drawBehind {
                glassBed(Rect(Offset.Zero, size), size.height / 2, ground)
            })
        }
        Row(
            Modifier
                // Over a scene, which may be dark or busy, the glass is the bars' own near white.
                .then(
                    if (scene == null) Modifier.energyGlass(own, 26.dp, dense)
                    else Modifier.energyGlass(scene, 26.dp, dense)
                )
                // Alone on a light page, or a light card, it needs a line round it.
                .then(if (scene == null && isLightSurface()) Modifier.border(softBorder(), CircleShape) else Modifier)
                // The words change under the glass's own outline, never past it.
                .clip(CircleShape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ManageSearch, null, Modifier.size(20.dp), tint = blue)
            EnergyRollText(status, MaterialTheme.typography.bodyLarge, blue)
        }
    }
}

/** Dots that stream downward, growing, and stretch into bars before they go. */
@Composable
fun EnergyDotsLoader(modifier: Modifier = Modifier) {
    val clock = rememberSeconds()
    val under = rememberGlassBackdrop()
    val ground = energyGround(MaterialTheme.colorScheme.surfaceContainer)
    Box(modifier.size(88.dp, 132.dp)) {
        val scene = LocalEnergyBackdrop.current
        if (scene == null) Box(Modifier.matchParentSize().energyUnder(under, ground))
        Box(Modifier.matchParentSize().energyGlass(scene ?: under, 32.dp))
        Canvas(Modifier.matchParentSize().padding(vertical = 8.dp)) {
            val now = clock.floatValue
            val count = 7
            repeat(count) { i ->
                val x = (i / count.toFloat() + now * 0.42f) % 1f
                // Slow and close together at the top, quick at the bottom.
                val y = size.height * (0.35f * x + 0.65f * x * x)
                val tall = (3f + 9f * ramp(x, 0f, 0.7f)).dp.toPx()
                val wide = tall + ramp(x, 0.62f, 0.86f) * 24.dp.toPx()
                drawRoundRect(
                    androidx.compose.ui.graphics.lerp(EnergyColor.Green, EnergyColor.Cyan, x),
                    Offset((size.width - wide) / 2, y - tall / 2),
                    Size(wide, tall),
                    CornerRadius(tall / 2),
                    alpha = ramp(x, 0f, 0.12f) * (1f - ramp(x, 0.88f, 1f))
                )
            }
        }
    }
}

/** A card with light pooled along its lower edge; the light shows it was made for you just now. */
@Composable
fun EnergyGlowCard(
    modifier: Modifier = Modifier,
    power: Float = 1.15f,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val under = rememberGlassBackdrop()
    val ground = energyGround(scheme.surfaceContainer)
    Box(modifier, propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().energyUnder(under, ground).drawBehind {
            glassBed(Rect(Offset.Zero, size), 28.dp.toPx(), ground)
        })
        Column(
            Modifier
                .energyGlass(LocalEnergyBackdrop.current ?: under, 28.dp)
                .clip(RoundedCornerShape(28.dp))
                .drawBehind {
                    // The colour drifts from blue through lavender to pink and back.
                    val now = clock.floatValue
                    with(paint) {
                        rim(Down + sin(now * 0.8f) * 0.6f, 0.9f + 0.11f * sin(now * 0.6f), 0.4f, power, 28.dp.toPx(), 11.dp.toPx())
                    }
                }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/** The answer, plainly, with where it came from underneath. */
@Composable
fun EnergyAnswerCard(answer: String, source: String, from: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().energyFilm(RoundedCornerShape(24.dp), alpha = 0.78f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EnergyRevealText(answer, MaterialTheme.typography.titleMedium, scheme.onSurface)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.surfaceContainerHigh)
                .border(softBorder(), RoundedCornerShape(16.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Email, null, tint = EnergyColor.Red)
            Column(Modifier.weight(1f)) {
                Text(source, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Text(from, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Text("Gmail", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
        }
    }
}
