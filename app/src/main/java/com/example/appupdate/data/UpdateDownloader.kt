package com.example.appupdate.data

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class UpdateDownloader(context: Context) {
    private val appContext = context.applicationContext

    suspend fun download(
        versionCode: Long,
        url: String,
        expectedSha256: String?,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val parsedUrl = URL(url)
        require(parsedUrl.protocol.equals("https", ignoreCase = true)) {
            "APK download URL must use HTTPS"
        }

        val directory = File(appContext.cacheDir, UPDATE_DIRECTORY).apply {
            if (!exists() && !mkdirs()) {
                throw IOException("Cannot create update cache directory")
            }
            listFiles()?.forEach { it.delete() }
        }

        val target = File(directory, "app-update-$versionCode.apk")
        val partial = File(directory, "${target.name}.part")
        partial.delete()

        val connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "AppUpdateSkeleton/1.0")
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("APK download failed with HTTP $responseCode")
            }
            require(connection.url.protocol.equals("https", ignoreCase = true)) {
                "APK download redirect must stay on HTTPS"
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L }
            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            var lastReportAt = 0L

            connection.inputStream.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count == -1) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        downloadedBytes += count

                        val now = System.currentTimeMillis()
                        if (now - lastReportAt >= PROGRESS_INTERVAL_MS) {
                            onProgress(downloadedBytes, totalBytes)
                            lastReportAt = now
                        }
                    }
                }
            }

            coroutineContext.ensureActive()
            if (totalBytes != null && downloadedBytes != totalBytes) {
                throw IOException("APK download was incomplete")
            }

            val actualSha256 = digest.digest().toHexString()
            if (expectedSha256 != null && !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                throw IOException("APK checksum mismatch")
            }

            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }

            onProgress(downloadedBytes, totalBytes ?: downloadedBytes)
            target
        } catch (e: Exception) {
            partial.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    private fun ByteArray.toHexString(): String {
        val result = StringBuilder(size * 2)
        for (byte in this) {
            val value = byte.toInt() and 0xFF
            result.append(HEX_CHARS[value ushr 4])
            result.append(HEX_CHARS[value and 0x0F])
        }
        return result.toString()
    }

    private companion object {
        const val UPDATE_DIRECTORY = "updates"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 25_000
        const val PROGRESS_INTERVAL_MS = 100L
        const val HEX_CHARS = "0123456789abcdef"
    }
}
