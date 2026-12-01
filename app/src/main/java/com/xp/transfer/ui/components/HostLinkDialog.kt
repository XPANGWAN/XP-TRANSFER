package com.xp.transfer.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xp.transfer.ui.theme.Muted
import com.xp.transfer.ui.theme.Panel
import com.xp.transfer.ui.theme.Red
import com.xp.transfer.ui.theme.Silver
import java.util.Locale

private fun isPkgCandidate(raw: String): Boolean {
    val value = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
    if (value.scheme != "http" && value.scheme != "https") return false
    val path = value.path.orEmpty().lowercase(Locale.ROOT)
    val query = value.query.orEmpty().lowercase(Locale.ROOT)
    return path.endsWith(".pkg") ||
        (query.contains(".pkg") && (query.contains("download") || query.contains("file"))) ||
        value.getQueryParameter("filename")?.endsWith(".pkg", true) == true
}

/**
 * A user-driven host browser. It deliberately keeps ad/redirect pages navigable:
 * users can complete required clicks themselves; no CAPTCHA or access-control bypass.
 */
@Composable
fun HostLinkDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onPkgLinkReady: (String) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var detectedUrl by remember { mutableStateOf<String?>(null) }
    var pageTitle by remember { mutableStateOf("Opening host page…") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(8.dp),
            color = Panel,
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("HOST LINK BROWSER", color = Red, style = MaterialTheme.typography.labelSmall)
                        Text(pageTitle, color = Silver, maxLines = 1, style = MaterialTheme.typography.titleSmall)
                        Text(currentUrl, color = Muted, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Silver)
                    }
                }
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = { context ->
                        WebView(context).apply {
                            webView = this
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadsImagesAutomatically = true
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.setSupportMultipleWindows(true)
                            settings.allowContentAccess = false
                            settings.allowFileAccess = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    pageTitle = title?.take(80)?.ifBlank { "Host page" } ?: "Host page"
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: android.os.Message?
                                ): Boolean {
                                    val parent = webView ?: return false
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                    val popup = WebView(context)
                                    popup.settings.javaScriptEnabled = true
                                    popup.settings.domStorageEnabled = true
                                    popup.webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                            val target = request?.url?.toString() ?: return false
                                            if (isPkgCandidate(target)) detectedUrl = target
                                            parent.loadUrl(target)
                                            popup.destroy()
                                            return true
                                        }
                                    }
                                    transport.webView = popup
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val target = request?.url?.toString() ?: return false
                                    currentUrl = target
                                    if (isPkgCandidate(target)) {
                                        detectedUrl = target
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        if (isPkgCandidate(url)) detectedUrl = url
                                    }
                                }
                            }
                            setDownloadListener(DownloadListener { url, _, contentDisposition, mimeType, _ ->
                                val candidate = url ?: return@DownloadListener
                                val suggested = contentDisposition.orEmpty()
                                if (isPkgCandidate(candidate) ||
                                    suggested.contains(".pkg", true) ||
                                    mimeType.equals("application/vnd.playstation.package", true) ||
                                    mimeType.equals("application/octet-stream", true)
                                ) detectedUrl = candidate
                            })
                            loadUrl(initialUrl)
                        }
                    },
                    update = { webView = it }
                )
                detectedUrl?.let { candidate ->
                    Text("A possible PKG download link was detected.", color = Silver, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { onPkgLinkReady(candidate) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Red)
                    ) {
                        Text("Use detected download link")
                    }
                }
                Text(
                    "Complete any required ad, redirect, or download-button steps here. Sign-in and CAPTCHA checks must be completed by you.",
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
