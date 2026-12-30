package com.galonasrama.student.ui

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.galonasrama.student.glass.LensPress
import com.galonasrama.student.glass.LensShape
import com.galonasrama.student.glass.LiquidLens
import com.galonasrama.student.glass.lensSource
import com.galonasrama.student.glass.rememberGlassBackdrop
import com.galonasrama.student.glass.rememberLift
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

private val Cell = 36.dp

/** Time picker: a column that rolls under a fixed band; the row in the band is the value. */
@Composable
fun WheelPicker(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberLazyListState(selected)
    LaunchedEffect(state) {
        // The row nearest the middle, once the wheel comes to rest.
        snapshotFlow { state.isScrollInProgress }.collect { moving ->
            if (!moving) {
                val half = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.div(2) ?: 0
                onSelect(state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > half) 1 else 0)
            }
        }
    }
    val lens = rememberGlassBackdrop()
    val lift = rememberLift(state.isScrollInProgress)
    Box(modifier.width(72.dp).height(Cell * 5).semantics { contentDescription = "$label ${items[selected]}" }) {
        // The band is recorded with the numbers: without it the lens would go white as it settles back.
        Box(Modifier.lensSource(lens, scheme.surfaceContainer)) {
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().height(Cell)
                    .clip(CircleShape).background(scheme.surfaceContainerHigh).border(softBorder(), CircleShape)
            )
            LazyColumn(
                state = state,
                flingBehavior = rememberSnapFlingBehavior(state),
                contentPadding = PaddingValues(vertical = Cell * 2)
            ) {
                items(items.size) { i ->
                    Box(
                        Modifier.fillMaxWidth().height(Cell).graphicsLayer {
                            // Rows away from the band lean back and fade, as on a drum.
                            val info = state.layoutInfo
                            val row = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
                            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val away = ((row.offset + row.size / 2f) - middle) / row.size
                            rotationX = (-away * 22f).coerceIn(-70f, 70f)
                            alpha = (1f - abs(away) * 0.36f).coerceIn(0.1f, 1f)
                        },
                        contentAlignment = Alignment.Center
                    ) { Text(items[i], style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) }
                }
            }
        }
        // While the drum turns, the band lifts off it as a lens.
        LiquidLens(lens, lift) { size ->
            val up = lift().coerceAtLeast(0f)
            val w = size.width + 8.dp.toPx() * up
            val h = Cell.toPx() + 10.dp.toPx() * up
            LensShape(Rect(Offset((size.width - w) / 2f, (size.height - h) / 2f), Size(w, h)))
        }
    }
}

/** Date picker: an inline month, one tap to choose. */
@Composable
fun GlassCalendar(selected: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) =
    MonthGrid(selected, null, onSelect, modifier)

/**
 * A span of days: the first tap sets where it starts, the next where it ends. A tap before the
 * start, or once both are set, begins again. The days between lie on a band.
 */
@Composable
fun GlassRangeCalendar(
    start: LocalDate,
    end: LocalDate?,
    onChange: (LocalDate, LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) = MonthGrid(start, end, { day ->
    if (end == null && day > start) onChange(start, day) else onChange(day, null)
}, modifier)

@Composable
private fun MonthGrid(selected: LocalDate, end: LocalDate?, onSelect: (LocalDate) -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val locale = Locale.forLanguageTag("en-US")
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, locale)} ${month.year}",
                Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleMedium
            )
            SoftIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month") { month = month.minusMonths(1) }
            SoftIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month", Modifier.padding(start = 8.dp)) {
                month = month.plusMonths(1)
            }
        }
        Row {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                Text(
                    it, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant
                )
            }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = List(lead) { 0 } + (1..month.lengthOfMonth()).toList()
        cells.chunked(7).forEach { week ->
            Row {
                repeat(7) { i ->
                    val day = week.getOrElse(i) { 0 }
                    val date = if (day != 0) month.atDay(day) else null
                    val band = scheme.primary.copy(alpha = 0.18f)
                    Box(
                        Modifier.weight(1f).height(40.dp).drawBehind {
                            if (date == null || end == null || date < selected || date > end) return@drawBehind
                            val from = if (date == selected) size.width / 2 else 0f
                            val to = if (date == end) size.width / 2 else size.width
                            drawRect(band, Offset(from, 2.dp.toPx()), Size(to - from, 36.dp.toPx()))
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        if (date != null) {
                            val on = date == selected || date == end
                            val source = remember { MutableInteractionSource() }
                            LensPress(source, grow = 4.dp) {
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape)
                                        .background(if (on) scheme.primary else scheme.surfaceContainer)
                                        .border(softBorder(), CircleShape)
                                        .semantics { this.selected = on }
                                        .clickable(source, LocalIndication.current, role = Role.Button) { onSelect(date) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$day", style = MaterialTheme.typography.bodyMedium,
                                        color = if (on) scheme.onPrimary else scheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Text field as a row of a grouped form: name at the start, value beside it, clear or reveal at the end. */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    first: Boolean,
    last: Boolean,
    placeholder: String = "",
    secure: Boolean = false,
    error: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    var reveal by rememberSaveable { mutableStateOf(false) }
    SoftCard(Modifier.fillMaxWidth(), shape = listShape(first, last)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label, Modifier.width(92.dp), style = MaterialTheme.typography.titleSmall,
                color = if (error) scheme.error else scheme.onSurface
            )
            BasicTextField(
                value,
                onValueChange,
                Modifier.weight(1f).semantics { contentDescription = label },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                singleLine = true,
                keyboardOptions = if (secure) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                visualTransformation = if (secure && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
                decorationBox = { field ->
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                    }
                    field()
                }
            )
            if (secure) {
                Icon(
                    if (reveal) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (reveal) "Hide" else "Show",
                    Modifier.clip(CircleShape).clickable { reveal = !reveal },
                    tint = scheme.onSurfaceVariant
                )
            } else if (value.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Cancel, "Clear",
                    Modifier.clip(CircleShape).clickable { onValueChange("") },
                    tint = scheme.onSurfaceVariant
                )
            }
        }
    }
}
