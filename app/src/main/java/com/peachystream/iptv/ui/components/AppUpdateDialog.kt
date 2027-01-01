package com.peachystream.iptv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.peachystream.iptv.BuildConfig
import com.peachystream.iptv.data.update.AppUpdateInfo
import com.peachystream.iptv.data.update.AppUpdateState
import com.peachystream.iptv.ui.theme.PeachyColors
import com.peachystream.iptv.ui.theme.tvFocusHighlight

@Composable
fun AppUpdateDialog(
    updateState: AppUpdateState,
    onDownloadUpdate: (AppUpdateInfo) -> Unit,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = when (updateState) {
        is AppUpdateState.UpdateAvailable -> updateState.info
        is AppUpdateState.Downloading -> updateState.info
        is AppUpdateState.ReadyToInstall -> updateState.info
        else -> return
    }

    val isDownloading = updateState is AppUpdateState.Downloading
    val isReady = updateState is AppUpdateState.ReadyToInstall

    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PeachyColors.SurfaceDark,
            border = BorderStroke(1.dp, PeachyColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PeachyLogo(size = 48.dp, animated = true, showBadgeBackground = true)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update Available",
                            style = MaterialTheme.typography.titleLarge,
                            color = PeachyColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} → ${info.tagName}" +
                                if (info.apkSizeBytes > 0L) " • ${formatBytesMb(info.apkSizeBytes)}" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = PeachyColors.PeachPrimary
                        )
                    }
                }

                HorizontalDivider(color = PeachyColors.BorderSubtle)

                if (info.releaseNotes.isNotBlank()) {
                    Text(
                        text = info.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    Text(
                        text = "${info.releaseTitle} is ready to download and install from GitHub Releases.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PeachyColors.TextSecondary
                    )
                }

                if (updateState is AppUpdateState.Downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (updateState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { updateState.progress },
                                color = PeachyColors.PeachPrimary,
                                trackColor = PeachyColors.SurfaceHighlight,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            val pct = (updateState.progress * 100).toInt()
                            Text(
                                text = "Downloading APK... ${formatBytesMb(updateState.downloadedBytes)} / ${formatBytesMb(updateState.totalBytes)} ($pct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachSoft
                            )
                        } else {
                            LinearProgressIndicator(
                                color = PeachyColors.PeachPrimary,
                                trackColor = PeachyColors.SurfaceHighlight,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Text(
                                text = "Downloading APK... ${formatBytesMb(updateState.downloadedBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = PeachyColors.PeachSoft
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp))
                    ) {
                        Text("Later")
                    }

                    Button(
                        onClick = {
                            if (isReady) onInstallUpdate() else onDownloadUpdate(info)
                        },
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PeachyColors.PeachPrimary,
                            contentColor = PeachyColors.OnPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusHighlight(RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isDownloading -> "Downloading..."
                                isReady -> "Install Update"
                                else -> "Download & Install"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

internal fun formatBytesMb(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return "%.1f MB".format(mb)
}
