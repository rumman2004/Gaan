package iad1tya.echo.music.ui.screens.settings

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordTokenWebView(
    onTokenExtracted: (String) -> Unit,
    onClose: () -> Unit = {},
) {
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    val delivered = remember { AtomicBoolean(false) }

    fun extractTokenScript(): String =
        """
        (function() {
            try {
                var iframe = document.createElement('iframe');
                document.head.appendChild(iframe);
                var pd = Object.getOwnPropertyDescriptor(iframe.contentWindow, 'localStorage');
                iframe.remove();
                if (pd) {
                    Object.defineProperty(window, 'localStorage', pd);
                }
                var t = window.localStorage && window.localStorage.getItem('token');
                if (t && t !== 'null') {
                    DiscordInterface.onToken(t);
                    return;
                }
            } catch(e) {}
            try {
                if (typeof webpackChunkdiscord_app !== 'undefined') {
                    var req = webpackChunkdiscord_app.push([[Symbol()], {}, function(e) { return e; }]);
                    webpackChunkdiscord_app.pop();
                    if (req && req.c) {
                        for (var k in req.c) {
                            var m = req.c[k];
                            if (m && m.exports && m.exports.default && typeof m.exports.default.getToken === 'function') {
                                var wt = m.exports.default.getToken();
                                if (wt) { DiscordInterface.onToken(wt); return; }
                            }
                        }
                    }
                }
            } catch(e2) {}
        })();
        """.trimIndent()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Connect Discord") },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                    )
                }
            },
        )
        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.userAgentString =
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

                    addJavascriptInterface(
                        object : Any() {
                            @JavascriptInterface
                            fun onToken(token: String?) {
                                val cleanToken = token
                                    ?.trim()
                                    ?.removePrefix("\"")
                                    ?.removeSuffix("\"")
                                    ?.trim()
                                    .orEmpty()
                                if (cleanToken.isNotBlank() && cleanToken != "null" && delivered.compareAndSet(false, true)) {
                                    post { onTokenExtracted(cleanToken) }
                                }
                            }
                        },
                        "DiscordInterface",
                    )

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            isLoading = newProgress < 100
                        }
                    }

                    fun scheduleExtractChecks(view: WebView, url: String?) {
                        if (url != null && (url.contains("discord.com/channels") || url.contains("discord.com/app"))) {
                            val script = extractTokenScript()
                            view.evaluateJavascript(script, null)
                            view.postDelayed({ view.evaluateJavascript(script, null) }, 800)
                            view.postDelayed({ view.evaluateJavascript(script, null) }, 2000)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            scheduleExtractChecks(view, url)
                        }

                        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            scheduleExtractChecks(view, url)
                        }
                    }
                    loadUrl("https://discord.com/login")
                }
            },
        )
    }
}
