package iad1tya.echo.music.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.db.entities.ArtistEntity
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.db.entities.SongEntity
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.playback.queues.ListQueue
import iad1tya.echo.music.stats.ReplayDayStat
import iad1tya.echo.music.stats.ReplayFormat
import iad1tya.echo.music.stats.ReplayPeriod
import iad1tya.echo.music.stats.ReplayStoryCardExporter
import iad1tya.echo.music.stats.ReplaySummaryUi
import iad1tya.echo.music.stats.ReplayUiAlbum
import iad1tya.echo.music.stats.ReplayUiArtist
import iad1tya.echo.music.stats.ReplayUiSong
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.menu.SongMenu
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.viewmodels.StatsViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sign

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    navController: NavController,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val menuState = LocalMenuState.current
    val coroutineScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current ?: return

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    val period by viewModel.period.collectAsState()
    val archiveMonthOffset by viewModel.archiveMonthOffset.collectAsState()
    val oldestMonthOffset by viewModel.oldestMonthOffset.collectAsState()
    val summary by viewModel.replaySummary.collectAsState()
    val allTimeDays by viewModel.allTimeDays.collectAsState()
    val allTimeStats by viewModel.allTimeStats.collectAsState()
    val calMonthOffset by viewModel.calMonthOffset.collectAsState()
    val selectedDayTip by viewModel.selectedDayTip.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    var showAllSongs by rememberSaveable { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showShareModal by remember { mutableStateOf(false) }

    val topSong = summary.songs.firstOrNull()
    val topAlbum = summary.albums.firstOrNull()
    var coverPalettePair by remember { mutableStateOf(Color(0xFF3E3554) to Color(0xFF8B6CE8)) }

    LaunchedEffect(topSong?.thumb) {
        coverPalettePair = ReplayFormat.extractReplayColors(context, topSong?.thumb)
    }

    val washColor by animateColorAsState(
        targetValue = coverPalettePair.first,
        animationSpec = tween(durationMillis = 550),
        label = "ReplayWashColor",
    )
    val accentColor by animateColorAsState(
        targetValue = coverPalettePair.second,
        animationSpec = tween(durationMillis = 550),
        label = "ReplayAccentColor",
    )

    val listState = rememberLazyListState()
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val replaySongIds = remember(summary.songs) { summary.songs.mapTo(HashSet()) { it.id } }
    val isReplayPlaying = isPlaying && mediaMetadata?.id in replaySongIds

    val playReplayAt: (Int) -> Unit = { startIdx ->
        val queueItems = summary.songs.take(50).map { it.toReplayMediaMetadata().toMediaItem() }
        if (queueItems.isNotEmpty()) {
            playerConnection.playQueue(
                ListQueue(
                    title = "Replay · ${summary.periodSubtitle}",
                    items = queueItems,
                    startIndex = startIdx.coerceIn(0, queueItems.lastIndex),
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top)),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    top = 64.dp,
                    bottom = windowInsets.asPaddingValues().calculateBottomPadding() + 28.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "period_pills") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReplayPeriodPills(
                            selected = period,
                            archiveMonthOffset = archiveMonthOffset,
                            onSelect = {
                                showAllSongs = false
                                viewModel.selectPeriod(it)
                            },
                        )
                        if (period == ReplayPeriod.LAST_MONTH) {
                            ArchiveMonthNavigatorRow(
                                archiveMonthOffset = archiveMonthOffset,
                                oldestMonthOffset = oldestMonthOffset,
                                onStep = { delta ->
                                    showAllSongs = false
                                    viewModel.stepArchiveMonth(delta)
                                },
                            )
                        }
                    }
                }

                if (!summary.hasData) {
                    item(key = "empty_state") {
                        ReplayEmptyStateCard(period = period)
                    }
                    if (allTimeDays.values.any { it > 0L }) {
                        item(key = "activity_calendar_card") {
                            ReplayActivityCalendarCard(
                                summary = summary,
                                allTimeDays = allTimeDays,
                                calMonthOffset = calMonthOffset,
                                oldestMonthOffset = oldestMonthOffset,
                                archiveMonthOffset = archiveMonthOffset,
                                selectedDayTip = selectedDayTip,
                                accentColor = accentColor,
                                onStepMonth = viewModel::stepCalendarMonth,
                                onSelectDayTip = viewModel::setSelectedDayTip,
                                onOpenMonthReplay = { offset ->
                                    showAllSongs = false
                                    viewModel.openArchiveMonth(offset)
                                },
                            )
                        }
                    }
                } else {
                    item(key = "hero_card") {
                        ReplayHeroVinylCard(
                            summary = summary,
                            washColor = washColor,
                            accentColor = accentColor,
                            sleeveUrl = topAlbum?.thumb ?: topSong?.thumb,
                            labelUrl = topSong?.thumb,
                            isReplayPlaying = isReplayPlaying,
                            onPlayReplay = { playReplayAt(0) },
                            onShareCard = { showShareModal = true },
                        )
                    }

                    item(key = "liner_notes") {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            summary.artists.firstOrNull()?.let { topArtist ->
                                TopArtistSpotlightCard(
                                    artist = topArtist,
                                    onClick = {
                                        val cleanName = ReplayFormat.cleanArtistName(topArtist.name)
                                        val id = topArtist.artistId?.takeIf {
                                            it.isNotBlank() && !it.startsWith("LA") && !it.startsWith("replay_")
                                        }
                                        if (id != null) {
                                            navController.navigate("artist/${Uri.encode(id)}")
                                        } else {
                                            navController.navigate("artist/${Uri.encode("name_$cleanName")}")
                                        }
                                    },
                                )
                            }
                            summary.peakHour?.let { peak ->
                                ListeningHourCurveCard(
                                    peakHour = peak,
                                    hours = summary.hours,
                                )
                            }
                        }
                    }

                    if (summary.songs.isNotEmpty()) {
                        item(key = "top_songs_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Top songs",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                if (summary.songs.size > 10) {
                                    Text(
                                        text = if (showAllSongs) "Show top 10" else "See all ${min(50, summary.songs.size)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = accentColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showAllSongs = !showAllSongs }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        val visibleSongs = summary.songs.take(if (showAllSongs) 50 else 10)
                        val maxTrackMs = summary.songs.firstOrNull()?.ms?.coerceAtLeast(1L) ?: 1L
                        itemsIndexed(
                            items = visibleSongs,
                            key = { _, song -> "replay_song_${song.id}" },
                        ) { index, song ->
                            ReplayTopSongRow(
                                rank = index + 1,
                                song = song,
                                topMs = maxTrackMs,
                                accentColor = accentColor,
                                isActive = song.id == mediaMetadata?.id,
                                isPlaying = isPlaying,
                                onClick = {
                                    if (song.id == mediaMetadata?.id) {
                                        playerConnection.togglePlayPause()
                                    } else {
                                        playReplayAt(index)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val menuSong = song.toMenuSong()
                                    menuState.show {
                                        SongMenu(
                                            originalSong = menuSong,
                                            navController = navController,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                            )
                        }
                    }

                    if (summary.artists.isNotEmpty()) {
                        item(key = "top_artists_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Top artists",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    itemsIndexed(
                                        items = summary.artists.take(12),
                                        key = { _, artist -> "replay_artist_${artist.name.lowercase()}" },
                                    ) { index, artist ->
                                        ReplayTopArtistCircle(
                                            rank = index + 1,
                                            artist = artist,
                                            onClick = {
                                                val cleanName = ReplayFormat.cleanArtistName(artist.name)
                                                val id = artist.artistId?.takeIf {
                                                    it.isNotBlank() && !it.startsWith("LA") && !it.startsWith("replay_")
                                                }
                                                if (id != null) {
                                                    navController.navigate("artist/${Uri.encode(id)}")
                                                } else {
                                                    navController.navigate("artist/${Uri.encode("name_$cleanName")}")
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (summary.albums.isNotEmpty()) {
                        item(key = "top_albums_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Top albums",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    itemsIndexed(
                                        items = summary.albums.take(12),
                                        key = { _, album -> "replay_album_${album.name.lowercase()}_${album.artist.lowercase()}" },
                                    ) { index, album ->
                                        ReplayTopAlbumTile(
                                            rank = index + 1,
                                            album = album,
                                            onClick = {
                                                val id = album.albumId
                                                if (!id.isNullOrBlank()) {
                                                    navController.navigate("album/$id")
                                                } else {
                                                    val q = listOf(album.name, album.artist).filter { it.isNotBlank() }.joinToString(" ")
                                                    navController.navigate("search/${Uri.encode(q)}")
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "activity_calendar_card") {
                        ReplayActivityCalendarCard(
                            summary = summary,
                            allTimeDays = allTimeDays,
                            calMonthOffset = calMonthOffset,
                            oldestMonthOffset = oldestMonthOffset,
                            archiveMonthOffset = archiveMonthOffset,
                            selectedDayTip = selectedDayTip,
                            accentColor = accentColor,
                            onStepMonth = viewModel::stepCalendarMonth,
                            onSelectDayTip = viewModel::setSelectedDayTip,
                            onOpenMonthReplay = { offset ->
                                showAllSongs = false
                                viewModel.openArchiveMonth(offset)
                            },
                        )
                    }
                }
            }
        }

        // Compact Top AppBar with title & subtitle (no wasted blank space above heading)
        TopAppBar(
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Replay",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp,
                        ),
                    )
                    Text(
                        text = summary.periodSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            windowInsets = WindowInsets.statusBars,
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                    )
                }
            },
            actions = {
                IconButton(onClick = viewModel::refresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Replay",
                    )
                }
                IconButton(onClick = { showHistorySheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.history),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
            ),
        )

        if (showHistorySheet) {
            ActivityHistoryBottomSheet(
                onDismiss = { showHistorySheet = false },
                totalPlayTimeMs = summary.totalMs,
                allTimePlayTimeMs = allTimeStats.totalMs,
                uniqueSongs = summary.uniqueSongs,
                uniqueArtists = summary.uniqueArtists,
                uniqueAlbums = summary.uniqueAlbums,
                periodLabel = summary.periodSubtitle,
            )
        }

        if (showShareModal) {
            ReplayShareStoryModal(
                summary = summary,
                washColor = washColor,
                accentColor = accentColor,
                onDismiss = { showShareModal = false },
            )
        }
    }
}

@Composable
private fun ReplayPeriodPills(
    selected: ReplayPeriod,
    archiveMonthOffset: Int = 1,
    onSelect: (ReplayPeriod) -> Unit,
) {
    val shortMonthYearFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReplayPeriod.entries.forEach { period ->
            val isSelected = period == selected
            val pillLabel = if (period == ReplayPeriod.LAST_MONTH && isSelected && archiveMonthOffset > 1) {
                YearMonth.now().minusMonths(archiveMonthOffset.toLong()).format(shortMonthYearFmt)
            } else {
                period.label
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentColor = if (isSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelect(period) },
            ) {
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun ArchiveMonthNavigatorRow(
    archiveMonthOffset: Int,
    oldestMonthOffset: Int,
    onStep: (Int) -> Unit,
) {
    val ym = YearMonth.now().minusMonths(archiveMonthOffset.toLong())
    val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    val canBack = archiveMonthOffset < oldestMonthOffset.coerceAtLeast(1)
    val canForward = archiveMonthOffset > 1
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(enabled = canBack, onClick = { onStep(1) }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Older month")
            }
            Text(
                text = ym.format(fmt),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            IconButton(enabled = canForward, onClick = { onStep(-1) }) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Newer month")
            }
        }
    }
}

@Composable
private fun ReplayEmptyStateCard(period: ReplayPeriod) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 42.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(38.dp),
            )
            Text(
                text = "Nothing on this record yet",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (period == ReplayPeriod.WEEK) {
                    "Your week fills in as you listen — every song counts here."
                } else {
                    "Play something first — Replay fills in automatically from local & cloud listening."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ReplayHeroVinylCard(
    summary: ReplaySummaryUi,
    washColor: Color,
    accentColor: Color,
    sleeveUrl: String?,
    labelUrl: String?,
    isReplayPlaying: Boolean,
    onPlayReplay: () -> Unit,
    onShareCard: () -> Unit,
) {
    val animatedMinutes by animateIntAsState(
        targetValue = summary.minutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "HeroMinutes",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "VinylSpin")
    val discRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "VinylAngle",
    )

    val facts = buildList {
        add("${String.format("%,d", summary.plays)} ${if (summary.plays == 1L) "play" else "plays"}")
        add("${summary.activeDays} ${if (summary.activeDays == 1) "day" else "days"}")
        when {
            summary.currentStreak > 0 -> {
                val bestNote = if (summary.longestStreak > summary.currentStreak) " (best ${summary.longestStreak})" else ""
                add("🔥 ${summary.currentStreak}-day streak$bestNote")
            }
            summary.longestStreak > 1 -> add("${summary.longestStreak}-day best streak")
        }
    }.joinToString(" · ")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        washColor.copy(alpha = 0.96f),
                        accentColor.copy(alpha = 0.58f),
                        Color(0xFF14121B),
                    ),
                )
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "MINUTES LISTENED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                        ),
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        text = String.format("%,d", animatedMinutes),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp,
                        ),
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = facts,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Spacer(Modifier.width(12.dp))

                // Vinyl Disc peeking out of Album Sleeve
                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(92.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(84.dp)
                            .graphicsLayer {
                                rotationZ = if (isReplayPlaying) discRotation else 14f
                            }
                            .clip(CircleShape)
                            .background(Color(0xFF121216))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .border(0.7.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                        )
                        if (!labelUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = labelUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF121216))
                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 10.dp,
                        color = Color(0xFF1E1E24),
                        modifier = Modifier.size(88.dp),
                    ) {
                        if (!sleeveUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = sleeveUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPlayReplay,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF111115),
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isReplayPlaying) "Playing Replay" else "Play Replay",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }

                FilledTonalButton(
                    onClick = onShareCard,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Share Story Card",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopArtistSpotlightCard(
    artist: ReplayUiArtist,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "TOP ARTIST",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ArtistAvatarThumb(
                    url = artist.thumb,
                    sizeDp = 70,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${ReplayFormat.fmtHours(artist.ms)} · ${artist.plays} ${if (artist.plays == 1L) "play" else "plays"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ListeningHourCurveCard(
    peakHour: Int,
    hours: List<Long>,
) {
    val skyColor = ReplayFormat.skyColorAt(peakHour)
    val totalHourMs = hours.sum().coerceAtLeast(1L)
    val pct = ((hours.getOrNull(peakHour) ?: 0L) * 100.0 / totalHourMs).toInt().coerceAtLeast(1)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        skyColor,
                        skyColor.copy(alpha = 0.72f),
                    ),
                )
            )
            .padding(18.dp),
    ) {
        Column {
            Text(
                text = "YOUR HOUR",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                ),
                color = Color.White.copy(alpha = 0.74f),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = ReplayFormat.hourLabel(peakHour),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = Color.White,
                )
                Text(
                    text = "$pct% of your listening",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            SteffenDayCurve(
                hours = hours,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(0, 6, 12, 18).forEach { h ->
                    Text(
                        text = ReplayFormat.hourLabel(h),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SteffenDayCurve(
    hours: List<Long>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val safeHours = if (hours.size == 24) hours else List(24) { hours.getOrNull(it) ?: 0L }
        val maxVal = safeHours.maxOrNull()?.coerceAtLeast(1L)?.toFloat() ?: 1f

        val pts = safeHours.mapIndexed { idx, ms ->
            val x = ((idx + 0.5f) / 24f) * w
            val y = h - 4f - (ms / maxVal) * (h - 14f)
            Offset(x, y)
        }

        val n = pts.size
        val step = pts[1].x - pts[0].x
        val slopes = FloatArray(n - 1) { i -> (pts[i + 1].y - pts[i].y) / step.coerceAtLeast(1f) }
        val tangents = FloatArray(n) { i ->
            when (i) {
                0 -> slopes[0]
                n - 1 -> slopes[n - 2]
                else -> {
                    val s0 = slopes[i - 1]
                    val s1 = slopes[i]
                    if (sign(s0) != sign(s1)) {
                        0f
                    } else {
                        val avgAbs = abs(s0 + s1) / 4f
                        sign(s0) * minOf(abs(s0), abs(s1), avgAbs) * 2f
                    }
                }
            }
        }

        fun clampY(v: Float): Float = v.coerceIn(3f, h - 3f)

        val linePath = Path().apply {
            moveTo(0f, pts[0].y)
            lineTo(pts[0].x, pts[0].y)
            for (i in 0 until n - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                cubicTo(
                    p0.x + step / 3f,
                    clampY(p0.y + tangents[i] * step / 3f),
                    p1.x - step / 3f,
                    clampY(p1.y - tangents[i + 1] * step / 3f),
                    p1.x,
                    p1.y,
                )
            }
            lineTo(w, pts[n - 1].y)
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = linePath,
            color = Color.White.copy(alpha = 0.94f),
            style = Stroke(width = 5f, cap = StrokeCap.Round),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplayTopSongRow(
    rank: Int,
    song: ReplayUiSong,
    topMs: Long,
    accentColor: Color,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val pct = ((song.ms.toFloat() / topMs.coerceAtLeast(1L).toFloat()).coerceIn(0.06f, 1f))
    val containerColor = if (isActive) {
        accentColor.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = rank.toString().padStart(2, '0'),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (rank == 1 || isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(24.dp),
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (!song.thumb.isNullOrBlank()) {
                    AsyncImage(
                        model = song.thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = ReplayFormat.shortTitle(song.title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artist.isNotBlank()) {
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(pct)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isActive && isPlaying) "Playing" else ReplayFormat.fmtHours(song.ms),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${song.plays} ${if (song.plays == 1L) "play" else "plays"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReplayTopArtistCircle(
    rank: Int,
    artist: ReplayUiArtist,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ArtistAvatarThumb(
            url = artist.thumb,
            sizeDp = 96,
        )
        Text(
            text = "$rank. ${artist.name}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = ReplayFormat.fmtHours(artist.ms),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReplayTopAlbumTile(
    rank: Int,
    album: ReplayUiAlbum,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(128.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!album.thumb.isNullOrBlank()) {
                AsyncImage(
                    model = album.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.MusicNote, contentDescription = null)
            }
        }
        Text(
            text = "$rank. ${album.name}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = ReplayFormat.fmtHours(album.ms),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ArtistAvatarThumb(
    url: String?,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size((sizeDp / 2).dp),
            )
        }
    }
}

@Composable
private fun ReplayActivityCalendarCard(
    summary: ReplaySummaryUi,
    allTimeDays: Map<String, Long>,
    calMonthOffset: Int,
    oldestMonthOffset: Int,
    archiveMonthOffset: Int,
    selectedDayTip: String?,
    accentColor: Color,
    onStepMonth: (Int) -> Unit,
    onSelectDayTip: (String?) -> Unit,
    onOpenMonthReplay: (Int) -> Unit,
) {
    val today = LocalDate.now()
    val wide = summary.period == ReplayPeriod.YEAR || summary.period == ReplayPeriod.ALL
    val calMonth = YearMonth.from(today).minusMonths(calMonthOffset.toLong())
    val (rangeStart, rangeEnd) = when (summary.period) {
        ReplayPeriod.YEAR -> LocalDate.of(today.year, 1, 1) to LocalDate.of(today.year, 12, 31)
        ReplayPeriod.ALL -> today.minusDays(364) to today
        else -> calMonth.atDay(1) to calMonth.atEndOfMonth()
    }
    val daySource = if (wide) summary.days else allTimeDays
    val weeks = remember(rangeStart, rangeEnd, daySource, today) {
        ReplayFormat.calendarWeeks(rangeStart, rangeEnd, daySource, today)
    }
    val allCells = weeks.flatten()
    val calMax = allCells.filter { it.inRange && !it.ahead }.maxOfOrNull { it.ms }?.coerceAtLeast(1L) ?: 1L
    val bestDay = if (summary.period == ReplayPeriod.ALL) summary.biggestDay ?: ReplayFormat.biggestDay(allCells) else ReplayFormat.biggestDay(allCells)
    val dayTipFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    val monthHeaderFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    val shortMonthYearFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
    val shortMonthFmt = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    val calMonthHasListening = allCells.any { it.inRange && !it.ahead && it.ms > 0L }
    val showOpenMonthBtn = !wide &&
        calMonthOffset > 0 &&
        calMonthHasListening &&
        (summary.period != ReplayPeriod.LAST_MONTH || calMonthOffset != archiveMonthOffset)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MilestoneStatCell(value = summary.uniqueSongs, label = "Songs")
                MilestoneStatCell(value = summary.uniqueArtists, label = "Artists")
                MilestoneStatCell(value = summary.uniqueAlbums, label = "Albums")
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Listening calendar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                bestDay?.let { (date, ms) ->
                    Text(
                        text = "Biggest day: ${date.format(dayTipFmt)} (${ReplayFormat.fmtHours(ms)})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            if (!wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        enabled = calMonthOffset < oldestMonthOffset.coerceAtLeast(1),
                        onClick = { onStepMonth(1) },
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = calMonth.format(monthHeaderFmt),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        if (showOpenMonthBtn) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = accentColor.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenMonthReplay(calMonthOffset) },
                            ) {
                                Text(
                                    text = "View ${calMonth.format(shortMonthYearFmt)} stats",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        enabled = calMonthOffset > 0,
                        onClick = { onStepMonth(-1) },
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }

                // Weekday header row (Mon .. Sun)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { dayName ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Full-width month calendar rows (7 days per week)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            week.forEach { cell ->
                                MonthCalendarDayTile(
                                    cell = cell,
                                    today = today,
                                    maxMs = calMax,
                                    isBest = bestDay?.first == cell.date && cell.inRange,
                                    accentColor = accentColor,
                                    onClick = {
                                        if (cell.inRange && !cell.ahead) {
                                            val desc = if (cell.ms > 0L) ReplayFormat.fmtHours(cell.ms) else "no listening"
                                            onSelectDayTip("${cell.date.format(dayTipFmt)} · $desc")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                val calScrollState = rememberScrollState()
                LaunchedEffect(wide, weeks.size) {
                    calScrollState.scrollTo(calScrollState.maxValue)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Fixed weekday axis labels on the left (Mon, Wed, Fri)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(top = 18.dp),
                    ) {
                        listOf("M", "", "W", "", "F", "", "").forEach { lbl ->
                            Box(
                                modifier = Modifier.height(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(calScrollState),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        weeks.forEachIndexed { wIdx, week ->
                            val firstInWeek = week.firstOrNull { it.inRange }?.date
                            val prevWeekMonth = if (wIdx > 0) weeks[wIdx - 1].firstOrNull { it.inRange }?.date?.monthValue else null
                            val showMonthLbl = firstInWeek != null && firstInWeek.monthValue != prevWeekMonth && firstInWeek.dayOfMonth <= 7
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(modifier = Modifier.height(14.dp), contentAlignment = Alignment.CenterStart) {
                                    if (showMonthLbl && firstInWeek != null) {
                                        Text(
                                            text = firstInWeek.format(shortMonthFmt),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                week.forEach { cell ->
                                    HeatmapCellBox(
                                        cell = cell,
                                        maxMs = calMax,
                                        isBest = bestDay?.first == cell.date && cell.inRange,
                                        accentColor = accentColor,
                                        onClick = {
                                            if (cell.inRange && !cell.ahead) {
                                                val desc = if (cell.ms > 0L) ReplayFormat.fmtHours(cell.ms) else "no listening"
                                                onSelectDayTip("${cell.date.format(dayTipFmt)} · $desc")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact heat scale legend + selected day tip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!selectedDayTip.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = selectedDayTip,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Tap any day for details",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Less",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    listOf(0.10f, 0.28f, 0.50f, 0.76f, 1.0f).forEachIndexed { i, alpha ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (i == 0) MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                                    else accentColor.copy(alpha = alpha)
                                )
                        )
                    }
                    Text(
                        text = "More",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCalendarDayTile(
    cell: ReplayDayStat,
    today: LocalDate,
    maxMs: Long,
    isBest: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!cell.inRange) {
        Spacer(modifier = modifier.height(40.dp))
        return
    }
    val level = if (cell.ahead || cell.ms <= 0L) {
        0
    } else {
        ceil((cell.ms.toDouble() / maxMs.coerceAtLeast(1L).toDouble()) * 4.0).toInt().coerceIn(1, 4)
    }
    val bg = when {
        cell.ahead -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
        level == 0 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        level == 1 -> accentColor.copy(alpha = 0.28f)
        level == 2 -> accentColor.copy(alpha = 0.50f)
        level == 3 -> accentColor.copy(alpha = 0.76f)
        else -> accentColor
    }
    val isToday = cell.date == today
    val textColor = when {
        cell.ahead -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        level >= 3 -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(
                when {
                    isBest -> Modifier.border(1.5.dp, Color.White, RoundedCornerShape(10.dp))
                    isToday -> Modifier.border(1.2.dp, accentColor, RoundedCornerShape(10.dp))
                    else -> Modifier
                }
            )
            .clickable(enabled = !cell.ahead, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cell.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (cell.ms > 0L || isToday) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
        )
    }
}

@Composable
private fun MilestoneStatCell(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = String.format("%,d", value),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HeatmapCellBox(
    cell: ReplayDayStat,
    maxMs: Long,
    isBest: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    if (!cell.inRange) {
        Spacer(Modifier.size(16.dp))
        return
    }
    val level = if (cell.ahead || cell.ms <= 0L) {
        0
    } else {
        ceil((cell.ms.toDouble() / maxMs.coerceAtLeast(1L).toDouble()) * 4.0).toInt().coerceIn(1, 4)
    }
    val bg = when {
        cell.ahead -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
        level == 0 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        level == 1 -> accentColor.copy(alpha = 0.28f)
        level == 2 -> accentColor.copy(alpha = 0.50f)
        level == 3 -> accentColor.copy(alpha = 0.76f)
        else -> accentColor
    }
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .then(
                if (isBest) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                else Modifier
            )
            .clickable(enabled = !cell.ahead, onClick = onClick),
    )
}

@Composable
private fun ReplayShareStoryModal(
    summary: ReplaySummaryUi,
    washColor: Color,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cardBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var busyAction by remember { mutableStateOf(false) }

    LaunchedEffect(summary, washColor, accentColor) {
        cardBitmap = runCatching {
            ReplayStoryCardExporter.renderStoryBitmap(context, summary, washColor, accentColor)
        }.getOrNull()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0A0A0D),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Share your Replay",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = cardBitmap
                    if (bmp != null) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            shadowElevation = 24.dp,
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(9f / 16f),
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "GAAN Replay Story Card",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        CircularProgressIndicator(color = accentColor)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        enabled = cardBitmap != null && !busyAction,
                        onClick = {
                            val bmp = cardBitmap ?: return@Button
                            scope.launch {
                                busyAction = true
                                runCatching {
                                    ReplayStoryCardExporter.shareStoryBitmap(context, bmp, summary.periodSubtitle)
                                }.onFailure {
                                    Toast.makeText(context, "Could not share Replay card", Toast.LENGTH_SHORT).show()
                                }
                                busyAction = false
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF111115),
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Image", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        enabled = cardBitmap != null && !busyAction,
                        onClick = {
                            val bmp = cardBitmap ?: return@OutlinedButton
                            scope.launch {
                                busyAction = true
                                runCatching {
                                    ReplayStoryCardExporter.saveStoryToGallery(context, bmp, summary.periodSubtitle)
                                }.onSuccess {
                                    Toast.makeText(context, "Saved Replay card to Pictures", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, "Could not save Replay card", Toast.LENGTH_SHORT).show()
                                }
                                busyAction = false
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Image", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun ReplayUiSong.toReplayMediaMetadata(): MediaMetadata =
    localSong?.toMediaMetadata() ?: MediaMetadata(
        id = id,
        title = title,
        artists = ReplayFormat.creditNames(artist).map { MediaMetadata.Artist(id = null, name = it) },
        duration = durationSec,
        thumbnailUrl = thumb,
        album = albumName?.let { MediaMetadata.Album(id = "replay_album_$id", title = it) },
    )

private fun ReplayUiSong.toMenuSong(): Song =
    localSong ?: Song(
        song = SongEntity(
            id = id,
            title = title,
            duration = durationSec,
            thumbnailUrl = thumb,
            albumName = albumName,
            totalPlayTime = ms,
        ),
        artists = ReplayFormat.creditNames(artist).mapIndexed { idx, name ->
            ArtistEntity(id = "replay_${id}_$idx", name = name)
        },
        album = null,
    )

enum class OptionStats { WEEKS, MONTHS, YEARS, CONTINUOUS }
