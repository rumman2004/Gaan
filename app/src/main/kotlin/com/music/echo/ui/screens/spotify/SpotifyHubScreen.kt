@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package iad1tya.echo.music.ui.screens.spotify

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.spotify.LiveSpotifyPlaylistSummary
import iad1tya.echo.music.spotify.LiveSpotifyRepository
import iad1tya.echo.music.spotify.SpotifyAuth
import iad1tya.echo.music.viewmodels.LiveSpotifyViewModel
import java.net.URLEncoder

private val SpotifyGreen = Color(0xFF1ED760)

@Composable
fun SpotifyHubScreen(
    navController: NavController,
    viewModel: LiveSpotifyViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val session by viewModel.session.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()

    var showLoginDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    val heroCovers = remember(playlists) {
        playlists.filter { !it.isLikedSongs && !it.thumbnailUrl.isNullOrBlank() }
            .mapNotNull { it.thumbnailUrl }
    }

    fun navigateToPlaylist(id: String) {
        val encoded = URLEncoder.encode(id, "UTF-8")
        navController.navigate("spotify_playlist/$encoded")
    }

    val insets = LocalPlayerAwareWindowInsets.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = ((maxWidth - 32.dp) / 166.dp).toInt().coerceAtLeast(2)
        val playlistRows = remember(playlists, columnCount) { playlists.chunked(columnCount) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(
                bottom = insets.asPaddingValues().calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "spotify_hero") {
                SpotifyCollectionHero(
                    isConnected = session.isConnected,
                    accountName = session.accountName,
                    avatarUrl = session.accountAvatarUrl,
                    problem = session.problem,
                    covers = heroCovers,
                    playlistCount = playlists.size,
                    isLoading = isLoading,
                    onConnect = { showLoginDialog = true },
                    onRefresh = { viewModel.refreshPlaylists(forceRefresh = true) },
                    onDisconnect = { showDisconnectConfirm = true },
                    onPasteLink = { showLinkDialog = true },
                )
            }

            if (!error.isNullOrBlank()) {
                item(key = "spotify_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = error.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            if (session.isConnected && session.problem.isNullOrBlank()) {
                if (playlists.isNotEmpty()) {
                    items(
                        items = playlistRows,
                        key = { row -> row.joinToString("_") { it.id } },
                    ) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { item ->
                                SpotifyCoverTile(
                                    item = item,
                                    onClick = { navigateToPlaylist(item.id) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val url = if (item.isLikedSongs) {
                                            "https://open.spotify.com/collection/tracks"
                                        } else {
                                            "https://open.spotify.com/playlist/${item.id}"
                                        }
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columnCount - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else if (isLoading) {
                    item(key = "spotify_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = SpotifyGreen)
                        }
                    }
                }
            }

            item(key = "spotify_footer") {
                Text(
                    text = if (session.isConnected) {
                        "Tap any playlist to stream tracks directly against YouTube Music without pre-importing."
                    } else {
                        "Songs play from YouTube Music, matched automatically by title, artist, and duration. Credentials stay encrypted on this device."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // Back button floating cleanly above hero
        IconButton(
            onClick = navController::navigateUp,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top + WindowInsetsSides.Start))
                .padding(start = 12.dp, top = 8.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f)),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    if (showLoginDialog) {
        iad1tya.echo.music.ui.screens.SpotifyLoginSheet(
            onDismiss = { showLoginDialog = false },
            onCookiesCaptured = { spDc, spKey ->
                showLoginDialog = false
                viewModel.connectWithCookies(spDc = spDc, spKey = spKey)
            },
        )
    }

    if (showLinkDialog) {
        var linkText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Open Spotify Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste any Spotify playlist URL or spotify.link shortlink to play it live in GAAN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        label = { Text("Spotify playlist link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val raw = linkText
                        showLinkDialog = false
                        viewModel.openPlaylistByLink(raw) { id -> navigateToPlaylist(id) }
                    },
                    enabled = linkText.isNotBlank(),
                ) {
                    Text("Open")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDisconnectConfirm) {
        AlertDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            title = { Text("Disconnect Spotify?") },
            text = {
                Text("Your Spotify session on this device will be removed. Already saved GAAN playlists won't be affected.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisconnectConfirm = false
                        viewModel.disconnect()
                    }
                ) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SpotifyCollectionHero(
    isConnected: Boolean,
    accountName: String,
    avatarUrl: String?,
    problem: String?,
    covers: List<String>,
    playlistCount: Int,
    isLoading: Boolean,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onPasteLink: () -> Unit,
) {
    val wallTransition = rememberInfiniteTransition(label = "SpotifyWallShift")
    val shiftFraction by wallTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "WallDrift",
    )

    val surfaceBg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0A0D))
            .clip(RoundedCornerShape(bottomStart = 0.dp, bottomEnd = 0.dp)),
    ) {
        // Drifting tilted multi-row cover wall (matching Gaan IOS CollectionHero)
        if (covers.isNotEmpty()) {
            val padded = remember(covers) {
                List(24) { idx -> covers[idx % covers.size] }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.55f)
                    .graphicsLayer {
                        rotationZ = -7f
                        scaleX = 1.25f
                        scaleY = 1.25f
                    },
            ) {
                for (r in 0 until 3) {
                    val dir = if (r % 2 == 0) -1f else 1f
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer {
                            translationX = dir * shiftFraction * 180f - (if (dir > 0) 140f else 0f)
                        },
                    ) {
                        for (c in 0 until 10) {
                            val src = padded[(r * 8 + c) % padded.size]
                            AsyncImage(
                                model = src,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                    }
                }
            }
        }

        // Scrim & Spotify Green Ambient Light
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x590A0A0D),
                        0.58f to Color(0xB80A0A0D),
                        1f to surfaceBg,
                    )
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(SpotifyGreen.copy(alpha = 0.28f), Color.Transparent),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .padding(start = 18.dp, end = 18.dp, top = 72.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_spotify_waves),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = when {
                        !isConnected -> "Not connected"
                        !problem.isNullOrBlank() -> "Needs reconnecting"
                        accountName.isNotBlank() -> "Connected as $accountName"
                        else -> "Connected"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.90f),
                )
            }

            Text(
                text = "Spotify",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1).sp,
                ),
                color = Color.White,
            )

            Text(
                text = when {
                    !problem.isNullOrBlank() -> problem
                    isConnected -> "$playlistCount ${if (playlistCount == 1) "playlist" else "playlists"} matched to Gaan Music"
                    else -> "Sign in to Spotify to view your playlists and Liked Songs matched live."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.80f),
            )

            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isConnected || !problem.isNullOrBlank()) {
                    Button(
                        onClick = onConnect,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0A0A0D),
                        ),
                    ) {
                        Text(
                            text = if (isConnected) "Reconnect Spotify" else "Connect Spotify",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Button(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0A0A0D),
                        ),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isLoading) "Refreshing…" else "Refresh", fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = onDisconnect,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Disconnect", fontWeight = FontWeight.SemiBold)
                    }
                }

                IconButton(
                    onClick = onPasteLink,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = "Open Spotify Link",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyCoverTile(
    item: LiveSpotifyPlaylistSummary,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            when {
                item.isLikedSongs -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.favorite),
                            contentDescription = "Liked on Spotify",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }

                !item.thumbnailUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = when {
                item.isLikedSongs -> "Liked on Spotify"
                item.owner.isNotBlank() -> "By ${item.owner}"
                item.trackCount != null -> "${item.trackCount} songs"
                else -> "Playlist"
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

