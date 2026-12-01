package com.xp.transfer

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xp.transfer.data.downloads.DirectPackageDownloader
import com.xp.transfer.data.files.PackageFile
import com.xp.transfer.data.files.PackageFileRepository
import com.xp.transfer.ui.components.*
import com.xp.transfer.ui.screens.*
import com.xp.transfer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActiveDialog { SCAN, MANUAL_IP, DIRECT_URL }

@Composable
fun XPTransferApp() {
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<ActiveDialog?>(null) }
    var manualIp by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf<PackageFile?>(null) }
    var downloadStatus by remember { mutableStateOf("No download started") }
    var isDownloading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                selectedFile = PackageFileRepository.inspect(context, uri)
                Toast.makeText(context, "PKG file added to your selection.", Toast.LENGTH_SHORT).show()
                tab = 2
            } catch (error: Exception) {
                Toast.makeText(context, error.message ?: "Unable to read this package file.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val browsePackages = { filePicker.launch(arrayOf("*/*")) }

    XPTransferTheme {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF101115), tonalElevation = 0.dp) {
                    val items = listOf(
                        Triple("Home", Icons.Rounded.Home, 0),
                        Triple("Transfers", Icons.Rounded.SwapHoriz, 1),
                        Triple("Files", Icons.Rounded.FolderOpen, 2),
                        Triple("Settings", Icons.Rounded.Settings, 3)
                    )
                    items.forEach { (label, icon, index) ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Red, selectedTextColor = Silver,
                                indicatorColor = Color(0xFF32171D),
                                unselectedIconColor = Muted, unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(Ink).padding(padding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item { Header() }
                when (tab) {
                    0 -> item {
                        HomeScreen(
                            onScan = { dialog = ActiveDialog.SCAN },
                            onManual = { dialog = ActiveDialog.MANUAL_IP },
                            onPhone = browsePackages,
                            onUrl = { dialog = ActiveDialog.DIRECT_URL }
                        )
                    }
                    1 -> item { TransfersScreen() }
                    2 -> item {
                        FilesScreen(
                            selectedFile = selectedFile,
                            onBrowse = browsePackages,
                            onRemove = { selectedFile = null },
                            downloadStatus = downloadStatus
                        )
                    }
                    else -> item { SettingsScreen() }
                }
            }
        }

        when (dialog) {
            ActiveDialog.SCAN -> InfoDialog(
                title = "PS4 discovery",
                message = "Automatic discovery will scan your local Wi-Fi network for a compatible Remote Package Installer service. The network engine is planned as the next phase.",
                confirm = { dialog = null }, confirmLabel = "Got it", dismiss = { dialog = null }
            )
            ActiveDialog.MANUAL_IP -> EntryDialog(
                title = "Connect using IP", label = "PS4 IP address", value = manualIp,
                onValue = { manualIp = it }, placeholder = "192.168.1.100",
                confirmLabel = "Save address",
                onConfirm = {
                    dialog = null
                    Toast.makeText(context, "Address saved for the connection phase.", Toast.LENGTH_LONG).show()
                },
                onDismiss = { dialog = null }
            )
            ActiveDialog.DIRECT_URL -> EntryDialog(
                title = "Download PKG from URL", label = "Direct PKG download link", value = directUrl,
                onValue = { directUrl = it }, placeholder = "https://example.com/game.pkg",
                confirmLabel = if (isDownloading) "Downloading…" else "Download PKG",
                onConfirm = {
                    if (!isDownloading) {
                        isDownloading = true
                        downloadStatus = "Connecting to download server…"
                        dialog = null
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    DirectPackageDownloader(context).download(directUrl) { done, total ->
                                        downloadStatus = if (total != null && total > 0L) {
                                            val percent = (done * 100 / total).coerceIn(0, 100)
                                            "Downloading PKG: " + percent + "%"
                                        } else {
                                            "Downloaded " + (done / (1024 * 1024)) + " MB"
                                        }
                                    }
                                }
                                selectedFile = result
                                downloadStatus = "Download complete: " + result.name
                                tab = 2
                                Toast.makeText(context, "PKG downloaded successfully.", Toast.LENGTH_LONG).show()
                            } catch (error: Exception) {
                                downloadStatus = "Download failed: " + (error.message ?: "Unknown error")
                                Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
                            } finally {
                                isDownloading = false
                            }
                        }
                    }
                },
                onDismiss = { dialog = null }
            )
            null -> Unit
        }
    }
}
