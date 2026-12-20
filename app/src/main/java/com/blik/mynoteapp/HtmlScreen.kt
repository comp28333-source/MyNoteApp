package com.blik.mynoteapp
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlScreen() {
    var reloadVersion by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    BackHandler(enabled = webViewRef?.canGoBack() == true) { webViewRef?.goBack() }
    key(reloadVersion) {
        DisposableEffect(Unit) {
            onDispose {
                val wv = webViewRef ?: return@onDispose
                webViewRef = null
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.postDelayed({
                    try { wv.stopLoading(); wv.loadUrl("about:blank"); wv.destroy() } catch (_: Exception) {}
                }, 160L)
            }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val bridge = WebBridge(ctx)
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(Color(0xFF181C23).toArgb())
                    settings.apply {
                        javaScriptEnabled = true; loadWithOverviewMode = false; useWideViewPort = true
                        domStorageEnabled = true; databaseEnabled = true; allowFileAccess = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        setSupportMultipleWindows(true)
                    }
                    addJavascriptInterface(bridge, "AndroidBridge")
                    setDownloadListener(DownloadListener { url, _, _, mimeType, _ ->
                        if (url.startsWith("data:")) {
                            val comma = url.indexOf(',')
                            if (comma > 0) bridge.saveBase64File("download.bin", mimeType ?: "application/octet-stream", url.substring(comma + 1))
                        } else if (url.startsWith("http://") || url.startsWith("https://")) {
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
                        }
                    })
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val u = request?.url?.toString() ?: return false
                            if (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("file://") ||
                                u.startsWith("about:") || u.startsWith("data:") || u.startsWith("blob:")
                            ) return false
                            return try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))); true } catch (_: Exception) { true }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                            val tmp = WebView(ctx)
                            tmp.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                    val u = req?.url?.toString()
                                    if (u != null && (u.startsWith("http://") || u.startsWith("https://"))) {
                                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: Exception) {}
                                    }
                                    v?.destroy(); return true
                                }
                            }
                            transport.webView = tmp; resultMsg.sendToTarget(); return true
                        }
                    }
                    loadUrl("file:///android_asset/index.html")
                    webViewRef = this
                }
            }
        )
    }
}
