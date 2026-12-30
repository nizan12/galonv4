package com.galonasrama.student.energy

import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/* The motion of the launch film, measured frame by frame. */

/** 0 before [from], 1 after [to], eased between. */
internal fun ramp(x: Float, from: Float, to: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Where the light on a capsule is, [phase] laps in. It never stops: quick round the two caps, slower
 * across the middle of the top and bottom, its tails breathing as it goes.
 */
internal class Lap(phase: Float) {
    private val turn = phase * 4f * Math.PI.toFloat()

    val at = phase + 0.55f * kotlin.math.sin(turn) / (4f * Math.PI.toFloat())
    val ahead = 0.3f + 0.07f * kotlin.math.sin(turn)
    val behind = 0.3f - 0.07f * kotlin.math.sin(turn)
    val hue = 0.11f + 0.11f * kotlin.math.cos(at * 2f * Math.PI.toFloat())
}

/**
 * A stretch of light from [tail] forward to [head], brightest [focus] of the way along. Light here never
 * just fades: it leaves by its tail catching up with its head.
 */
internal class Stretch(tail: Float, head: Float, focus: Float = 0.7f) {
    private val from = minOf(tail, head)
    private val to = maxOf(tail, head)
    val at = from + (to - from) * focus
    // A short stretch keeps soft ends: at no length at all an end would be cut square.
    val ahead = maxOf(to - at, 0.045f)
    val behind = maxOf(at - from, 0.045f)
}

/**
 * Text that arrives the way the film writes it: left to right, each letter out of a blue blur, sharpening
 * and then settling into [color]. When [text] only grows, only the new letters arrive.
 */
@Composable
fun EnergyRevealText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    perLetter: Int = 30,
    maxLines: Int = Int.MAX_VALUE
) {
    val shown = remember { Animatable(0f) }
    val last = remember { mutableStateOf("") }
    LaunchedEffect(text) {
        if (!text.startsWith(last.value)) shown.snapTo(0f)
        last.value = text
        val end = text.length + Window + Cooling
        shown.animateTo(end, tween(((end - shown.value) * perLetter).toInt().coerceAtLeast(0), easing = LinearEasing))
    }
    BasicText(
        buildAnnotatedString {
            val head = shown.value
            text.forEachIndexed { i, letter ->
                val sharp = ((head - i) / Window).coerceIn(0f, 1f)
                val settled = ((head - i - Window) / Cooling).coerceIn(0f, 1f)
                val ink = lerp(EnergyColor.Blue, color, settled)
                val shadow = if (sharp > 0f && sharp < 1f) {
                    Shadow(EnergyColor.Blue.copy(alpha = sharp), Offset.Zero, (1f - sharp) * 30f + 1f)
                } else null
                withStyle(SpanStyle(color = ink.copy(alpha = sharp * sharp), shadow = shadow)) { append(letter) }
            }
        },
        modifier,
        style.copy(textAlign = textAlign),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

private const val Window = 7f
private const val Cooling = 22f

/**
 * One line that changes by rolling. The whole line turns over, letter after letter from the left, letters
 * the two lines share included, while the width glides from the old one to the new in a single movement.
 */
@Composable
fun EnergyRollText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        text,
        modifier.clearAndSetSemantics { contentDescription = text },
        // Nothing is clipped: a letter is gone by its own fading, never by an edge passing over it.
        transitionSpec = {
            (EnterTransition.None togetherWith ExitTransition.None) using
                SizeTransform(clip = false) { from, to ->
                    // Widening starts at once, to make room. Narrowing waits for the old letters,
                    // or they would be left standing outside whatever holds the line.
                    if (to.width >= from.width) tween(RollWidth, easing = FastOutSlowInEasing)
                    else tween(RollWidth, RollOut + RollOutSpread, FastOutSlowInEasing)
                }
        },
        contentAlignment = Alignment.CenterStart,
        label = "roll"
    ) { line ->
        // A long line turns no later than a short one.
        val step = (Spread / line.length.coerceAtLeast(1)).coerceAtMost(30)
        Row {
            line.forEachIndexed { i, letter ->
                // One number per letter: 1 waiting below, 0 in place, -1 gone above. Where it is, how
                // soft it is and how faint all come from it, so the blur is only ever on what moves.
                val at by transition.animateFloat(
                    {
                        // Letters leave quicker than they arrive, ahead of the width closing on them.
                        // At each place the old letter is gone before the new one shows, or the two
                        // lines lie over each other, which on a dark ground reads as a smear.
                        if (targetState == EnterExitState.PostExit) tween(RollOut, i * RollOutSpread / line.length.coerceAtLeast(1), FastOutSlowInEasing)
                        else tween(RollTime, RollOut * 4 / 5 + i * step, FastOutSlowInEasing)
                    },
                    label = "letter"
                ) {
                    when (it) {
                        EnterExitState.PreEnter -> 1f
                        EnterExitState.Visible -> 0f
                        EnterExitState.PostExit -> -1f
                    }
                }
                val away = abs(at).coerceAtMost(1f)
                BasicText(
                    letter.toString(),
                    Modifier
                        .graphicsLayer {
                            translationY = at * size.height * 0.7f
                            alpha = 1f - away
                        }
                        .blur(8.dp * away, BlurredEdgeTreatment.Unbounded),
                    style = style.copy(color = color),
                    softWrap = false
                )
            }
        }
    }
}

private const val RollTime = 340
private const val RollOut = 160
private const val RollWidth = 360
private const val RollOutSpread = 60
private const val Spread = 240

/** Leaving content goes out of focus and arriving content comes into it. Needs Android 12; else a fade. */
@Composable
internal fun AnimatedVisibilityScope.blurThrough(radius: Dp = 18.dp): Modifier {
    val blur by transition.animateDp({ spring(1f, 260f) }, label = "blur") { if (it == EnterExitState.Visible) 0.dp else radius }
    return Modifier.blur(blur.coerceAtLeast(0.dp), BlurredEdgeTreatment.Unbounded)
}
