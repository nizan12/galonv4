@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.galonasrama.student.energy

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.GlassBackdrop
import com.galonasrama.student.glass.GlassOverlay
import com.galonasrama.student.glass.LiquidSheet
import com.galonasrama.student.glass.isLightSurface
import com.galonasrama.student.glass.liquidTouch
import kotlin.math.PI
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The voice panel: one body of liquid glass across the top. It opens out of a point at
 * the top centre and listens, gathers into a droplet while it works, and pours open again to answer.
 * Something to be saved ends in a tick, the droplet flies off and a sheet comes up to confirm it.
 * The conversation is simulated; no microphone or model is used.
 */

private enum class PanelPhase { Listening, Typing, Thinking, Answer, Confirm }

private const val SPOKEN = "How much did I spend this week?"
private const val ANSWER = "$64 this week. Most of it went on food, slightly up from last week."
private const val SAVE = "Log a $3.50 coffee"

/** Needs an overlay host, as menus do. */
@Composable
fun EnergyVoicePanel(visible: Boolean, onDismiss: () -> Unit) {
    var keep by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) keep = true else {
            // As long as the panel takes to draw back into its point.
            delay(440)
            keep = false
        }
    }
    if (visible || keep) GlassOverlay { backdrop -> PanelScene(visible, backdrop, onDismiss) }
}

@Composable
private fun PanelScene(open: Boolean, backdrop: GlassBackdrop, onDismiss: () -> Unit) {
    var phase by remember { mutableStateOf(PanelPhase.Listening) }
    var question by remember { mutableStateOf("") }
    var heard by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var turn by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }
    BackHandler(open) { onDismiss() }

    fun ask(words: String) {
        question = words
        answer = ""
        status = ""
        phase = PanelPhase.Thinking
    }
    fun listen() {
        sheet = false
        heard = ""
        phase = PanelPhase.Listening
        turn++
    }

    // What the person "says", one word at a time.
    LaunchedEffect(turn) {
        if (phase != PanelPhase.Listening) return@LaunchedEffect
        delay(1100)
        val words = SPOKEN.split(" ")
        for (i in words.indices) {
            if (phase != PanelPhase.Listening) return@LaunchedEffect
            heard = words.take(i + 1).joinToString(" ")
            delay(360)
        }
        delay(600)
        if (phase == PanelPhase.Listening) ask(heard)
    }
    // What the assistant does with it.
    LaunchedEffect(phase, question) {
        if (phase == PanelPhase.Thinking) {
            val saving = question == SAVE
            delay(900)
            status = "Thinking…"
            delay(1200)
            status = if (saving) "Preparing the entry…" else "Adding it up…"
            delay(1400)
            phase = if (saving) PanelPhase.Confirm else PanelPhase.Answer
        } else if (phase == PanelPhase.Answer) {
            val words = ANSWER.split(" ")
            for (i in words.indices) {
                answer = words.take(i + 1).joinToString(" ")
                delay(70)
            }
        }
    }

    val scrim by animateFloatAsState(if (open) 0.42f else 0f, tween(if (open) 200 else 300), label = "scrim")
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = scrim) }
                .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } } else Modifier)
        )
        Panel(
            backdrop, open, phase, heard, question, answer, status,
            onTick = { sheet = true },
            onType = { phase = PanelPhase.Typing },
            onListen = ::listen,
            onAsk = ::ask
        )
        LiquidSheet(sheet && open, onDismiss, backdrop, "Save this expense?") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val scheme = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxWidth().energyFilm(RoundedCornerShape(24.dp), alpha = 0.8f).padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Coffee", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                        Text("Food · Main wallet · today", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Text("−$3.50", style = MaterialTheme.typography.titleMedium, color = scheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PanelChip("Redo", Modifier.weight(1f)) { listen() }
                    PanelChip("Save", Modifier.weight(1f), filled = true, onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun Panel(
    backdrop: GlassBackdrop,
    open: Boolean,
    phase: PanelPhase,
    heard: String,
    question: String,
    answer: String,
    status: String,
    onTick: () -> Unit,
    onType: () -> Unit,
    onListen: () -> Unit,
    onAsk: (String) -> Unit
) {
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val dark = !isLightSurface()

    // How far the finished droplet has flown off; at 1 the panel is out of sight.
    val lift = remember { Animatable(0f) }
    // 1 gathered into a droplet, 0 the open panel.
    val morph = remember { Animatable(1f) }
    // The droplet stretched sideways to carry words.
    val expand = remember { Animatable(0f) }
    // 1 while the whole thing is drawn into the point at the top centre.
    val vanish = remember { Animatable(1f) }
    val spin = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }

    LaunchedEffect(phase, open) {
        if (!open) return@LaunchedEffect
        when (phase) {
            PanelPhase.Thinking -> {
                tick.snapTo(0f)
                launch { lift.animateTo(0f, tween(220)) }
                launch {
                    delay(140)
                    spin.animateTo(1f, spring(0.55f, 260f))
                }
                morph.animateTo(1f, spring(0.86f, 340f))
            }
            PanelPhase.Confirm -> {
                launch { expand.animateTo(0f, spring(0.9f, 500f)) }
                delay(500)
                // The indicator shrinks away as the tick is drawn in its place.
                launch { spin.animateTo(0f, tween(200, easing = FastOutLinearInEasing)) }
                delay(110)
                tick.animateTo(1f, tween(230, easing = FastOutSlowInEasing))
                delay(240)
                lift.animateTo(1f, tween(220, easing = FastOutLinearInEasing))
                onTick()
            }
            else -> {
                launch { expand.animateTo(0f, spring(1f, 500f)) }
                launch { spin.animateTo(0f, tween(180)) }
                tick.snapTo(0f)
                launch { lift.animateTo(0f, tween(260)) }
                if (vanish.value > 0f) {
                    // Opening: the close played backwards, out of the top centre.
                    launch { vanish.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
                    morph.animateTo(0f, spring(1f, 420f))
                } else {
                    morph.animateTo(0f, spring(0.9f, 560f))
                }
            }
        }
    }
    LaunchedEffect(open) {
        if (open) return@LaunchedEffect
        launch { expand.animateTo(0f, tween(180)) }
        launch { spin.animateTo(0f, tween(160)) }
        launch { vanish.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
        morph.animateTo(1f, spring(1f, 420f))
    }

    val wave = rememberInfiniteTransition(label = "wave").animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "phase"
    )
    val clock = rememberSeconds()
    val speaking = phase == PanelPhase.Listening && heard.isNotEmpty() && open
    val loud = animateFloatAsState(if (speaking) 1f else 0f, spring(1f, 200f), label = "loud")

    var wordsHeight by remember { mutableStateOf(0.dp) }
    val wordsTop by animateDpAsState(
        when (phase) {
            PanelPhase.Answer -> 20.dp
            PanelPhase.Listening -> 68.dp
            else -> 96.dp
        },
        spring(1f, 520f), label = "wordsTop"
    )
    // The glass edge sits right under the words and follows their size.
    // The lens hangs below the words, clear of them.
    val rest = maxOf(VoiceWaveRest + 50.dp, wordsHeight + 104.dp)

    var pillText by remember { mutableStateOf("") }
    if (status.isNotEmpty()) pillText = status
    val style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
    val measurer = rememberTextMeasurer()
    val textWidth by animateFloatAsState(
        remember(pillText, style) { measurer.measure(pillText, style).size.width.toFloat() },
        spring(0.9f, 600f), label = "pillWidth"
    )
    val wantsWords = open && phase == PanelPhase.Thinking && status.isNotEmpty()
    LaunchedEffect(wantsWords) { expand.animateTo(if (wantsWords) 1f else 0f, spring(0.85f, 380f)) }

    val dropY = WindowInsets.statusBars.getTop(density) + with(density) { 76.dp.toPx() }
    fun state() = VoiceWaveState(
        phase = wave.value,
        intensity = 0.15f + 0.85f * loud.value * (0.25f + 0.75f * fakeVoice(clock.floatValue)),
        rest = rest,
        morph = morph.value,
        lift = lift.value,
        dropY = dropY * (1f - vanish.value),
        dropScale = 1f - 0.97f * vanish.value,
        pill = with(density) { expand.value * (textWidth + 26.dp.toPx()) / 2f }
    )

    val ribbon = remember(dark) {
        if (dark) listOf(Color(0xFF60A5FA), Color(0xFF38BDF8), Color(0xFFFB7185), Color(0xFFFBBF24), Color(0xFF4ADE80))
        else listOf(Color(0xFF3B82F6), Color(0xFF0284C7), Color(0xFFE11D48), Color(0xFFD97706), Color(0xFF15803D))
    }
    // The colour of every other sheet.
    val surface = scheme.surfaceContainerLow

    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = 1f - ((vanish.value - 0.2f) / 0.8f).coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .semantics { paneTitle = "Voice panel" }
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        if (lift.value < 1f) VoiceGlassWave(
            backdrop, ::state, surface, surface, ribbon, dark,
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    // In whole steps: the glass is a new GPU buffer at every new size.
                    val step = 64.dp.roundToPx()
                    val wanted = (rest + VoiceWaveRoom).roundToPx()
                    val height = (wanted + step - 1) / step * step
                    val placed = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placed.width, height) { placed.place(0, 0) }
                }
        ) { now ->
            // Without the glass shader: the same shapes, solid.
            if (now.morph > 0.5f) {
                val radius = VoiceDropRadius.toPx() * now.dropScale
                val centre = Offset(size.width / 2f, now.dropY - voiceDropRise(now))
                drawRoundRect(
                    surface, centre - Offset(radius + now.pill, radius),
                    Size(2 * (radius + now.pill), 2 * radius), CornerRadius(radius), alpha = 1f - now.lift
                )
            } else {
                drawRoundRect(surface, Offset(0f, -40.dp.toPx()), Size(size.width, now.rest.toPx() + 40.dp.toPx()), CornerRadius(40.dp.toPx()))
            }
        }

        if (phase == PanelPhase.Thinking || phase == PanelPhase.Confirm) {
            // The indicator keeps the left end of the droplet as it stretches.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .size(48.dp)
                    .graphicsLayer {
                        val now = state()
                        translationX = -now.pill
                        translationY = now.dropY - voiceDropRise(now) - size.height / 2f
                        scaleX = spin.value
                        scaleY = spin.value
                        alpha = spin.value.coerceIn(0f, 1f) * (1f - now.lift * 1.8f).coerceIn(0f, 1f)
                    }
            ) { LoadingIndicator(Modifier.fillMaxSize(), color = EnergyColor.Blue) }
        }
        val ink = scheme.onSurface
        val path = remember { Path() }
        val part = remember { Path() }
        val measure = remember { PathMeasure() }
        Canvas(Modifier.matchParentSize()) {
            if (tick.value <= 0f) return@Canvas
            val now = state()
            val centre = Offset(size.width / 2f - now.pill, now.dropY - voiceDropRise(now))
            val unit = 1.dp.toPx()
            path.reset()
            path.moveTo(centre.x - 13f * unit, centre.y + unit)
            path.lineTo(centre.x - 4f * unit, centre.y + 10f * unit)
            path.lineTo(centre.x + 14f * unit, centre.y - 9f * unit)
            measure.setPath(path, false)
            part.reset()
            measure.getSegment(0f, measure.length * tick.value, part, true)
            drawPath(
                part, ink, (1f - now.lift * 1.8f).coerceIn(0f, 1f),
                Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // What it is doing, written inside the droplet as it stretches.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .layout { measurable, _ ->
                    val wide = textWidth.toInt().coerceAtLeast(0) + 2
                    val tall = 32.dp.roundToPx()
                    val placed = measurable.measure(Constraints(maxHeight = tall))
                    layout(wide, tall) { placed.place(0, (tall - placed.height) / 2) }
                }
                .graphicsLayer {
                    translationX = 18.dp.toPx() * expand.value
                    translationY = dropY - size.height / 2f
                    alpha = ((expand.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                }
                .clipToBounds()
        ) {
            AnimatedContent(
                pillText,
                transitionSpec = {
                    (fadeIn(tween(200, 170)) + slideInVertically(tween(260, 170)) { it / 2 }) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(tween(150)) { -it / 2 }) using SizeTransform(clip = false)
                },
                label = "status"
            ) { Text(it, style = style, color = scheme.onSurface, softWrap = false) }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .onSizeChanged { wordsHeight = with(density) { it.height.toDp() } }
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = wordsTop, bottom = 24.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    // The words show only once the panel is nearly open, and are drawn up into the
                    // droplet only while it is mostly gathered, so nothing slides under the eye.
                    val gathered = morph.value.coerceIn(0f, 1f)
                    alpha = ((0.3f - gathered) / 0.25f).coerceIn(0f, 1f)
                    val drawn = ((gathered - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    scaleX = 1f - 0.3f * drawn
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationY = -drawn * 30.dp.toPx()
                }
        ) {
            AnimatedContent(
                phase,
                Modifier.fillMaxWidth().animateContentSize(EnergySpring.snappy()),
                transitionSpec = {
                    fadeIn(tween(220, 110)) togetherWith fadeOut(tween(200)) using SizeTransform(clip = false)
                },
                contentAlignment = Alignment.TopCenter,
                label = "scene"
            ) { scene ->
                Column(Modifier.fillMaxWidth().then(blurThrough()), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (scene) {
                        PanelPhase.Listening -> {
                            if (heard.isEmpty()) {
                                Text("Listening…", style = MaterialTheme.typography.titleLarge, color = scheme.onSurfaceVariant)
                            } else {
                                EnergyRevealText(
                                    heard, MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    scheme.onSurface, textAlign = TextAlign.Center
                                )
                            }
                            Row(Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PanelChip("Type", icon = Icons.Rounded.Keyboard, onClick = onType)
                                PanelChip(SAVE) { onAsk(SAVE) }
                            }
                        }
                        PanelPhase.Typing -> TypedWords(onAsk, onListen)
                        PanelPhase.Answer -> AnswerWords(question, answer, onAsk, onListen, onType)
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun TypedWords(onAsk: (String) -> Unit, onMic: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun send() {
        if (text.isNotBlank()) onAsk(text.trim())
    }
    Row(
        Modifier.fillMaxWidth().energyFilm(CircleShape, alpha = 0.85f).padding(start = 20.dp, end = 8.dp).height(56.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            text, { text = it }, Modifier.weight(1f).focusRequester(focus),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            decorationBox = { field ->
                if (text.isEmpty()) Text("Ask anything", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                field()
            }
        )
        PanelChip("Send", filled = true) { send() }
    }
    Row(Modifier.padding(top = 16.dp)) { PanelChip("Speak", icon = Icons.Rounded.Mic, onClick = onMic) }
}

/** The question in a bubble on the right, the answer on the left, what it found, and what next. */
@Composable
private fun AnswerWords(question: String, answer: String, onAsk: (String) -> Unit, onAgain: () -> Unit, onType: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            question,
            Modifier.widthIn(max = 280.dp)
                .energyFilm(RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp), alpha = 0.85f)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = scheme.onSurface
        )
    }
    EnergyRevealText(
        answer, MaterialTheme.typography.bodyLarge, scheme.onSurface,
        Modifier.fillMaxWidth().padding(top = 14.dp).animateContentSize(EnergySpring.snappy()), perLetter = 12
    )
    Column(
        Modifier.fillMaxWidth().padding(top = 14.dp).energyFilm(RoundedCornerShape(22.dp), alpha = 0.8f).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Spend("Food", "$32", 1f, EnergyColor.Blue)
        Spend("Transport", "$20", 0.62f, EnergyColor.Violet)
        Spend("Other", "$12", 0.37f, EnergyColor.Green)
    }
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        PanelChip("Ask again", icon = Icons.Rounded.Mic, onClick = onAgain)
        PanelChip("Type", icon = Icons.Rounded.Keyboard, onClick = onType)
    }
    Row(Modifier.padding(top = 10.dp)) { PanelChip(SAVE) { onAsk(SAVE) } }
}

@Composable
private fun Spend(name: String, amount: String, share: Float, colour: Color) {
    val scheme = MaterialTheme.colorScheme
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(350)
        grow.animateTo(share, spring(0.75f, 90f))
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(scheme.onSurface.copy(alpha = 0.1f), cornerRadius = round)
            drawRoundRect(colour, size = Size(size.width * grow.value.coerceIn(0f, 1f), size.height), cornerRadius = round)
        }
    }
}

@Composable
private fun PanelChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (filled) scheme.onPrimary else scheme.onSurface
    Row(
        modifier
            .liquidTouch()
            .energyFilm(CircleShape, alpha = 0.85f, colour = if (filled) scheme.primary else null)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}
