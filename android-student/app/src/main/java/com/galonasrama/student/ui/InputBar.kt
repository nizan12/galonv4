@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.galonasrama.student.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.galonasrama.student.energy.EnergySpring
import com.galonasrama.student.glass.liquidTouch
import com.galonasrama.student.glass.liquidTug

/* Two input bars with one motion: the body gives under a held finger, it grows line by line on a
   spring, and the send button takes no room until there is something to send. */

private val Corner = RoundedCornerShape(28.dp)
private val Typing = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

/** The send button's place: it widens from nothing and the button turns upright as it pops in. */
@Composable
private fun Arriving(visible: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    visible,
    enter = expandHorizontally(EnergySpring.bouncy(), clip = false) + scaleIn(EnergySpring.bouncy()) + fadeIn(),
    exit = shrinkHorizontally(spring(stiffness = 500f), clip = false) + scaleOut() + fadeOut()
) { content() }

private fun Modifier.growing(): Modifier =
    animateContentSize(spring(dampingRatio = 0.75f, stiffness = 500f, visibilityThreshold = IntSize(1, 1)))

/** The kit's own field as a bar: a bordered pill like the form rows, with its buttons inside. */
@Composable
fun SoftInputBar(
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Message",
    onAttach: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    var text by rememberSaveable { mutableStateOf("") }
    Row(
        modifier.fillMaxWidth().liquidTug(maxX = 8.dp, maxY = 6.dp)
            .clip(Corner)
            .background(scheme.surfaceContainerHigh)
            .border(softBorder(), Corner)
            .growing()
            .padding(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        IconButton(onClick = onAttach, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp).liquidTouch()) {
            Icon(Icons.Rounded.Add, "Attach", tint = scheme.onSurfaceVariant)
        }
        BasicTextField(
            text,
            { text = it },
            Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = placeholder },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            maxLines = 4,
            keyboardOptions = Typing,
            decorationBox = { field ->
                Box(Modifier.padding(horizontal = 4.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    }
                    field()
                }
            }
        )
        Arriving(text.isNotBlank()) {
            SoftIconButton(Icons.Rounded.ArrowUpward, "Send", style = SoftButtonStyle.Primary) {
                if (text.isNotBlank()) {
                    onSend(text.trim())
                    text = ""
                }
            }
        }
    }
}

/** Material 3 Expressive: its filled TextField as a pill, the send button beside it. */
@Composable
fun ExpressiveInputBar(
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Message",
    onAttach: () -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberTextFieldState()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        TextField(
            state,
            Modifier.weight(1f).liquidTug(maxX = 8.dp, maxY = 6.dp).growing()
                .semantics { contentDescription = placeholder },
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text(placeholder) },
            leadingIcon = {
                IconButton(onClick = onAttach, shapes = IconButtonDefaults.shapes(), modifier = Modifier.liquidTouch()) {
                    Icon(Icons.Rounded.Add, "Attach")
                }
            },
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
            keyboardOptions = Typing,
            shape = Corner,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = scheme.surfaceContainerHighest,
                unfocusedContainerColor = scheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
        Arriving(state.text.isNotBlank()) {
            FilledIconButton(
                onClick = {
                    if (state.text.isNotBlank()) {
                        onSend(state.text.toString().trim())
                        state.clearText()
                    }
                },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.padding(start = 8.dp).liquidTug(maxX = 8.dp, maxY = 8.dp, grab = true).size(56.dp)
            ) { Icon(Icons.Rounded.ArrowUpward, "Send") }
        }
    }
}
