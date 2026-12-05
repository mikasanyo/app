package com.example.appupdate.data

data class AvailableUpdate(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val downloadUrl: String,
    val fallbackUrl: String?,
    val sha256: String?,
    val releaseNotes: String,
    val isCritical: Boolean,
)

internal data class RemoteUpdateManifest(
    val latestVersionCode: Long,
    val latestVersionName: String,
    val minSupportedVersionCode: Long,
    val downloadUrl: String,
    val fallbackUrl: String?,
    val sha256: String?,
    val releaseNotes: String,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val update: AvailableUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val cause: Throwable) : UpdateCheckResult
}
