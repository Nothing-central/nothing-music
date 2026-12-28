package com.nothingmusic.ui

import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nothingmusic.data.PlaylistStore
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingGoldDim
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothingmusic.R
import com.nothingmusic.VlcMusicPlayer
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingDivider
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary

@Composable
fun QueueScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val queue by VlcMusicPlayer.queue.collectAsState()
    val index by VlcMusicPlayer.currentIndex.collectAsState()
    val label by VlcMusicPlayer.queueLabel.collectAsState()
    var saving by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    if (saving) {
        AlertDialog(
            onDismissRequest = { saving = false },
            containerColor = NothingSurface2,
            title = { Text("Save as playlist", color = NothingTextPrimary, fontSize = 18.sp) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        val chosen = VlcMusicPlayer.selectedSongs().map { it.id }.distinct()
                        val made = PlaylistStore.create(context, name.trim())
                        val all = PlaylistStore.load(context).map {
                            if (it.id == made.id) it.copy(songIds = chosen) else it
                        }
                        PlaylistStore.save(context, all)
                        android.widget.Toast.makeText(context, "Playlist saved (${chosen.size} tracks)", android.widget.Toast.LENGTH_SHORT).show()
                        name = ""
                        saving = false
                    }
                }) { Text("Save", color = NothingGold) }
            },
            dismissButton = {
                TextButton(onClick = { saving = false }) { Text("Cancel", color = NothingGoldDim) }
            }
        )
    }

    Column(Modifier.fillMaxSize().background(NothingBlack)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            VlcIconButton(R.drawable.ic_back, onClose)
            Column(Modifier.weight(1f)) {
                Text(
                    label.ifBlank { "Play queue" },
                    color = NothingTextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("${queue.size} tracks", color = NothingTextSecondary, fontSize = 11.sp)
            }
            if (queue.isNotEmpty()) {
                VlcIconButton(R.drawable.ic_add, { saving = true }, tint = NothingGold)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))

        if (queue.isEmpty()) {
            Box(Modifier.weight(1f)) { EmptyState("Queue is empty") }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(queue, key = { i, song -> "${song.id}_$i" }) { i, song ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
                            if (i == index) {
                                VlcIcon(R.drawable.ic_equalizer, 15.dp, NothingGold)
                            } else {
                                Text("${i + 1}", color = NothingTextSecondary, fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clickable { VlcMusicPlayer.jumpTo(i) }) {
                            Text(
                                song.title,
                                color = if (i == index) NothingGold else NothingTextPrimary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artist,
                                color = NothingTextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        VlcIconButton(R.drawable.ic_chevron_up, { VlcMusicPlayer.move(i, i - 1) }, size = 18.dp, tint = NothingTextSecondary)
                        VlcIconButton(R.drawable.ic_chevron_down, { VlcMusicPlayer.move(i, i + 1) }, size = 18.dp, tint = NothingTextSecondary)
                        if (queue.size > 1) {
                            VlcIconButton(R.drawable.ic_close, { VlcMusicPlayer.removeFromQueue(i) }, size = 18.dp, tint = NothingTextSecondary)
                        }
                    }
                }
            }
        }
    }
}
