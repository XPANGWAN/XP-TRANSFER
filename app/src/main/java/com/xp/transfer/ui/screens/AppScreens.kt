package com.xp.transfer.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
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
    onRemove: () -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
    downloadStatus: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PageTitle("Your files", "Choose a package stored on your Android device.")
        ActionCard(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            icon = Icons.Rounded.FolderOpen,
            title = "Browse phone storage",
            subtitle = selectedFile?.name ?: "Select a PKG file to prepare it",
            accent = Red,
            onClick = onBrowse
        )
        if (selectedFile != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedFile.name, color = Silver, style = MaterialTheme.typography.titleMedium)
                    Text(selectedFile.sizeLabel, color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Text("Selected and ready for the transfer engine", color = Red, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onRemove) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Remove selection")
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
