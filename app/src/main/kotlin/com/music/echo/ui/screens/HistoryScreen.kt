

package iad1tya.echo.music.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.utils.parseCookieString
import iad1tya.echo.music.LocalDatabase
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.HistorySource
import iad1tya.echo.music.constants.InnerTubeCookieKey
import iad1tya.echo.music.extensions.metadata
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.playback.queues.ListQueue
import iad1tya.echo.music.playback.queues.YouTubeQueue
import iad1tya.echo.music.supabase.SyncedTrackRecord
import iad1tya.echo.music.ui.component.ChipsRow
import iad1tya.echo.music.ui.component.HideOnScrollFAB
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.component.SongListItem
import iad1tya.echo.music.ui.component.YouTubeListItem
import iad1tya.echo.music.ui.menu.SelectionMediaMetadataMenu
import iad1tya.echo.music.ui.menu.SongMenu
import iad1tya.echo.music.ui.menu.YouTubeSongMenu
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.DateAgo
import iad1tya.echo.music.viewmodels.HistoryViewModel
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    navController: NavController,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSaveable(
        saver = listSaver<MutableList<Long>, Long>(
            save = { it.toList() },
            restore = { it.toMutableStateList() }
        )
    ) { mutableStateListOf() }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearching) {
        if (isSearching) {
            focusRequester.requestFocus()
        }
    }
    if (isSearching) {
        BackHandler {
            isSearching = false
            query = TextFieldValue()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val historySource by viewModel.historySource.collectAsState()

    val historyPage by viewModel.historyPage.collectAsState()
    val cloudHistory by viewModel.cloudHistory.collectAsState()
    val gaanSession by viewModel.gaanSession.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    val events by viewModel.events.collectAsState()

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val isLoggedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAllHistory()
    }

    fun dateAgoToString(dateAgo: DateAgo): String {
        return when (dateAgo) {
            DateAgo.Today -> context.getString(R.string.today)
            DateAgo.Yesterday -> context.getString(R.string.yesterday)
            DateAgo.ThisWeek -> context.getString(R.string.this_week)
            DateAgo.LastWeek -> context.getString(R.string.last_week)
            is DateAgo.Other -> dateAgo.date.format(DateTimeFormatter.ofPattern("yyyy/MM"))
        }
    }

    val filteredEvents = remember(events, query) {
        if (query.text.isEmpty()) {
            events
        } else {
            events.mapValues { (_, songs) ->
                songs.filter { event ->
                    event.song.song.title.contains(query.text, ignoreCase = true) ||
                            event.song.artists.any {
                                it.name.contains(
                                    query.text,
                                    ignoreCase = true
                                )
                            }
                }
            }.filterValues { it.isNotEmpty() }
        }
    }

    val filteredRemoteContent = remember(historyPage, query) {
        if (query.text.isEmpty()) {
            historyPage?.sections
        } else {
            historyPage?.sections?.map { section ->
                section.copy(
                    songs = section.songs.filter { song ->
                        song.title.contains(query.text, ignoreCase = true) ||
                                song.artists.any { it.name.contains(query.text, ignoreCase = true) }
                    }
                )
            }?.filter { it.songs.isNotEmpty() }
        }
    }

    val filteredCloudHistory = remember(cloudHistory, query) {
        if (query.text.isEmpty()) {
            cloudHistory
        } else {
            cloudHistory.filter {
                it.title.contains(query.text, ignoreCase = true) ||
                    it.artist.contains(query.text, ignoreCase = true)
            }
        }
    }

    val allEvents = remember(filteredEvents) {
        filteredEvents.values.flatten()
    }

    LaunchedEffect(allEvents) {
        selection.fastForEachReversed { eventId ->
            if (allEvents.find { it.event.id == eventId } == null) {
                selection.remove(eventId)
            }
        }
    }

    val lazyListState = rememberLazyListState()

    Box(Modifier.fillMaxSize()) {
        PixelatedHistoryBackdrop(modifier = Modifier.fillMaxSize())

        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                .asPaddingValues(),
            modifier = Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top
                )
            )
        ) {
            item(key = "chips_row") {
                val chips = buildList {
                    add(HistorySource.ALL to "All")
                    add(HistorySource.LOCAL to stringResource(R.string.local_history))
                    if (gaanSession.isSignedInAccount) {
                        add(HistorySource.CLOUD to "GAAN Cloud")
                    }
                    if (isLoggedIn) {
                        add(HistorySource.REMOTE to stringResource(R.string.remote_history))
                    }
                }
                ChipsRow(
                    chips = chips,
                    currentValue = historySource,
                    onValueUpdate = {
                        viewModel.historySource.value = it
                        when (it) {
                            HistorySource.ALL -> viewModel.refreshAllHistory()
                            HistorySource.CLOUD -> viewModel.refreshAllHistory()
                            HistorySource.REMOTE -> viewModel.fetchRemoteHistory()
                            HistorySource.LOCAL -> Unit
                        }
                    }
                )
            }

            if (historySource == HistorySource.CLOUD) {
                stickyHeader {
                    PixelHistorySectionHeader(
                        title = "GAAN Cloud History (${filteredCloudHistory.size})",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                itemsIndexed(
                    items = filteredCloudHistory,
                    key = { index, item -> "cloud_${item.id}_$index" }
                ) { index, track ->
                    CloudHistoryRow(
                        track = track,
                        isActive = track.id == mediaMetadata?.id,
                        onClick = {
                            if (track.id == mediaMetadata?.id) {
                                playerConnection.togglePlayPause()
                            } else {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = "GAAN Cloud History",
                                        items = filteredCloudHistory.map { it.toHistoryMediaMetadata().toMediaItem() },
                                        startIndex = index
                                    )
                                )
                            }
                        }
                    )
                }
            }

            if ((historySource == HistorySource.REMOTE || historySource == HistorySource.ALL) && isLoggedIn) {
                filteredRemoteContent?.forEachIndexed { secIdx, section ->
                    stickyHeader(key = "ytm_header_${secIdx}_${section.title}") {
                        PixelHistorySectionHeader(
                            title = if (historySource == HistorySource.ALL) "YouTube Music · ${section.title}" else section.title,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    itemsIndexed(
                        items = section.songs,
                        key = { idx, song -> "ytm_${secIdx}_${song.id}_$idx" }
                    ) { _, song ->
                        YouTubeListItem(
                            item = song,
                            isActive = song.id == mediaMetadata?.id,
                            isPlaying = isPlaying,
                            shape = CutCornerShape(5.dp),
                            trailingContent = {
                                IconButton(
                                    onClick = {
                                        menuState.show {
                                            YouTubeSongMenu(
                                                song = song,
                                                navController = navController,
                                                onDismiss = menuState::dismiss,
                                                onHistoryRemoved = {
                                                    viewModel.fetchRemoteHistory()
                                                }
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = null
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    CutCornerShape(5.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (song.id == mediaMetadata?.id) {
                                            playerConnection.togglePlayPause()
                                        } else {
                                            playerConnection.playQueue(
                                                YouTubeQueue.radio(song.toMediaMetadata())
                                            )
                                        }
                                    },
                                    onLongClick = {
                                        menuState.show {
                                            YouTubeSongMenu(
                                                song = song,
                                                navController = navController,
                                                onDismiss = menuState::dismiss,
                                                onHistoryRemoved = {
                                                    viewModel.fetchRemoteHistory()
                                                }
                                            )
                                        }
                                    }
                                )
                                .animateItem()
                        )
                    }
                }
            }

            if (historySource == HistorySource.LOCAL || historySource == HistorySource.ALL) {
                filteredEvents.forEach { (dateAgo, dateEvents) ->
                    stickyHeader {
                        PixelHistorySectionHeader(
                            title = dateAgoToString(dateAgo),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    itemsIndexed(
                        items = dateEvents,
                        key = { index, event -> "${dateAgo}_${event.event.id}_$index" }
                    ) { index, event ->
                        val onCheckedChange: (Boolean) -> Unit = {
                            if (it) {
                                selection.add(event.event.id)
                            } else {
                                selection.remove(event.event.id)
                            }
                        }

                        SongListItem(
                            song = event.song,
                            isActive = event.song.id == mediaMetadata?.id,
                            isPlaying = isPlaying,
                            showInLibraryIcon = true,
                            shape = CutCornerShape(5.dp),
                            trailingContent = {
                                if (inSelectMode) {
                                    Checkbox(
                                        checked = event.event.id in selection,
                                        onCheckedChange = onCheckedChange
                                    )
                                } else {
                                    IconButton(
                                        onClick = {
                                            menuState.show {
                                                SongMenu(
                                                    originalSong = event.song,
                                                    event = event.event,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.more_vert),
                                            contentDescription = null
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (inSelectMode) {
                                            onCheckedChange(event.event.id !in selection)
                                        } else if (event.song.id == mediaMetadata?.id) {
                                            playerConnection.togglePlayPause()
                                        } else {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = dateAgoToString(dateAgo),
                                                    items = dateEvents.map { it.song.toMediaItem() },
                                                    startIndex = index
                                                )
                                            )
                                        }
                                    },
                                    onLongClick = {
                                        if (!inSelectMode) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            inSelectMode = true
                                            onCheckedChange(true)
                                        }
                                    }
                                )
                                .animateItem()
                        )
                    }
                }
            }

            if (historySource == HistorySource.ALL && gaanSession.isSignedInAccount) {
                val localIds = allEvents.mapTo(HashSet()) { it.song.id }
                val cloudOnly = filteredCloudHistory.filter { it.id !in localIds }
                if (cloudOnly.isNotEmpty()) {
                    stickyHeader {
                        PixelHistorySectionHeader(
                            title = "GAAN Cloud (${cloudOnly.size})",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    itemsIndexed(
                        items = cloudOnly,
                        key = { index, item -> "all_cloud_${item.id}_$index" }
                    ) { index, track ->
                        CloudHistoryRow(
                            track = track,
                            isActive = track.id == mediaMetadata?.id,
                            onClick = {
                                if (track.id == mediaMetadata?.id) {
                                    playerConnection.togglePlayPause()
                                } else {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = "GAAN Cloud History",
                                            items = cloudOnly.map { it.toHistoryMediaMetadata().toMediaItem() },
                                            startIndex = index
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }

            item(key = "bottom_spacer_history") {
                Spacer(modifier = Modifier.height(16.dp).animateItem())
            }
        }

        HideOnScrollFAB(
            visible = when (historySource) {
                HistorySource.REMOTE -> filteredRemoteContent?.any { it.songs.isNotEmpty() } == true
                HistorySource.CLOUD -> filteredCloudHistory.isNotEmpty()
                HistorySource.LOCAL -> allEvents.isNotEmpty()
                HistorySource.ALL -> allEvents.isNotEmpty() || filteredCloudHistory.isNotEmpty() || filteredRemoteContent?.any { it.songs.isNotEmpty() } == true
            },
            lazyListState = lazyListState,
            icon = R.drawable.shuffle,
            onClick = {
                when (historySource) {
                    HistorySource.REMOTE -> {
                        val songs = filteredRemoteContent?.flatMap { it.songs } ?: emptyList()
                        if (songs.isNotEmpty()) {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.history),
                                    items = songs.map { it.toMediaItem() }.shuffled()
                                )
                            )
                        }
                    }
                    HistorySource.CLOUD -> {
                        if (filteredCloudHistory.isNotEmpty()) {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.history),
                                    items = filteredCloudHistory.map { it.toHistoryMediaMetadata().toMediaItem() }.shuffled()
                                )
                            )
                        }
                    }
                    else -> {
                        val items = allEvents.map { it.song.toMediaItem() }
                            .ifEmpty { filteredCloudHistory.map { it.toHistoryMediaMetadata().toMediaItem() } }
                        if (items.isNotEmpty()) {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = context.getString(R.string.history),
                                    items = items.shuffled()
                                )
                            )
                        }
                    }
                }
            }
        )
    }

    TopAppBar(
        title = {
            if (inSelectMode) {
                Text(pluralStringResource(R.plurals.n_selected, selection.size, selection.size))
            } else if (isSearching) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            } else {
                Text(stringResource(R.string.history))
            }
        },
        navigationIcon = {
            if (inSelectMode) {
                IconButton(onClick = onExitSelectionMode) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = null,
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (isSearching) {
                            isSearching = false
                            query = TextFieldValue()
                        } else {
                            navController.navigateUp()
                        }
                    },
                    onLongClick = {
                        if (!isSearching) {
                            navController.backToMain()
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = null
                    )
                }
            }
        },
        actions = {
            if (inSelectMode) {
                Checkbox(
                    checked = selection.size == allEvents.size && selection.isNotEmpty(),
                    onCheckedChange = {
                        if (selection.size == allEvents.size) {
                            selection.clear()
                        } else {
                            selection.clear()
                            selection.addAll(allEvents.map { it.event.id })
                        }
                    }
                )
                IconButton(
                    enabled = selection.isNotEmpty(),
                    onClick = {
                        menuState.show {
                            SelectionMediaMetadataMenu(
                                songSelection = selection.mapNotNull { eventId ->
                                    allEvents.find { it.event.id == eventId }?.song?.toMediaItem()?.metadata
                                },
                                onDismiss = menuState::dismiss,
                                clearAction = onExitSelectionMode,
                                currentItems = emptyList()
                            )
                        }
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = null
                    )
                }
            } else if (!isSearching) {
                IconButton(
                    onClick = { viewModel.refreshAllHistory() },
                    enabled = !isRefreshing,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.sync),
                        contentDescription = "Refresh history"
                    )
                }
                IconButton(
                    onClick = { isSearching = true }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.search),
                        contentDescription = null
                    )
                }
            }
        }
    )
}


@Composable
private fun PixelatedHistoryBackdrop(modifier: Modifier = Modifier) {
    val pixelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.035f)

    Canvas(modifier = modifier) {
        val cell = 24.dp.toPx()
        val pixel = 2.dp.toPx()
        val line = 1.dp.toPx()

        var y = 0f
        var row = 0
        while (y < size.height) {
            drawRect(
                color = gridColor,
                topLeft = Offset(0f, y),
                size = Size(size.width, line)
            )

            var x = 0f
            var column = 0
            while (x < size.width) {
                if ((row * 31 + column * 17) % 11 == 0) {
                    drawRect(
                        color = pixelColor,
                        topLeft = Offset(x, y),
                        size = Size(pixel, pixel)
                    )
                }
                x += cell
                column++
            }
            y += cell
            row++
        }
    }
}

@Composable
private fun PixelHistorySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    val shape = CutCornerShape(5.dp)

    Box(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .background(
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                shape
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun SyncedTrackRecord.toHistoryMediaMetadata(): MediaMetadata =
    MediaMetadata(
        id = id,
        title = title,
        artists = artist.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { MediaMetadata.Artist(id = null, name = it) },
        duration = duration,
        thumbnailUrl = thumb.ifBlank { null },
        album = album?.let { MediaMetadata.Album(id = "album_$id", title = it) },
        explicit = explicit,
    )

@Composable
private fun CloudHistoryRow(
    track: SyncedTrackRecord,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val shape = CutCornerShape(5.dp)
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
                shape,
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape,
            )
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        coil3.compose.AsyncImage(
            model = track.thumb.ifBlank { null },
            contentDescription = track.title,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
        )
        Spacer(modifier = Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist.ifBlank { "Cloud History" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        if (track.duration > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "%d:%02d".format(track.duration / 60, track.duration % 60),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
