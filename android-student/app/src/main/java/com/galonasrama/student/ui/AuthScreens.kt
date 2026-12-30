package com.galonasrama.student.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.galonasrama.student.data.StudentUiState
import com.galonasrama.student.glass.GlassButton
import com.galonasrama.student.glass.GlassIconButton
import com.galonasrama.student.glass.LiquidAlert
import com.galonasrama.student.glass.MenuAnchor
import com.galonasrama.student.glass.menuAnchor

@Composable
fun LoginScreen(
    state: StudentUiState,
    onSignIn: (String, String) -> Unit,
    onResetPassword: (String) -> Unit,
    onOpenRegister: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showReset by remember { mutableStateOf(false) }
    val resetAnchor = remember { MenuAnchor() }

    GlassScreen(
        overlays = true,
        bottom = { backdrop ->
            GlassButton(
                backdrop = backdrop,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { if (!state.busy) onSignIn(email, password) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                Text(if (state.busy) "Memproses..." else "Masuk")
            }
        }
    ) {
        item {
            Spacer(Modifier.height(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(Icons.Rounded.WaterDrop, MaterialTheme.colorScheme.primary)
                Text("Masuk ke GalonAsrama", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Pantau giliran galon kamar, konfirmasi pembelian, dan lacak pengantaran.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.firebaseReady && state.errorMessage != null) {
            item {
                SoftCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        item {
            GroupedList {
                FormField(
                    label = "Email",
                    value = email,
                    onValueChange = { email = it },
                    first = true,
                    last = false,
                    placeholder = "nama@email.com"
                )
                FormField(
                    label = "Sandi",
                    value = password,
                    onValueChange = { password = it },
                    first = false,
                    last = true,
                    placeholder = "Kata sandi",
                    secure = true
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton(
                    onClick = { showReset = true },
                    style = SoftButtonStyle.Neutral,
                    enabled = email.isNotBlank() && !state.busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(resetAnchor)
                ) {
                    Text("Lupa kata sandi")
                }

                SoftButton(
                    onClick = onOpenRegister,
                    style = SoftButtonStyle.Outline,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Daftar akun penghuni")
                }
            }
        }
    }

    LiquidAlert(
        visible = showReset,
        title = "Reset kata sandi?",
        message = "Tautan atur ulang kata sandi akan dikirim ke ${email.trim()}.",
        confirm = "Kirim tautan",
        cancel = "Batal",
        onConfirm = {
            showReset = false
            onResetPassword(email)
        },
        onDismiss = { showReset = false },
        anchor = resetAnchor
    )
}

@Composable
fun RegisterScreen(
    state: StudentUiState,
    onRegister: (name: String, email: String, phone: String, password: String, confirm: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    GlassScreen(
        overlays = true,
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
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = { if (!state.busy) onRegister(name, email, phone, password, confirm) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Text(if (state.busy) "Membuat akun..." else "Buat akun")
            }
        }
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Daftar akun penghuni", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Setelah terdaftar, admin akan menempatkan Anda ke kamar asrama.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            GroupedList {
                FormField("Nama", name, { name = it }, first = true, last = false, placeholder = "Nama lengkap")
                FormField("Email", email, { email = it }, first = false, last = false, placeholder = "nama@email.com")
                FormField("WhatsApp", phone, { phone = it }, first = false, last = false, placeholder = "08123456789")
                FormField("Sandi", password, { password = it }, first = false, last = false, placeholder = "Min. 6 karakter", secure = true)
                FormField("Ulangi", confirm, { confirm = it }, first = false, last = true, placeholder = "Ulangi sandi", secure = true)
            }
        }
    }
}
