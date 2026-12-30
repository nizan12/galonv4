package com.galonasrama.student.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.galonasrama.student.glass.GlassBackdrop
import com.galonasrama.student.glass.GlassOverlayLayer
import com.galonasrama.student.glass.LocalOverlayHost
import com.galonasrama.student.glass.ProgressiveBlurEdge
import com.galonasrama.student.glass.glassBackdrop
import com.galonasrama.student.glass.rememberGlassBackdrop

/**
 * Scaffold standar Material Glass untuk seluruh layar aplikasi penghuni.
 * Memisahkan layer konten (direkam), blur tepi scroll, dan kontrol glass mengambang.
 */
@Composable
fun GlassScreen(
    overlays: Boolean,
    underTabBar: Boolean = false,
    progressiveBlur: Boolean = false,
    top: (@Composable BoxScope.(GlassBackdrop) -> Unit)? = null,
    bottom: (@Composable BoxScope.(GlassBackdrop) -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val backdrop = rememberGlassBackdrop()
    val host = LocalOverlayHost.current
    val background = MaterialTheme.colorScheme.background
    val needsBackdrop = top != null || bottom != null || overlays || progressiveBlur
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topEdge = if (top != null) 72.dp else 20.dp
    val bottomEdge = if (underTabBar) 140.dp else 40.dp
    val edgeColors = listOf(
        background.copy(alpha = 0.94f),
        background.copy(alpha = 0.62f),
        Color.Transparent
    )

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .then(if (needsBackdrop) Modifier.glassBackdrop(backdrop, background) else Modifier)
                .imePadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = statusBar + topEdge + 4.dp,
                bottom = navigationBar + bottomEdge + if (bottom != null) 76.dp else 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )

        if (progressiveBlur) {
            ProgressiveBlurEdge(
                backdrop = backdrop,
                tint = background,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBar + topEdge)
            )
            ProgressiveBlurEdge(
                backdrop = backdrop,
                tint = background,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navigationBar + bottomEdge),
                fromTop = false
            )
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusBar + topEdge)
                    .background(Brush.verticalGradient(edgeColors))
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navigationBar + bottomEdge)
                    .background(Brush.verticalGradient(edgeColors.reversed()))
            )
        }

        if (top != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                top(backdrop)
            }
        }

        if (bottom != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp,
                        bottom = if (underTabBar) 92.dp else 12.dp
                    )
            ) {
                bottom(backdrop)
            }
        }

        if (overlays && host != null) {
            GlassOverlayLayer(host, backdrop)
        }
    }
}
