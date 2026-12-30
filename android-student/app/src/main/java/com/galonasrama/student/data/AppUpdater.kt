package com.galonasrama.student.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val htmlUrl: String
)

object AppUpdater {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/nizan12/galonv4/releases/latest"
    private const val USER_AGENT = "GalonAsrama-Android"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    suspend fun checkForUpdate(currentVersionName: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val bodyText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(bodyText)

            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) return@withContext null

            val remoteVersion = tagName
                .removePrefix("android-")
                .removePrefix("Android-")
                .removePrefix("v")
                .removePrefix("V")
                .trim()
            if (!isNewerVersion(remoteVersion, currentVersionName)) return@withContext null

            val assets = json.optJSONArray("assets") ?: return@withContext null
            var chosenUrl: String? = null
            var fallbackUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").lowercase()
                val downloadUrl = asset.optString("browser_download_url").trim()
                if (name.endsWith(".apk") && downloadUrl.isNotBlank()) {
                    if (name.contains("release")) {
                        chosenUrl = downloadUrl
                        break
                    } else if (fallbackUrl == null) {
                        fallbackUrl = downloadUrl
                    }
                }
            }
            val apkUrl = chosenUrl ?: fallbackUrl ?: return@withContext null

            val rawNotes = json.optString("body").trim()
            val notes = when {
                rawNotes.isBlank() -> "Perbaikan performa dan stabilitas aplikasi."
                rawNotes.length > 400 -> rawNotes.take(397).trimEnd() + "..."
                else -> rawNotes
            }
            val htmlUrl = json.optString("html_url").trim()

            UpdateInfo(
                versionName = remoteVersion,
                tagName = tagName,
                releaseNotes = notes,
                apkUrl = apkUrl,
                htmlUrl = htmlUrl
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".apk")) file.delete()
        }
        val targetFile = File(updatesDir, "galonasrama-update.apk")

        var currentUrl = apkUrl
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 30_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/octet-stream")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || redirects >= 5) {
                    error("Terlalu banyak pengalihan saat mengunduh pembaruan.")
                }
                currentUrl = location
                redirects++
                continue
            }
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                error("Gagal mengunduh pembaruan (HTTP $code).")
            }
            break
        }

        try {
            val total = conn.contentLengthLong
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)
            var lastReported = -1f
            conn.inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val progress = if (total > 0L) {
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            -1f
                        }
                        if (progress < 0f && lastReported >= 0f) {
                            lastReported = -1f
                            onProgress(-1f)
                        } else if (progress >= 0f && (progress - lastReported >= 0.01f || progress >= 1f)) {
                            lastReported = progress
                            onProgress(progress)
                        }
                    }
                }
            }
            onProgress(1f)
            targetFile
        } finally {
            conn.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = parseVersionParts(remote)
        val cParts = parseVersionParts(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> =
        version.split(".").map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
}
