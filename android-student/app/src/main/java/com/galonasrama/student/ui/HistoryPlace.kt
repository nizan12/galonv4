package com.galonasrama.student.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.galonasrama.student.data.PurchaseHistory
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.data.formatRupiah
import com.galonasrama.student.data.formatTimestamp
import com.galonasrama.student.data.gallonTypeLabel
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.LiquidSearchField
import com.galonasrama.student.glass.LiquidSheet
import com.galonasrama.student.glass.glassBackdrop
import com.galonasrama.student.glass.rememberGlassBackdrop

@Composable
fun HistoryPlace(
    state: StudentUiState,
    onSettleCash: (uid: String, name: String) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingSettle by remember { mutableStateOf<Pair<String, String>?>(null) }
    var detailItem by remember { mutableStateOf<PurchaseHistory?>(null) }
    var sheetProgress by remember { mutableFloatStateOf(0f) }

    val pageBackdrop = rememberGlassBackdrop()
    val tabLabels = remember { listOf("Bulan ini", "Semua", "Relasi") }
    val needSheetBackdrop = detailItem != null || sheetProgress > 0f
    val user = state.currentUserData
    val q = searchQuery.trim().lowercase()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - 0.05f * sheetProgress
                    scaleX = scale
                    scaleY = scale
                    clip = sheetProgress > 0f
                    shape = RoundedCornerShape(30.dp * sheetProgress)
                }
                .then(
                    if (needSheetBackdrop) Modifier.glassBackdrop(pageBackdrop, MaterialTheme.colorScheme.background)
                    else Modifier
                )
        ) {
            GlassScreen(
                overlays = false,
                underTabBar = true,
                top = { backdrop ->
                    LiquidSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        backdrop = backdrop,
                        placeholder = "Cari pembeli atau catatan...",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Riwayat", style = MaterialTheme.typography.headlineMedium)
                        GlassSegmented(
                            options = tabLabels,
                            selected = tab,
                            onSelect = { tab = it }
                        )
                    }
                }

                when (tab) {
                    0, 1 -> {
                        val base = if (tab == 0) state.currentMonthHistory else state.history
                        val items = if (q.isEmpty()) base else base.filter { p ->
                            p.buyerName.lowercase().contains(q) ||
                                p.description.lowercase().contains(q) ||
                                gallonTypeLabel(p.gallonType).lowercase().contains(q)
                        }
                        if (items.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Outlined.ReceiptLong,
                                    title = if (q.isNotEmpty()) "Tidak ditemukan" else "Belum ada pembelian",
                                    text = when {
                                        q.isNotEmpty() -> "Coba kata kunci lain untuk pencarian transaksi."
                                        tab == 0 -> "Transaksi galon bulan ini akan tampil di sini."
                                        else -> "Belum ada riwayat transaksi untuk kamar ini."
                                    }
                                )
                            }
                        } else {
                            item {
                                GroupedList {
                                    items.forEachIndexed { idx, p ->
                                        val source = if (p.paymentMethod == "kas") "Kas kamar" else "Pribadi"
                                        val subtitle = buildString {
                                            append(formatTimestamp(p.timestamp, includeYear = tab == 1))
                                            append(" · ")
                                            append(source)
                                            append(" · ")
                                            append(gallonTypeLabel(p.gallonType))
                                            if (p.isDebtPayment) append(" · Pelunasan")
                                            if (p.description.isNotBlank()) append("\n${p.description}")
                                        }
                                        ListRow(
                                            title = p.buyerName,
                                            subtitle = subtitle,
                                            first = idx == 0,
                                            last = idx == items.lastIndex,
                                            onClick = { detailItem = p },
                                            trailing = {
                                                Text(
                                                    formatRupiah(p.cost),
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val helped = user?.helpedBy?.entries?.toList().orEmpty()
                            .filter { q.isEmpty() || it.value.name.lowercase().contains(q) }
                        val borrowed = user?.borrowedFrom?.entries?.toList().orEmpty()
                            .filter { q.isEmpty() || it.value.name.lowercase().contains(q) }

                        item { SectionHeader("Pernah Anda bantu") }
                        if (helped.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Outlined.SwapHoriz,
                                    title = "Belum ada catatan membantu",
                                    text = "Saat Anda menggantikan giliran teman sekamar, catatannya muncul di sini."
                                )
                            }
                        } else {
                            item {
                                GroupedList {
                                    helped.forEachIndexed { idx, (uid, info) ->
                                        ListRow(
                                            title = info.name,
                                            subtitle = "Dibantu ${info.count}x",
                                            first = idx == 0,
                                            last = idx == helped.lastIndex,
                                            trailing = {
                                                if ((user?.skipCredits ?: 0) > 0) {
                                                    SoftButton(
                                                        onClick = { pendingSettle = uid to info.name },
                                                        style = SoftButtonStyle.Tonal
                                                    ) {
                                                        Text("Lunas tunai")
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        item { SectionHeader("Pernah membantu Anda") }
                        if (borrowed.isEmpty()) {
                            item {
                                ListRow(
                                    title = "Tidak ada riwayat bypass",
                                    subtitle = "Anda belum pernah meminjam giliran teman sekamar.",
                                    first = true,
                                    last = true
                                )
                            }
                        } else {
                            item {
                                GroupedList {
                                    borrowed.forEachIndexed { idx, (_, info) ->
                                        ListRow(
                                            title = info.name,
                                            subtitle = "Menggantikan Anda ${info.count}x",
                                            first = idx == 0,
                                            last = idx == borrowed.lastIndex
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Detail transaksi dalam LiquidSheet kaca
        LiquidSheet(
            visible = detailItem != null,
            onDismiss = { detailItem = null },
            backdrop = pageBackdrop,
            title = "Detail transaksi",
            onProgress = { sheetProgress = it }
        ) {
            detailItem?.let { p ->
                GroupedList {
                    ListRow(
                        title = "Pembeli",
                        subtitle = p.buyerName + if (p.isDebtPayment) " (Pelunasan utang)" else "",
                        first = true,
                        last = false
                    )
                    ListRow(
                        title = "Waktu",
                        subtitle = formatTimestamp(p.timestamp, includeYear = true),
                        first = false,
                        last = false
                    )
                    ListRow(
                        title = "Jenis & sumber dana",
                        subtitle = "${gallonTypeLabel(p.gallonType)} · ${if (p.paymentMethod == "kas") "Kas kamar" else "Uang pribadi"}",
                        first = false,
                        last = false
                    )
                    ListRow(
                        title = "Biaya",
                        subtitle = formatRupiah(p.cost),
                        first = false,
                        last = false
                    )
                    ListRow(
                        title = "Catatan",
                        subtitle = p.description.ifBlank { "Tidak ada catatan" },
                        first = false,
                        last = false
                    )
                    ListRow(
                        title = "Bukti foto",
                        subtitle = buildString {
                            append("${p.photoUrls.size} foto pembeli")
                            if (p.deliveryProofUrls.isNotEmpty()) append(" · ${p.deliveryProofUrls.size} foto kurir")
                        },
                        first = false,
                        last = true
                    )
                }
            }
        }
    }

    LiquidAlert(
        visible = pendingSettle != null,
        title = "Konfirmasi lunas tunai?",
        message = "${pendingSettle?.second.orEmpty()} sudah melunasi 1 utang galon via tunai atau transfer?",
        confirm = "Konfirmasi",
        cancel = "Batal",
        onConfirm = {
            val target = pendingSettle
            pendingSettle = null
            if (target != null) onSettleCash(target.first, target.second)
        },
        onDismiss = { pendingSettle = null }
    )
}
