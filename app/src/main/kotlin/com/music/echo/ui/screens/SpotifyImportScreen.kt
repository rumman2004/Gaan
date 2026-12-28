@file:OptIn(ExperimentalMaterial3Api::class)

package iad1tya.echo.music.ui.screens

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceResponse
import android.webkit.WebResourceError
import android.webkit.WebChromeClient
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebSettings
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.spotifyimport.SpotifyImportViewModel
import iad1tya.echo.music.spotifyimport.SpotifyImportUiState
import iad1tya.echo.music.spotifyimport.SpotifyImportProgressUi
import iad1tya.echo.music.spotifyimport.SpotifyImportSummaryUi
import iad1tya.echo.music.spotifyimport.SpotifyImportSourceUi
import iad1tya.echo.music.spotifyimport.SpotifyImportSourceType
import iad1tya.echo.music.ui.component.DefaultDialog
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.Material3SettingsGroup
import iad1tya.echo.music.ui.component.Material3SettingsItem
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.spotify.SpotifyAuth
import android.net.Uri

@Composable
fun SpotifyImportScreen(
    navController: NavController,
    spotifyImportViewModel: SpotifyImportViewModel = hiltViewModel(),
) {
    val state by spotifyImportViewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showSpotifyLogin by remember { mutableStateOf(false) }
    var showSpotifySources by remember { mutableStateOf(false) }
    var showAddByLink by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.spotify_import_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), null)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                ),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Material3SettingsGroup(
                    title = "Spotify Import",
                    items = spotifyImportItems(
                        state = state,
                        viewModel = spotifyImportViewModel,
                        onConnect = { showSpotifyLogin = true },
                        onSelectSources = { showSpotifySources = true },
                        onAddByLink = { showAddByLink = true },
                    ),
                )
            }
        }
    }

    SpotifyImportDialogs(
        state = state,
        viewModel = spotifyImportViewModel,
        showSpotifyLogin = showSpotifyLogin,
        showAddByLink = showAddByLink,
        showSpotifySources = showSpotifySources,
        onDismissLogin = { showSpotifyLogin = false },
        onDismissAddByLink = { showAddByLink = false },
        onDismissSources = { showSpotifySources = false },
    )
}

@Composable
private fun spotifyImportItems(
    state: SpotifyImportUiState,
    viewModel: SpotifyImportViewModel,
    onConnect: () -> Unit,
    onSelectSources: () -> Unit,
    onAddByLink: () -> Unit,
): List<Material3SettingsItem> {
    if (!state.isAuthenticated) {
        return listOf(
            Material3SettingsItem(
                title = { Text(stringResource(R.string.spotify_connect)) },
                description = { Text(stringResource(R.string.spotify_not_connected)) },
                icon = painterResource(R.drawable.ic_spotify),
                enabled = state.progress == null && !state.isLoading,
                onClick = onConnect,
            ),
            Material3SettingsItem(
                title = { Text(stringResource(R.string.spotify_import_by_link)) },
                description = { Text(stringResource(R.string.spotify_import_by_link_desc)) },
                icon = painterResource(R.drawable.link),
                enabled = state.progress == null && !state.isLoading,
                onClick = onAddByLink,
            ),
        )
    }

    val idle = !state.isLoading && state.progress == null
    return listOf(
        Material3SettingsItem(
            title = {
                Text(
                    if (state.accountName.isNotBlank()) stringResource(R.string.spotify_connected_as, state.accountName)
                    else stringResource(R.string.spotify_account)
                )
            },
            description = if (state.isLoading) {
                { Text(stringResource(R.string.spotify_loading_library)) }
            } else null,
            icon = painterResource(R.drawable.ic_spotify),
            enabled = true,
            onClick = null,
        ),
        Material3SettingsItem(
            title = { Text(stringResource(R.string.spotify_select_sources)) },
            description = {
                Text(
                    if (state.hasSources) stringResource(R.string.spotify_available_count, state.sources.size)
                    else stringResource(R.string.spotify_no_sources)
                )
            },
            icon = painterResource(R.drawable.playlist_play),
            enabled = state.hasSources && state.progress == null,
            onClick = onSelectSources,
        ),
        Material3SettingsItem(
            title = { Text(stringResource(R.string.spotify_import_by_link)) },
            description = { Text(stringResource(R.string.spotify_import_by_link_desc)) },
            icon = painterResource(R.drawable.link),
            enabled = idle,
            onClick = onAddByLink,
        ),
        Material3SettingsItem(
            title = { Text(stringResource(R.string.spotify_import_selected)) },
            description = { Text(stringResource(R.string.spotify_selected_count, state.selectedSourceIds.size)) },
            icon = painterResource(R.drawable.playlist_add),
            enabled = state.canImport,
            onClick = { viewModel.importSelectedSources() },
        ),
        Material3SettingsItem(
            title = { Text(stringResource(R.string.spotify_refresh)) },
            description = { Text(stringResource(R.string.spotify_import_desc)) },
            icon = painterResource(R.drawable.sync),
            enabled = idle,
            onClick = { viewModel.loadSources() },
        ),
        Material3SettingsItem(
            title = { Text(stringResource(R.string.action_logout)) },
            description = { Text(stringResource(R.string.action_logout_desc)) },
            icon = painterResource(R.drawable.logout),
            enabled = idle,
            onClick = { viewModel.logout() },
        ),
    )
}

@Composable
private fun SpotifyImportDialogs(
    state: SpotifyImportUiState,
    viewModel: SpotifyImportViewModel,
    showSpotifyLogin: Boolean,
    showAddByLink: Boolean,
    showSpotifySources: Boolean,
    onDismissLogin: () -> Unit,
    onDismissAddByLink: () -> Unit,
    onDismissSources: () -> Unit,
) {
    if (showSpotifyLogin) {
        SpotifyLoginSheet(
            onDismiss = onDismissLogin,
            onCookiesCaptured = { spDc, spKey ->
                onDismissLogin()
                viewModel.connectWithCookies(spDc = spDc, spKey = spKey)
            },
        )
    }

    if (showAddByLink) {
        SpotifyAddByLinkDialog(
            enabled = !state.isLoading && state.progress == null,
            onDismiss = onDismissAddByLink,
            onAdd = { link ->
                onDismissAddByLink()
                viewModel.addPlaylistByUrl(link)
            },
        )
    }

    if (showSpotifySources && state.isAuthenticated) {
        SpotifySourcePickerSheet(
            state = state,
            onDismiss = onDismissSources,
            onToggleSource = viewModel::toggleSource,
            onSelectAll = viewModel::selectAllSources,
            onClearSelection = viewModel::clearSelection,
            onImport = {
                onDismissSources()
                viewModel.importSelectedSources()
            },
        )
    }

    state.errorMessage?.let { error ->
        SpotifyErrorDialog(
            message = error,
            onDismiss = { viewModel.dismissError() },
        )
    }

    state.summary?.let { summary ->
        SpotifyImportSummaryDialog(
            summary = summary,
            onDismiss = { viewModel.dismissSummary() },
        )
    }

    state.progress?.let { progress ->
        SpotifyImportProgressDialog(
            progress = progress,
            onCancel = { viewModel.cancelImport() },
        )
    }
}

@Composable
private fun SpotifyImportProgressDialog(
    progress: SpotifyImportProgressUi,
    onCancel: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onCancel,
        title = { Text(stringResource(R.string.spotify_import_in_progress)) },
        buttons = {
            TextButton(onClick = onCancel) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.spotify_import_progress_step, progress.sourceTitle, progress.completedSources, progress.totalSources, progress.matchedTracks, progress.totalTracks))
            LinearProgressIndicator(
                progress = { progress.percent.toFloat() / 100f },
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
            )
        }
    }
}

@Composable
fun SpotifyLoginSheet(
    onDismiss: () -> Unit,
    onCookiesCaptured: (spDc: String, spKey: String) -> Unit,
) {
    var containerView by remember { mutableStateOf<android.widget.FrameLayout?>(null) }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }
    var parentWebViewRef by remember { mutableStateOf<WebView?>(null) }
    var captured by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(iad1tya.echo.music.spotify.SpotifyAuth.LOGIN_URL) }
    var statusOverride by remember { mutableStateOf<String?>(null) }
    var facebookHomeRecoveries by remember { mutableIntStateOf(0) }

    fun returnToSpotifyLogin(clearSpotifyOnly: Boolean = false) {
        val parent = parentWebViewRef ?: return
        val container = containerView
        if (container != null) {
            for (index in container.childCount - 1 downTo 0) {
                val child = container.getChildAt(index) as? WebView ?: continue
                if (child !== parent) {
                    child.destroySpotifyLoginWebView()
                }
            }
        }
        activeWebView = parent
        if (clearSpotifyOnly) {
            clearSpotifySessionCookies(CookieManager.getInstance())
        }
        parent.loadUrl(iad1tya.echo.music.spotify.SpotifyAuth.LOGIN_URL)
    }

    DisposableEffect(Unit) {
        onDispose {
            containerView?.let { container ->
                for (index in container.childCount - 1 downTo 0) {
                    (container.getChildAt(index) as? WebView)?.destroySpotifyLoginWebView()
                }
            }
            activeWebView = null
            parentWebViewRef = null
            containerView = null
        }
    }

    val isOffSpotifyDomain = remember(currentUrl) {
        val host = runCatching { Uri.parse(currentUrl).host?.lowercase() }.getOrNull().orEmpty()
        host.isNotBlank() && host != "spotify.com" && !host.endsWith(".spotify.com")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        val current = activeWebView
                        val parent = parentWebViewRef
                        when {
                            current != null && current.canGoBack() -> current.goBack()
                            current != null && parent != null && current !== parent -> returnToSpotifyLogin()
                            else -> onDismiss()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.spotify_login_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = statusOverride ?: stringResource(R.string.spotify_waiting_for_login),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isOffSpotifyDomain) {
                        TextButton(
                            onClick = {
                                statusOverride = null
                                returnToSpotifyLogin()
                            },
                        ) {
                            Text("Spotify")
                        }
                    }
                    IconButton(onClick = { activeWebView?.reload() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload",
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                        )
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (loadProgress.coerceIn(5, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { context ->
                        val container = android.widget.FrameLayout(context)
                        containerView = container

                        lateinit var attachClients: (WebView, WebView) -> Unit
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)

                        fun captureCookies(url: String?): Boolean {
                            if (captured) return true
                            val cookies = readSpotifyCookies(cookieManager, url)
                            val spDc = cookies["sp_dc"].orEmpty()
                            if (spDc.isBlank()) return false
                            captured = true
                            cookieManager.flush()
                            onCookiesCaptured(spDc, cookies["sp_key"].orEmpty())
                            return true
                        }

                        fun maybeRecoverFromFacebookHome(url: String?, targetParent: WebView): Boolean {
                            if (captured || facebookHomeRecoveries >= 2) return false
                            if (!isFacebookLoggedInHomeUrl(url)) return false
                            if (!hasFacebookSessionCookie(cookieManager)) return false
                            facebookHomeRecoveries += 1
                            statusOverride = "Facebook signed in — tap Continue with Facebook to finish"
                            Log.d("GaanSpotifyWebView", "Detected Facebook home with active session; returning to Spotify login")
                            targetParent.post {
                                if (!captured) {
                                    returnToSpotifyLogin()
                                }
                            }
                            return true
                        }

                        attachClients = { targetWebView, parentWebView ->
                            cookieManager.setAcceptThirdPartyCookies(targetWebView, true)
                            targetWebView.configureSpotifyLoginWebView(context)
                            targetWebView.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean = shouldOverrideSpotifyLoginUrl(
                                    view = view,
                                    url = request.url?.toString(),
                                    captureCookies = ::captureCookies,
                                )

                                @Deprecated("Deprecated in Java")
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    url: String?,
                                ): Boolean = shouldOverrideSpotifyLoginUrl(
                                    view = view,
                                    url = url,
                                    captureCookies = ::captureCookies,
                                )

                                override fun onPageStarted(
                                    view: WebView,
                                    url: String?,
                                    favicon: android.graphics.Bitmap?,
                                ) {
                                    isLoading = true
                                    url?.let {
                                        currentUrl = it
                                        val host = runCatching { Uri.parse(it).host?.lowercase() }.getOrNull().orEmpty()
                                        if (host == "open.spotify.com") {
                                            statusOverride = null
                                        }
                                    }
                                    captureCookies(url)
                                }

                                override fun onPageFinished(
                                    view: WebView,
                                    url: String?,
                                ) {
                                    isLoading = false
                                    url?.let { currentUrl = it }
                                    if (!captureCookies(url)) {
                                        maybeRecoverFromFacebookHome(url, parentWebView)
                                    }
                                }
                            }
                            targetWebView.webChromeClient = SpotifyLoginWebChromeClient(
                                container = container,
                                parentWebView = parentWebView,
                                onProgressChangedCallback = { progress ->
                                    loadProgress = progress
                                    if (progress >= 100) isLoading = false
                                },
                                onConfigurePopup = { popup -> attachClients(popup, parentWebView) },
                                onActiveWebViewChanged = { active -> activeWebView = active },
                            )
                        }

                        val spotifyWebView = WebView(context).apply {
                            attachClients(this, this)
                            parentWebViewRef = this
                            activeWebView = this
                            // Clear only Spotify's own session cookies so Facebook/Google trusted-device
                            // cookies stay intact ("Continue as <Name>" works without verification loops).
                            clearSpotifySessionCookies(cookieManager)
                            loadUrl(iad1tya.echo.music.spotify.SpotifyAuth.LOGIN_URL)
                        }

                        container.addView(
                            spotifyWebView,
                            android.widget.FrameLayout.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                        container
                    },
                    update = { _ -> },
                )
            }
        }
    }
}

private fun buildSpotifyLoginUserAgent(context: Context): String {
    val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
    if (defaultUa.isBlank()) {
        return "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
    // Strip WebView markers while keeping the real Android device/Chrome UA so OAuth providers
    // don't see an Android-vs-Windows fingerprint mismatch (Facebook checkpoint) or `; wv)` block.
    return defaultUa
        .replace("; wv)", ")")
        .replace("Version/4.0 ", "")
}

private fun WebView.destroySpotifyLoginWebView() {
    stopLoading()
    webChromeClient = null
    webViewClient = WebViewClient()
    loadUrl("about:blank")
    (parent as? android.view.ViewGroup)?.removeView(this)
    destroy()
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
private fun WebView.configureSpotifyLoginWebView(context: Context) {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        loadsImagesAutomatically = true
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(true)
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        userAgentString = buildSpotifyLoginUserAgent(context)
    }
}

private class SpotifyLoginWebChromeClient(
    private val container: android.widget.FrameLayout,
    private val parentWebView: WebView,
    private val onProgressChangedCallback: (Int) -> Unit,
    private val onConfigurePopup: (WebView) -> Unit,
    private val onActiveWebViewChanged: (WebView) -> Unit,
) : WebChromeClient() {
    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onProgressChangedCallback(newProgress)
    }

    override fun onCreateWindow(
        view: WebView,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: android.os.Message,
    ): Boolean {
        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
        closePopupWebViews()

        val popupWebView = WebView(view.context)
        onConfigurePopup(popupWebView)

        container.addView(
            popupWebView,
            android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        popupWebView.bringToFront()
        popupWebView.requestFocus()
        onActiveWebViewChanged(popupWebView)
        transport.webView = popupWebView
        resultMsg.sendToTarget()
        return true
    }

    override fun onCloseWindow(window: WebView) {
        if (window !== parentWebView) {
            window.destroySpotifyLoginWebView()
        }
        val topRemaining = (container.childCount - 1 downTo 0)
            .asSequence()
            .mapNotNull { container.getChildAt(it) as? WebView }
            .firstOrNull()
            ?: parentWebView
        onActiveWebViewChanged(topRemaining)
    }

    private fun closePopupWebViews() {
        for (index in container.childCount - 1 downTo 0) {
            val child = container.getChildAt(index) as? WebView ?: continue
            if (child !== parentWebView) {
                child.destroySpotifyLoginWebView()
            }
        }
        onActiveWebViewChanged(parentWebView)
    }
}

private fun clearSpotifySessionCookies(cookieManager: CookieManager) {
    val domains = listOf(
        "https://accounts.spotify.com",
        "https://open.spotify.com",
        "https://spotify.com",
        "https://www.spotify.com",
    )
    val names = linkedSetOf(
        "sp_dc",
        "sp_key",
        "sp_t",
        "sp_landing",
        "sp_sso_csrf_token",
        "__Host-sp_csrf_sid",
        "__Secure-TPASESSION",
    )
    domains.forEach { origin ->
        cookieManager.getCookie(origin)
            ?.split(";")
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            ?.forEach { part ->
                val eq = part.indexOf('=')
                if (eq > 0) {
                    val name = part.substring(0, eq).trim()
                    if (name.isNotBlank()) names.add(name)
                }
            }
    }
    val epoch = "Thu, 01 Jan 1970 00:00:00 GMT"
    names.forEach { name ->
        if (name.startsWith("__Host-") || name.startsWith("__Secure-")) {
            cookieManager.setCookie("https://accounts.spotify.com", "$name=; Path=/; Secure; Expires=$epoch; Max-Age=0")
            cookieManager.setCookie("https://open.spotify.com", "$name=; Path=/; Secure; Expires=$epoch; Max-Age=0")
        } else {
            cookieManager.setCookie("https://open.spotify.com", "$name=; Domain=.spotify.com; Path=/; Secure; Expires=$epoch; Max-Age=0")
            cookieManager.setCookie("https://accounts.spotify.com", "$name=; Path=/; Expires=$epoch; Max-Age=0")
        }
    }
    cookieManager.flush()
}

private fun isFacebookLoggedInHomeUrl(url: String?): Boolean {
    val uri = runCatching { Uri.parse(url ?: return false) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val isFacebookHost = host == "facebook.com" ||
        host == "www.facebook.com" ||
        host == "m.facebook.com" ||
        host == "mbasic.facebook.com" ||
        host == "touch.facebook.com" ||
        host == "web.facebook.com"
    if (!isFacebookHost) return false

    val path = (uri.path ?: "/").lowercase().trimEnd('/')
    val query = (uri.encodedQuery ?: "").lowercase()

    val protectedMarkers = listOf(
        "oauth",
        "login",
        "checkpoint",
        "two_step",
        "two_factor",
        "challenge",
        "consent",
        "recover",
        "device-based",
        "cookie",
        "privacy",
        "help",
        "dialog",
    )
    if (protectedMarkers.any { marker -> path.contains(marker) }) return false
    if (query.contains("client_id=") ||
        query.contains("redirect_uri=") ||
        query.contains("oauth") ||
        query.contains("checkpoint") ||
        query.contains("next=")
    ) {
        return false
    }

    return path.isEmpty() || path == "/home.php" || path == "/index.php"
}

private fun hasFacebookSessionCookie(cookieManager: CookieManager): Boolean {
    val origins = listOf(
        "https://www.facebook.com",
        "https://m.facebook.com",
        "https://facebook.com",
    )
    return origins.any { origin ->
        val cookie = cookieManager.getCookie(origin).orEmpty()
        cookie.split(";").any { part ->
            val trimmed = part.trim()
            trimmed.startsWith("c_user=") && trimmed.substringAfter("c_user=").isNotBlank()
        }
    }
}

private fun shouldOverrideSpotifyLoginUrl(
    view: WebView,
    url: String?,
    captureCookies: (String?) -> Boolean,
): Boolean {
    if (captureCookies(url)) return true

    val targetUrl = url?.takeIf(String::isNotBlank) ?: return false
    if (targetUrl.isWebViewLoadableUrl()) return false

    targetUrl.intentBrowserFallbackUrl()?.let { fallbackUrl -> view.loadUrl(fallbackUrl) }
    return true
}

private fun String.isWebViewLoadableUrl(): Boolean {
    val scheme = runCatching { Uri.parse(this).scheme?.lowercase() }.getOrNull()
    return scheme == "http" ||
            scheme == "https" ||
            scheme == "javascript" ||
            scheme == "data" ||
            scheme == "blob"
}

private fun String.intentBrowserFallbackUrl(): String? =
    runCatching { android.content.Intent.parseUri(this, android.content.Intent.URI_INTENT_SCHEME) }
        .getOrNull()
        ?.getStringExtra("browser_fallback_url")
        ?.takeIf { it.isWebViewLoadableUrl() }

private fun readSpotifyCookies(
    cookieManager: CookieManager,
    currentUrl: String?,
): Map<String, String> {
    val urls = linkedSetOf(
        "https://open.spotify.com",
        "https://accounts.spotify.com",
        "https://spotify.com",
    )
    currentUrl?.toSpotifyCookieOrigin()?.let(urls::add)
    val cookies = linkedMapOf<String, String>()
    cookieManager.flush()
    urls.forEach { url ->
        cookieManager.getCookie(url)
            ?.split(";")
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            ?.forEach { part ->
                val separator = part.indexOf('=')
                if (separator <= 0) return@forEach
                val key = part.substring(0, separator).trim()
                val value = part.substring(separator + 1).trim()
                if (key.isNotBlank()) {
                    cookies[key] = value
                }
            }
    }
    return cookies
}

private fun String.toSpotifyCookieOrigin(): String? {
    val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (host != "spotify.com" && !host.endsWith(".spotify.com")) return null
    val scheme = uri.scheme
        ?.takeIf { it.equals("https", ignoreCase = true) || it.equals("http", ignoreCase = true) }
        ?: "https"
    return "$scheme://$host"
}

@Composable
private fun SpotifyAddByLinkDialog(
    enabled: Boolean,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var link by remember { mutableStateOf("") }

    DefaultDialog(
        onDismiss = onDismiss,
        title = { Text(stringResource(R.string.spotify_import_by_link)) },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
            TextButton(
                onClick = { onAdd(link) },
                enabled = enabled && link.isNotBlank(),
            ) {
                Text(stringResource(R.string.spotify_add))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.spotify_import_by_link_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.spotify_import_by_link_hint)) },
            )
        }
    }
}

@Composable
private fun SpotifySourcePickerSheet(
    state: SpotifyImportUiState,
    onDismiss: () -> Unit,
    onToggleSource: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onImport: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        modifier = Modifier.fillMaxHeight(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.spotify_select_sources),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.spotify_selected_count, state.selectedSourceIds.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onClearSelection,
                ) {
                    Text(stringResource(R.string.spotify_clear_selection))
                }
                TextButton(
                    onClick = onSelectAll,
                ) {
                    Text(stringResource(R.string.spotify_select_all))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 6.dp),
            ) {
                items(
                    items = state.sources,
                    key = { it.id },
                    contentType = { it.type },
                ) { source ->
                    SpotifySourceRow(
                        source = source,
                        selected = source.id in state.selectedSourceIds,
                        onClick = { onToggleSource(source.id) },
                    )
                }
            }

            Button(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                enabled = state.canImport,
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.spotify_import_selected))
            }
        }
    }
}

@Composable
private fun SpotifySourceRow(
    source: SpotifyImportSourceUi,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val subtitle = when {
        source.subtitle.isNotBlank() -> source.subtitle
        source.type == SpotifyImportSourceType.LIKED_SONGS -> stringResource(R.string.spotify_liked_songs_desc)
        else -> stringResource(R.string.spotify_account)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SpotifySourceThumbnail(source)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = source.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = source.trackCount?.let { stringResource(R.string.spotify_track_count, it) } ?: subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Checkbox(
                checked = selected,
                onCheckedChange = { onClick() },
            )
        }
    }
}

@Composable
private fun SpotifySourceThumbnail(source: SpotifyImportSourceUi) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!source.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = source.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(
                    if (source.type == SpotifyImportSourceType.LIKED_SONGS) {
                        R.drawable.favorite
                    } else {
                        R.drawable.playlist_play
                    },
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun SpotifyErrorDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        title = { Text("Import failed") },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SpotifyImportSummaryDialog(
    summary: SpotifyImportSummaryUi,
    onDismiss: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        title = { Text(stringResource(R.string.spotify_import_complete)) },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(
                    R.string.spotify_import_summary,
                    summary.sourceCount,
                    summary.importedTracks,
                    summary.failedTracks,
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            summary.sources.forEach { source ->
                Text(
                    text = stringResource(
                        R.string.spotify_source_summary,
                        source.title,
                        source.importedTracks,
                        source.totalTracks,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
