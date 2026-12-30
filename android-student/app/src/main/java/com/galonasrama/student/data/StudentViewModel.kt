package com.galonasrama.student.data

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.galonasrama.student.BuildConfig
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class StudentViewModel(
    private val repo: StudentRepository = StudentRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(StudentUiState(firebaseReady = repo.isFirebaseInitialized))
    val state = _state.asStateFlow()

    private var removeAuthListener: (() -> Unit)? = null
    private var userReg: ListenerRegistration? = null
    private var roomReg: ListenerRegistration? = null
    private var membersReg: ListenerRegistration? = null
    private var purchasesReg: ListenerRegistration? = null
    private var deliveryReg: ListenerRegistration? = null
    private var couriersReg: ListenerRegistration? = null
    private var settingsReg: ListenerRegistration? = null
    private var boundRoomId: String? = null

    init {
        if (repo.isFirebaseInitialized) {
            settingsReg = repo.observeSettings { enabled ->
                _state.update { it.copy(waNotificationsEnabled = enabled) }
            }
            couriersReg = repo.observeOnlineCouriers { couriers ->
                _state.update { it.copy(onlineCouriers = couriers) }
            }
            removeAuthListener = repo.observeAuthState { uid ->
                if (uid == null) {
                    clearDataListeners()
                    _state.update {
                        it.copy(
                            authLoading = false,
                            dataLoading = false,
                            user = null,
                            room = null,
                            members = emptyList(),
                            history = emptyList(),
                            activeDelivery = null
                        )
                    }
                } else {
                    bindUser(uid)
                }
            }
        } else {
            _state.update {
                it.copy(
                    authLoading = false,
                    firebaseReady = false,
                    errorMessage = "File app/google-services.json belum dipasang. Tambahkan dari Firebase Console (project splitbillgalonschedule) lalu sync ulang."
                )
            }
        }
        checkForUpdate(silent = true)
    }

    private fun bindUser(uid: String) {
        userReg?.remove()
        _state.update { it.copy(dataLoading = true) }
        userReg = repo.observeUser(uid) { profile ->
            _state.update { it.copy(authLoading = false, user = profile) }
            if (profile != null) {
                viewModelScope.launch {
                    runCatching { repo.ensureMonthlyQuota(profile) }
                }
                val nextRoomId = profile.roomId
                if (nextRoomId != boundRoomId) {
                    bindRoom(nextRoomId)
                }
            }
        }
    }

    private fun bindRoom(roomId: String?) {
        roomReg?.remove()
        membersReg?.remove()
        purchasesReg?.remove()
        deliveryReg?.remove()
        boundRoomId = roomId

        if (roomId.isNullOrBlank()) {
            _state.update {
                it.copy(
                    dataLoading = false,
                    room = null,
                    members = emptyList(),
                    history = emptyList(),
                    activeDelivery = null
                )
            }
            return
        }

        roomReg = repo.observeRoom(roomId) { room ->
            _state.update { it.copy(room = room, dataLoading = false) }
        }
        membersReg = repo.observeRoomMembers(roomId) { members ->
            _state.update { it.copy(members = members) }
        }
        purchasesReg = repo.observeRoomPurchases(roomId) { list ->
            _state.update { it.copy(history = list) }
        }
        deliveryReg = repo.observeActiveDelivery(roomId) { order ->
            _state.update { it.copy(activeDelivery = order) }
        }
    }

    private fun clearDataListeners() {
        userReg?.remove(); userReg = null
        roomReg?.remove(); roomReg = null
        membersReg?.remove(); membersReg = null
        purchasesReg?.remove(); purchasesReg = null
        deliveryReg?.remove(); deliveryReg = null
        boundRoomId = null
    }

    override fun onCleared() {
        removeAuthListener?.invoke()
        clearDataListeners()
        couriersReg?.remove()
        settingsReg?.remove()
        super.onCleared()
    }

    fun clearToast() = _state.update { it.copy(toastMessage = null) }
    fun clearError() = _state.update { it.copy(errorMessage = null) }
    fun setDarkOverride(dark: Boolean?) = _state.update { it.copy(darkOverride = dark) }
    fun setDynamicColor(enabled: Boolean) = _state.update { it.copy(dynamicColor = enabled) }
    fun setGlassOpacity(opacity: Float) = _state.update { it.copy(glassOpacity = opacity.coerceIn(0f, 1f)) }
    fun openUpdatePrompt() = _state.update { it.copy(updateDismissed = false) }
    fun dismissUpdatePrompt() = _state.update { it.copy(updateDismissed = true) }

    fun checkForUpdate(silent: Boolean = false) {
        if (_state.value.checkingUpdate) return
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(checkingUpdate = true) }
            }
            try {
                val info = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                if (info != null) {
                    _state.update {
                        it.copy(
                            checkingUpdate = false,
                            availableUpdate = info,
                            updateDismissed = false,
                            downloadedApkPath = if (it.availableUpdate?.versionName == info.versionName) it.downloadedApkPath else null
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            checkingUpdate = false,
                            availableUpdate = null,
                            toastMessage = if (!silent) "Aplikasi sudah versi terbaru (v${BuildConfig.VERSION_NAME})" else it.toastMessage
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        checkingUpdate = false,
                        toastMessage = if (!silent) "Gagal memeriksa pembaruan. Periksa koneksi internet." else it.toastMessage
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val snap = _state.value
        val info = snap.availableUpdate ?: return
        if (snap.updateDownloadProgress != null) return

        val appCtx = context.applicationContext
        val existingPath = snap.downloadedApkPath
        if (existingPath != null) {
            val existingFile = File(existingPath)
            if (existingFile.exists()) {
                val started = runCatching { AppUpdater.installApk(appCtx, existingFile) }.getOrDefault(false)
                if (!started) {
                    _state.update { it.copy(toastMessage = "Aktifkan izin 'Izinkan dari sumber ini', lalu ketuk Pasang sekarang lagi.") }
                }
                return
            }
        }

        viewModelScope.launch {
            _state.update { it.copy(updateDownloadProgress = 0f, updateDismissed = true) }
            try {
                val apkFile = AppUpdater.downloadApk(appCtx, info.apkUrl) { progress ->
                    _state.update { it.copy(updateDownloadProgress = progress) }
                }
                _state.update {
                    it.copy(
                        updateDownloadProgress = null,
                        downloadedApkPath = apkFile.absolutePath
                    )
                }
                val started = runCatching { AppUpdater.installApk(appCtx, apkFile) }.getOrDefault(false)
                if (!started) {
                    _state.update {
                        it.copy(
                            updateDismissed = false,
                            toastMessage = "Aktifkan izin 'Izinkan dari sumber ini', lalu ketuk Pasang sekarang lagi."
                        )
                    }
                }
            } catch (_: Throwable) {
                _state.update {
                    it.copy(
                        updateDownloadProgress = null,
                        toastMessage = "Gagal mengunduh pembaruan. Coba lagi nanti."
                    )
                }
            }
        }
    }

    private fun runAction(successToast: String? = null, onDone: (() -> Unit)? = null, block: suspend () -> String?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, errorMessage = null) }
            try {
                val msg = block() ?: successToast
                _state.update { it.copy(busy = false, toastMessage = msg) }
                onDone?.invoke()
            } catch (e: Throwable) {
                _state.update { it.copy(busy = false, toastMessage = mapError(e)) }
            }
        }
    }

    private fun mapError(e: Throwable): String {
        val code = (e as? FirebaseAuthException)?.errorCode
        return when (code) {
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> "Email atau kata sandi salah."
            "ERROR_USER_NOT_FOUND" -> "Akun tidak ditemukan."
            "ERROR_WEAK_PASSWORD" -> "Kata sandi minimal 6 karakter."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Email sudah terdaftar."
            "ERROR_REQUIRES_RECENT_LOGIN" -> "Sesi login terlalu lama. Silakan keluar lalu masuk kembali."
            "ERROR_TOO_MANY_REQUESTS" -> "Terlalu banyak percobaan. Coba beberapa saat lagi."
            else -> e.message ?: "Terjadi kesalahan. Silakan coba lagi."
        }
    }

    fun signIn(email: String, password: String) {
        if (!repo.isFirebaseInitialized) {
            _state.update { it.copy(toastMessage = "Pasang google-services.json terlebih dahulu.") }
            return
        }
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(toastMessage = "Isi email dan kata sandi.") }
            return
        }
        runAction {
            repo.signIn(email, password)
            null
        }
    }

    fun register(name: String, email: String, phone: String, password: String, confirm: String, onDone: () -> Unit) {
        if (!repo.isFirebaseInitialized) {
            _state.update { it.copy(toastMessage = "Pasang google-services.json terlebih dahulu.") }
            return
        }
        when {
            name.isBlank() || email.isBlank() || phone.isBlank() -> {
                _state.update { it.copy(toastMessage = "Lengkapi semua data pendaftaran.") }
                return
            }
            password.length < 6 -> {
                _state.update { it.copy(toastMessage = "Kata sandi minimal 6 karakter.") }
                return
            }
            password != confirm -> {
                _state.update { it.copy(toastMessage = "Konfirmasi kata sandi tidak cocok.") }
                return
            }
        }
        runAction("Akun berhasil dibuat", onDone) {
            repo.register(name, email, phone, password)
            null
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(toastMessage = "Masukkan email akun Anda.") }
            return
        }
        runAction("Tautan reset dikirim ke email Anda") {
            repo.sendPasswordReset(email)
            null
        }
    }

    fun signOut() {
        if (repo.isFirebaseInitialized) repo.signOut()
    }

    fun toggleCuti(toCuti: Boolean) {
        val snap = _state.value
        val user = snap.currentUserData ?: return
        runAction {
            repo.toggleCutiStatus(user, snap.room, snap.members, toCuti, snap.waNotificationsEnabled)
            if (toCuti) "Status diubah ke cuti" else "Status diubah ke aktif"
        }
    }

    fun reportWaterEmpty() {
        val snap = _state.value
        val room = snap.room ?: return
        val user = snap.currentUserData ?: return
        runAction("Laporan air galon habis terkirim") {
            repo.reportWaterEmpty(room, user, snap.activeMember, snap.waNotificationsEnabled)
            null
        }
    }

    fun markWaterAvailable() {
        val room = _state.value.room ?: return
        runAction("Status air diubah ke tersedia") {
            repo.markWaterAvailable(room)
            null
        }
    }

    fun confirmDeliveryReceived() {
        val order = _state.value.activeDelivery ?: return
        val room = _state.value.room
        runAction("Galon dikonfirmasi diterima") {
            repo.confirmDeliveryReceived(order, room)
            null
        }
    }

    fun cancelDeliveryOrder() {
        val order = _state.value.activeDelivery ?: return
        runAction("Pesanan kurir dibatalkan") {
            repo.cancelDeliveryOrder(order)
            null
        }
    }

    fun confirmPurchase(
        context: Context,
        cost: Long,
        gallonType: String,
        paymentMethod: String,
        description: String,
        photoUris: List<Uri>,
        courier: UserProfile?,
        onDone: () -> Unit
    ) {
        val snap = _state.value
        val user = snap.currentUserData ?: return
        val room = snap.room ?: return
        if (photoUris.isEmpty()) {
            _state.update { it.copy(toastMessage = "Harap pilih minimal 1 bukti foto.") }
            return
        }
        runAction(onDone = onDone) {
            val encoded = withContext(Dispatchers.IO) {
                photoUris.map { repo.compressImageToDataUrl(context, it) }
            }
            repo.confirmPurchase(
                user = user,
                room = room,
                members = snap.members,
                cost = cost,
                gallonType = gallonType,
                paymentMethod = paymentMethod,
                description = description,
                photoBase64List = encoded,
                courier = courier,
                onlineCouriers = snap.onlineCouriers,
                waEnabled = snap.waNotificationsEnabled
            )
        }
    }

    fun bypassTurn(substituteUid: String, onDone: () -> Unit) {
        val snap = _state.value
        val user = snap.currentUserData ?: return
        val room = snap.room ?: return
        runAction("Bypass berhasil. Anda mencatat 1 utang galon.", onDone) {
            repo.bypassTurn(user, room, snap.members, substituteUid, snap.waNotificationsEnabled)
            null
        }
    }

    fun settleCashDebt(helpeeUid: String, helpeeName: String) {
        val snap = _state.value
        val user = snap.currentUserData ?: return
        val targetUser = snap.members.find { it.uid == helpeeUid }
        runAction("Pelunasan tunai dari $helpeeName tercatat") {
            repo.settleCashDebt(user, helpeeUid, targetUser, snap.waNotificationsEnabled)
            null
        }
    }

    fun updateProfile(name: String, phone: String) {
        val user = _state.value.currentUserData ?: return
        if (name.isBlank() || phone.isBlank()) {
            _state.update { it.copy(toastMessage = "Nama dan nomor WhatsApp wajib diisi.") }
            return
        }
        runAction("Profil berhasil diperbarui") {
            repo.updateProfile(user, name, phone)
            null
        }
    }

    fun updateProfilePhoto(context: Context, uri: Uri) {
        val user = _state.value.currentUserData ?: return
        runAction("Foto profil diperbarui") {
            val dataUrl = withContext(Dispatchers.IO) {
                repo.compressImageToDataUrl(context, uri, maxSize = 300, quality = 55)
            }
            repo.updateProfilePhoto(user, dataUrl)
            null
        }
    }

    fun changePassword(current: String, next: String, confirm: String, onDone: () -> Unit) {
        when {
            current.isBlank() -> {
                _state.update { it.copy(toastMessage = "Masukkan kata sandi saat ini.") }
                return
            }
            next.length < 6 -> {
                _state.update { it.copy(toastMessage = "Kata sandi baru minimal 6 karakter.") }
                return
            }
            next != confirm -> {
                _state.update { it.copy(toastMessage = "Konfirmasi kata sandi tidak cocok.") }
                return
            }
        }
        runAction("Kata sandi berhasil diperbarui", onDone) {
            repo.changePassword(current, next)
            null
        }
    }
}
