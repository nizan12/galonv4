package com.galonasrama.student.data

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Immutable
data class InteractionRecord(
    val name: String = "",
    val count: Int = 0
)

@Immutable
data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "student",
    val roomId: String? = null,
    val turnOrder: Int = 0,
    val photoUrl: String? = null,
    val phoneNumber: String = "",
    val bypassQuota: Int = 3,
    val maxBypassQuota: Int = 3,
    val skipCredits: Int = 0,
    val bypassDebt: Int = 0,
    val helpedBy: Map<String, InteractionRecord> = emptyMap(),
    val borrowedFrom: Map<String, InteractionRecord> = emptyMap(),
    val lastQuotaReset: String = "",
    val isOnline: Boolean = false,
    val status: String = "aktif"
)

@Immutable
data class Room(
    val id: String = "",
    val name: String = "",
    val currentTurnIndex: Int = 0,
    val memberUids: List<String> = emptyList(),
    val lastBypasserUid: String? = null,
    val cycleCount: Int = 0,
    val waterStatus: String = "available",
    val waterReportedBy: String? = null,
    val waterReportedAt: Timestamp? = null
)

@Immutable
data class PurchaseHistory(
    val id: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val photoUrls: List<String> = emptyList(),
    val deliveryProofUrls: List<String> = emptyList(),
    val timestamp: Timestamp? = null,
    val cost: Long = 0,
    val description: String = "",
    val isBypassTask: Boolean = false,
    val isDebtPayment: Boolean = false,
    val paymentMethod: String = "pribadi",
    val gallonType: String = "isi_ulang"
)

@Immutable
data class DeliveryOrder(
    val id: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val status: String = "pending",
    val cost: Long = 0,
    val description: String = "",
    val timestamp: Timestamp? = null,
    val tukangGalonUid: String? = null,
    val tukangGalonName: String? = null,
    val photoUrls: List<String> = emptyList(),
    val deliveryProofUrls: List<String> = emptyList(),
    val purchaseId: String? = null
)

@Immutable
data class StudentUiState(
    val authLoading: Boolean = true,
    val dataLoading: Boolean = false,
    val busy: Boolean = false,
    val firebaseReady: Boolean = true,
    val user: UserProfile? = null,
    val room: Room? = null,
    val members: List<UserProfile> = emptyList(),
    val history: List<PurchaseHistory> = emptyList(),
    val activeDelivery: DeliveryOrder? = null,
    val onlineCouriers: List<UserProfile> = emptyList(),
    val waNotificationsEnabled: Boolean = false,
    val darkOverride: Boolean? = null,
    val dynamicColor: Boolean = false,
    val glassOpacity: Float = 0.5f,
    val availableUpdate: UpdateInfo? = null,
    val updateDismissed: Boolean = false,
    val checkingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val downloadedApkPath: String? = null,
    val toastMessage: String? = null,
    val errorMessage: String? = null
) {
    val safeTurnIndex: Int
        get() = if (members.isEmpty()) 0
        else (((room?.currentTurnIndex ?: 0) % members.size) + members.size) % members.size

    val activeMember: UserProfile?
        get() = members.getOrNull(safeTurnIndex)

    val isMyTurn: Boolean
        get() = user != null && activeMember?.uid == user.uid

    val currentUserData: UserProfile?
        get() = members.find { it.uid == user?.uid } ?: user

    val isCurrentInDebt: Boolean
        get() = (activeMember?.bypassDebt ?: 0) > 0

    val canUseBypass: Boolean
        get() = isMyTurn
            && activeDelivery == null
            && (currentUserData?.bypassQuota ?: 0) > 0
            && room?.lastBypasserUid.isNullOrEmpty()
            && !isCurrentInDebt
            && members.size > 1

    val currentMonthHistory: List<PurchaseHistory>
        get() {
            val now = Calendar.getInstance()
            val year = now.get(Calendar.YEAR)
            val month = now.get(Calendar.MONTH)
            return history.filter { item ->
                val ts = item.timestamp ?: return@filter false
                val cal = Calendar.getInstance().apply { time = ts.toDate() }
                cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
            }
        }

    val currentMonthSpend: Long
        get() = currentMonthHistory.sumOf { it.cost }

    val totalRoomSpend: Long
        get() = history.sumOf { it.cost }
}

/** Deterministic tie-breaker identical to the web app (fixes buyer-attribution race). */
fun sortRoomMembers(list: List<UserProfile>): List<UserProfile> =
    list.sortedWith(compareBy<UserProfile> { it.turnOrder }.thenBy { it.uid })

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale("id", "ID"))
    return "Rp ${formatter.format(amount)}"
}

fun formatTimestamp(ts: Timestamp?, includeYear: Boolean = false): String {
    if (ts == null) return "-"
    val pattern = if (includeYear) "d MMM yyyy, HH:mm" else "d MMM, HH:mm"
    return SimpleDateFormat(pattern, Locale("id", "ID")).format(ts.toDate())
}

fun gallonTypeLabel(type: String): String = when (type) {
    "isi_ulang" -> "Isi ulang"
    "aqua" -> "Aqua"
    "le_minerale" -> "Le Minerale"
    "kustom" -> "Lainnya"
    else -> type
}
