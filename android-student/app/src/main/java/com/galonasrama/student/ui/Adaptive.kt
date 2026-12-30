package com.galonasrama.student.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** From here the places move from a bar under the thumb to a rail at the side. */
val RailFrom = 600.dp

/** From here a list and what it opens stand side by side. */
val TwoPanesFrom = 840.dp

/** A page read top to bottom grows no wider than this; wider windows give it margins. */
val PageMax = 680.dp

/** True for a page shown beside the list that chose it: it has nothing to go back to. */
val LocalInPane = staticCompositionLocalOf { false }

/** The width of the app's window, which in split screen is not the width of the device. */
@Composable
fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
