package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearancePortalScreen(
    onNavigateBack: () -> Unit
) {
    var isLoading by remember { mutableStateOf(false) }
    var webView: WebView? by remember { mutableStateOf(null) }
    
    // File Chooser state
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

    // Intercept back actions
    BackHandler(enabled = webView != null && webView!!.canGoBack()) {
        webView?.goBack()
    }

    Scaffold(
        topBar = {
            NavBackTopBar(
                title = "No Due Clearance",
                onNavBack = {
                    if (webView != null && webView!!.canGoBack()) {
                        webView?.goBack()
                    } else {
                        onNavigateBack()
                    }
                }
            ).invoke()
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            ClearanceWebContainer(
                onLoadingStateChange = { isLoading = it },
                onWebViewCreated = { webView = it },
                onShowFileChooser = { callback, params ->
                    filePathCallback?.onReceiveValue(null) // Cancel existing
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
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ClearanceWebContainer(
    modifier: Modifier = Modifier,
    onLoadingStateChange: (Boolean) -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    onShowFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean
) {
    val baseUrl = "https://gces-no-due-clearance-portal.onrender.com/"
    val allowedHost = "onrender.com"

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    allowFileAccess = true
                }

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
                        val url = request?.url ?: return false
                        val host = url.host
                        return if (host != null && host.contains(allowedHost)) {
                            false
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, url)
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

                loadUrl(baseUrl)
                onWebViewCreated(this)
            }
        },
        update = {}
    )
}
