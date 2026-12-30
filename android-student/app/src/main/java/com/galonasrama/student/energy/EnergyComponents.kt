package com.galonasrama.student.energy

import com.galonasrama.student.glass.liquidTouch
import com.galonasrama.student.glass.liquidTug
import com.galonasrama.student.glass.rememberGlassBackdrop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Down = (PI / 2).toFloat()

/** Seconds since this first appeared. Read it while drawing, not while composing. */
@Composable
fun rememberSeconds(): FloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1e9f }
    }
    return seconds
}

private enum class Ask { Idle, Thinking, Answered }

/**
 * The prompt bar. At rest it is a plain grey pill; focus writes a line of light round it; sending sets
 * the light running while the machine thinks; it recedes as soon as the answer is there.
 */
@Composable
fun EnergyPromptBar(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val paint = rememberEnergyPaint()
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    var text by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(Ask.Idle) }
    var question by remember { mutableStateOf("") }

    LaunchedEffect(ask) {
        if (ask == Ask.Thinking) {
            delay(2600)
            ask = Ask.Answered
        } else if (ask == Ask.Answered) {
            delay(2400)
            ask = Ask.Idle
        }
    }
    val awake = focused || ask == Ask.Thinking
    // The light writes itself in along the bottom edge and laps the bar for as long as it is awake. To
    // leave, it keeps moving while its tail catches up with its head.
    val life = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }
    val rate by rememberUpdatedState(if (ask == Ask.Thinking) 0.6f else 0.26f)
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(awake) {
        if (!awake && life.value == 0f) return@LaunchedEffect
        if (awake) {
            phase = 0f
            gone.snapTo(0f)
            life.snapTo(0f)
        }
        val run = launch {
            var last = withFrameNanos { it }
            while (true) withFrameNanos {
                phase += (it - last) / 1e9f * rate
                last = it
            }
        }
        if (awake) {
            life.animateTo(1f, tween(1100, easing = LinearEasing))
        } else {
            gone.animateTo(1f, tween(1100, easing = LinearEasing))
            life.snapTo(0f)
            run.cancel()
        }
    }

    fun send() {
        if (text.isBlank() || ask == Ask.Thinking) return
        question = text
        text = ""
        focus.clearFocus()
        ask = Ask.Thinking
    }

    val lapLight: DrawScope.(Rect, Float, Float) -> Unit = { capsule, strength, soft ->
        val grow = life.value
        if (grow > 0f) {
            val lap = Lap(phase)
            val grown = ramp(grow, 0f, 0.75f)
            // Starts in the middle of the bottom edge and runs leftward up to the cap.
            val at = lap.at - 0.25f * (1f - ramp(grow, 0f, 1f))
            // Never quite nothing, or the leading end is cut square.
            val ahead = lap.ahead * ramp(grow, 0.35f, 1f) + 0.08f * grown
            val behind = lap.behind * grown
            val leave = gone.value
            val head = at + ahead + 0.22f * leave
            val tail = head - (ahead + behind + 0.04f * leave) * (1f - leave)
            val rest = behind / (ahead + behind).coerceAtLeast(0.001f)
            val light = Stretch(tail, head, rest + (0.7f - rest) * ramp(leave, 0f, 0.5f))
            with(paint) {
                comet(
                    capsule, light.at, light.ahead, light.behind, lap.hue,
                    power = strength * (grow * 4f).coerceAtMost(1f) * (1f - ramp(leave, 0.35f, 1f)),
                    soft = soft
                )
            }
        }
    }

    val under = rememberGlassBackdrop()
    val ground = energyGround(scheme.surfaceContainer)
    Box(modifier.fillMaxWidth().height(104.dp).liquidTug(maxX = 8.dp, maxY = 6.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().energyUnder(under, ground)) {
            val inset = 16.dp.toPx()
            val capsule = Rect(Offset(inset, size.height / 2 - 28.dp.toPx()), Size(size.width - inset * 2, 56.dp.toPx()))
            glassBed(capsule, capsule.height / 2, ground)
            lapLight(capsule, 1f, 1f)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(56.dp).energyGlass(under, 28.dp, MeltBase, meltStyle())
                .clip(CircleShape)
                .drawBehind { lapLight(Rect(Offset.Zero, size), MeltPower, MeltSpread) }
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(22.dp), tint = scheme.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                BasicTextField(
                    text, { text = it }, Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(EnergyColor.Blue),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    interactionSource = source
                )
                if (text.isEmpty()) {
                    EnergyRollText(
                        when (ask) {
                            Ask.Idle -> "Ask anything"
                            Ask.Thinking -> "Writing an answer…"
                            Ask.Answered -> "Done: “${if (question.length > 12) question.take(11) + "…" else question}”"
                        },
                        MaterialTheme.typography.bodyLarge,
                        scheme.onSurfaceVariant
                    )
                }
            }
            val ready by animateFloatAsState(if (text.isBlank()) 0f else 1f, EnergySpring.bouncy(), label = "send")
            Box(
                Modifier
                    .size(40.dp * ready.coerceAtLeast(0f))
                    // Takes no room until there is something to send.
                    .graphicsLayer {
                        alpha = ready.coerceIn(0f, 1f)
                        rotationZ = (1f - ready) * -90f
                    }
                    .liquidTouch()
                    .energyFilm(CircleShape, colour = EnergyColor.Blue)
                    .clip(CircleShape)
                    .clickable(enabled = text.isNotBlank(), role = Role.Button) { send() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.ArrowUpward, "Send", Modifier.size(20.dp), tint = Color.White) }
        }
    }
}

/**
 * A dark pill with light pooled in its lower edge. Pressing gathers the light and sends it round;
 * while [busy] it keeps circling.
 */
@Composable
fun EnergyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val surface = energyGround(MaterialTheme.colorScheme.surfaceContainer)
    val paint = rememberEnergyPaint()
    val clock = rememberSeconds()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(1f, 500f), label = "press")
    val work by animateFloatAsState(if (busy) 1f else 0f, tween(600), label = "work")
    // How far the light has been carried round. It is added up frame by frame, so pressing again and
    // again only changes its speed and never throws it somewhere else.
    var spin by remember { mutableFloatStateOf(0f) }
    val speed by rememberUpdatedState(work)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos {
            val dt = ((it - last) / 1e9f).coerceAtMost(0.05f)
            last = it
            spin += dt * 4.2f * speed
            // At rest it drifts home to the lower edge.
            val turn = (2 * PI).toFloat()
            val home = kotlin.math.round(spin / turn) * turn
            spin += (home - spin) * (dt * 3f * (1f - speed)).coerceIn(0f, 1f)
        }
    }
    val under = rememberGlassBackdrop()
    Box(
        modifier
            // It swells under the finger, as Apple's glass does, and follows it once held.
            .graphicsLayer {
                scaleX = 1f + press * 0.05f
                scaleY = 1f + press * 0.05f
            }
            .liquidTug(maxX = 10.dp, maxY = 8.dp, grab = true),
        propagateMinConstraints = true
    ) {
        Box(Modifier.matchParentSize().energyUnder(under, surface).drawBehind {
            glassBed(Rect(Offset.Zero, size), size.height / 2, surface)
        })
        Row(
            Modifier
                .height(56.dp)
                .energyGlass(under, 28.dp)
                .liquidTouch(pull = false)
                .clip(CircleShape)
                .drawBehind {
                    val now = clock.floatValue
                    val idle = Down + sin(now * 1.1f) * 0.5f * (1f - work)
                    with(paint) {
                        rim(
                            lamp = idle + spin + press * 1.6f,
                            hue = 0.93f + 0.04f * sin(now) + work * 0.12f * sin(spin * 0.25f),
                            spread = 0.14f + work * 0.6f,
                            power = 0.95f + press * 0.3f + work * 0.1f,
                            // Wide and soft along the lower edge, where the lamp is: a tail of light.
                            // The rest of the edge stays thin, and the glass above it clear.
                            depth = 10.dp.toPx() * (1f + press * 0.6f)
                        )
                    }
                }
                .clickable(source, null, role = Role.Button, onClick = onClick)
                .padding(horizontal = 26.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** "Create" turns into "Generating" and back, the light doing the talking. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EnergyGenerateDemo(modifier: Modifier = Modifier) {
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) {
            delay(3200)
            busy = false
        }
    }
    EnergyButton({ busy = !busy }, modifier, busy) {
        EnergyRollText(if (busy) "Creating" else "Create", MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurface)
        // A shape that keeps turning into the next one while the work goes on.
        AnimatedVisibility(
            busy,
            enter = fadeIn(EnergySpring.smooth()) + scaleIn(EnergySpring.bouncy(), 0.3f) + expandHorizontally(EnergySpring.snappy()),
            exit = fadeOut(tween(220)) + scaleOut(EnergySpring.snappy(), 0.3f) + shrinkHorizontally(EnergySpring.smooth())
        ) {
            LoadingIndicator(Modifier.padding(start = 10.dp).size(26.dp), color = EnergyColor.Blue)
        }
    }
}

