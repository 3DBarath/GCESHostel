package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.theme.LocalHostelTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearancePortalScreen(
    url: String,
    title: String,
    allowedHost: String,
    onNavigateBack: () -> Unit,
    showTopBar: Boolean = true,
    /**
     * Keeps the page clear of the status bar, navigation bar and keyboard here, and tells the
     * page there are none. A WebView does not pass the safe area to every page it loads, so a
     * page that relies on it can end up under the clock.
     */
    padSystemBars: Boolean = false
) {
    val tokens = LocalHostelTokens.current
    var isLoading by remember { mutableStateOf(false) }
    var webView: WebView? by remember { mutableStateOf(null) }

    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        filePathCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        filePathCallback = null
    }

    val multipleFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        filePathCallback?.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        filePathCallback = null
    }

    BackHandler(enabled = webView != null && webView!!.canGoBack()) {
        webView?.goBack()
    }

    val content: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier = modifier.fillMaxSize()) {
            ClearanceWebContainer(
                url = url,
                allowedHost = allowedHost,
                modifier = Modifier.fillMaxSize(),
                consumeInsets = padSystemBars,
                onLoadingStateChange = { isLoading = it },
                onWebViewCreated = { webView = it },
                onShowFileChooser = { callback, params ->
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = callback

                    val mimeTypes = params.acceptTypes
                    if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                        multipleFilePickerLauncher.launch(mimeTypes)
                    } else {
                        filePickerLauncher.launch(mimeTypes)
                    }
                    true
                }
            )

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = tokens.brandPrimary,
                    trackColor = tokens.tonalWellFill
                )
            }
        }
    }

    if (showTopBar) {
        HostelSubScreenScaffold(
            title = title,
            onNavBack = {
                if (webView != null && webView!!.canGoBack()) {
                    webView?.goBack()
                } else {
                    onNavigateBack()
                }
            }
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    } else {
        content(if (padSystemBars) Modifier.background(tokens.canvasBg).safeDrawingPadding() else Modifier)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ClearanceWebContainer(
    url: String,
    allowedHost: String,
    modifier: Modifier = Modifier,
    consumeInsets: Boolean = false,
    onLoadingStateChange: (Boolean) -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean
) {
    var createdWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            createdWebView?.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                clearHistory()
                removeAllViews()
                destroy()
            }
            createdWebView = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                createdWebView = this
                if (consumeInsets) {
                    ViewCompat.setOnApplyWindowInsetsListener(this) { _, _ -> WindowInsetsCompat.CONSUMED }
                }
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    allowFileAccess = false
                    allowContentAccess = false
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
                    layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                }

                isHorizontalScrollBarEnabled = false
                isVerticalScrollBarEnabled = true

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        onLoadingStateChange(true)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onLoadingStateChange(false)
                        CookieManager.getInstance().flush()
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val requestUri = request?.url ?: return false
                        val scheme = requestUri.scheme?.lowercase()
                        val host = requestUri.host?.lowercase()
                        val normalizedAllowed = allowedHost.trim().lowercase().trimStart('.')
                        val isAllowedHost = host != null &&
                            (host == normalizedAllowed || host.endsWith(".$normalizedAllowed"))
                        return if (scheme == "https" && isAllowedHost) {
                            false
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, requestUri)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                            true
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        return if (filePathCallback != null && fileChooserParams != null) {
                            onShowFileChooser(filePathCallback, fileChooserParams)
                        } else {
                            false
                        }
                    }
                }

                loadUrl(url)
                onWebViewCreated(this)
            }
        },
        update = {}
    )
}
