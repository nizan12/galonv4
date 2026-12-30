package com.galonasrama.student.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.Calendar

class StudentRepository {

    val isFirebaseInitialized: Boolean
        get() = try {
            FirebaseApp.getInstance() != null
        } catch (_: IllegalStateException) {
            false
        }

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    fun currentUid(): String? = if (isFirebaseInitialized) auth.currentUser?.uid else null

    fun observeAuthState(onChange: (String?) -> Unit): () -> Unit {
        if (!isFirebaseInitialized) {
            onChange(null)
            return {}
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            onChange(firebaseAuth.currentUser?.uid)
        }
        auth.addAuthStateListener(listener)
        return { auth.removeAuthStateListener(listener) }
    }

    fun observeUser(uid: String, onUpdate: (UserProfile?) -> Unit): ListenerRegistration =
        db.collection("users").document(uid).addSnapshotListener { snap, _ ->
            onUpdate(snap?.toUserProfile())
        }

    fun observeRoom(roomId: String, onUpdate: (Room?) -> Unit): ListenerRegistration =
        db.collection("rooms").document(roomId).addSnapshotListener { snap, _ ->
            onUpdate(snap?.toRoom())
        }

    fun observeRoomMembers(roomId: String, onUpdate: (List<UserProfile>) -> Unit): ListenerRegistration =
        db.collection("users").whereEqualTo("roomId", roomId).addSnapshotListener { snap, _ ->
            val list = snap?.documents?.mapNotNull { it.toUserProfile() }.orEmpty()
            onUpdate(sortRoomMembers(list))
        }

    fun observeRoomPurchases(roomId: String, onUpdate: (List<PurchaseHistory>) -> Unit): ListenerRegistration =
        db.collection("purchases")
            .whereEqualTo("roomId", roomId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { it.toPurchaseHistory() }.orEmpty()
                onUpdate(list)
            }

    fun observeActiveDelivery(roomId: String, onUpdate: (DeliveryOrder?) -> Unit): ListenerRegistration =
        db.collection("delivery_orders")
            .whereEqualTo("roomId", roomId)
            .whereIn("status", listOf("pending", "processing", "delivered"))
            .limit(1)
            .addSnapshotListener { snap, _ ->
                onUpdate(snap?.documents?.firstOrNull()?.toDeliveryOrder())
            }

    fun observeOnlineCouriers(onUpdate: (List<UserProfile>) -> Unit): ListenerRegistration =
        db.collection("users")
            .whereEqualTo("role", "tukang_galon")
            .whereEqualTo("isOnline", true)
            .addSnapshotListener { snap, _ ->
                onUpdate(snap?.documents?.mapNotNull { it.toUserProfile() }.orEmpty())
            }

    fun observeSettings(onUpdate: (Boolean) -> Unit): ListenerRegistration =
        db.collection("settings").document("global").addSnapshotListener { snap, _ ->
            onUpdate(snap?.getBoolean("isWANotificationsEnabled") == true)
        }

    suspend fun ensureMonthlyQuota(user: UserProfile) {
        if (user.role != "student") return
        val cal = Calendar.getInstance()
        val key = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}"
        if (user.lastQuotaReset != key) {
            db.collection("users").document(user.uid).update(
                mapOf(
                    "bypassQuota" to (if (user.maxBypassQuota > 0) user.maxBypassQuota else 3),
                    "lastQuotaReset" to key
                )
            ).await()
        }
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun register(name: String, email: String, phone: String, password: String) {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val fbUser = result.user ?: error("Gagal membuat akun")
        fbUser.updateProfile(
            UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
        ).await()

        val cal = Calendar.getInstance()
        val monthKey = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}"
        val profile = hashMapOf(
            "uid" to fbUser.uid,
            "email" to email.trim(),
            "displayName" to name.trim(),
            "role" to "student",
            "roomId" to null,
            "turnOrder" to 0,
            "phoneNumber" to phone.trim(),
            "bypassQuota" to 3,
            "maxBypassQuota" to 3,
            "skipCredits" to 0,
            "bypassDebt" to 0,
            "lastQuotaReset" to monthKey,
            "status" to "aktif"
        )
        db.collection("users").document(fbUser.uid).set(profile).await()
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun updateProfile(user: UserProfile, displayName: String, phoneNumber: String) {
        val trimmedName = displayName.trim()
        val trimmedPhone = phoneNumber.trim()
        val updates = mutableMapOf<String, Any>()
        if (trimmedName != user.displayName) {
            updates["displayName"] = trimmedName
            auth.currentUser?.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(trimmedName).build()
            )?.await()
        }
        if (trimmedPhone != user.phoneNumber) {
            updates["phoneNumber"] = trimmedPhone
        }
        if (updates.isNotEmpty()) {
            db.collection("users").document(user.uid).update(updates).await()
        }
    }

    suspend fun updateProfilePhoto(user: UserProfile, photoDataUrl: String) {
        db.collection("users").document(user.uid).update("photoUrl", photoDataUrl).await()
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val fbUser = auth.currentUser ?: error("Sesi akun tidak ditemukan. Silakan masuk kembali.")
        val email = fbUser.email ?: error("Email akun tidak ditemukan.")
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        fbUser.reauthenticate(credential).await()
        fbUser.updatePassword(newPassword).await()
    }

    suspend fun toggleCutiStatus(
        user: UserProfile,
        room: Room?,
        members: List<UserProfile>,
        toCuti: Boolean,
        waEnabled: Boolean = false
    ) {
        val newStatus = if (toCuti) "cuti" else "aktif"
        db.collection("users").document(user.uid).update("status", newStatus).await()

        if (newStatus == "cuti" && room != null && members.isNotEmpty()) {
            val currentIdx = (((room.currentTurnIndex) % members.size) + members.size) % members.size
            if (members[currentIdx].uid == user.uid) {
                var nextIdx = (currentIdx + 1) % members.size
                var loopCount = 0
                while (loopCount < members.size) {
                    val candidate = members[nextIdx]
                    val isCandidateCuti = candidate.uid == user.uid || candidate.status == "cuti"
                    if (!isCandidateCuti && candidate.skipCredits <= 0) break
                    if (!isCandidateCuti && candidate.skipCredits > 0) {
                        db.collection("users").document(candidate.uid)
                            .update("skipCredits", FieldValue.increment(-1))
                            .await()
                    }
                    nextIdx = (nextIdx + 1) % members.size
                    loopCount++
                }
                if (loopCount < members.size) {
                    db.collection("rooms").document(room.id)
                        .update("currentTurnIndex", nextIdx)
                        .await()
                    if (waEnabled) {
                        val nextUser = members[nextIdx]
                        val debtNote = if (nextUser.bypassDebt > 0) "(Sisa utang: ${nextUser.bypassDebt})" else ""
                        WhatsAppNotifier.sendWA(
                            nextUser.phoneNumber,
                            "*GANTI GILIRAN GALON*\n---\nHalo *${nextUser.displayName}*, giliran Anda untuk membeli galon di *${room.name}* telah tiba $debtNote.\n\nUpload bukti di: https://galonasrama.vercel.app"
                        )
                    }
                }
            }
        }
    }

    suspend fun reportWaterEmpty(
        room: Room,
        user: UserProfile,
        activeMember: UserProfile? = null,
        waEnabled: Boolean = false
    ) {
        db.collection("rooms").document(room.id).update(
            mapOf(
                "waterStatus" to "empty",
                "waterReportedBy" to user.displayName,
                "waterReportedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (waEnabled && activeMember != null) {
            WhatsAppNotifier.sendWA(
                activeMember.phoneNumber,
                "*AIR GALON HABIS*\n---\nHalo *${activeMember.displayName}*, *${user.displayName}* melaporkan air galon di *${room.name}* habis.\n\nMohon segera beli atau pesan di: https://galonasrama.vercel.app"
            )
        }
    }

    suspend fun markWaterAvailable(room: Room) {
        db.collection("rooms").document(room.id).update(
            mapOf(
                "waterStatus" to "available",
                "waterReportedBy" to null,
                "waterReportedAt" to null
            )
        ).await()
    }

    suspend fun confirmPurchase(
        user: UserProfile,
        room: Room,
        members: List<UserProfile>,
        cost: Long,
        gallonType: String,
        paymentMethod: String,
        description: String,
        photoBase64List: List<String>,
        courier: UserProfile?,
        onlineCouriers: List<UserProfile> = emptyList(),
        waEnabled: Boolean = false
    ): String {
        require(photoBase64List.isNotEmpty()) { "Harap unggah minimal 1 bukti foto" }

        // Guard deterministik: baca ulang room terbaru agar atribusi pembeli akurat
        val freshSnap = db.collection("rooms").document(room.id).get().await()
        val freshRoom = freshSnap.toRoom() ?: error("Data kamar tidak ditemukan")
        val sorted = sortRoomMembers(members)
        val safeIdx = if (sorted.isEmpty()) 0 else (((freshRoom.currentTurnIndex) % sorted.size) + sorted.size) % sorted.size
        val active = sorted.getOrNull(safeIdx)
        require(active != null && active.uid == user.uid) {
            "Giliran sudah berubah. Saat ini bukan giliran Anda."
        }

        val currentDebt = active.bypassDebt
        val isDebtPayment = currentDebt > 0
        val purchaseData = hashMapOf(
            "buyerUid" to active.uid,
            "buyerName" to active.displayName,
            "roomId" to freshRoom.id,
            "roomName" to freshRoom.name,
            "cost" to cost,
            "description" to description.trim(),
            "photoUrls" to photoBase64List,
            "deliveryProofUrls" to emptyList<String>(),
            "timestamp" to FieldValue.serverTimestamp(),
            "isDebtPayment" to isDebtPayment,
            "isBypassTask" to !freshRoom.lastBypasserUid.isNullOrEmpty(),
            "paymentMethod" to paymentMethod,
            "gallonType" to gallonType
        )
        val purchaseRef = db.collection("purchases").add(purchaseData).await()

        if (courier != null) {
            val isBroadcast = courier.uid == "broadcast"
            val orderData = hashMapOf(
                "roomId" to freshRoom.id,
                "roomName" to freshRoom.name,
                "buyerUid" to active.uid,
                "buyerName" to active.displayName,
                "status" to "pending",
                "cost" to cost,
                "description" to description.trim(),
                "timestamp" to FieldValue.serverTimestamp(),
                "tukangGalonUid" to if (isBroadcast) null else courier.uid,
                "tukangGalonName" to if (isBroadcast) "Siapa Saja" else courier.displayName,
                "photoUrls" to photoBase64List,
                "purchaseId" to purchaseRef.id
            )
            db.collection("delivery_orders").add(orderData).await()
            if (waEnabled) {
                val waMessage = "*PESANAN GALON BARU*\n---\nKamar: ${freshRoom.name}\nPemesan: ${active.displayName}\nBiaya: ${formatRupiah(cost)}\nCatatan: ${description.trim().ifBlank { "-" }}\n---\nMohon diproses melalui web: https://galonasrama.vercel.app"
                if (isBroadcast) {
                    onlineCouriers.forEach { t ->
                        if (t.phoneNumber.isNotBlank()) WhatsAppNotifier.sendWA(t.phoneNumber, waMessage)
                    }
                } else if (courier.phoneNumber.isNotBlank()) {
                    WhatsAppNotifier.sendWA(courier.phoneNumber, waMessage)
                }
            }
        }

        if (isDebtPayment) {
            db.collection("users").document(active.uid)
                .update("bypassDebt", FieldValue.increment(-1))
                .await()
            markWaterAvailable(freshRoom)
            return if (currentDebt - 1 > 0) {
                "1 utang galon terbayar. Sisa utang: ${currentDebt - 1}"
            } else {
                "Utang lunas. Sekarang giliran reguler Anda."
            }
        }

        var nextIndex = (safeIdx + 1) % sorted.size
        var isCycleCompleted = safeIdx == sorted.size - 1
        var loopCount = 0
        while (loopCount < sorted.size) {
            val nextUser = sorted[nextIndex]
            val isCuti = nextUser.status == "cuti"
            if (!isCuti && nextUser.skipCredits <= 0) break
            if (!isCuti && nextUser.skipCredits > 0) {
                db.collection("users").document(nextUser.uid)
                    .update("skipCredits", FieldValue.increment(-1))
                    .await()
            }
            if (nextIndex == sorted.size - 1) isCycleCompleted = true
            nextIndex = (nextIndex + 1) % sorted.size
            loopCount++
        }

        val roomUpdate = mutableMapOf<String, Any?>(
            "currentTurnIndex" to nextIndex,
            "lastBypasserUid" to null,
            "waterStatus" to "available",
            "waterReportedBy" to null,
            "waterReportedAt" to null
        )
        if (isCycleCompleted) {
            roomUpdate["cycleCount"] = freshRoom.cycleCount + 1
        }
        db.collection("rooms").document(freshRoom.id).update(roomUpdate).await()
        val nextUser = sorted[nextIndex]
        if (waEnabled) {
            val debtNote = if (nextUser.bypassDebt > 0) "(Sisa utang: ${nextUser.bypassDebt})" else ""
            WhatsAppNotifier.sendWA(
                nextUser.phoneNumber,
                "*GANTI GILIRAN GALON*\n---\nHalo *${nextUser.displayName}*, giliran Anda untuk membeli galon di *${freshRoom.name}* telah tiba $debtNote.\n\nUpload bukti di: https://galonasrama.vercel.app"
            )
        }
        return "Tersimpan. Giliran berikutnya: ${nextUser.displayName}"
    }

    suspend fun bypassTurn(
        user: UserProfile,
        room: Room,
        members: List<UserProfile>,
        substituteUid: String,
        waEnabled: Boolean = false
    ) {
        val freshSnap = db.collection("rooms").document(room.id).get().await()
        val freshRoom = freshSnap.toRoom() ?: error("Data kamar tidak ditemukan")
        val sorted = sortRoomMembers(members)
        val safeIdx = if (sorted.isEmpty()) 0 else (((freshRoom.currentTurnIndex) % sorted.size) + sorted.size) % sorted.size
        require(sorted.getOrNull(safeIdx)?.uid == user.uid) {
            "Giliran sudah berubah. Saat ini bukan giliran Anda."
        }
        val subIndex = sorted.indexOfFirst { it.uid == substituteUid }
        val substitute = sorted.getOrNull(subIndex) ?: error("Teman sekamar tidak ditemukan")

        db.collection("rooms").document(freshRoom.id).update(
            mapOf(
                "currentTurnIndex" to subIndex,
                "lastBypasserUid" to user.uid
            )
        ).await()

        db.collection("users").document(user.uid).update(
            mapOf(
                "bypassQuota" to FieldValue.increment(-1),
                "bypassDebt" to FieldValue.increment(1),
                "borrowedFrom.$substituteUid" to mapOf(
                    "name" to substitute.displayName,
                    "count" to ((user.borrowedFrom[substituteUid]?.count ?: 0) + 1),
                    "lastDate" to FieldValue.serverTimestamp()
                )
            )
        ).await()

        db.collection("users").document(substituteUid).update(
            mapOf(
                "skipCredits" to FieldValue.increment(1),
                "helpedBy.${user.uid}" to mapOf(
                    "name" to user.displayName,
                    "count" to ((substitute.helpedBy[user.uid]?.count ?: 0) + 1),
                    "lastDate" to FieldValue.serverTimestamp()
                )
            )
        ).await()

        if (waEnabled) {
            WhatsAppNotifier.sendWA(
                substitute.phoneNumber,
                "*BYPASS GILIRAN*\n---\nHalo *${substitute.displayName}*, *${user.displayName}* melakukan bypass di *${freshRoom.name}*.\n\nMohon bantuannya untuk membeli galon."
            )
        }
    }

    suspend fun confirmDeliveryReceived(order: DeliveryOrder, room: Room?) {
        db.collection("delivery_orders").document(order.id).update(
            mapOf(
                "status" to "completed",
                "completedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (room != null) markWaterAvailable(room)
    }

    suspend fun cancelDeliveryOrder(order: DeliveryOrder) {
        db.collection("delivery_orders").document(order.id).update(
            mapOf(
                "status" to "cancelled",
                "cancelReason" to "Dibatalkan oleh pemesan kamar"
            )
        ).await()
    }

    suspend fun settleCashDebt(
        user: UserProfile,
        helpeeUid: String,
        targetUser: UserProfile? = null,
        waEnabled: Boolean = false
    ) {
        db.collection("users").document(user.uid)
            .update("skipCredits", FieldValue.increment(-1))
            .await()
        db.collection("users").document(helpeeUid)
            .update("bypassDebt", FieldValue.increment(-1))
            .await()
        if (waEnabled && targetUser != null) {
            WhatsAppNotifier.sendWA(
                targetUser.phoneNumber,
                "*PELUNASAN UTANG TUNAI*\n---\nHalo *${targetUser.displayName}*, *${user.displayName}* mengonfirmasi 1 utang galon Anda telah lunas."
            )
        }
    }

    fun compressImageToDataUrl(context: Context, uri: Uri, maxSize: Int = 720, quality: Int = 55): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Gagal membaca file foto")
        val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: error("File bukan gambar yang valid")
        var width = original.width
        var height = original.height
        if (width > height) {
            if (width > maxSize) {
                height = (height * maxSize.toFloat() / width).toInt()
                width = maxSize
            }
        } else {
            if (height > maxSize) {
                width = (width * maxSize.toFloat() / height).toInt()
                height = maxSize
            }
        }
        val resized = Bitmap.createScaledBitmap(original, width.coerceAtLeast(1), height.coerceAtLeast(1), true)
        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }
}

private fun DocumentSnapshot.toInteractionMap(field: String): Map<String, InteractionRecord> {
    val raw = get(field) as? Map<*, *> ?: return emptyMap()
    return raw.mapNotNull { (k, v) ->
        val key = k as? String ?: return@mapNotNull null
        val entry = v as? Map<*, *> ?: return@mapNotNull null
        val name = entry["name"] as? String ?: ""
        val count = (entry["count"] as? Number)?.toInt() ?: 0
        key to InteractionRecord(name = name, count = count)
    }.toMap()
}

private fun DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    return UserProfile(
        uid = id,
        email = getString("email") ?: "",
        displayName = getString("displayName") ?: "",
        role = getString("role") ?: "student",
        roomId = getString("roomId"),
        turnOrder = (getLong("turnOrder") ?: 0L).toInt(),
        photoUrl = getString("photoUrl"),
        phoneNumber = getString("phoneNumber") ?: "",
        bypassQuota = (getLong("bypassQuota") ?: 3L).toInt(),
        maxBypassQuota = (getLong("maxBypassQuota") ?: 3L).toInt(),
        skipCredits = (getLong("skipCredits") ?: 0L).toInt(),
        bypassDebt = (getLong("bypassDebt") ?: 0L).toInt(),
        helpedBy = toInteractionMap("helpedBy"),
        borrowedFrom = toInteractionMap("borrowedFrom"),
        lastQuotaReset = getString("lastQuotaReset") ?: "",
        isOnline = getBoolean("isOnline") ?: false,
        status = getString("status") ?: "aktif"
    )
}

private fun DocumentSnapshot.toRoom(): Room? {
    if (!exists()) return null
    @Suppress("UNCHECKED_CAST")
    return Room(
        id = id,
        name = getString("name") ?: "",
        currentTurnIndex = (getLong("currentTurnIndex") ?: 0L).toInt(),
        memberUids = (get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        lastBypasserUid = getString("lastBypasserUid"),
        cycleCount = (getLong("cycleCount") ?: 0L).toInt(),
        waterStatus = getString("waterStatus") ?: "available",
        waterReportedBy = getString("waterReportedBy"),
        waterReportedAt = getTimestamp("waterReportedAt")
    )
}

private fun DocumentSnapshot.toPurchaseHistory(): PurchaseHistory? {
    if (!exists()) return null
    return PurchaseHistory(
        id = id,
        buyerUid = getString("buyerUid") ?: "",
        buyerName = getString("buyerName") ?: "",
        roomId = getString("roomId") ?: "",
        roomName = getString("roomName") ?: "",
        photoUrls = (get("photoUrls") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        deliveryProofUrls = (get("deliveryProofUrls") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        timestamp = getTimestamp("timestamp"),
        cost = getLong("cost") ?: 0L,
        description = getString("description") ?: "",
        isBypassTask = getBoolean("isBypassTask") ?: false,
        isDebtPayment = getBoolean("isDebtPayment") ?: false,
        paymentMethod = getString("paymentMethod") ?: "pribadi",
        gallonType = getString("gallonType") ?: "isi_ulang"
    )
}

private fun DocumentSnapshot.toDeliveryOrder(): DeliveryOrder? {
    if (!exists()) return null
    return DeliveryOrder(
        id = id,
        roomId = getString("roomId") ?: "",
        roomName = getString("roomName") ?: "",
        buyerUid = getString("buyerUid") ?: "",
        buyerName = getString("buyerName") ?: "",
        status = getString("status") ?: "pending",
        cost = getLong("cost") ?: 0L,
        description = getString("description") ?: "",
        timestamp = getTimestamp("timestamp"),
        tukangGalonUid = getString("tukangGalonUid"),
        tukangGalonName = getString("tukangGalonName"),
        photoUrls = (get("photoUrls") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        deliveryProofUrls = (get("deliveryProofUrls") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        purchaseId = getString("purchaseId")
    )
}
