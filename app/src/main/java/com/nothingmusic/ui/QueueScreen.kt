package com.nothingmusic.ui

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
                        Column(Modifier.weight(1f)) {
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
                        VlcIconButton(R.drawable.ic_chevron_up, {
                            if (i > 0) {
                                val newQueue = queue.toMutableList()
                                val moved = newQueue.removeAt(i)
                                newQueue.add(i - 1, moved)
                                val newIndex = when (index) {
                                    i -> i - 1
                                    i - 1 -> i
                                    else -> index
                                }
                                VlcMusicPlayer.playQueue(context, newQueue, newIndex, label)
                            }
                        }, size = 18.dp, tint = NothingTextSecondary)
                        if (queue.size > 1) {
                            VlcIconButton(R.drawable.ic_close, {
                                val newQueue = queue.toMutableList().apply { removeAt(i) }
                                val newIndex = if (i < index) (index - 1) else index
                                VlcMusicPlayer.playQueue(
                                    context,
                                    newQueue,
                                    newIndex.coerceIn(0, newQueue.size - 1),
                                    label
                                )
                            }, size = 18.dp, tint = NothingTextSecondary)
                        }
                    }
                }
            }
        }
    }
}
