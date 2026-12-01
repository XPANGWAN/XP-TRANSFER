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
import com.xp.transfer.data.files.GameCoverRepository
import com.xp.transfer.network.discovery.LanPs4Discovery
import com.xp.transfer.network.protocols.RemotePackageInstallerClient
import com.xp.transfer.network.protocols.DpiPayloadClient
import com.xp.transfer.network.protocols.DpiTransferSession
import com.xp.transfer.network.protocols.DpiTransportException
import com.xp.transfer.network.protocols.RpiTaskProgressClient
import com.xp.transfer.transfer.server.RangeFileServer
import com.xp.transfer.transfer.server.RangeUrlProxyServer
import com.xp.transfer.ui.components.*
import com.xp.transfer.ui.screens.*
import com.xp.transfer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActiveDialog { SCAN, MANUAL_IP, DIRECT_URL, HOST_BROWSER }

@Composable
fun XPTransferApp() {
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<ActiveDialog?>(null) }
    var manualIp by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }
    var hostStartUrl by remember { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf<PackageFile?>(null) }
    var downloadStatus by remember { mutableStateOf("No download started") }
    var coverStatus by remember { mutableStateOf("Artwork is detected automatically when a PS4 title ID is available.") }
    var isDownloading by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var connectedIp by remember { mutableStateOf<String?>(null) }
    var rpiAvailable by remember { mutableStateOf(false) }
    var consoleStatus by remember { mutableStateOf("Waiting for a console on your network") }
    var transferTaskId by remember { mutableStateOf<Long?>(null) }
    var transferTaskIp by remember { mutableStateOf<String?>(null) }
    var transferProgressStatus by remember { mutableStateOf("Install task accepted by the PS4.") }
    var isRefreshingProgress by remember { mutableStateOf(false) }
    var fileServer by remember { mutableStateOf<RangeFileServer?>(null) }
    var urlProxyServer by remember { mutableStateOf<RangeUrlProxyServer?>(null) }
    var dpiSession by remember { mutableStateOf<DpiTransferSession?>(null) }
    var activeServerUrl by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installer = remember { RemotePackageInstallerClient() }
    val dpiClient = remember { DpiPayloadClient() }
    val progressReader = remember { RpiTaskProgressClient() }

    DisposableEffect(fileServer) {
        onDispose { fileServer?.close() }
    }
    DisposableEffect(urlProxyServer) {
        onDispose { urlProxyServer?.close() }
    }
    DisposableEffect(dpiSession) {
        onDispose { dpiSession?.close() }
    }

    fun resolvePackageCover(file: PackageFile) {
        val titleId = file.titleId
        if (titleId.isNullOrBlank()) {
            coverStatus = "No CUSA title ID found; automatic artwork lookup is unavailable for this file."
            return
        }
        if (file.coverUri != null) {
            coverStatus = "Game artwork loaded."
            return
        }
        coverStatus = "Finding official game artwork for $titleId…"
        scope.launch {
            val artwork = withContext(Dispatchers.IO) {
                runCatching { GameCoverRepository.fetch(context, titleId) }.getOrNull()
            }
            if (selectedFile?.uri == file.uri) {
                if (artwork != null) {
                    selectedFile = selectedFile?.copy(coverUri = artwork)
                    coverStatus = "Game artwork found automatically."
                } else {
                    coverStatus = "No automatic artwork was found for $titleId."
                }
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                val inspected = PackageFileRepository.inspect(context, uri)
                fileServer?.close()
                fileServer = null
                urlProxyServer?.close()
                urlProxyServer = null
                dpiSession?.close()
                dpiSession = null
                activeServerUrl = null
                selectedFile = inspected
                coverStatus = "Checking for official game artwork…"
                resolvePackageCover(inspected)
                transferTaskId = null
                transferTaskIp = null
                transferProgressStatus = "No active install task."
                downloadStatus = "Package selected and ready."
                Toast.makeText(context, "PKG file added to your selection.", Toast.LENGTH_SHORT).show()
                tab = 2
            } catch (error: Exception) {
                Toast.makeText(context, error.message ?: "Unable to read this package file.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val browsePackages = { filePicker.launch(arrayOf("*/*")) }

    fun installPackageUrlOnPs4(rawUrl: String, keepHostBrowser: Boolean = false) {
        if (isDownloading) return
        val ip = connectedIp
        if (ip == null) {
            downloadStatus = "Connect to your PS4 first, then send the PKG URL."
            Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
            return
        }
        isDownloading = true
        dialog = if (keepHostBrowser) ActiveDialog.HOST_BROWSER else null
        scope.launch {
            var proxy: RangeUrlProxyServer? = null
            try {
                urlProxyServer?.close()
                urlProxyServer = null
                dpiSession?.close()
                dpiSession = null
                transferTaskId = null
                transferTaskIp = null
                downloadStatus = "Checking remote PKG metadata and HTTP Range support for BinLoader…"
                try {
                    val info = withContext(Dispatchers.IO) { RangeUrlProxyServer.inspect(rawUrl) }
                    proxy = RangeUrlProxyServer(info)
                    val localUrl = withContext(Dispatchers.IO) { proxy!!.start() }
                    urlProxyServer = proxy
                    downloadStatus = "Starting BinLoader streaming. The phone will relay file ranges without saving the full PKG."
                    val result = withContext(Dispatchers.IO) {
                        dpiClient.sendPackage(
                            context = context,
                            ps4Ip = ip,
                            phoneHttpUrl = localUrl,
                            packageName = info.fileName.substringBeforeLast('.', info.fileName),
                            contentId = info.contentId,
                            packageType = info.contentType,
                            packageSize = info.sizeBytes,
                            onSessionClosed = { proxy?.close() }
                        )
                    }
                    dpiSession = result.session
                    transferProgressStatus = "BinLoader accepted the remote PKG. The phone is streaming validated HTTP byte ranges; the proxy stays active during requests and closes after 5 minutes idle or when the session is cancelled."
                    downloadStatus = result.message
                } catch (binError: Exception) {
                    val safeToFallback = (binError as? DpiTransportException)?.safeToFallback
                        ?: (binError !is DpiTransportException)
                    proxy?.close()
                    proxy = null
                    urlProxyServer = null
                    if (!safeToFallback || !rpiAvailable) throw binError

                    downloadStatus = "BinLoader streaming is unavailable for this link. Trying direct Remote Package Installer…"
                    val response = withContext(Dispatchers.IO) { installer.installDirect(ip, rawUrl) }
                    if (!response.accepted) error("RPI rejected the PKG URL: ${response.message}")
                    transferTaskId = response.taskId
                    transferTaskIp = if (response.taskId != null) ip else null
                    transferProgressStatus = if (response.taskId != null) {
                        "RPI accepted remote URL task #${response.taskId}. The PS4 downloads directly from the host."
                    } else {
                        "RPI accepted the remote PKG URL. The PS4 downloads directly from the host."
                    }
                    downloadStatus = "RPI accepted the URL. The phone did not download the PKG."
                }
                Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                proxy?.close()
                urlProxyServer = null
                downloadStatus = "Could not send PKG URL: ${error.message ?: "unknown error"}"
                Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
            } finally {
                isDownloading = false
            }
        }
    }

    fun downloadPackage(rawUrl: String, keepHostBrowser: Boolean = false) {
        if (isDownloading) return
        isDownloading = true
        downloadStatus = "Connecting to host and resolving PKG download…"
        dialog = if (keepHostBrowser) ActiveDialog.HOST_BROWSER else null
        scope.launch {
            try {
                var lastProgress = -1
                val result = withContext(Dispatchers.IO) {
                    DirectPackageDownloader(context).download(rawUrl) { done, total ->
                        val status = if (total != null && total > 0L) {
                            val percent = (done * 100 / total).coerceIn(0, 100).toInt()
                            if (percent != lastProgress) {
                                lastProgress = percent
                                "Downloading PKG: $percent%"
                            } else null
                        } else {
                            val megabytes = (done / (1024 * 1024)).toInt()
                            if (megabytes != lastProgress) {
                                lastProgress = megabytes
                                "Downloaded $megabytes MB"
                            } else null
                        }
                        if (status != null) scope.launch(Dispatchers.Main.immediate) { downloadStatus = status }
                    }
                }
                fileServer?.close()
                fileServer = null
                activeServerUrl = null
                selectedFile = result
                coverStatus = "Checking for official game artwork…"
                resolvePackageCover(result)
                transferTaskId = null
                transferTaskIp = null
                transferProgressStatus = "No active install task."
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

    fun scanForConsole() {
        if (isScanning) return
        isScanning = true
        consoleStatus = "Scanning local Wi-Fi network…"
        scope.launch {
            try {
                val found = LanPs4Discovery.scan()
                val verified = found.firstOrNull { it.binLoaderResponded } ?: found.firstOrNull { it.rpiResponded }
                if (verified != null) {
                    connectedIp = verified.address
                    rpiAvailable = verified.rpiResponded
                    manualIp = verified.address
                    consoleStatus = when {
                        verified.binLoaderResponded && verified.rpiResponded -> "GoldHEN BinLoader ready; RPI fallback available."
                        verified.binLoaderResponded -> "GoldHEN BinLoader ready. RPI fallback not detected."
                        else -> "RPI fallback ready. GoldHEN BinLoader not detected."
                    }
                    Toast.makeText(context, "PS4 found at ${verified.address}", Toast.LENGTH_LONG).show()
                } else {
                    connectedIp = null
                    rpiAvailable = false
                    consoleStatus = "No supported PS4 transfer service found. Enable GoldHEN Payload Server or RPI."
                    Toast.makeText(context, "No GoldHEN BinLoader or RPI service found.", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                connectedIp = null
                rpiAvailable = false
                consoleStatus = "Scan failed: ${error.message ?: "network error"}"
            } finally {
                isScanning = false
            }
        }
    }

    fun sendSelectedPackage() {
        val file = selectedFile ?: return
        val ip = connectedIp ?: run {
            Toast.makeText(context, "Connect to your PS4 first.", Toast.LENGTH_LONG).show()
            return
        }
        if (isSending) return
        isSending = true
        transferTaskId = null
        transferTaskIp = null
        transferProgressStatus = "Waiting for PS4 install task information."
        downloadStatus = "Preparing local package server…"
        scope.launch {
            try {
                val existingServer = fileServer
                val server = existingServer ?: RangeFileServer(context, file.uri, file.name, expectedSize = file.sizeBytes)
                val url = if (existingServer == null) {
                    withContext(Dispatchers.IO) { server.start() }.also {
                        fileServer = server
                        activeServerUrl = it
                    }
                } else {
                    activeServerUrl ?: error("The local package server URL is unavailable.")
                }
                dpiSession?.close()
                dpiSession = null
                transferTaskId = null
                transferTaskIp = null
                downloadStatus = "Trying primary BinLoader transfer…"

                val dpiResult = if (!file.contentId.isNullOrBlank() && file.sizeBytes != null && file.sizeBytes > 0L) {
                    try {
                        Result.success(withContext(Dispatchers.IO) {
                            dpiClient.sendPackage(
                                context = context,
                                ps4Ip = ip,
                                phoneHttpUrl = url,
                                packageName = file.displayTitle,
                                contentId = file.contentId,
                                packageType = file.contentType,
                                packageSize = file.sizeBytes
                            )
                        })
                    } catch (error: Exception) {
                        Result.failure(error)
                    }
                } else {
                    Result.failure(IllegalStateException("PKG metadata is incomplete for DPI; using RPI fallback."))
                }

                if (dpiResult.isSuccess) {
                    val result = dpiResult.getOrThrow()
                    dpiSession = result.session
                    transferProgressStatus = "BinLoader payload handed off. The PS4 is retrieving the PKG from the phone."
                    downloadStatus = result.message
                } else {
                    val dpiError = dpiResult.exceptionOrNull()!!
                    val safeToFallback = (dpiError as? DpiTransportException)?.safeToFallback ?: (dpiError !is DpiTransportException)
                    if (!safeToFallback) throw dpiError

                    downloadStatus = "BinLoader unavailable. Switching to RPI fallback…"
                    val response = withContext(Dispatchers.IO) { installer.installDirect(ip, url) }
                    if (response.accepted) {
                        transferTaskId = response.taskId
                        transferTaskIp = if (response.taskId != null) ip else null
                        transferProgressStatus = if (response.taskId != null) {
                            "RPI accepted the task. Refresh to read the PS4 transfer counters."
                        } else {
                            "RPI accepted the install request; this version did not return a task ID."
                        }
                        downloadStatus = "RPI fallback accepted the PKG request. Keep XP-TRANSFER open during transfer."
                    } else {
                        server.close()
                        fileServer = null
                        activeServerUrl = null
                        error("RPI rejected the request: ${response.message}")
                    }
                }
                Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                fileServer?.close()
                fileServer = null
                activeServerUrl = null
                downloadStatus = "Transfer request failed: ${error.message ?: "unknown error"}"
                Toast.makeText(context, downloadStatus, Toast.LENGTH_LONG).show()
            } finally {
                isSending = false
            }
        }
    }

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
                            onScan = { scanForConsole() },
                            onManual = { dialog = ActiveDialog.MANUAL_IP },
                            onPhone = browsePackages,
                            onUrl = { dialog = ActiveDialog.DIRECT_URL },
                            consoleStatus = if (isScanning) "Scanning local network…" else consoleStatus,
                            consoleAddress = connectedIp?.let { "PS4 • $it" }
                        )
                    }
                    1 -> item {
                        TransfersScreen(
                            taskId = transferTaskId,
                            progressStatus = transferProgressStatus,
                            isDpiSessionActive = dpiSession != null,
                            isRefreshing = isRefreshingProgress,
                            onRefresh = {
                                val task = transferTaskId
                                val ip = transferTaskIp
                                if (task != null && ip != null && !isRefreshingProgress) {
                                    isRefreshingProgress = true
                                    scope.launch {
                                        try {
                                            val progress = withContext(Dispatchers.IO) { progressReader.fetch(ip, task) }
                                            transferProgressStatus = progress.display() +
                                                if (progress.errorCode != null && progress.errorCode != 0L) " • PS4 error " + progress.errorCode else ""
                                        } catch (error: Exception) {
                                            transferProgressStatus = "Progress unavailable: " + (error.message ?: "PS4 did not respond")
                                        } finally {
                                            isRefreshingProgress = false
                                        }
                                    }
                                }
                            }
                        )
                    }
                    2 -> item {
                        FilesScreen(
                            selectedFile = selectedFile,
                            onBrowse = browsePackages,
                            onRemove = {
                                fileServer?.close()
                                fileServer = null
                                urlProxyServer?.close()
                                urlProxyServer = null
                                activeServerUrl = null
                                selectedFile = null
                                transferTaskId = null
                                transferTaskIp = null
                                transferProgressStatus = "No active install task."
                                dpiSession?.close()
                                dpiSession = null
                            },
                            onSend = { sendSelectedPackage() },
                            canSend = connectedIp != null && !isSending,
                            downloadStatus = downloadStatus,
                            coverStatus = coverStatus
                        )
                    }
                    else -> item { SettingsScreen() }
                }
            }
        }

        when (dialog) {
            ActiveDialog.SCAN -> InfoDialog(
                title = "PS4 discovery",
                message = "The app scans your local Wi-Fi subnet for GoldHEN BinLoader first, then Remote Package Installer as a fallback.",
                confirm = { dialog = null }, confirmLabel = "Got it", dismiss = { dialog = null }
            )
            ActiveDialog.MANUAL_IP -> EntryDialog(
                title = "Connect using IP", label = "PS4 IP address", value = manualIp,
                onValue = { manualIp = it }, placeholder = "192.168.1.100",
                confirmLabel = "Verify address",
                onConfirm = {
                    try {
                        val validated = installer.validateIp(manualIp)
                        dialog = null
                        connectedIp = null
                        consoleStatus = "Checking GoldHEN BinLoader and RPI…"
                        scope.launch {
                            try {
                                val services = withContext(Dispatchers.IO) {
                                    val binLoader = dpiClient.probe(validated)
                                    val rpi = installer.probe(validated)
                                    binLoader to rpi
                                }
                                val (binLoader, rpi) = services
                                val responds = binLoader || rpi
                                connectedIp = if (responds) validated else null
                                rpiAvailable = rpi
                                consoleStatus = when {
                                    binLoader && rpi -> "GoldHEN BinLoader ready; RPI fallback available."
                                    binLoader -> "GoldHEN BinLoader verified. RPI fallback not detected."
                                    rpi -> "RPI fallback verified. GoldHEN BinLoader not detected."
                                    else -> "No supported service responded. Enable GoldHEN Payload Server or RPI."
                                }
                                Toast.makeText(context, consoleStatus, Toast.LENGTH_LONG).show()
                            } catch (error: Exception) {
                                connectedIp = null
                                rpiAvailable = false
                                consoleStatus = "Connection check failed: ${error.message ?: "network error"}"
                                Toast.makeText(context, consoleStatus, Toast.LENGTH_LONG).show()
                            }
                        }
                    } catch (error: Exception) {
                        Toast.makeText(context, error.message ?: "Invalid IP address.", Toast.LENGTH_LONG).show()
                    }
                },
                onDismiss = { dialog = null }
            )
            ActiveDialog.DIRECT_URL -> EntryDialog(
                title = "Open host or direct link", label = "Paste a hosting page or direct PKG URL", value = directUrl,
                onValue = { directUrl = it }, placeholder = "https://vik1ngf1le.online/f/…",
                confirmLabel = "Continue",
                onConfirm = {
                    val candidate = directUrl.trim()
                    val parsed = runCatching { java.net.URL(candidate) }.getOrNull()
                    if (parsed == null || parsed.host.isBlank() ||
                        (parsed.protocol != "http" && parsed.protocol != "https") || parsed.userInfo != null
                    ) {
                        Toast.makeText(context, "Enter a valid HTTP or HTTPS hosting link.", Toast.LENGTH_LONG).show()
                    } else if (candidate.substringBefore('?').endsWith(".pkg", true)) {
                        installPackageUrlOnPs4(candidate)
                    } else {
                        hostStartUrl = candidate
                        dialog = ActiveDialog.HOST_BROWSER
                    }
                },
                onDismiss = { dialog = null }
            )
            ActiveDialog.HOST_BROWSER -> HostLinkDialog(
                initialUrl = hostStartUrl,
                onDismiss = { dialog = null },
                downloadStatus = downloadStatus,
                isDownloading = isDownloading,
                onPkgLinkReady = { candidate ->
                    directUrl = candidate
                    installPackageUrlOnPs4(candidate, keepHostBrowser = true)
                }
            )
            null -> Unit
        }
    }
}

