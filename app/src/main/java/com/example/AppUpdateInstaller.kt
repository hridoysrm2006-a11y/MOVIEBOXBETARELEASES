package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

object AppUpdateInstaller {
    suspend fun downloadAndVerify(context: Context, url: String, expectedSha256: String, expectedSizeBytes: Long, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        require(url.startsWith("https://", true)) { "Update URL must use HTTPS." }
        val expected = expectedSha256.trim().removePrefix("sha256:").replace(":", "").lowercase()
        require(expected.matches(Regex("[0-9a-f]{64}"))) { "Admin release SHA-256 checksum is missing or invalid." }
        val dir = File(context.cacheDir, "app-update").apply { mkdirs() }
        val apk = File(dir, "moviebox-update.apk")
        if (apk.isFile && sha256(apk) == expected) { onProgress(100); return@withContext apk }
        val request = Request.Builder().url(url).get().build()
        OkHttpClient.Builder().build().newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Download failed: HTTP ${response.code}" }
            val body = response.body ?: error("Update server returned an empty file.")
            val total = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes
            val temp = File(dir, "moviebox-update.part")
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            body.byteStream().use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        downloaded += count
                        if (total > 0L) onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 99))
                    }
                }
            }
            if (expectedSizeBytes > 0L && downloaded != expectedSizeBytes) { temp.delete(); error("Downloaded file size does not match the admin release record.") }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, true)) { temp.delete(); error("SHA-256 verification failed. The APK was not installed.") }
            apk.delete()
            check(temp.renameTo(apk)) { "Could not prepare the downloaded APK." }
            onProgress(100)
        }
        apk
    }

    fun install(context: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        return true
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
