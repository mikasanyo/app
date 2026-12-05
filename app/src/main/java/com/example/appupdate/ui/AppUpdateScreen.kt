package com.example.appupdate.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appupdate.R
import com.example.appupdate.data.AvailableUpdate
import com.example.appupdate.ui.theme.AppUpdateTheme
import com.example.appupdate.util.ApkInstaller
import com.example.appupdate.util.UrlOpener
import java.util.Locale

@Composable
fun AppUpdateScreen(updateViewModel: UpdateViewModel = viewModel()) {
    val state by updateViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val availableUpdate = state.availableUpdate

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        updateViewModel.consumeMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        HomeContent(
            state = state,
            onCheckUpdate = { updateViewModel.checkForUpdates(manual = true) },
            onShowUpdate = updateViewModel::showUpdateDialog,
            modifier = Modifier.padding(innerPadding),
        )
    }

    if (state.isUpdateDialogVisible && availableUpdate != null) {
        UpdateDialog(
            update = availableUpdate,
            currentVersionName = state.currentVersionName,
            downloadState = state.downloadState,
            onStartDownload = updateViewModel::startDownload,
            onCancelDownload = updateViewModel::cancelDownload,
            onRetryDownload = updateViewModel::startDownload,
            onDefer = updateViewModel::deferUpdate,
            onOpenFallback = {
                val fallbackUrl = availableUpdate.fallbackUrl
                if (fallbackUrl != null && UrlOpener.open(context, fallbackUrl)) {
                    updateViewModel.hideUpdateDialog()
                } else {
                    Toast.makeText(context, R.string.open_url_failed, Toast.LENGTH_SHORT).show()
                }
            },
            onInstall = {
                val apkFile = (state.downloadState as? DownloadUiState.Downloaded)?.apkFile
                if (apkFile != null) {
                    when (val result = ApkInstaller.install(context, apkFile)) {
                        ApkInstaller.Result.Started -> Unit

                        ApkInstaller.Result.NeedInstallPermission -> {
                            val opened = ApkInstaller.openInstallPermissionSettings(context)
                            Toast.makeText(
                                context,
                                if (opened) {
                                    R.string.install_permission_hint
                                } else {
                                    R.string.install_permission_settings_failed
                                },
                                Toast.LENGTH_LONG,
                            ).show()
                        }

                        ApkInstaller.Result.NoInstaller -> {
                            Toast.makeText(
                                context,
                                R.string.no_apk_installer,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }

                        is ApkInstaller.Result.Failed -> {
                            Toast.makeText(
                                context,
                                R.string.install_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun HomeContent(
    state: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onShowUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.home_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            ) {
                Text(
                    text = stringResource(
                        R.string.current_version,
                        state.currentVersionName,
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { if (!state.isChecking) onCheckUpdate() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(stringResource(R.string.checking))
                } else {
                    Text(stringResource(R.string.check_update))
                }
            }

            val update = state.availableUpdate
            if (update != null) {
                Spacer(Modifier.height(20.dp))
                UpdateAvailableCard(update = update, onClick = onShowUpdate)
            }
        }
    }
}

@Composable
private fun UpdateAvailableCard(
    update: AvailableUpdate,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (update.isCritical) {
                            R.string.update_required_title
                        } else {
                            R.string.update_found_title
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.update_available_card,
                        update.latestVersionName,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            Text(
                text = stringResource(R.string.view_update),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun UpdateDialog(
    update: AvailableUpdate,
    currentVersionName: String,
    downloadState: DownloadUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onDefer: () -> Unit,
    onOpenFallback: () -> Unit,
    onInstall: () -> Unit,
) {
    val isDownloading = downloadState is DownloadUiState.Downloading

    val title: String = when (downloadState) {
        DownloadUiState.Idle -> stringResource(
            if (update.isCritical) R.string.update_required_title else R.string.update_found_title,
        )

        is DownloadUiState.Downloading -> stringResource(R.string.downloading_title)
        is DownloadUiState.Downloaded -> stringResource(R.string.download_ready_title)
        is DownloadUiState.Failed -> stringResource(R.string.download_failed_title)
    }

    val confirmLabel: Int = when (downloadState) {
        DownloadUiState.Idle -> R.string.download_update_now
        is DownloadUiState.Downloading -> R.string.cancel_download
        is DownloadUiState.Downloaded -> R.string.install_update
        is DownloadUiState.Failed -> R.string.retry
    }

    val onConfirm: () -> Unit = when (downloadState) {
        DownloadUiState.Idle -> onStartDownload
        is DownloadUiState.Downloading -> onCancelDownload
        is DownloadUiState.Downloaded -> onInstall
        is DownloadUiState.Failed -> onRetryDownload
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDefer() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (downloadState) {
                    DownloadUiState.Idle -> {
                        UpdateAvailableContent(
                            update = update,
                            currentVersionName = currentVersionName,
                            onOpenFallback = onOpenFallback,
                        )
                    }

                    is DownloadUiState.Downloading -> {
                        DownloadProgressContent(downloadState)
                    }

                    is DownloadUiState.Downloaded -> {
                        Text(
                            text = stringResource(
                                R.string.download_complete_message,
                                update.latestVersionName,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    is DownloadUiState.Failed -> {
                        DownloadFailedContent(
                            update = update,
                            onOpenFallback = onOpenFallback,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(confirmLabel))
            }
        },
        dismissButton = if (isDownloading) {
            null
        } else {
            {
                TextButton(onClick = onDefer) {
                    Text(stringResource(R.string.later))
                }
            }
        },
    )
}

@Composable
private fun UpdateAvailableContent(
    update: AvailableUpdate,
    currentVersionName: String,
    onOpenFallback: () -> Unit,
) {
    val message = if (update.isCritical) {
        stringResource(
            R.string.update_required_message,
            currentVersionName,
            update.latestVersionName,
        )
    } else {
        stringResource(R.string.update_found_message, update.latestVersionName)
    }

    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
    )

    if (update.releaseNotes.isNotBlank()) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.release_notes),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = update.releaseNotes,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (update.fallbackUrl != null) {
        Spacer(Modifier.height(16.dp))
        FallbackDownloadLink(onOpenFallback)
    }
}

@Composable
private fun DownloadProgressContent(downloadState: DownloadUiState.Downloading) {
    Text(
        text = stringResource(R.string.downloading_message),
        style = MaterialTheme.typography.bodyMedium,
    )

    Spacer(Modifier.height(16.dp))

    val progress = downloadState.progress
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.download_progress,
                (progress * 100).toInt(),
                formatBytes(downloadState.downloadedBytes),
                formatBytes(downloadState.totalBytes ?: 0L),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.download_progress_unknown,
                formatBytes(downloadState.downloadedBytes),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DownloadFailedContent(
    update: AvailableUpdate,
    onOpenFallback: () -> Unit,
) {
    Text(
        text = stringResource(R.string.download_failed_message),
        style = MaterialTheme.typography.bodyMedium,
    )

    if (update.fallbackUrl != null) {
        Spacer(Modifier.height(16.dp))
        FallbackDownloadLink(onOpenFallback)
    }
}

@Composable
private fun FallbackDownloadLink(onClick: () -> Unit) {
    Text(
        text = stringResource(R.string.browser_download_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(onClick = onClick) {
        Text(stringResource(R.string.browser_download))
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"

    val kilobytes = bytes / 1024.0
    if (kilobytes < 1024.0) {
        return String.format(Locale.getDefault(), "%.1f KB", kilobytes)
    }

    return String.format(Locale.getDefault(), "%.1f MB", kilobytes / 1024.0)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun UpdateScreenPreview() {
    AppUpdateTheme {
        HomeContent(
            state = UpdateUiState(
                currentVersionName = "1.0.0",
                availableUpdate = AvailableUpdate(
                    latestVersionCode = 2,
                    latestVersionName = "1.1.0",
                    downloadUrl = "https://example.com/download",
                    fallbackUrl = "https://www.lanzou.com/",
                    sha256 = null,
                    releaseNotes = "修复若干问题\n优化启动速度",
                    isCritical = false,
                ),
            ),
            onCheckUpdate = {},
            onShowUpdate = {},
        )
    }
}
