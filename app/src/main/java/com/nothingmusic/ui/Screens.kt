package com.nothingmusic.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothingmusic.HmsAnalytics
import com.nothingmusic.R
import com.nothingmusic.VlcMusicPlayer
import com.nothingmusic.data.MusicRepository
import com.nothingmusic.data.PlaylistStore
import com.nothingmusic.data.SettingsStore
import com.nothingmusic.data.Song
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingDivider
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingGoldDim
import com.nothingmusic.ui.theme.NothingSurface
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Library
// ---------------------------------------------------------------------------

@Composable
fun currentSongId(): Long? {
    val queue by VlcMusicPlayer.queue.collectAsState()
    val index by VlcMusicPlayer.currentIndex.collectAsState()
    return queue.getOrNull(index)?.id
}

private fun playAll(context: android.content.Context, songs: List<Song>, label: String) {
    if (songs.isEmpty()) return
    VlcMusicPlayer.playQueue(context, songs, 0, label)
}

@Composable
private fun DetailHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    artUri: String? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VlcIconButton(R.drawable.ic_back, onBack)
        if (artUri != null) {
            AlbumArt(artUri, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = NothingTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(subtitle, color = NothingTextSecondary, fontSize = 12.sp, maxLines = 1)
            }
        }
        VlcIconButton(R.drawable.ic_play, onPlayAll, tint = NothingGold)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
}

@Composable
fun ArtistsScreen(query: String) {
    val context = LocalContext.current
    val songs by MusicRepository.songs.collectAsState()
    val currentId = currentSongId()
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    val artists = remember(songs, query) {
        songs.map { it.artist }.distinct().sorted().filter { it.contains(query, true) }
    }

    val artist = selectedArtist
    if (artist == null) {
        if (artists.isEmpty()) {
            EmptyState("No media")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(artists, key = { it }) { name ->
                    val count = songs.count { it.artist == name }
                    VlcMediaRow(
                        icon = R.drawable.ic_person,
                        title = name,
                        subtitle = "$count ${if (count == 1) "track" else "tracks"}",
                        onClick = { selectedArtist = name }
                    )
                }
            }
        }
    } else {
        val tracks = remember(songs, artist) { songs.filter { it.artist == artist }.sortedBy { it.album } }
        Column(Modifier.fillMaxSize()) {
            DetailHeader(
                title = artist,
                subtitle = "${tracks.size} tracks",
                onBack = { selectedArtist = null },
                onPlayAll = { playAll(context, tracks, artist) }
            )
            LazyColumn(Modifier.weight(1f)) {
                items(tracks, key = { it.id }) { song ->
                    VlcSongRow(
                        song = song,
                        subtitle = song.album,
                        isCurrent = song.id == currentId,
                        onClick = { playSongWithContext(context, song) },
                        onLongPress = { menuSong = song },
                        onMore = { menuSong = song }
                    )
                }
            }
        }
    }
    menuSong?.let { song -> SongContextMenu(song, context) { menuSong = null } }
}

private data class AlbumEntry(
    val title: String,
    val artist: String,
    val artUri: String?,
    val trackCount: Int
)

@Composable
fun AlbumsScreen(query: String) {
    val context = LocalContext.current
    val songs by MusicRepository.songs.collectAsState()
    val currentId = currentSongId()
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    val albums = remember(songs, query) {
        songs.groupBy { it.album }
            .map { (album, tracks) ->
                AlbumEntry(
                    title = album,
                    artist = tracks.first().artist,
                    artUri = tracks.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri,
                    trackCount = tracks.size
                )
            }
            .sortedBy { it.title.lowercase() }
            .filter { it.title.contains(query, true) || it.artist.contains(query, true) }
    }

    val album = selectedAlbum
    if (album == null) {
        if (albums.isEmpty()) {
            EmptyState("No media")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(albums, key = { it.title }) { entry ->
                    Column(Modifier.clickable { selectedAlbum = entry.title }) {
                        AlbumArt(entry.artUri, Modifier.fillMaxWidth().aspectRatio(1f))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            entry.title,
                            color = NothingTextPrimary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            entry.artist,
                            color = NothingTextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        val tracks = remember(songs, album) { songs.filter { it.album == album } }
        Column(Modifier.fillMaxSize()) {
            DetailHeader(
                title = album,
                subtitle = "${tracks.size} tracks",
                onBack = { selectedAlbum = null },
                onPlayAll = { playAll(context, tracks, album) },
                artUri = tracks.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            )
            LazyColumn(Modifier.weight(1f)) {
                items(tracks, key = { it.id }) { song ->
                    VlcSongRow(
                        song = song,
                        subtitle = "${song.artist} • ${formatDuration(song.duration)}",
                        isCurrent = song.id == currentId,
                        onClick = { playSongWithContext(context, song) },
                        onLongPress = { menuSong = song },
                        onMore = { menuSong = song }
                    )
                }
            }
        }
    }
    menuSong?.let { song -> SongContextMenu(song, context) { menuSong = null } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TracksScreen(query: String) {
    val context = LocalContext.current
    val songs by MusicRepository.songs.collectAsState()
    val currentId = currentSongId()
    var menuSong by remember { mutableStateOf<Song?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val filtered = remember(songs, query) {
        songs.filter {
            it.title.contains(query, true) ||
                it.artist.contains(query, true) ||
                it.album.contains(query, true)
        }.sortedWith(
            compareBy(
                { if (it.title.firstOrNull()?.isLetter() == true) 1 else 0 },
                { it.title.lowercase() }
            )
        )
    }
    val groups = remember(filtered) {
        filtered.groupBy { sortLetter(it.title) }
            .toList()
            .sortedWith(compareBy({ if (it.first.first().isLetter()) 1 else 0 }, { it.first }))
    }
    val groupIndex = remember(groups) {
        val map = LinkedHashMap<String, Int>()
        var index = 0
        groups.forEach { (letter, tracks) ->
            map[letter] = index
            index += 1 + tracks.size
        }
        map
    }

    if (filtered.isEmpty()) {
        EmptyState("No media")
        return
    }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), state = listState) {
                groups.forEach { (letter, tracks) ->
                    stickyHeader(key = "header_$letter") { GroupHeader(letter) }
                    items(tracks, key = { it.id }) { song ->
                        VlcSongRow(
                            song = song,
                            subtitle = song.artist,
                            isCurrent = song.id == currentId,
                            onClick = { playSongWithContext(context, song) },
                            onLongPress = { menuSong = song },
                            onMore = { menuSong = song }
                        )
                    }
                }
                item(key = "bottom_space") { Spacer(Modifier.height(92.dp)) }
            }
            Column(
                Modifier.fillMaxHeight().width(26.dp).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                groups.forEach { (letter, _) ->
                    Text(
                        letter,
                        color = NothingGoldDim,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clickable { scope.launch { listState.scrollToItem(groupIndex[letter] ?: 0) } }
                            .padding(vertical = 1.dp)
                    )
                }
            }
        }
        VlcFab(
            icon = R.drawable.ic_shuffle,
            onClick = {
                if (filtered.isNotEmpty()) {
                    VlcMusicPlayer.playQueue(context, filtered.shuffled(), 0, "Shuffle")
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        )
    }
    menuSong?.let { song -> SongContextMenu(song, context) { menuSong = null } }
}

@Composable
fun GenresScreen(query: String) {
    val context = LocalContext.current
    val songs by MusicRepository.songs.collectAsState()
    val currentId = currentSongId()
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    val genres = remember(songs, query) {
        songs.map { it.genre }.distinct().sorted().filter { it.contains(query, true) }
    }

    val genre = selectedGenre
    if (genre == null) {
        if (genres.isEmpty()) {
            EmptyState("No media")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(genres, key = { it }) { name ->
                    val count = songs.count { it.genre == name }
                    VlcMediaRow(
                        icon = R.drawable.ic_equalizer,
                        title = name,
                        subtitle = "$count ${if (count == 1) "track" else "tracks"}",
                        onClick = { selectedGenre = name }
                    )
                }
            }
        }
    } else {
        val tracks = remember(songs, genre) { songs.filter { it.genre == genre } }
        Column(Modifier.fillMaxSize()) {
            DetailHeader(
                title = genre,
                subtitle = "${tracks.size} tracks",
                onBack = { selectedGenre = null },
                onPlayAll = { playAll(context, tracks, genre) }
            )
            LazyColumn(Modifier.weight(1f)) {
                items(tracks, key = { it.id }) { song ->
                    VlcSongRow(
                        song = song,
                        subtitle = song.artist,
                        isCurrent = song.id == currentId,
                        onClick = { playSongWithContext(context, song) },
                        onLongPress = { menuSong = song },
                        onMore = { menuSong = song }
                    )
                }
            }
        }
    }
    menuSong?.let { song -> SongContextMenu(song, context) { menuSong = null } }
}

// ---------------------------------------------------------------------------
// Playlists
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen() {
    val context = LocalContext.current
    val songs by MusicRepository.songs.collectAsState()
    val currentId = currentSongId()
    var playlists by remember { mutableStateOf(PlaylistStore.load(context)) }
    var openId by remember { mutableStateOf<Long?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val open = playlists.firstOrNull { it.id == openId }

    Box(Modifier.fillMaxSize()) {
        if (open == null) {
            if (playlists.isEmpty()) {
                EmptyState("No playlists")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(playlists, key = { it.id }) { playlist ->
                        VlcMediaRow(
                            icon = R.drawable.ic_playlist,
                            title = playlist.name,
                            subtitle = "${playlist.songIds.size} ${if (playlist.songIds.size == 1) "track" else "tracks"}",
                            onClick = { openId = playlist.id }
                        )
                    }
                }
            }
            VlcFab(
                icon = R.drawable.ic_add,
                onClick = { showCreate = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
            )
        } else {
            val tracks = remember(open.songIds, songs) {
                open.songIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
            }
            Column(Modifier.fillMaxSize()) {
                DetailHeader(
                    title = open.name,
                    subtitle = "${tracks.size} tracks",
                    onBack = { openId = null },
                    onPlayAll = { playAll(context, tracks, open.name) }
                )
                if (tracks.isEmpty()) {
                    Box(Modifier.weight(1f)) { EmptyState("Playlist is empty") }
                } else {
                    LazyColumn(Modifier.weight(1f)) {
                        items(tracks, key = { it.id }) { song ->
                            VlcSongRow(
                                song = song,
                                subtitle = song.artist,
                                isCurrent = song.id == currentId,
                                onClick = { playSongWithContext(context, song) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = NothingSurface2,
            title = { Text("New playlist", color = NothingTextPrimary, fontSize = 18.sp) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        PlaylistStore.create(context, newName.trim())
                        playlists = PlaylistStore.load(context)
                        newName = ""
                        showCreate = false
                    }
                }) { Text("Create", color = NothingGold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel", color = NothingGoldDim) }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Song actions
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongContextMenu(song: Song, context: android.content.Context, onDismiss: () -> Unit) {
    val playlists = remember { PlaylistStore.load(context) }
    var showAdd by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NothingSurface2) {
        Column(Modifier.padding(bottom = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArt(song.albumArtUri, Modifier.size(48.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = NothingTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(song.artist, color = NothingTextSecondary, fontSize = 12.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            VlcMenuRow(R.drawable.ic_next, "Play next") {
                val queue = VlcMusicPlayer.queue.value.toMutableList()
                val index = VlcMusicPlayer.currentIndex.value
                val insertAt = (index + 1).coerceIn(0, queue.size)
                queue.add(insertAt, song)
                VlcMusicPlayer.playQueue(context, queue, VlcMusicPlayer.currentIndex.value, VlcMusicPlayer.queueLabel.value)
                onDismiss()
            }
            VlcMenuRow(R.drawable.ic_playlist, "Add to playlist") { showAdd = true }
            VlcMenuRow(R.drawable.ic_info, "Information") { showInfo = true }
            VlcMenuRow(R.drawable.ic_share, "Share") {
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, "${song.title} - ${song.artist}")
                }
                context.startActivity(android.content.Intent.createChooser(intent, "Share"))
                onDismiss()
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = NothingSurface2,
            title = { Text("Add to playlist", color = NothingTextPrimary, fontSize = 18.sp) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    playlists.forEach { playlist ->
                        Text(
                            playlist.name,
                            color = NothingTextPrimary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    PlaylistStore.addSong(context, playlist.id, song.id)
                                    showAdd = false
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                    if (playlists.isEmpty()) {
                        Text("No playlists yet", color = NothingTextSecondary, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel", color = NothingGoldDim) }
            }
        )
    }

    if (showInfo) {
        SongInfoSheet(song, context) {
            showInfo = false
            onDismiss()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoSheet(song: Song, context: android.content.Context, onDismiss: () -> Unit) {
    val retriever = android.media.MediaMetadataRetriever()
    var bitrate = ""
    var sampleRate = ""
    var fileSize = ""
    val infoUri = song.contentUri ?: song.uri
    try {
        try {
            retriever.setDataSource(context, android.net.Uri.parse(infoUri))
        } catch (_: Throwable) {
            try {
                retriever.setDataSource(song.uri)
            } catch (_: Throwable) {
            }
        }
        bitrate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE) ?: ""
        sampleRate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_SAMPLERATE) ?: ""
    } catch (_: Throwable) {
    } finally {
        try {
            retriever.release()
        } catch (_: Throwable) {
        }
    }
    try {
        context.contentResolver.query(
            android.net.Uri.parse(infoUri),
            arrayOf(android.provider.OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (index >= 0) fileSize = cursor.getLong(index).toString()
            }
        }
    } catch (_: Throwable) {
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NothingSurface2) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArt(song.albumArtUri, Modifier.size(48.dp))
                Spacer(Modifier.width(16.dp))
                Text(
                    song.title,
                    color = NothingTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            InfoRow("Artist", song.artist)
            InfoRow("Album", song.album)
            InfoRow("Genre", song.genre)
            InfoRow("Duration", formatDuration(song.duration))
            InfoRow("Bitrate", if (bitrate.isNotBlank()) "$bitrate bps" else "Unknown")
            InfoRow("Sample rate", if (sampleRate.isNotBlank()) "$sampleRate Hz" else "Unknown")
            InfoRow("File size", if (fileSize.isNotBlank()) "$fileSize bytes" else "Unknown")
            InfoRow("Path", song.uri)
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, color = NothingTextSecondary, fontSize = 12.sp, modifier = Modifier.width(104.dp))
        Text(value, color = NothingTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
    }
}

fun playSongWithContext(context: android.content.Context, song: Song) {
    val (queue, label) = com.nothingmusic.data.AutoQueue.buildForSong(context, song)
    val index = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
    VlcMusicPlayer.playQueue(context, queue, index, label)
    HmsAnalytics.trackSongPlayed(context, song.title, song.artist)
}

// ---------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    var eqEnabled by remember { mutableStateOf(SettingsStore.eqEnabled(context)) }
    var crossfade by remember { mutableStateOf(SettingsStore.crossfadeEnabled(context)) }
    var sleepDefault by remember { mutableStateOf(SettingsStore.sleepDefaultMinutes(context)) }
    var updateStatus by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val library by MusicRepository.songs.collectAsState()
    val versionName = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
    } catch (_: Throwable) {
        "1.0"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text(
            "Settings",
            color = NothingTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp)
        )

        VlcSectionHeader("Playback")
        VlcSettingsRow(
            title = "Equalizer",
            subtitle = "Apply the saved equalizer to playback",
            icon = R.drawable.ic_equalizer,
            trailing = {
                Switch(
                    checked = eqEnabled,
                    onCheckedChange = { value ->
                        eqEnabled = value
                        SettingsStore.setEqEnabled(context, value)
                        VlcMusicPlayer.refreshEq(context)
                    },
                    colors = eqSwitchColors()
                )
            }
        )
        VlcSettingsRow(
            title = "Crossfade",
            subtitle = "Fade volume in when a track advances",
            icon = R.drawable.ic_repeat,
            trailing = {
                Switch(
                    checked = crossfade,
                    onCheckedChange = { value ->
                        crossfade = value
                        SettingsStore.setCrossfadeEnabled(context, value)
                    },
                    colors = eqSwitchColors()
                )
            }
        )

        VlcSectionHeader("Sleep timer default")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                VlcChip("$minutes min", selected = sleepDefault == minutes) {
                    sleepDefault = minutes
                    SettingsStore.setSleepDefaultMinutes(context, minutes)
                }
            }
        }

        VlcSectionHeader("Library")
        VlcSettingsRow(
            title = "Rescan library",
            subtitle = if (scanning) "Scanning…" else "${library.size} tracks indexed",
            icon = R.drawable.ic_refresh,
            onClick = {
                if (!scanning) {
                    scanning = true
                    scope.launch {
                        MusicRepository.scan(context)
                        scanning = false
                    }
                }
            }
        )

        VlcSectionHeader("About")
        VlcSettingsRow(
            title = "Check for updates",
            subtitle = updateStatus.ifBlank { "Version $versionName" },
            icon = R.drawable.ic_download,
            onClick = {
                if (!checking) {
                    checking = true
                    updateStatus = "Checking…"
                    scope.launch {
                        updateStatus = withContext(kotlinx.coroutines.Dispatchers.IO) { checkForUpdate(context) }
                        checking = false
                    }
                }
            }
        )
        Text(
            "Built in Kenya by Ernest Tech House",
            color = NothingTextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp)
        )
    }
}

private suspend fun checkForUpdate(context: android.content.Context): String {
    return try {
        val repo = SettingsStore.githubRepo(context)
        val url = java.net.URL("https://api.github.com/repos/$repo/releases/latest")
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        val code = connection.responseCode
        if (code != 200) return "HTTP $code"
        val text = connection.inputStream.bufferedReader().readText()
        val json = org.json.JSONObject(text)
        val tag = json.optString("tag_name")
        val htmlUrl = json.optString("html_url")
        val latest = tag.trimStart('v')
        val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        if (latest != current && tag.isNotBlank()) "New version $tag available: $htmlUrl" else "Up to date ($current)"
    } catch (e: Throwable) {
        "Failed: ${e.message}"
    }
}

// ---------------------------------------------------------------------------
// Onboarding
// ---------------------------------------------------------------------------

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var page by remember { mutableStateOf(0) }
    val pages = listOf(
        "Welcome" to "Your local music library, played with libVLC.",
        "Library" to "Browse by artist, album, track or genre and queue a whole artist in one tap.",
        "Ready" to "Playlists, equalizer and a sleep timer are built in."
    )
    Column(
        Modifier.fillMaxSize().background(NothingBlack).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VlcIcon(R.drawable.ic_brand_note, 48.dp, NothingGold)
        Spacer(Modifier.height(24.dp))
        Text(
            pages[page].first,
            color = NothingTextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            pages[page].second,
            color = NothingTextSecondary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            pages.indices.forEach { index ->
                Box(
                    Modifier
                        .size(if (index == page) 8.dp else 6.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (index == page) NothingGold else NothingSurface2)
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(
            if (page < pages.lastIndex) "NEXT" else "START",
            color = NothingGold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.3.sp,
            modifier = Modifier
                .clickable { if (page < pages.lastIndex) page++ else onFinish() }
                .padding(12.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

private fun sortLetter(title: String): String {
    val first = title.firstOrNull() ?: ' '
    return when {
        first.isLetter() -> first.uppercaseChar().toString()
        first.isDigit() -> "#"
        else -> "*"
    }
}
