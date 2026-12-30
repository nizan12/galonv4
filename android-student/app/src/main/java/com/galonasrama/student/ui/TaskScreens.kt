package com.galonasrama.student.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.data.UserProfile
import com.galonasrama.student.glass.GlassButton
import com.galonasrama.student.glass.GlassIconButton
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.glassBackdrop
import com.galonasrama.student.glass.glassFill
import com.galonasrama.student.glass.rememberGlassBackdrop
import com.galonasrama.student.motion.PushStack
import com.galonasrama.student.motion.Route
import com.galonasrama.student.motion.ZoomSource
import com.galonasrama.student.motion.rememberNavigator
import com.galonasrama.student.motion.zoomContent
import com.galonasrama.student.motion.zoomShared
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun decodeUriBitmap(context: Context, uri: Uri, maxPx: Int): ImageBitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcW = info.size.width
            val srcH = info.size.height
            val longest = maxOf(srcW, srcH)
            if (longest > maxPx && longest > 0) {
                val scale = maxPx.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (srcW * scale).toInt().coerceAtLeast(1),
                    (srcH * scale).toInt().coerceAtLeast(1)
                )
            }
        }.asImageBitmap()
    } else {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        var sample = 1
        val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (longest / sample > maxPx * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
        }
    }
}.getOrNull()

@Composable
private fun rememberUriBitmap(uri: Uri, maxPx: Int): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uri, key2 = maxPx) {
        value = withContext(Dispatchers.IO) { decodeUriBitmap(context, uri, maxPx) }
    }
    return bitmap
}

@Composable
fun ConfirmPurchaseScreen(
    state: StudentUiState,
    isTop: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        cost: Long,
        gallonType: String,
        paymentMethod: String,
        description: String,
        photos: List<Uri>,
        courier: UserProfile?
    ) -> Unit
) {
    val photoNav = rememberNavigator("form")
    BackHandler(enabled = isTop && photoNav.stack.size == 1) { onBack() }

    val context = LocalContext.current
    val gallonKeys = remember { listOf("isi_ulang", "aqua", "le_minerale", "kustom") }
    val gallonLabels = remember { listOf("Isi ulang", "Aqua", "Le Minerale", "Lainnya") }
    val gallonPrices = remember { listOf(6000L, 20000L, 21000L, 6000L) }
    val paymentLabels = remember { listOf("Uang pribadi", "Kas kamar") }

    var gallonIdx by rememberSaveable { mutableIntStateOf(0) }
    var costText by rememberSaveable { mutableStateOf("6000") }
    var paymentIdx by rememberSaveable { mutableIntStateOf(0) }
    var description by rememberSaveable { mutableStateOf("") }
    var useCourier by rememberSaveable { mutableStateOf(false) }
    var selectedCourierUid by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val pickImages = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotos = (selectedPhotos + uris).distinct().take(5)
        }
    }

    val selectedCourier: UserProfile? = remember(useCourier, selectedCourierUid, state.onlineCouriers) {
        when {
            !useCourier -> null
            selectedCourierUid == "broadcast" -> UserProfile(uid = "broadcast", displayName = "Siapa Saja")
            selectedCourierUid != null -> state.onlineCouriers.find { it.uid == selectedCourierUid }
            else -> null
        }
    }

    PushStack(photoNav) { key ->
        if (key.startsWith("photo_")) {
            val targetUri = selectedPhotos.find { "photo_${it.hashCode()}" == key }
            if (targetUri != null) {
                ProofPhotoViewer(
                    uri = targetUri,
                    onBack = photoNav::pop,
                    onDelete = {
                        photoNav.pop()
                        selectedPhotos = selectedPhotos.filterNot { it == targetUri }
                    }
                )
            }
        } else {
            GlassScreen(
                overlays = false,
                top = { backdrop ->
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        description = "Kembali",
                        backdrop = backdrop,
                        onClick = onBack
                    )
                },
                bottom = { backdrop ->
                    GlassButton(
                        backdrop = backdrop,
                        tint = glassFill(MaterialTheme.colorScheme.primary, 0.85f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = {
                            if (state.busy) return@GlassButton
                            if (useCourier && selectedCourier == null) {
                                android.widget.Toast.makeText(context, "Pilih kurir atau matikan opsi kurir.", android.widget.Toast.LENGTH_SHORT).show()
                                return@GlassButton
                            }
                            val parsedCost = costText.filter { it.isDigit() }.toLongOrNull() ?: 0L
                            onSubmit(
                                parsedCost,
                                gallonKeys[gallonIdx],
                                if (paymentIdx == 0) "pribadi" else "kas",
                                description,
                                selectedPhotos,
                                selectedCourier
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Text(if (state.busy) "Menyimpan..." else "Simpan giliran")
                    }
                }
            ) {
                item(key = "header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Konfirmasi pembelian", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Kamar ${state.room?.name.orEmpty()} · Pembeli: ${state.activeMember?.displayName.orEmpty()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "gallon_hdr") { SectionHeader("Jenis galon") }
                item(key = "gallon_seg") {
                    GlassSegmented(
                        options = gallonLabels,
                        selected = gallonIdx,
                        onSelect = { idx ->
                            gallonIdx = idx
                            if (idx < 3) costText = gallonPrices[idx].toString()
                        }
                    )
                }

                item(key = "cost") {
                    LabeledField(
                        label = "Biaya galon",
                        value = costText,
                        onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                        suffix = "Rp",
                        helper = "Sesuaikan jika harga berbeda",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item(key = "payment_hdr") { SectionHeader("Sumber dana") }
                item(key = "payment_seg") {
                    GlassSegmented(
                        options = paymentLabels,
                        selected = paymentIdx,
                        onSelect = { paymentIdx = it }
                    )
                }

                item(key = "photo_hdr") { SectionHeader("Bukti foto (wajib)") }
                item(key = "photos") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GroupedList {
                            ListRow(
                                title = if (selectedPhotos.isEmpty()) "Pilih foto bukti pembelian" else "${selectedPhotos.size} foto dipilih",
                                subtitle = if (selectedPhotos.isEmpty()) "Maksimal 5 foto" else "Maksimal 5 foto · Ketuk foto untuk melihat",
                                first = true,
                                last = true,
                                leading = { IconTile(Icons.Rounded.AddAPhoto, MaterialTheme.colorScheme.primary) },
                                onClick = { pickImages.launch("image/*") }
                            )
                        }
                        if (selectedPhotos.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                itemsIndexed(selectedPhotos, key = { _, uri -> uri.toString() }) { idx, uri ->
                                    val zoomId = "photo_${uri.hashCode()}"
                                    val thumb = rememberUriBitmap(uri, maxPx = 300)
                                    val shape = SmoothShape(16.dp)
                                    Box(Modifier.size(96.dp)) {
                                        ZoomSource(photoNav, zoomId, Modifier.fillMaxSize()) {
                                            Box(
                                                Modifier
                                                    .fillMaxSize()
                                                    .zoomShared("photo")
                                                    .clip(shape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                    .border(softBorder(), shape)
                                                    .clickable(role = Role.Button) {
                                                        photoNav.push(Route(zoomId, from = zoomId))
                                                    }
                                            ) {
                                                if (thumb != null) {
                                                    Image(
                                                        bitmap = thumb,
                                                        contentDescription = "Foto bukti #${idx + 1}",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .align(Alignment.Center),
                                                        strokeWidth = 2.dp
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(5.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.62f))
                                                .clickable(role = Role.Button) {
                                                    selectedPhotos = selectedPhotos.filterNot { it == uri }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Hapus foto",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "desc") {
                    LabeledField(
                        label = "Catatan (opsional)",
                        value = description,
                        onValueChange = { description = it },
                        helper = "Contoh: bayar pakai QRIS",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item(key = "courier_hdr") { SectionHeader("Jasa kurir") }
                item(key = "courier") {
                    GroupedList {
                        ListRow(
                            title = "Gunakan jasa kurir",
                            subtitle = "Pesan antar galon dari kurir yang sedang online",
                            first = true,
                            last = !useCourier,
                            trailing = {
                                GlassSwitch(
                                    checked = useCourier,
                                    onCheckedChange = {
                                        useCourier = it
                                        if (!it) selectedCourierUid = null
                                    },
                                    label = "Gunakan jasa kurir"
                                )
                            }
                        )
                        if (useCourier) {
                            if (state.onlineCouriers.isEmpty()) {
                                ListRow(
                                    title = "Tidak ada kurir online",
                                    subtitle = "Matikan opsi kurir jika membeli sendiri.",
                                    first = false,
                                    last = true
                                )
                            } else {
                                state.onlineCouriers.forEach { courier ->
                                    ListRow(
                                        title = courier.displayName,
                                        subtitle = "Online",
                                        first = false,
                                        last = false,
                                        selected = selectedCourierUid == courier.uid,
                                        onClick = { selectedCourierUid = courier.uid },
                                        trailing = { SelectMark(selectedCourierUid == courier.uid) }
                                    )
                                }
                                ListRow(
                                    title = "Siapa saja (Broadcast)",
                                    subtitle = "Kirim permintaan ke semua kurir online",
                                    first = false,
                                    last = true,
                                    selected = selectedCourierUid == "broadcast",
                                    onClick = { selectedCourierUid = "broadcast" },
                                    trailing = { SelectMark(selectedCourierUid == "broadcast") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * PhotoViewer mengikuti resep Material Glass: gambar tumbuh mulus dari thumbnail (ZoomSource),
 * mendukung pinch-to-zoom, double-tap zoom, tarik ke bawah untuk menutup, dan predictive back.
 */
@Composable
private fun ProofPhotoViewer(
    uri: Uri,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var pull by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val backdrop = rememberGlassBackdrop()
    val fullBitmap = rememberUriBitmap(uri, maxPx = 1440)
    val aspect = remember(fullBitmap) {
        val b = fullBitmap
        if (b != null && b.height > 0) b.width.toFloat() / b.height.toFloat() else 4f / 3f
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .zoomContent()
                .glassBackdrop(backdrop, Color.Black)
                .graphicsLayer { alpha = 1f - (pull / (size.height * 0.5f)).coerceIn(0f, 0.7f) }
                .background(Color.Black)
        )
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        val from = zoom
                        val to = if (zoom > 1f) 1f else 2.5f
                        val moved = pan
                        scope.launch {
                            animate(0f, 1f) { p, _ ->
                                zoom = from + (to - from) * p
                                pan = moved * (1f - p)
                            }
                        }
                    })
                }
                .pointerInput(aspect) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val scale = event.calculateZoom()
                            val move = event.calculatePan()
                            zoom = (zoom * scale).coerceIn(1f, 5f)
                            if (zoom > 1f) {
                                val maxX = size.width * (zoom - 1f) / 2f
                                val maxY = (size.width / aspect) * (zoom - 1f) / 2f
                                pan = Offset(
                                    (pan.x + move.x).coerceIn(-maxX, maxX),
                                    (pan.y + move.y).coerceIn(-maxY, maxY)
                                )
                                pull = 0f
                            } else {
                                pan = Offset.Zero
                                pull = (pull + move.y).coerceAtLeast(0f)
                            }
                            if (move != Offset.Zero || scale != 1f) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                        if (pull > with(density) { 120.dp.toPx() }) {
                            onBack()
                        } else if (pull > 0f) {
                            val from = pull
                            scope.launch { animate(from, 0f) { v, _ -> pull = v } }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val imageModifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxWidth()
                .aspectRatio(aspect)
                // Harus sebelum zoomShared agar posisi & skala yang dibaca sudah sesuai gestur.
                .graphicsLayer {
                    val small = 1f - (pull / (size.height * 4f)).coerceIn(0f, 0.25f)
                    scaleX = zoom * small
                    scaleY = zoom * small
                    translationX = pan.x
                    translationY = pan.y + pull
                }
                .zoomShared("photo")

            if (fullBitmap != null) {
                Image(
                    bitmap = fullBitmap,
                    contentDescription = "Preview bukti foto",
                    contentScale = ContentScale.Fit,
                    modifier = imageModifier
                )
            } else {
                Box(imageModifier, contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .zoomContent(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                description = "Kembali",
                backdrop = backdrop,
                onClick = onBack
            )
            GlassIconButton(
                icon = Icons.Rounded.Delete,
                description = "Hapus foto",
                backdrop = backdrop,
                onClick = onDelete
            )
        }
    }
}

@Composable
fun BypassScreen(
    state: StudentUiState,
    isTop: Boolean,
    onBack: () -> Unit,
    onConfirmBypass: (substituteUid: String) -> Unit
) {
    BackHandler(enabled = isTop) { onBack() }

    val user = state.currentUserData
    val candidates = state.members.filter { it.uid != user?.uid }
    var chosen by remember { mutableStateOf<UserProfile?>(null) }

    GlassScreen(
        overlays = true,
        top = { backdrop ->
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                description = "Kembali",
                backdrop = backdrop,
                onClick = onBack
            )
        }
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Bypass giliran", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Pilih teman sekamar yang menggantikan hari ini. Pengganti mendapat +1 skip point dan Anda mencatat 1 utang galon.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            GroupedList {
                candidates.forEachIndexed { idx, member ->
                    ListRow(
                        title = member.displayName,
                        subtitle = if (member.status == "cuti") "Sedang cuti" else "Skip point: ${member.skipCredits}",
                        first = idx == 0,
                        last = idx == candidates.lastIndex,
                        leading = {
                            UserAvatar(
                                name = member.displayName,
                                photoUrl = member.photoUrl,
                                size = 40.dp,
                                online = member.status != "cuti"
                            )
                        },
                        trailing = { Text("Pilih", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) },
                        onClick = { if (!state.busy) chosen = member }
                    )
                }
            }
        }
    }

    LiquidAlert(
        visible = chosen != null,
        title = "Bypass ke ${chosen?.displayName.orEmpty()}?",
        message = "Kuota bypass Anda berkurang 1 dan Anda mencatat 1 utang galon.",
        confirm = "Konfirmasi bypass",
        cancel = "Batal",
        onConfirm = {
            val target = chosen
            chosen = null
            if (target != null) onConfirmBypass(target.uid)
        },
        onDismiss = { chosen = null }
    )
}
