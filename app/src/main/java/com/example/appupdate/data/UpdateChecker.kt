package com.example.appupdate.data

import android.content.Context
import android.net.Uri
import androidx.core.content.pm.PackageInfoCompat
import java.io.IOException
import java.io.Reader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class InstalledAppVersion(
    val versionCode: Long,
    val versionName: String,
)

class UpdateChecker(
    context: Context,
    private val manifestUrl: String = UpdateConfig.MANIFEST_URL,
) {
    private val appContext = context.applicationContext

    fun currentVersion(): InstalledAppVersion = readInstalledVersion(appContext)

    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val manifest = fetchManifest()
            val installed = readInstalledVersion(appContext)

            if (installed.versionCode >= manifest.latestVersionCode) {
                UpdateCheckResult.UpToDate
            } else {
                UpdateCheckResult.UpdateAvailable(
                    AvailableUpdate(
                        latestVersionCode = manifest.latestVersionCode,
                        latestVersionName = manifest.latestVersionName,
                        downloadUrl = manifest.downloadUrl,
                        fallbackUrl = manifest.fallbackUrl,
                        sha256 = manifest.sha256,
                        releaseNotes = manifest.releaseNotes,
                        isCritical = installed.versionCode < manifest.minSupportedVersionCode,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e)
        }
    }

    private fun fetchManifest(): RemoteUpdateManifest {
        val url = URL(manifestUrl)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "The update manifest URL must use HTTPS"
        }

        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "AppUpdateSkeleton/1.0")
        }

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("Update manifest request failed with HTTP $responseCode")
            }
            require(connection.url.protocol.equals("https", ignoreCase = true)) {
                "The update manifest redirect must stay on HTTPS"
            }

            val body = connection.inputStream
                .bufferedReader(StandardCharsets.UTF_8)
                .use { reader -> readLimited(reader) }

            return parseManifest(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(reader: Reader): String {
        val buffer = CharArray(4 * 1024)
        val output = StringBuilder()

        while (true) {
            val count = reader.read(buffer)
            if (count == -1) break
            if (output.length + count > MAX_MANIFEST_CHARS) {
                throw IOException("Update manifest is larger than $MAX_MANIFEST_CHARS characters")
            }
            output.append(buffer, 0, count)
        }
        return output.toString()
    }

    private fun parseManifest(body: String): RemoteUpdateManifest {
        val json = JSONObject(body.removePrefix("\uFEFF"))
        val latestVersionCode = json.optLong("latestVersionCode", -1L)
        require(latestVersionCode > 0) { "latestVersionCode must be a positive integer" }

        val minSupportedVersionCode = if (
            json.has("minSupportedVersionCode") && !json.isNull("minSupportedVersionCode")
        ) {
            json.getLong("minSupportedVersionCode")
        } else {
            0L
        }
        require(minSupportedVersionCode >= 0) {
            "minSupportedVersionCode must not be negative"
        }
        require(minSupportedVersionCode <= latestVersionCode) {
            "minSupportedVersionCode must not be greater than latestVersionCode"
        }

        val latestVersionName = json.stringOrNull("latestVersionName")
            ?: latestVersionCode.toString()
        val downloadUrl = requireNotNull(json.stringOrNull("downloadUrl")) {
            "downloadUrl is required"
        }
        val downloadScheme = Uri.parse(downloadUrl).scheme
        require(downloadScheme.equals("https", ignoreCase = true)) {
            "downloadUrl must use HTTPS"
        }

        val fallbackUrl = json.stringOrNull("fallbackUrl")?.also { url ->
            val scheme = Uri.parse(url).scheme
            require(scheme.equals("https", ignoreCase = true) || scheme.equals("http", ignoreCase = true)) {
                "fallbackUrl must use HTTP or HTTPS"
            }
        }

        val sha256 = json.stringOrNull("sha256")?.lowercase(java.util.Locale.ROOT)?.also { hash ->
            require(SHA_256_PATTERN.matches(hash)) {
                "sha256 must be a 64-character hex string"
            }
        }

        val releaseNotes = json.stringOrNull("releaseNotes")
            ?.take(MAX_RELEASE_NOTES_CHARS)
            .orEmpty()

        return RemoteUpdateManifest(
            latestVersionCode = latestVersionCode,
            latestVersionName = latestVersionName,
            minSupportedVersionCode = minSupportedVersionCode,
            downloadUrl = downloadUrl,
            fallbackUrl = fallbackUrl,
            sha256 = sha256,
            releaseNotes = releaseNotes,
        )
    }

    private fun JSONObject.stringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() }
    }

    private fun readInstalledVersion(context: Context): InstalledAppVersion {
        @Suppress("DEPRECATION")
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        val versionName = packageInfo.versionName
            ?.takeIf { it.isNotBlank() }
            ?: versionCode.toString()

        return InstalledAppVersion(
            versionCode = versionCode,
            versionName = versionName,
        )
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 8_000
        const val MAX_MANIFEST_CHARS = 64 * 1024
        const val MAX_RELEASE_NOTES_CHARS = 2_000
        val SHA_256_PATTERN = Regex("[a-f0-9]{64}")
    }
}
