package com.galonasrama.student.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.galonasrama.student.BuildConfig
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.glass.GlassButton
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.LiquidSheet
import com.galonasrama.student.glass.MenuAnchor
import com.galonasrama.student.glass.glassBackdrop
import com.galonasrama.student.glass.menuAnchor
import com.galonasrama.student.glass.rememberGlassBackdrop
import kotlin.math.roundToInt

@Composable
fun ProfilePlace(
    state: StudentUiState,
    onUpdateProfile: (name: String, phone: String) -> Unit,
    onUpdatePhoto: (Uri) -> Unit,
    onChangePassword: (current: String, next: String, confirm: String, onDone: () -> Unit) -> Unit,
    onToggleDark: (Boolean?) -> Unit,
    onToggleDynamic: (Boolean) -> Unit,
    onGlassOpacityChange: (Float) -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenUpdatePrompt: () -> Unit,
    onSignOut: () -> Unit
) {
    val user = state.currentUserData ?: return
    var displayName by rememberSaveable(user.uid) { mutableStateOf(user.displayName) }
    var phoneNumber by rememberSaveable(user.uid) { mutableStateOf(user.phoneNumber) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswordSheet by remember { mutableStateOf(false) }
    var sheetProgress by remember { mutableFloatStateOf(0f) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val signOutAnchor = remember { MenuAnchor() }
    val pageBackdrop = rememberGlassBackdrop()
    val needSheetBackdrop = showPasswordSheet || sheetProgress > 0f
    val pickPhoto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null && !state.busy) onUpdatePhoto(uri)
    }

    LaunchedEffect(user.displayName, user.phoneNumber) {
        displayName = user.displayName
        phoneNumber = user.phoneNumber
    }

    val hasProfileChanges = displayName.trim() != user.displayName || phoneNumber.trim() != user.phoneNumber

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
                bottom = if (hasProfileChanges) {
                    { backdrop ->
                        GlassButton(
                            backdrop = backdrop,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            onClick = { if (!state.busy) onUpdateProfile(displayName, phoneNumber) }
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null)
                            Text(if (state.busy) "Menyimpan..." else "Simpan profil")
                        }
                    }
                } else null
            ) {
                item { Text("Profil", style = MaterialTheme.typography.headlineMedium) }

                item {
                    SoftCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !state.busy, role = Role.Button) {
                                        pickPhoto.launch("image/*")
                                    }
                            ) {
                                UserAvatar(
                                    name = user.displayName,
                                    photoUrl = user.photoUrl,
                                    size = 64.dp,
                                    online = false
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.CameraAlt,
                                        contentDescription = "Ganti foto profil",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    state.room?.name?.let { "Kamar $it · Penghuni" } ?: "Belum ditempatkan di kamar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    if (state.busy) "Mengunggah foto..." else "Ketuk foto untuk mengganti",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { SectionHeader("Informasi akun") }
                item {
                    GroupedList {
                        FormField("Nama", displayName, { displayName = it }, first = true, last = false, placeholder = "Nama lengkap")
                        FormField("WhatsApp", phoneNumber, { phoneNumber = it }, first = false, last = true, placeholder = "08123456789")
                    }
                }

                item { SectionHeader("Keamanan") }
                item {
                    GroupedList {
                        ListRow(
                            title = "Ganti kata sandi",
                            subtitle = "Verifikasi sandi lama untuk memperbarui keamanan akun",
                            first = true,
                            last = true,
                            leading = { IconTile(Icons.Rounded.Lock, MaterialTheme.colorScheme.primary) },
                            onClick = { showPasswordSheet = true }
                        )
                    }
                }

                item { SectionHeader("Tampilan") }
                item {
                    GroupedList {
                        ListRow(
                            title = "Mode gelap",
                            subtitle = when (state.darkOverride) {
                                null -> "Mengikuti sistem"
                                true -> "Aktif"
                                false -> "Nonaktif"
                            },
                            first = true,
                            last = false,
                            trailing = {
                                GlassSwitch(
                                    checked = state.darkOverride == true,
                                    onCheckedChange = { onToggleDark(if (it) true else false) },
                                    label = "Mode gelap"
                                )
                            }
                        )
                        ListRow(
                            title = "Warna dinamis (Material You)",
                            subtitle = "Sesuaikan aksen dengan wallpaper perangkat",
                            first = false,
                            last = true,
                            trailing = {
                                GlassSwitch(
                                    checked = state.dynamicColor,
                                    onCheckedChange = onToggleDynamic,
                                    label = "Warna dinamis"
                                )
                            }
                        )
                    }
                }

                item {
                    val glassLabel = when {
                        state.glassOpacity <= 0.05f -> "Clear"
                        state.glassOpacity >= 0.95f -> "Tinted"
                        else -> "${(state.glassOpacity * 100).roundToInt()}%"
                    }
                    SoftCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Glass", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    glassLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            GlassSlider(
                                value = state.glassOpacity,
                                onValueChange = onGlassOpacityChange,
                                label = "Glass Clear ke Tinted"
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Tinted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { SectionHeader("Aplikasi") }
                item {
                    GroupedList {
                        ListRow(
                            title = if (state.availableUpdate != null) {
                                "Pembaruan tersedia (v${state.availableUpdate.versionName})"
                            } else {
                                "Pembaruan aplikasi"
                            },
                            subtitle = when {
                                state.updateDownloadProgress != null -> "Mengunduh pembaruan..."
                                state.checkingUpdate -> "Memeriksa pembaruan..."
                                else -> "Versi v${BuildConfig.VERSION_NAME} · Ketuk untuk cek pembaruan"
                            },
                            first = true,
                            last = true,
                            leading = { IconTile(Icons.Rounded.SystemUpdate, MaterialTheme.colorScheme.primary) },
                            onClick = {
                                if (state.availableUpdate != null) onOpenUpdatePrompt() else onCheckUpdate()
                            }
                        )
                    }
                }

                item {
                    SoftButton(
                        onClick = { confirmSignOut = true },
                        style = SoftButtonStyle.Outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(signOutAnchor)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Text("Keluar dari akun")
                    }
                }
            }
        }

        // Sheet kaca untuk ganti kata sandi
        LiquidSheet(
            visible = showPasswordSheet,
            onDismiss = { showPasswordSheet = false },
            backdrop = pageBackdrop,
            title = "Ganti kata sandi",
            onProgress = { sheetProgress = it }
        ) {
            GroupedList {
                FormField("Lama", currentPassword, { currentPassword = it }, first = true, last = false, placeholder = "Sandi saat ini", secure = true)
                FormField("Baru", newPassword, { newPassword = it }, first = false, last = false, placeholder = "Min. 6 karakter", secure = true)
                FormField("Ulangi", confirmPassword, { confirmPassword = it }, first = false, last = true, placeholder = "Ulangi sandi baru", secure = true)
            }
            Spacer(Modifier.height(14.dp))
            SoftButton(
                onClick = {
                    onChangePassword(currentPassword, newPassword, confirmPassword) {
                        currentPassword = ""
                        newPassword = ""
                        confirmPassword = ""
                        showPasswordSheet = false
                    }
                },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.busy) "Memperbarui..." else "Perbarui kata sandi")
            }
        }
    }

    LiquidAlert(
        visible = confirmSignOut,
        title = "Keluar dari akun?",
        message = "Anda perlu masuk kembali untuk melihat jadwal giliran kamar.",
        confirm = "Keluar",
        cancel = "Batal",
        destructive = true,
        onConfirm = {
            confirmSignOut = false
            onSignOut()
        },
        onDismiss = { confirmSignOut = false },
        anchor = signOutAnchor
    )
}
