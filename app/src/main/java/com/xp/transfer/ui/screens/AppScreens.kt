package com.xp.transfer.ui.screens

import android.widget.ImageView
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.layout.ContentScale
import com.xp.transfer.data.files.PackageFile
import com.xp.transfer.ui.components.*
import com.xp.transfer.ui.theme.*

@Composable
fun HomeScreen(onScan: () -> Unit, onManual: () -> Unit, onPhone: () -> Unit, onUrl: () -> Unit, consoleStatus: String, consoleAddress: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        HeroTitle()
        ConsoleCard(onScan = onScan, onManual = onManual, consoleStatus = consoleStatus, consoleAddress = consoleAddress)
        QuickActions(onPhone = onPhone, onUrl = onUrl)
        TransferOverview()
        TipCard()
    }
}

@Composable
fun TransfersScreen(
    taskId: Long?,
    progressStatus: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Transfers", "Track every package sent to your console.")
        if (taskId == null) {
            EmptyState(Icons.Rounded.SwapHoriz, "Nothing is moving yet", "Your active and completed transfers will appear here.")
        } else {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("REMOTE PACKAGE INSTALLER", color = Red, style = MaterialTheme.typography.labelSmall)
                    Text("PS4 task #$taskId", color = Silver, style = MaterialTheme.typography.titleMedium)
                    Text(progressStatus, color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onRefresh, enabled = !isRefreshing, colors = ButtonDefaults.buttonColors(containerColor = Red)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRefreshing) "Refreshing…" else "Refresh PS4 progress")
                    }
                }
            }
        }
    }
}

@Composable
fun FilesScreen(
    selectedFile: PackageFile?,
    onBrowse: () -> Unit,
    onPickCover: () -> Unit,
    onRemove: () -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
    downloadStatus: String,
    coverStatus: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Your files", "Your PKG library with game artwork.")
        ActionCard(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            icon = Icons.Rounded.FolderOpen,
            title = "Browse phone storage",
            subtitle = selectedFile?.name ?: "Select a PKG file to prepare it",
            accent = Red,
            onClick = onBrowse
        )
        if (selectedFile != null) {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (selectedFile.coverUri != null) {
                        AndroidView(
                            modifier = Modifier.width(104.dp).height(142.dp),
                            factory = { context -> ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                            update = { view -> view.setImageURI(selectedFile.coverUri) }
                        )
                    } else {
                        Surface(
                            modifier = Modifier.width(104.dp).height(142.dp),
                            color = Raised,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.Center) {
                                Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = Red, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (selectedFile.titleId != null) "SEARCHING GAME ART" else "GAME COVER",
                                    color = Muted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(selectedFile.displayTitle, color = Silver, style = MaterialTheme.typography.titleMedium)
                        selectedFile.titleId?.let { Text(it, color = Red, style = MaterialTheme.typography.labelMedium) }
                        Text(selectedFile.sizeLabel, color = Muted, style = MaterialTheme.typography.bodyMedium)
                        Text("Ready for transfer", color = Red, style = MaterialTheme.typography.bodySmall)
                        Text(coverStatus, color = Muted, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = onPickCover, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                            Icon(Icons.Rounded.Image, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text(if (selectedFile.coverUri == null) "Add cover" else "Change cover")
                        }
                        TextButton(onClick = onRemove, contentPadding = PaddingValues(0.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text("Remove file")
                        }
                    }
                }
            }
        }
        Button(onClick = onSend, enabled = canSend && selectedFile != null, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Red)) {
            Icon(Icons.Rounded.Send, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Send to PS4")
        }
        Text(downloadStatus, color = Muted, style = MaterialTheme.typography.bodySmall)
        TipCard()
    }
}

@Composable
fun SettingsScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Settings", "Tune your XP-TRANSFER experience.")
        SettingsCard()
        AboutCard()
    }
}
