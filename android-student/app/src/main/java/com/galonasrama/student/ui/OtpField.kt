package com.galonasrama.student.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * A code typed into boxes. It is one text field underneath, so pasting works. [error] shakes the
 * row once and paints it.
 */
@Composable
fun OtpField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    error: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error) {
            shake.snapTo(1f)
            shake.animateTo(0f, spring(1f, 90f))
        }
    }
    BasicTextField(
        value,
        { onValueChange(it.filter(Char::isDigit).take(length)) },
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                translationX = sin(shake.value * 6 * PI).toFloat() * 10.dp.toPx() * shake.value
            }
            .semantics { contentDescription = "$length-digit code" },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                repeat(length) { i ->
                    val next = focused && i == value.length.coerceAtMost(length - 1)
                    val line by animateDpAsState(if (next || error) 2.dp else 1.dp, label = "line")
                    val pop = remember { Animatable(1f) }
                    val digit = value.getOrNull(i)
                    LaunchedEffect(digit) {
                        if (digit != null) {
                            pop.snapTo(0.4f)
                            pop.animateTo(1f, spring(0.55f, 600f))
                        }
                    }
                    Box(
                        Modifier.weight(1f, fill = false).widthIn(max = 52.dp).fillMaxWidth().height(60.dp)
                            .background(scheme.surfaceContainerHigh, SmoothShape(16.dp))
                            .border(
                                line,
                                when {
                                    error -> scheme.error
                                    next -> scheme.primary
                                    else -> scheme.outlineVariant
                                },
                                SmoothShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            digit?.toString() ?: "",
                            Modifier.graphicsLayer {
                                scaleX = pop.value
                                scaleY = pop.value
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = scheme.onSurface
                        )
                    }
                }
            }
        }
    )
}
