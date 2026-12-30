package com.galonasrama.student.energy

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import com.galonasrama.student.glass.offsetFrom
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.GlassBackdrop
import com.galonasrama.student.glass.GlassStyle
import com.galonasrama.student.glass.glassFill
import com.galonasrama.student.glass.isLightSurface
import com.galonasrama.student.glass.liquidGlass

/*
 * The glass of the Energy components. The light is drawn on a layer of its own, under the glass, so the
 * glass has something to bend: a gradient seen through a curved rim is what makes it read as glass.
 */

/** What lies behind the pieces, when they can look through it: a picture, a wallpaper, the voice card. Null on a plain page. */
val LocalEnergyBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/** Apple's three springs: no bounce, a little, and a lot. */
internal object EnergySpring {
    fun <T> smooth(): FiniteAnimationSpec<T> = spring(1f, 220f)
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(0.82f, 380f)
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(0.64f, 300f)
}

/**
 * Records what lies under a piece of glass: the scene behind, if there is one, and the light drawn
 * here. Only the light is put on screen, so nothing is painted twice. [ground] is what the glass sees
 * where nothing was drawn.
 */
@Composable
internal fun Modifier.energyUnder(backdrop: GlassBackdrop, ground: Color): Modifier {
    val scene = LocalEnergyBackdrop.current
    val light = rememberGraphicsLayer()
    var own by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return this
        .onGloballyPositioned {
            own = it
            backdrop.coordinates = it
            backdrop.position = it.positionInWindow()
        }
        .drawWithContent {
            val area = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
            backdrop.fill = ground
            light.record(size = area) { this@drawWithContent.drawContent() }
            backdrop.layer.record(size = area) {
                if (scene != null) {
                    val at = scene.offsetFrom(own, backdrop.position)
                    translate(at.x, at.y) { drawLayer(scene.layer) }
                }
                drawLayer(light)
            }
            drawLayer(light)
        }
}

/** The ground a piece paints under its glass: none where there is a scene to see. */
@Composable
internal fun energyGround(plain: Color): Color = if (LocalEnergyBackdrop.current == null) plain else Color.Transparent

/** The app's own glass, over [backdrop]. [base] is how dense it is at the default glass setting. */
@Composable
internal fun Modifier.energyGlass(
    backdrop: GlassBackdrop,
    corner: Dp,
    base: Float = 0.74f,
    style: GlassStyle = energyStyle()
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val colour = if (isLightSurface()) scheme.surfaceContainerLowest else scheme.surfaceContainerHigh
    return liquidGlass(backdrop, corner, glassFill(colour, base), style)
}

/** How dense the glass is where a comet runs round it: thin enough for the light to come through. */
internal const val MeltBase = 0.46f

/** The share of the comet drawn again inside the glass, wider, so it runs into the pill. */
internal const val MeltPower = 0.7f
internal const val MeltSpread = 1.8f

/** And how soft, so the light under it spreads instead of showing as a second line. */
@Composable
internal fun meltStyle(): GlassStyle = energyStyle().copy(blur = 6.dp)

/**
 * The lens of these pieces. A dark theme bends at full strength (a light one at 0.6), which on a
 * capsule this small draws whatever lies behind as two more capsules inside it. So it bends less there.
 */
@Composable
internal fun energyStyle(): GlassStyle =
    if (isLightSurface()) GlassStyle.Regular
    else GlassStyle.Regular.copy(blur = 5.dp, bevel = 13.dp, refraction = 0.7f, dispersion = 0.03f)

/**
 * The body of a capsule or card as the glass sees it: its plain ground, with a faint shade below that
 * lifts the glass off the page. It adds no colour of its own; only the Energy light does that.
 */
internal fun DrawScope.glassBed(body: Rect, radius: Float, ground: Color) {
    if (ground.alpha == 0f) return
    for (i in 1..4) {
        val spread = i * 1.5.dp.toPx()
        drawRoundRect(
            Color.Black.copy(alpha = 0.012f),
            body.topLeft + Offset(-spread, -spread + 3.dp.toPx()),
            Size(body.width + spread * 2, body.height + spread * 2),
            CornerRadius(radius + spread)
        )
    }
    drawRoundRect(ground, body.topLeft, body.size, CornerRadius(radius))
}

/**
 * A control that sits on glass. Glass is never stacked on glass, so it is a bright film with a rim lit
 * from the top, as the glass around it is.
 */
@Composable
internal fun Modifier.energyFilm(shape: Shape, alpha: Float = 0.62f, colour: Color? = null): Modifier {
    val light = isLightSurface()
    val fill = colour ?: MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = alpha)
    // On a light theme a bright rim is white on white: a pale fill needs a real line to be seen.
    val line = MaterialTheme.colorScheme.outlineVariant
    val rim = if (light && (colour == null || colour.luminance() > 0.5f)) SolidColor(line) else Brush.verticalGradient(
        listOf(Color.White.copy(alpha = if (light) 0.95f else 0.34f), Color.White.copy(alpha = if (light) 0.2f else 0.04f), Color.White.copy(alpha = if (light) 0.6f else 0.16f))
    )
    return this.background(fill, shape).border(1.dp, rim, shape)
}

/** An icon that turns into another the way Apple's symbols do: the old one shrinks out of focus as the new one comes. */
@Composable
internal fun EnergySymbol(icon: ImageVector, description: String?, modifier: Modifier = Modifier, tint: Color) {
    AnimatedContent(
        icon,
        transitionSpec = {
            (scaleIn(EnergySpring.bouncy(), 0.4f) + fadeIn(spring(1f, 500f))) togetherWith
                (scaleOut(EnergySpring.snappy(), 0.4f) + fadeOut(spring(1f, 700f)))
        },
        contentAlignment = Alignment.Center,
        label = "symbol"
    ) { shown ->
        Box(blurThrough(8.dp)) { Icon(shown, description, modifier, tint) }
    }
}
