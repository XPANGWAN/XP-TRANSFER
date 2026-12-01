package com.xp.transfer.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xp.transfer.ui.theme.Muted
import com.xp.transfer.ui.theme.Panel
import com.xp.transfer.ui.theme.Red
import com.xp.transfer.ui.theme.Silver
import kotlinx.coroutines.delay
import org.json.JSONTokener
import java.util.Locale

private fun isPkgCandidate(raw: String): Boolean {
    val value = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
    if (value.scheme != "http" && value.scheme != "https") return false
    val path = value.path.orEmpty().lowercase(Locale.ROOT)
    val query = value.query.orEmpty().lowercase(Locale.ROOT)
    return path.endsWith(".pkg") ||
        value.getQueryParameter("filename")?.endsWith(".pkg", true) == true ||
        (query.contains(".pkg") && (query.contains("download") || query.contains("file")))
}

@Composable
fun HostLinkDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    downloadStatus: String,
    isDownloading: Boolean,
    onPkgLinkReady: (String) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var detectedUrl by remember { mutableStateOf<String?>(null) }
    var pageTitle by remember { mutableStateOf("Opening host page…") }
    var canGoBack by remember { mutableStateOf(false) }

    // Poll the rendered DOM and resource list so links inserted after CAPTCHA,
    // countdowns, ad steps or JavaScript button presses are discovered too.
    LaunchedEffect(webView) {
        while (webView != null) {
            webView?.evaluateJavascript(
                """
                (function() {
                  const found = [];
                  const add = value => {
                    if (typeof value === 'string' && value) found.push(value);
                  };
                  document.querySelectorAll('a[href], [data-href], [data-url], form[action]').forEach(el => {
                    add(el.href);
                    add(el.getAttribute('data-href'));
                    add(el.getAttribute('data-url'));
                    add(el.action);
                  });
                  try {
                    performance.getEntriesByType('resource').forEach(entry => add(entry.name));
                  } catch (_) {}
                  return found.find(value =>
                    /\.pkg(?:$|[?#])/i.test(value) ||
                    /[?&](?:filename|file)=[^&#]*\.pkg/i.test(value)
                  ) || '';
                })();
                """.trimIndent()
            ) { encoded ->
                val candidate = runCatching { JSONTokener(encoded).nextValue() as? String }.getOrNull()
                if (!candidate.isNullOrBlank() && isPkgCandidate(candidate)) detectedUrl = candidate
            }
            delay(900)
        }
    }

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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            webView?.goBack()
                            canGoBack = webView?.canGoBack() == true
                        },
                        enabled = canGoBack
                    ) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Silver)
                    }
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
                            // Popups are redirected into this same visible WebView below.
                            settings.setSupportMultipleWindows(true)
                            settings.allowContentAccess = false
                            settings.allowFileAccess = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = object : WebChromeClient() {
                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    pageTitle = title?.take(80)?.ifBlank { "Host page" } ?: "Host page"
                                }

                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?
                                ): Boolean {
                                    val parent = webView ?: return false
                                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                    val popup = WebView(context).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    }
                                    popup.webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                            val target = request?.url?.toString() ?: return false
                                            parent.post {
                                                parent.loadUrl(target)
                                                currentUrl = target
                                                canGoBack = parent.canGoBack()
                                            }
                                            return true
                                        }

                                        override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                            if (!url.isNullOrBlank()) {
                                                parent.post {
                                                    parent.loadUrl(url)
                                                    currentUrl = url
                                                    canGoBack = parent.canGoBack()
                                                    if (isPkgCandidate(url)) detectedUrl = url
                                                }
                                            }
                                        }
                                    }
                                    transport.webView = popup
                                    resultMsg?.sendToTarget()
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
                                    // Includes ad and intermediate redirect pages: keep them in this WebView.
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        canGoBack = view?.canGoBack() == true
                                        if (isPkgCandidate(url)) detectedUrl = url
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                }
                            }

                            setDownloadListener(DownloadListener { url, _, disposition, mimeType, _ ->
                                val candidate = url ?: return@DownloadListener
                                val filenameLooksLikePkg = Regex(
                                    """filename\*?=.*?\.pkg(?:["';]|$)""",
                                    RegexOption.IGNORE_CASE
                                ).containsMatchIn(disposition.orEmpty())
                                if (isPkgCandidate(candidate) || filenameLooksLikePkg ||
                                    mimeType.equals("application/vnd.playstation.package", true)
                                ) detectedUrl = candidate
                            })
                            loadUrl(initialUrl)
                        }
                    },
                    update = {
                        webView = it
                        canGoBack = it.canGoBack()
                    }
                )
                detectedUrl?.let { candidate ->
                    Text("A possible PKG download URL was detected. The PS4 will fetch it directly from the host.", color = Silver, style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = { onPkgLinkReady(candidate) },
                        enabled = !isDownloading,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Red)
                    ) {
                        Text(if (isDownloading) "Sending URL to PS4…" else "Send PKG URL to PS4")
                    }
                    Text(
                        downloadStatus,
                        color = if (downloadStatus.startsWith("Download complete")) Red else Muted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "Complete CAPTCHA and ad steps yourself. After detecting the final PKG link, send its URL to the PS4. The console downloads the file directly; the phone does not download the PKG. The host must allow the PS4 to access the link without your browser-only cookies or session.",
                    color = Muted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
