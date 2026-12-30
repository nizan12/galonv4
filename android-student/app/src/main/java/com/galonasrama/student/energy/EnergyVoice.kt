package com.galonasrama.student.energy

import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import com.galonasrama.student.glass.liquidTouch
import com.galonasrama.student.glass.liquidTug
import com.galonasrama.student.glass.rememberGlassBackdrop
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as blend
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.layout.fillMaxSize
import com.galonasrama.student.glass.LiquidPopover
import com.galonasrama.student.glass.MenuAnchor
import kotlin.math.sin
import kotlinx.coroutines.delay

/** What the assistant is doing; it decides how the light behaves. */
enum class VoiceState { Idle, Speaking, Thinking, Answered }

/** Two waves that never line up, so a simulated voice sounds like speech and not a metronome. */
internal fun fakeVoice(now: Float) = abs(sin(now * 6.3f) * 0.6f + sin(now * 10.7f + 1.3f) * 0.4f)

/**
 * The light round the edge of a listening surface: it pulses when idle, gathers as a person speaks,
 * drifts while processing and recedes once the answer is ready.
 */
@Composable
fun EnergyListeningGlow(state: VoiceState, modifier: Modifier = Modifier) {
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val soft = tween<Float>(700, easing = FastOutSlowInEasing)
    val speak by animateFloatAsState(if (state == VoiceState.Speaking) 1f else 0f, soft, label = "speak")
    val think by animateFloatAsState(if (state == VoiceState.Thinking) 1f else 0f, soft, label = "think")
    val done by animateFloatAsState(if (state == VoiceState.Answered) 1f else 0f, soft, label = "done")
    Canvas(modifier) {
        val now = clock.floatValue
        val voice = fakeVoice(now)
        val breath = 0.5f + 0.5f * sin(now * 2f)
        with(paint) {
            rim(
                lamp = (Math.PI / 2).toFloat() + think * 2.6f * sin(now * 1.6f),
                hue = 0.82f + 0.05f * sin(now * 0.7f) + think * 0.12f * sin(now * 2.4f),
                spread = 0.5f + speak * 0.5f,
                power = (0.75f + 0.12f * breath + speak * 0.3f) * (1f - done * 0.55f),
                radius = 36.dp.toPx(),
                depth = (3f + breath + speak * voice * 5f).dp.toPx()
            )
        }
    }
}

private const val QUESTION = "When is my flight to Fairbanks?"

/**
 * The voice pop-up: a sheet that grows out of the button that opened it, hears a question, says what
 * it is doing and answers, then folds back into the button. The conversation is simulated; no
 * microphone is used. Give [anchor] to that button with Modifier.menuAnchor. It needs an overlay host,
 * as menus do.
 */
@Composable
fun EnergyVoicePopup(visible: Boolean, anchor: MenuAnchor, onDismiss: () -> Unit) {
    val voice = remember { mutableStateOf(VoiceState.Idle) }
    LiquidPopover(
        visible, anchor, onDismiss,
        over = { shown -> EnergyScreenGlow(voice.value, shown) }
    ) { VoiceCard(onDismiss) { voice.value = it } }
}

/**
 * The glow round the screen while the assistant is there: on all sides at once, its corners rounded
 * like the screen's own, swelling with the voice. [shown] is how present it is, read while drawing.
 */
@Composable
fun EnergyScreenGlow(state: VoiceState, shown: () -> Float, modifier: Modifier = Modifier) {
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val view = LocalView.current
    val speak by animateFloatAsState(if (state == VoiceState.Speaking) 1f else 0f, tween(500), label = "speak")
    val done by animateFloatAsState(if (state == VoiceState.Answered) 1f else 0f, tween(900), label = "done")
    // It arrives as a flare, wide and bright, and settles to its own width.
    val flare = remember { Animatable(1f) }
    LaunchedEffect(Unit) { flare.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val now = clock.floatValue
        val corner = if (Build.VERSION.SDK_INT >= 31) {
            view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat()
        } else {
            null
        }
        val depth = 12.dp.toPx() + speak * fakeVoice(now) * 14.dp.toPx() + flare.value * 30.dp.toPx()
        with(paint) {
            halo(now, shown().coerceIn(0f, 1f) * (1f - done * 0.45f), corner?.takeIf { it > 0f } ?: 36.dp.toPx(), depth)
        }
    }
}

@Composable
private fun VoiceCard(onDismiss: () -> Unit, onState: (VoiceState) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // 0 greeting, 1 hearing, 2 reviewing, 3 searching, 4 answer. [round] restarts the exchange.
    var step by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var heard by remember { mutableIntStateOf(0) }
    LaunchedEffect(round) {
        step = 0
        heard = 0
        delay(1500)
        step = 1
        val words = QUESTION.split(" ")
        while (heard < words.size) {
            delay(380)
            heard++
        }
        delay(500)
        step = 2
        delay(1300)
        step = 3
        delay(1500)
        step = 4
    }
    val state = when (step) {
        0 -> VoiceState.Idle
        1 -> VoiceState.Speaking
        4 -> VoiceState.Answered
        else -> VoiceState.Thinking
    }
    SideEffect { onState(state) }
    Box(Modifier.fillMaxWidth().semantics { paneTitle = "Voice assistant" }) {
    Column(
            Modifier.fillMaxWidth().animateContentSize(EnergySpring.snappy()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 188.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    if (step == 3) 2 else step.coerceAtMost(4),
                    transitionSpec = {
                        (fadeIn(tween(300, 90)) + scaleIn(EnergySpring.bouncy(), 0.86f) + slideInVertically(EnergySpring.snappy()) { it / 8 }) togetherWith
                            (fadeOut(tween(200)) + scaleOut(EnergySpring.smooth(), 0.92f))
                    },
                    label = "exchange"
                ) { at ->
                    Column(
                        Modifier.fillMaxWidth().then(blurThrough()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (at) {
                            0 -> {
                                EnergyRevealText(
                                    "Hi, how can I help?",
                                    MaterialTheme.typography.headlineSmall,
                                    scheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    perLetter = 22
                                )
                                Text("Listening", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                            }
                            // The bubble widens as the words come in.
                            1 -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                val bubble = RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp)
                                EnergyRevealText(
                                    QUESTION.split(" ").take(heard).joinToString(" ").ifEmpty { "…" },
                                    MaterialTheme.typography.bodyLarge,
                                    scheme.onSurface,
                                    // It takes its words' size at once: a size trailing behind would cut them.
                                    Modifier.energyFilm(bubble, colour = scheme.surfaceContainerHighest)
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                    perLetter = 24
                                )
                            }
                            2 -> EnergyStatusPill(if (step >= 3) "Scanning your inbox…" else "Reviewing your request…")
                            else -> EnergyAnswerCard(
                                "Your flights are March 15 to 22.",
                                "Booking confirmation",
                                "From the airline"
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                RoundButton(Icons.Rounded.Mic, "Ask again") { round++ }
                RoundButton(Icons.Rounded.Close, "Close", onDismiss)
            }
        }
        EnergyListeningGlow(state, Modifier.matchParentSize())
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(60.dp)
            .liquidTouch()
            .energyFilm(CircleShape, colour = scheme.surfaceContainerHighest)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = scheme.onSurface) }
}

/**
 * The dictation capsule: stop on the left, send on the right, the voice drawn between them and a halo
 * that swells with it. Tap the middle button to start or stop. The voice is simulated.
 */
@Composable
fun EnergyVoiceBar(recording: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val live by animateFloatAsState(if (recording) 1f else 0f, EnergySpring.bouncy(), label = "live")
    // One sweep when recording starts: it blooms on the left, runs over the top and leaves on the right.
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(recording) {
        if (recording) sweep.snapTo(0f)
        // Stopping part way lets the sweep run out rather than cutting it off.
        sweep.animateTo(1f, tween((1600 * (1f - sweep.value)).toInt(), easing = LinearEasing))
    }
    val under = rememberGlassBackdrop()
    val ground = energyGround(scheme.surfaceContainer)
    Box(modifier.fillMaxWidth().height(96.dp).liquidTug(maxX = 8.dp, maxY = 6.dp), contentAlignment = Alignment.Center) {
        // Under the glass: the sweep, and the colour the voice stirs up.
        Canvas(Modifier.matchParentSize().energyUnder(under, ground)) {
            val now = clock.floatValue
            val inset = 16.dp.toPx()
            val tall = 60.dp.toPx()
            val top = (size.height - tall) / 2
            val capsule = androidx.compose.ui.geometry.Rect(Offset(inset, top), Size(size.width - inset * 2, tall))
            val s = sweep.value
            // The head crosses to the right cap first; the tail follows it in.
            val light = Stretch(
                tail = -0.1f + 0.62f * ramp(s, 0.25f, 1f),
                head = 0.08f + 0.5f * ramp(s, 0f, 0.85f)
            )
            glassBed(capsule, tall / 2, ground)
            with(paint) {
                comet(
                    capsule, light.at, light.ahead, light.behind,
                    hue = 0.04f + 0.34f * s,
                    power = ramp(s, 0f, 0.25f) * (1f - ramp(s, 0.5f, 1f)),
                    soft = 1.5f
                )
            }
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(60.dp).energyGlass(under, 30.dp, MeltBase, meltStyle()).clip(CircleShape).drawBehind {
            val s = sweep.value
            val light = Stretch(tail = -0.1f + 0.62f * ramp(s, 0.25f, 1f), head = 0.08f + 0.5f * ramp(s, 0f, 0.85f))
            with(paint) {
                comet(
                    androidx.compose.ui.geometry.Rect(Offset.Zero, size), light.at, light.ahead, light.behind,
                    hue = 0.04f + 0.34f * s,
                    power = MeltPower * ramp(s, 0f, 0.25f) * (1f - ramp(s, 0.5f, 1f)),
                    soft = 1.5f * MeltSpread
                )
            }
        })
        // The voice itself lies on the glass, sharp.
        Canvas(Modifier.matchParentSize()) {
            val now = clock.floatValue
            val inset = 16.dp.toPx()
            val tall = 60.dp.toPx()
            val top = (size.height - tall) / 2
            val capsule = androidx.compose.ui.geometry.Rect(Offset(inset, top), Size(size.width - inset * 2, tall))
            val start = capsule.left + 64.dp.toPx()
            val end = capsule.right - 64.dp.toPx()
            val step = 6.dp.toPx()
            val bars = ((end - start) / step).toInt()
            for (i in 0..bars) {
                val x = start + i * step
                val across = i / bars.toFloat()
                // Loudest a little right of the middle, quiet toward the ends, like the voice travelling.
                // Loudest a little right of the middle; it opens out from there once the sweep has passed.
                val wide = 0.08f + 0.34f * ramp(sweep.value, 0.35f, 1f)
                val loud = (1f - abs(across - 0.6f) / wide).coerceAtLeast(0f)
                val talk = live * loud * 30.dp.toPx() * (0.35f + 0.65f * abs(sin(now * 8f + i * 1.7f))) * (0.3f + 0.7f * fakeVoice(now + i * 0.05f))
                val height = 3.dp.toPx() + talk
                drawRoundRect(
                    blend(EnergyColor.Blue, EnergyColor.Violet, across),
                    Offset(x - 1.5.dp.toPx(), size.height / 2 - height / 2),
                    Size(3.dp.toPx(), height),
                    CornerRadius(1.5.dp.toPx()),
                    alpha = 0.45f + 0.55f * live.coerceIn(0f, 1f)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 26.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).liquidTouch().energyFilm(CircleShape, alpha = 0.8f).clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = if (recording) "Stop" else "Start", onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                EnergySymbol(
                    if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    if (recording) "Stop recording" else "Start recording",
                    Modifier.size(20.dp), tint = scheme.onSurface
                )
            }
            Box(
                Modifier.size(40.dp).graphicsLayer { alpha = 0.4f + 0.6f * live.coerceIn(0f, 1f) }
                    .liquidTouch().energyFilm(CircleShape, colour = EnergyColor.Blue).clip(CircleShape)
                    .clickable(enabled = recording, role = Role.Button, onClick = onToggle),
                contentAlignment = Alignment.Center
            ) { Icon(SendIcon, "Send", Modifier.size(20.dp), tint = Color.White) }
        }
    }
}
