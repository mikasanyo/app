package com.example.appupdate.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appupdate.R
import com.example.appupdate.data.AvailableUpdate
import com.example.appupdate.data.UpdateCheckResult
import com.example.appupdate.data.UpdateChecker
import com.example.appupdate.data.UpdateDownloader
import com.example.appupdate.data.UpdatePreferences
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DownloadUiState {
    data object Idle : DownloadUiState

    data class Downloading(
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : DownloadUiState {
        val progress: Float?
            get() = totalBytes
                ?.takeIf { it > 0L }
                ?.let { (downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
    }

    data class Downloaded(val apkFile: File) : DownloadUiState
    data class Failed(val reason: String) : DownloadUiState
}

data class UpdateUiState(
    val currentVersionName: String,
    val isChecking: Boolean = false,
    val availableUpdate: AvailableUpdate? = null,
    val isUpdateDialogVisible: Boolean = false,
    val downloadState: DownloadUiState = DownloadUiState.Idle,
    val message: String? = null,
)

class UpdateViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val checker = UpdateChecker(application)
    private val downloader = UpdateDownloader(application)
    private val preferences = UpdatePreferences(application)

    private val currentVersionName = runCatching {
        checker.currentVersion().versionName
    }.getOrDefault("?")

    private val _uiState = MutableStateFlow(
        UpdateUiState(currentVersionName = currentVersionName),
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    init {
        checkForUpdates()
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return

        checkJob = viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true, message = null) }

            when (val result = checker.check()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    val shouldShowDialog = manual ||
                        result.update.latestVersionCode > preferences.skippedVersionCode

                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = result.update,
                            isUpdateDialogVisible = shouldShowDialog,
                        )
                    }
                }

                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            availableUpdate = null,
                            isUpdateDialogVisible = false,
                            downloadState = DownloadUiState.Idle,
                            message = if (manual) {
                                app.getString(R.string.already_latest)
                            } else {
                                null
                            },
                        )
                    }
                }

                is UpdateCheckResult.Failed -> {
                    Log.w(TAG, "Update check failed", result.cause)
                    _uiState.update {
                        it.copy(
                            isChecking = false,
                            message = if (manual) {
                                app.getString(R.string.check_failed)
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }

    fun showUpdateDialog() {
        if (_uiState.value.availableUpdate == null) return
        _uiState.update { it.copy(isUpdateDialogVisible = true) }
    }

    fun startDownload() {
        val update = _uiState.value.availableUpdate ?: return
        if (downloadJob?.isActive == true) return

        _uiState.update {
            it.copy(
                isUpdateDialogVisible = true,
                downloadState = DownloadUiState.Downloading(
                    downloadedBytes = 0L,
                    totalBytes = null,
                ),
            )
        }

        downloadJob = viewModelScope.launch {
            try {
                val apkFile = downloader.download(
                    versionCode = update.latestVersionCode,
                    url = update.downloadUrl,
                    expectedSha256 = update.sha256,
                ) { downloadedBytes, totalBytes ->
                    _uiState.update { state ->
                        if (state.downloadState is DownloadUiState.Downloading) {
                            state.copy(
                                downloadState = DownloadUiState.Downloading(
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = totalBytes,
                                ),
                            )
                        } else {
                            state
                        }
                    }
                }

                _uiState.update {
                    it.copy(downloadState = DownloadUiState.Downloaded(apkFile))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "APK download failed", e)
                _uiState.update {
                    it.copy(
                        downloadState = DownloadUiState.Failed(
                            reason = e.message ?: "unknown download error",
                        ),
                    )
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update { it.copy(downloadState = DownloadUiState.Idle) }
    }

    /**
     * Remembers the skipped version so automatic startup checks stay quiet until
     * a newer version code appears. Manual checks still open the dialog.
     */
    fun deferUpdate() {
        val update = _uiState.value.availableUpdate

        if (update != null) {
            preferences.skippedVersionCode = update.latestVersionCode
        }

        downloadJob?.cancel()
        downloadJob = null

        _uiState.update {
            it.copy(
                isUpdateDialogVisible = false,
                downloadState = DownloadUiState.Idle,
                message = update?.let { available ->
                    app.getString(R.string.update_deferred, available.latestVersionName)
                },
            )
        }
    }

    fun hideUpdateDialog() {
        downloadJob?.cancel()
        downloadJob = null
        _uiState.update {
            it.copy(
                isUpdateDialogVisible = false,
                downloadState = DownloadUiState.Idle,
            )
        }
    }

    fun consumeMessage() {
        _uiState.update { if (it.message == null) it else it.copy(message = null) }
    }

    private companion object {
        const val TAG = "UpdateViewModel"
    }
}
