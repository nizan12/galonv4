package com.galonasrama.student

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.data.StudentViewModel
import com.galonasrama.student.glass.GlassButton
import com.galonasrama.student.glass.GlassOverlayLayer
import com.galonasrama.student.glass.GlassStyle
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.LiquidItem
import com.galonasrama.student.glass.LiquidMinimizingTabBar
import com.galonasrama.student.glass.LiquidToast
import com.galonasrama.student.glass.LocalOverlayHost
import com.galonasrama.student.glass.OverlayHost
import com.galonasrama.student.glass.glassBackdrop
import com.galonasrama.student.glass.glassFill
import com.galonasrama.student.glass.glassTint
import com.galonasrama.student.glass.liquidGlass
import com.galonasrama.student.glass.rememberGlassBackdrop
import com.galonasrama.student.motion.PushStack
import com.galonasrama.student.motion.Route
import com.galonasrama.student.motion.rememberNavigator
import com.galonasrama.student.ui.BypassScreen
import com.galonasrama.student.ui.ConfirmPurchaseScreen
import com.galonasrama.student.ui.HistoryPlace
import com.galonasrama.student.ui.HomePlace
import com.galonasrama.student.ui.LoginScreen
import com.galonasrama.student.ui.ProfilePlace
import com.galonasrama.student.ui.RegisterScreen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun GalonStudentApp(state: StudentUiState, model: StudentViewModel) {
    val overlays = remember { OverlayHost() }
    val context = LocalContext.current

    CompositionLocalProvider(LocalOverlayHost provides overlays) {
        if (state.authLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.user == null) {
            val authNav = rememberNavigator("login")
            PushStack(authNav) { key ->
                when (key) {
                    "register" -> RegisterScreen(
                        state = state,
                        onRegister = { name, email, phone, password, confirm ->
                            model.register(name, email, phone, password, confirm) {
                                authNav.pop()
                            }
                        },
                        onBack = authNav::pop
                    )
                    else -> LoginScreen(
                        state = state,
                        onSignIn = model::signIn,
                        onResetPassword = model::sendPasswordReset,
                        onOpenRegister = { authNav.push(Route("register")) }
                    )
                }
            }
        } else {
            val nav = rememberNavigator("main")
            PushStack(nav) { key ->
                val isTop = nav.stack.last().key == key
                when (key) {
                    "confirm" -> ConfirmPurchaseScreen(
                        state = state,
                        isTop = isTop,
                        onBack = nav::pop,
                        onSubmit = { cost, type, method, desc, photos, courier ->
                            model.confirmPurchase(
                                context = context,
                                cost = cost,
                                gallonType = type,
                                paymentMethod = method,
                                description = desc,
                                photoUris = photos,
                                courier = courier,
                                onDone = nav::pop
                            )
                        }
                    )
                    "bypass" -> BypassScreen(
                        state = state,
                        isTop = isTop,
                        onBack = nav::pop,
                        onConfirmBypass = { subUid ->
                            model.bypassTurn(subUid, onDone = nav::pop)
                        }
                    )
                    else -> MainScreen(
                        state = state,
                        model = model,
                        isTop = isTop,
                        onOpenConfirm = { nav.push(Route("confirm")) },
                        onOpenBypass = { nav.push(Route("bypass")) }
                    )
                }
            }
        }

        LiquidToast(
            visible = state.toastMessage != null,
            message = state.toastMessage.orEmpty(),
            onDismiss = model::clearToast
        )
    }
}

@Composable
private fun MainScreen(
    state: StudentUiState,
    model: StudentViewModel,
    isTop: Boolean,
    onOpenConfirm: () -> Unit,
    onOpenBypass: () -> Unit
) {
    val backdrop = rememberGlassBackdrop()
    val host = LocalOverlayHost.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val places = remember {
        listOf(
            LiquidItem("Beranda", Icons.Outlined.Home, Icons.Rounded.Home),
            LiquidItem("Riwayat", Icons.Outlined.History, Icons.Rounded.History),
            LiquidItem("Profil", Icons.Outlined.Person, Icons.Rounded.Person)
        )
    }

    val pager = rememberPagerState { places.size }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) swiped = true }
    val pagePosition = { pager.currentPage + pager.currentPageOffsetFraction }
    val select: (Int) -> Unit = { idx ->
        swiped = false
        scope.launch { pager.animateScrollToPage(idx) }
    }

    BackHandler(enabled = isTop && pager.currentPage != 0) { select(0) }

    var folded by remember { mutableStateOf(false) }
    val canFold by rememberUpdatedState(pager.currentPage == 0)
    LaunchedEffect(pager.currentPage) { folded = false }
    val foldWatch = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!canFold) return Offset.Zero
                if (available.y < -2f) folded = true
                if (available.y > 2f) folded = false
                return Offset.Zero
            }
        }
    }
    val isFolded = folded && pager.currentPage == 0
    val down by animateFloatAsState(
        targetValue = if (isFolded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 340f),
        label = "confirmFold"
    )
    val showConfirm = state.room != null && state.isMyTurn && state.activeDelivery == null && pager.currentPage == 0

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .glassBackdrop(backdrop, MaterialTheme.colorScheme.background)
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(foldWatch),
                beyondViewportPageCount = 0
            ) { page ->
                when (page) {
                    0 -> HomePlace(
                        state = state,
                        onOpenConfirmPurchase = onOpenConfirm,
                        onOpenBypass = onOpenBypass,
                        onToggleCuti = model::toggleCuti,
                        onReportWaterEmpty = model::reportWaterEmpty,
                        onMarkWaterAvailable = model::markWaterAvailable,
                        onConfirmDeliveryReceived = model::confirmDeliveryReceived,
                        onCancelDeliveryOrder = model::cancelDeliveryOrder
                    )
                    1 -> HistoryPlace(
                        state = state,
                        onSettleCash = model::settleCashDebt
                    )
                    else -> ProfilePlace(
                        state = state,
                        onUpdateProfile = model::updateProfile,
                        onUpdatePhoto = { uri -> model.updateProfilePhoto(context, uri) },
                        onChangePassword = model::changePassword,
                        onToggleDark = model::setDarkOverride,
                        onToggleDynamic = model::setDynamicColor,
                        onGlassOpacityChange = model::setGlassOpacity,
                        onCheckUpdate = { model.checkForUpdate(silent = false) },
                        onOpenUpdatePrompt = model::openUpdatePrompt,
                        onSignOut = model::signOut
                    )
                }
            }
        }

        // Tab bar menyusut saat scroll; tombol Konfirmasi giliran turun ke sisi kanannya
        Box(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            LiquidMinimizingTabBar(
                items = places,
                selected = pager.targetPage,
                onSelect = select,
                backdrop = backdrop,
                folded = isFolded,
                onExpand = { folded = false },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 14.dp)
                    .width(this@BoxWithConstraints.maxWidth - 32.dp),
                position = if (swiped) pagePosition else null,
                onDrag = { at ->
                    pager.scrollToPage(
                        at.roundToInt().coerceIn(0, places.lastIndex),
                        (at - at.roundToInt()).coerceIn(-0.5f, 0.5f)
                    )
                }
            )
            if (showConfirm) {
                val startPad = lerp(16.dp, 82.dp, down)
                val bottomPad = lerp(86.dp, 20.dp, down)
                val buttonWidth = (this@BoxWithConstraints.maxWidth - 16.dp - startPad).coerceAtLeast(120.dp)
                GlassButton(
                    backdrop = backdrop,
                    onClick = onOpenConfirm,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = startPad, bottom = bottomPad)
                        .width(buttonWidth),
                    tint = glassFill(MaterialTheme.colorScheme.primary, 0.80f),
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Text("Konfirmasi giliran", maxLines = 1)
                }
            }
        }

        val downloadProgress = state.updateDownloadProgress
        if (downloadProgress != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .liquidGlass(backdrop, 24.dp, glassTint(), GlassStyle.Frosted)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Mengunduh pembaruan...",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (downloadProgress >= 0f) {
                        Text(
                            "${(downloadProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (downloadProgress >= 0f) {
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (isTop && host != null) {
            GlassOverlayLayer(host, backdrop)
        }
    }

    val availableUpdate = state.availableUpdate
    LiquidAlert(
        visible = availableUpdate != null && !state.updateDismissed && state.updateDownloadProgress == null,
        title = availableUpdate?.let { "Pembaruan v${it.versionName} tersedia" }.orEmpty(),
        message = availableUpdate?.releaseNotes.orEmpty(),
        confirm = if (state.downloadedApkPath != null) "Pasang sekarang" else "Perbarui sekarang",
        cancel = "Nanti",
        onConfirm = { model.downloadAndInstallUpdate(context) },
        onDismiss = model::dismissUpdatePrompt
    )
}
