package com.nothingmusic.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothingmusic.R
import com.nothingmusic.SleepTimer
import com.nothingmusic.VlcMusicPlayer
import com.nothingmusic.data.Song
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingDivider
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingGoldDim
import com.nothingmusic.ui.theme.NothingSurface
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(song: Song, onClose: () -> Unit) {
    val context = LocalContext.current
    val isPlaying by VlcMusicPlayer.isPlaying.collectAsState()
    val position by VlcMusicPlayer.position.collectAsState()
    val duration by VlcMusicPlayer.duration.collectAsState()
    val shuffle by VlcMusicPlayer.shuffle.collectAsState()
    val repeat by VlcMusicPlayer.repeat.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    val art = rememberAlbumBitmap(song.artKey, 720)

    Box(Modifier.fillMaxSize().background(NothingBlack)) {
        if (art != null) {
            Image(
                painter = BitmapPainter(art.asImageBitmap()),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.55f,
                modifier = Modifier.fillMaxSize().blur(48.dp)
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to NothingBlack.copy(alpha = 0.82f),
                    0.45f to NothingBlack.copy(alpha = 0.5f),
                    1f to NothingBlack
                )
            )
        )

        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VlcIconButton(R.drawable.ic_chevron_down, onClose)
                Spacer(Modifier.weight(1f))
                VlcIconButton(R.drawable.ic_more, { showMenu = true })
            }

            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                AlbumArt(song.artKey, Modifier.aspectRatio(1f), corner = 0.dp, pxTarget = 720)
            }

            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(
                    song.title,
                    color = NothingTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    song.artist,
                    color = NothingTextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Seek10Button(forward = false) {
                    VlcMusicPlayer.seekTo((position - 10_000L).coerceAtLeast(0L))
                }
                Spacer(Modifier.width(28.dp))
                Seek10Button(forward = true) {
                    val limit = if (duration > 0L) duration else Long.MAX_VALUE
                    VlcMusicPlayer.seekTo((position + 10_000L).coerceAtMost(limit))
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDuration(position), color = NothingTextSecondary, fontSize = 11.sp)
                Text(formatDuration(duration), color = NothingTextSecondary, fontSize = 11.sp)
            }
            VlcSeekBar(
                progress = if (duration > 0L) position.toFloat() / duration.toFloat() else 0f,
                onSeek = { fraction -> VlcMusicPlayer.seekTo((fraction * duration).toLong()) },
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.clickable { VlcMusicPlayer.toggleShuffle() }.padding(10.dp)) {
                    VlcIcon(R.drawable.ic_shuffle, 22.dp, if (shuffle) NothingGold else NothingTextSecondary)
                }
                VlcIconButton(R.drawable.ic_prev, { VlcMusicPlayer.playPrevious() }, size = 26.dp)
                VlcPlayCircle(isPlaying = isPlaying, size = 62.dp) { VlcMusicPlayer.togglePlayPause() }
                VlcIconButton(R.drawable.ic_next, { VlcMusicPlayer.playNext() }, size = 26.dp)
                Box(Modifier.clickable { VlcMusicPlayer.cycleRepeat() }.padding(10.dp)) {
                    VlcIcon(
                        if (repeat == VlcMusicPlayer.RepeatMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                        22.dp,
                        if (repeat == VlcMusicPlayer.RepeatMode.OFF) NothingTextSecondary else NothingGold
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (showQueue) {
            QueueScreen(onClose = { showQueue = false })
        }
    }

    if (showMenu) {
        ModalBottomSheet(onDismissRequest = { showMenu = false }, containerColor = NothingSurface2) {
            Column(Modifier.padding(bottom = 12.dp)) {
                VlcMenuRow(R.drawable.ic_timer, "Sleep timer") {
                    showMenu = false
                    showSleep = true
                }
                VlcMenuRow(R.drawable.ic_equalizer, "Equalizer") {
                    showMenu = false
                    showEq = true
                }
                VlcMenuRow(R.drawable.ic_queue, "Play queue") {
                    showMenu = false
                    showQueue = true
                }
                VlcMenuRow(R.drawable.ic_info, "Information") {
                    showMenu = false
                    showInfo = true
                }
                VlcMenuRow(R.drawable.ic_share, "Share") {
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, "${song.title} - ${song.artist}")
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, "Share"))
                    showMenu = false
                }
                VlcMenuRow(R.drawable.ic_close, "Stop") {
                    VlcMusicPlayer.stop()
                    showMenu = false
                }
            }
        }
    }

    if (showEq) {
        ModalBottomSheet(onDismissRequest = { showEq = false }, containerColor = NothingSurface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Equalizer",
                    color = NothingTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                )
                EqualizerContent()
            }
        }
    }

    if (showSleep) {
        SleepTimerDialog(onDismiss = { showSleep = false })
    }

    if (showInfo) {
        SongInfoSheet(song, context) { showInfo = false }
    }
}

@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NothingSurface2,
        title = { Text("Sleep timer", color = NothingTextPrimary, fontSize = 18.sp) },
        text = {
            Column {
                listOf(15, 30, 45, 60).forEach { minutes ->
                    Text(
                        "$minutes minutes",
                        color = NothingTextPrimary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                SleepTimer.start(minutes)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp)
                    )
                }
                Text(
                    "Cancel timer",
                    color = NothingGoldDim,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            SleepTimer.cancel()
                            onDismiss()
                        }
                        .padding(vertical = 10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NothingGold) }
        }
    )
}
