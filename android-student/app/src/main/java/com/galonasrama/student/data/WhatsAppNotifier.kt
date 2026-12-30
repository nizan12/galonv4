package com.galonasrama.student.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object WhatsAppNotifier {
    private const val WA_ENDPOINT = "https://galonasrama.vercel.app/api/send-wa"

    suspend fun sendWA(target: String?, message: String) {
        if (target.isNullOrBlank() || target.trim() == "-") return

        var cleaned = target.replace(Regex("\\D"), "")
        cleaned = when {
            cleaned.startsWith("0") -> "62${cleaned.drop(1)}"
            !cleaned.startsWith("62") -> "62$cleaned"
            else -> cleaned
        }
        if (cleaned.length !in 8..15) return

        val idToken = runCatching {
            FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
        }.getOrNull() ?: return

        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(WA_ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                try {
                    val payload = JSONObject()
                        .put("target", cleaned)
                        .put("message", message)
                        .toString()
                        .toByteArray(Charsets.UTF_8)
                    conn.outputStream.use { it.write(payload) }
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            }
        }
    }
}
