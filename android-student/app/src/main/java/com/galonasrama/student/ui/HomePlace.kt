package com.galonasrama.student.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.data.formatRupiah
import com.galonasrama.student.data.formatTimestamp
import com.galonasrama.student.glass.GlassButtonGroup
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.MenuAnchor
import com.galonasrama.student.glass.ToolbarAction
import com.galonasrama.student.glass.menuAnchor

@Composable
fun HomePlace(
    state: StudentUiState,
    onOpenConfirmPurchase: () -> Unit,
    onOpenBypass: () -> Unit,
    onToggleCuti: (Boolean) -> Unit,
    onReportWaterEmpty: () -> Unit,
    onMarkWaterAvailable: () -> Unit,
    onConfirmDeliveryReceived: () -> Unit,
    onCancelDeliveryOrder: () -> Unit
) {
    var askEmpty by remember { mutableStateOf(false) }
    var askCancelOrder by remember { mutableStateOf(false) }
    val emptyAnchor = remember { MenuAnchor() }
    val cancelAnchor = remember { MenuAnchor() }

    val user = state.currentUserData
    val room = state.room

    val showTopActions = !state.dataLoading && user != null && !user.roomId.isNullOrBlank() && room != null

    GlassScreen(
        overlays = false,
        underTabBar = true,
        top = if (showTopActions && room != null) {
            { backdrop ->
                Box(Modifier.fillMaxWidth()) {
                    val actions = buildList {
                        if (room.waterStatus == "empty") {
                            add(
                                ToolbarAction(
                                    icon = Icons.Rounded.CheckCircle,
                                    label = "Tandai air tersedia",
                                    on = true,
                                    onClick = onMarkWaterAvailable
                                )
                            )
                        } else if (state.activeDelivery == null) {
                            add(
                                ToolbarAction(
                                    icon = Icons.Rounded.WaterDrop,
                                    label = "Lapor air habis",
                                    onClick = { askEmpty = true }
                                )
                            )
                        }
                        if (state.canUseBypass) {
                            add(
                                ToolbarAction(
                                    icon = Icons.Rounded.Repeat,
                                    label = "Bypass giliran",
                                    onClick = onOpenBypass
                                )
                            )
                        }
                    }
                    if (actions.isNotEmpty()) {
                        GlassButtonGroup(
                            actions = actions,
                            backdrop = backdrop,
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        } else null
    ) {
        if (state.dataLoading) {
            item { Text("Beranda", style = MaterialTheme.typography.headlineMedium) }
            item {
                GroupedList {
                    SkeletonRow(first = true, last = false)
                    SkeletonRow(first = false, last = false)
                    SkeletonRow(first = false, last = true)
                }
            }
            return@GlassScreen
        }

        if (user == null || user.roomId.isNullOrBlank() || room == null) {
            item {
                EmptyState(
                    icon = Icons.Outlined.MeetingRoom,
                    title = "Menunggu penempatan kamar",
                    text = "Akun ${user?.displayName.orEmpty()} sudah aktif. Admin asrama akan menempatkan Anda ke kamar."
                )
            }
            return@GlassScreen
        }

        // Judul & status kamar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(room.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${if (room.waterStatus == "empty") "Air habis" else "Air tersedia"} · Siklus #${room.cycleCount} · ${state.members.size} penghuni",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (room.waterStatus == "empty") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Banner air habis
        if (room.waterStatus == "empty") {
            item {
                SoftCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Air galon di kamar habis",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "Dilaporkan oleh ${room.waterReportedBy ?: "penghuni"} (${formatTimestamp(room.waterReportedAt)}). Menunggu ${state.activeMember?.displayName ?: "-"}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        SoftButton(
                            onClick = onMarkWaterAvailable,
                            style = SoftButtonStyle.Neutral,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tandai air tersedia")
                        }
                    }
                }
            }
        }

        // Pesanan kurir aktif
        state.activeDelivery?.let { order ->
            val heading = when (order.status) {
                "delivered" -> "Galon telah diantar ${order.tukangGalonName ?: "kurir"}"
                "processing" -> "${order.tukangGalonName ?: "Kurir"} sedang mengantar"
                else -> "Menunggu ${order.tukangGalonName ?: "kurir"}"
            }
            item {
                SoftCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconTile(Icons.Rounded.LocalShipping, MaterialTheme.colorScheme.primary)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    heading,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    formatRupiah(order.cost),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        when (order.status) {
                            "delivered" -> SoftButton(
                                onClick = onConfirmDeliveryReceived,
                                enabled = !state.busy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Konfirmasi galon diterima")
                            }
                            "pending" -> SoftButton(
                                onClick = { askCancelOrder = true },
                                style = SoftButtonStyle.Outline,
                                enabled = !state.busy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(cancelAnchor)
                            ) {
                                Text("Batalkan pesanan")
                            }
                        }
                    }
                }
            }
        }

        // Kartu giliran saat ini (fokus utama layar beranda)
        item {
            SoftCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = state.activeMember?.displayName ?: "?",
                            photoUrl = state.activeMember?.photoUrl,
                            size = 52.dp,
                            online = state.isMyTurn
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Giliran saat ini",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                state.activeMember?.displayName ?: "-",
                                style = MaterialTheme.typography.titleLarge
                            )
                            when {
                                state.isCurrentInDebt -> Text(
                                    "Melunasi utang (${state.activeMember?.bypassDebt ?: 0} galon)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                state.isMyTurn -> Text(
                                    "Giliran Anda hari ini",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (state.isMyTurn && state.activeDelivery == null && state.canUseBypass) {
                        SoftButton(
                            onClick = onOpenBypass,
                            style = SoftButtonStyle.Neutral,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null)
                            Text("Gunakan bypass giliran")
                        }
                    }
                }
            }
        }

        // Kontrol cepat kamar
        item {
            GroupedList {
                ListRow(
                    title = "Mode cuti",
                    subtitle = if (user.status == "cuti") "Giliran Anda dilewati sementara" else "Aktif dalam jadwal giliran",
                    first = true,
                    last = room.waterStatus == "empty" || state.activeDelivery != null,
                    trailing = {
                        GlassSwitch(
                            checked = user.status == "cuti",
                            onCheckedChange = onToggleCuti,
                            label = "Mode cuti"
                        )
                    }
                )
                if (room.waterStatus != "empty" && state.activeDelivery == null) {
                    ListRow(
                        title = "Lapor air galon habis",
                        subtitle = "Beri tahu penghuni yang sedang giliran",
                        first = false,
                        last = true,
                        modifier = Modifier.menuAnchor(emptyAnchor),
                        leading = { IconTile(Icons.Rounded.WaterDrop, MaterialTheme.colorScheme.error) },
                        onClick = { askEmpty = true }
                    )
                }
            }
        }

        // Ringkasan angka kamar
        item { SectionHeader("Ringkasan") }
        item {
            GroupedList {
                ListRow(
                    title = "Pengeluaran bulan ini",
                    subtitle = "${state.currentMonthHistory.size} pembelian",
                    first = true,
                    last = false,
                    trailing = {
                        Text(formatRupiah(state.currentMonthSpend), style = MaterialTheme.typography.titleSmall)
                    }
                )
                ListRow(
                    title = "Total pengeluaran kamar",
                    subtitle = "${state.history.size} total pembelian",
                    first = false,
                    last = false,
                    trailing = {
                        Text(formatRupiah(state.totalRoomSpend), style = MaterialTheme.typography.titleSmall)
                    }
                )
                ListRow(
                    title = "Kuota bypass Anda",
                    subtitle = "Skip point: ${user.skipCredits} · Utang: ${user.bypassDebt}",
                    first = false,
                    last = true,
                    trailing = {
                        Text(
                            "${user.bypassQuota} / ${user.maxBypassQuota}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                )
            }
        }

        // Antrean giliran
        item {
            SectionHeader("Antrean giliran") {
                Text(
                    "${state.members.size} orang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            GroupedList {
                state.members.forEachIndexed { idx, member ->
                    val isActive = idx == state.safeTurnIndex
                    val isSelf = member.uid == user.uid
                    val isCuti = member.status == "cuti"
                    val statusText = when {
                        isCuti -> "Cuti"
                        isActive -> "Aktif"
                        else -> "#${idx + 1}"
                    }
                    val detail = buildString {
                        append("Bypass ${member.bypassQuota}")
                        if (member.skipCredits > 0) append(" · Skip +${member.skipCredits}")
                        if (member.bypassDebt > 0) append(" · Utang ${member.bypassDebt}")
                    }
                    ListRow(
                        title = if (isSelf) "${member.displayName} (Anda)" else member.displayName,
                        subtitle = detail,
                        first = idx == 0,
                        last = idx == state.members.lastIndex,
                        selected = isActive,
                        leading = {
                            UserAvatar(
                                name = member.displayName,
                                photoUrl = member.photoUrl,
                                size = 38.dp,
                                online = isActive && !isCuti
                            )
                        },
                        trailing = {
                            Text(
                                statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isCuti -> MaterialTheme.colorScheme.error
                                    isActive -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    )
                }
            }
        }
    }

    LiquidAlert(
        visible = askEmpty,
        title = "Laporkan air habis?",
        message = "Status air kamar ${room?.name.orEmpty()} akan diubah menjadi habis.",
        confirm = "Laporkan",
        cancel = "Batal",
        destructive = true,
        onConfirm = {
            askEmpty = false
            onReportWaterEmpty()
        },
        onDismiss = { askEmpty = false },
        anchor = emptyAnchor
    )

    LiquidAlert(
        visible = askCancelOrder,
        title = "Batalkan pesanan kurir?",
        message = "Pesanan yang sedang menunggu akan dibatalkan.",
        confirm = "Batalkan",
        cancel = "Kembali",
        destructive = true,
        onConfirm = {
            askCancelOrder = false
            onCancelDeliveryOrder()
        },
        onDismiss = { askCancelOrder = false },
        anchor = cancelAnchor
    )
}
