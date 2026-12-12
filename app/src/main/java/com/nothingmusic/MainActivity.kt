package com.nothingmusic

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.nothingmusic.data.MusicRepository
import com.nothingmusic.data.SettingsStore
import com.nothingmusic.ui.AlbumsScreen
import com.nothingmusic.ui.ArtistsScreen
import com.nothingmusic.ui.EqualizerScreen
import com.nothingmusic.ui.GenresScreen
import com.nothingmusic.ui.NavItem
import com.nothingmusic.ui.NowPlayingScreen
import com.nothingmusic.ui.OnboardingScreen
import com.nothingmusic.ui.PlaylistsScreen
import com.nothingmusic.ui.SettingsScreen
import com.nothingmusic.ui.TracksScreen
import com.nothingmusic.ui.VlcBottomBar
import com.nothingmusic.ui.VlcIcon
import com.nothingmusic.ui.VlcMenuRow
import com.nothingmusic.ui.VlcMiniPlayer
import com.nothingmusic.ui.VlcSearchField
import com.nothingmusic.ui.VlcTabRow
import com.nothingmusic.ui.VlcTopBar
import com.nothingmusic.ui.warmAlbumArtCache
import com.nothingmusic.ui.theme.MusicTheme
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MusicTheme {
                PrivacyGate {
                    var ready by remember { mutableStateOf(false) }
                    var hasPermission by remember { mutableStateOf(checkPermission()) }

                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(2500)
                        if (!checkPermission()) {
                            requestPermission()
                        } else {
                            hasPermission = true
                        }
                        ready = true
                    }

                    LaunchedEffect(Unit) {
                        while (!hasPermission) {
                            kotlinx.coroutines.delay(500)
                            if (checkPermission()) hasPermission = true
                        }
                    }

                    LaunchedEffect(hasPermission) {
                        if (hasPermission && !MusicRepository.ready.value) {
                            val intent = android.content.Intent(this@MainActivity, MusicScanService::class.java)
                            startService(intent)
                            lifecycleScope.launch { MusicRepository.scan(this@MainActivity) }
                        }
                    }

                    if (!ready) {
                        SplashScreen()
                    } else if (!hasPermission && !checkPermission()) {
                        PermissionScreen(onRequest = { requestPermission() })
                    } else {
                        if (!hasPermission) hasPermission = checkPermission()
                        var onboarded by remember { mutableStateOf(SettingsStore.onboarded(this@MainActivity)) }
                        if (!onboarded) {
                            OnboardingScreen(onFinish = {
                                SettingsStore.setOnboarded(this@MainActivity, true)
                                onboarded = true
                            })
                        } else {
                            MainApp()
                        }
                    }
                }
            }
        }
    }

    private fun checkPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(permission)
    }
}

@Composable
private fun PrivacyGate(content: @Composable () -> Unit) {
    content()
}

private enum class MainTab { Audio, Playlists, Equalizer, Settings }

private enum class AudioTab(val label: String) {
    Artists("Artists"),
    Albums("Albums"),
    Tracks("Tracks"),
    Genres("Genres")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mainTab by remember { mutableStateOf(MainTab.Audio) }
    var audioTab by remember { mutableStateOf(AudioTab.Tracks) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }

    val queue by VlcMusicPlayer.queue.collectAsState()
    val currentIndex by VlcMusicPlayer.currentIndex.collectAsState()
    val isPlaying by VlcMusicPlayer.isPlaying.collectAsState()
    val position by VlcMusicPlayer.position.collectAsState()
    val duration by VlcMusicPlayer.duration.collectAsState()
    val song = queue.getOrNull(currentIndex)

    LaunchedEffect(Unit) {
        warmAlbumArtCache(context, MusicRepository.songs.first { it.isNotEmpty() })
    }

    Box(Modifier.fillMaxSize().background(NothingBlack).systemBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            VlcTopBar(
                onSearch = {
                    if (mainTab != MainTab.Audio) mainTab = MainTab.Audio
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                onMore = { showOverflow = true }
            )

            when (mainTab) {
                MainTab.Audio -> {
                    VlcTabRow(
                        tabs = AudioTab.entries.map { it.label },
                        selected = audioTab.ordinal,
                        onSelect = {
                            audioTab = AudioTab.entries[it]
                            searchOpen = false
                            query = ""
                        }
                    )
                    if (searchOpen) {
                        VlcSearchField(query = query, onQueryChange = { query = it }, onClose = {
                            searchOpen = false
                            query = ""
                        })
                    }
                    Box(Modifier.weight(1f)) {
                        when (audioTab) {
                            AudioTab.Artists -> ArtistsScreen(query)
                            AudioTab.Albums -> AlbumsScreen(query)
                            AudioTab.Tracks -> TracksScreen(query)
                            AudioTab.Genres -> GenresScreen(query)
                        }
                    }
                }

                MainTab.Playlists -> Box(Modifier.weight(1f)) { PlaylistsScreen() }
                MainTab.Equalizer -> Box(Modifier.weight(1f)) { EqualizerScreen() }
                MainTab.Settings -> Box(Modifier.weight(1f)) { SettingsScreen() }
            }

            if (song != null && !nowPlayingOpen) {
                VlcMiniPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    position = position,
                    duration = duration,
                    onClick = { nowPlayingOpen = true },
                    onToggle = { VlcMusicPlayer.togglePlayPause() }
                )
            }

            VlcBottomBar(
                items = listOf(
                    NavItem("Audio", R.drawable.ic_tab_tracks),
                    NavItem("Playlists", R.drawable.ic_tab_playlists),
                    NavItem("Equalizer", R.drawable.ic_equalizer),
                    NavItem("Settings", R.drawable.ic_tab_settings)
                ),
                selected = mainTab.ordinal,
                onSelect = {
                    mainTab = MainTab.entries[it]
                    searchOpen = false
                    query = ""
                }
            )
        }

        if (nowPlayingOpen && song != null) {
            NowPlayingScreen(song = song, onClose = { nowPlayingOpen = false })
        }
    }

    if (showOverflow) {
        ModalBottomSheet(onDismissRequest = { showOverflow = false }, containerColor = NothingSurface2) {
            Column(Modifier.padding(bottom = 12.dp)) {
                VlcMenuRow(R.drawable.ic_search, "Search") {
                    showOverflow = false
                    mainTab = MainTab.Audio
                    searchOpen = true
                }
                VlcMenuRow(R.drawable.ic_playlist, "Playlists") {
                    showOverflow = false
                    mainTab = MainTab.Playlists
                }
                VlcMenuRow(R.drawable.ic_equalizer, "Equalizer") {
                    showOverflow = false
                    mainTab = MainTab.Equalizer
                }
                VlcMenuRow(R.drawable.ic_refresh, "Rescan library") {
                    showOverflow = false
                    scope.launch { MusicRepository.scan(context) }
                }
                VlcMenuRow(R.drawable.ic_tab_settings, "Settings") {
                    showOverflow = false
                    mainTab = MainTab.Settings
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    Box(Modifier.fillMaxSize().background(NothingBlack), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(600)) + scaleIn(initialScale = 0.9f, animationSpec = tween(600))
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VlcIcon(R.drawable.ic_brand_note, 26.dp, NothingGold)
                Spacer(Modifier.height(18.dp))
                Text("Music", color = NothingTextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(NothingBlack).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VlcIcon(R.drawable.ic_brand_note, 52.dp, NothingGold)
        Spacer(Modifier.height(20.dp))
        Text(
            "Allow access to your music",
            color = NothingTextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Music reads audio files on this device to build your library. Your music files are not uploaded.",
            color = NothingTextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "GRANT PERMISSION",
            color = NothingGold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.3.sp,
            modifier = Modifier.clickable { onRequest() }.padding(12.dp)
        )
    }
}
