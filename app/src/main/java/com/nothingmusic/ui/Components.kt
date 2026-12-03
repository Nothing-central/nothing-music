package com.nothingmusic.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothingmusic.R
import com.nothingmusic.data.Song
import com.nothingmusic.ui.theme.NothingBlack
import com.nothingmusic.ui.theme.NothingDivider
import com.nothingmusic.ui.theme.NothingGold
import com.nothingmusic.ui.theme.NothingSurface
import com.nothingmusic.ui.theme.NothingSurface2
import com.nothingmusic.ui.theme.NothingTextPrimary
import com.nothingmusic.ui.theme.NothingTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A flat, untinted icon sized for VLC style toolbars and lists. */
@Composable
fun VlcIcon(res: Int, size: Dp = 24.dp, tint: Color = NothingTextPrimary) {
    Icon(painter = painterResource(res), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun VlcIconButton(res: Int, onClick: () -> Unit, size: Dp = 22.dp, tint: Color = NothingTextPrimary) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        VlcIcon(res, size, tint)
    }
}

/** Flat black app bar: brand mark, wordmark, search and overflow. */
@Composable
fun VlcTopBar(onSearch: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VlcIcon(R.drawable.ic_brand_note, 24.dp, NothingGold)
        Spacer(Modifier.width(12.dp))
        Text(
            "Music",
            color = NothingTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        VlcIconButton(R.drawable.ic_search, onSearch)
        VlcIconButton(R.drawable.ic_more, onMore)
    }
}

/** Uppercase, letter spaced tab strip with a thin accent underline, as in VLC's audio browser. */
@Composable
fun VlcTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            tabs.forEachIndexed { index, label ->
                val active = index == selected
                Column(
                    Modifier
                        .clickable { onSelect(index) }
                        .drawBehind {
                            if (active) {
                                val thickness = 2.dp.toPx()
                                drawRect(
                                    color = NothingGold,
                                    topLeft = Offset(0f, size.height - thickness),
                                    size = Size(size.width, thickness)
                                )
                            }
                        }
                ) {
                    Text(
                        label.uppercase(),
                        color = if (active) NothingGold else NothingTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.3.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
    }
}

@Composable
fun VlcSearchField(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp).height(52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VlcIcon(R.drawable.ic_search, 20.dp, NothingTextSecondary)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search", color = NothingTextSecondary, fontSize = 16.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = NothingTextPrimary, fontSize = 16.sp),
                cursorBrush = SolidColor(NothingGold),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
            VlcIcon(R.drawable.ic_close, 20.dp, NothingTextSecondary)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Throwable) {
        }
    }
}

data class NavItem(val label: String, val icon: Int)

/** Bottom navigation with icon above label and an accent highlight for the active destination. */
@Composable
fun VlcBottomBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(NothingSurface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(NothingDivider))
        Row(Modifier.fillMaxWidth().height(60.dp)) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    VlcIcon(item.icon, 23.dp, if (active) NothingGold else NothingTextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.label,
                        color = if (active) NothingGold else NothingTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun VlcFab(icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(56.dp).clip(CircleShape).background(NothingGold).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        VlcIcon(icon, 24.dp, NothingBlack)
    }
}

/** Mini player: hairline progress on top, cover, two line text, elapsed time and an accent play button. */
@Composable
fun VlcMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    onClick: () -> Unit,
    onToggle: () -> Unit
) {
    val fraction = if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth().background(NothingSurface).clickable { onClick() }) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(NothingSurface2)) {
            if (fraction > 0f) {
                Box(Modifier.fillMaxWidth(fraction).height(2.dp).background(NothingGold))
            }
        }
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArt(song.albumArtUri, Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, color = NothingTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = NothingTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(formatDuration(position), color = NothingTextSecondary, fontSize = 12.sp)
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(NothingGold).clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                VlcIcon(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play, 18.dp, NothingBlack)
            }
        }
    }
}

/** Standard VLC list row: 40dp cover, up to two title lines, grey subtitle, overflow button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VlcSongRow(
    song: Song,
    subtitle: String = song.artist,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    onMore: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(song.albumArtUri, Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = remember(song.title, subtitle, isCurrent) {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = if (isCurrent) NothingGold else NothingTextPrimary)) {
                        append(song.title)
                    }
                    append("\n")
                    withStyle(SpanStyle(color = NothingTextSecondary, fontSize = 12.sp)) {
                        append(subtitle)
                    }
                }
            },
            style = TextStyle(fontSize = 15.sp, lineHeight = 19.sp),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 2.dp)
        )
        if (onMore != null) {
            Box(
                Modifier.size(40.dp).clickable { onMore() },
                contentAlignment = Alignment.Center
            ) {
                VlcIcon(R.drawable.ic_more, 18.dp, NothingTextSecondary)
            }
        }
    }
}

/** Simple row for artists, genres and playlists: 40dp icon tile, title, optional subtitle. */
@Composable
fun VlcMediaRow(
    icon: Int,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    onMore: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).background(NothingSurface2, RoundedCornerShape(2.dp)),
            contentAlignment = Alignment.Center
        ) {
            VlcIcon(icon, 22.dp, NothingTextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NothingTextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, color = NothingTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onMore != null) {
            IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                VlcIcon(R.drawable.ic_more, 18.dp, NothingTextSecondary)
            }
        }
    }
}

@Composable
fun AlbumArt(uri: String?, modifier: Modifier = Modifier, corner: Dp = 2.dp, pxTarget: Int = 176) {
    val bmp = rememberAlbumBitmap(uri, pxTarget)
    val painter = remember(bmp) { bmp?.asImageBitmap()?.let { BitmapPainter(it) } }
    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(corner)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier.clip(RoundedCornerShape(corner)).background(NothingSurface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tab_tracks),
                contentDescription = null,
                tint = NothingTextSecondary,
                modifier = Modifier.fillMaxSize(0.42f)
            )
        }
    }
}

/** Decoded covers kept across list recycling so scrolling never re-decodes the same art. */
private val albumArtCache = object : android.util.LruCache<String, Bitmap>(160) {
    override fun sizeOf(key: String, value: Bitmap): Int = 1
}

/**
 * Decodes the library covers once, ahead of any scrolling, so list rows never show the
 * placeholder while the artwork is still being read from disk.
 */
suspend fun warmAlbumArtCache(context: android.content.Context, songs: List<Song>, limit: Int = 120) {
    withContext(Dispatchers.IO) {
        val targets = songs.asSequence()
            .mapNotNull { it.albumArtUri }
            .distinct()
            .take(limit)
            .toList()
        targets.forEach { uri ->
            val key = "$uri|176"
            if (albumArtCache.get(key) == null) {
                decodeAlbumArt(context, uri, 176)?.let { albumArtCache.put(key, it) }
            }
        }
    }
}

@Composable
fun rememberAlbumBitmap(uri: String?, targetPx: Int = 176): Bitmap? {
    val context = LocalContext.current
    val cacheKey = uri?.let { "$it|$targetPx" }
    var bmp by remember(cacheKey) { mutableStateOf(cacheKey?.let { albumArtCache.get(it) }) }
    LaunchedEffect(cacheKey) {
        if (cacheKey == null || uri.isNullOrBlank() || bmp != null) return@LaunchedEffect
        bmp = withContext(Dispatchers.IO) {
            albumArtCache.get(cacheKey) ?: decodeAlbumArt(context, uri, targetPx)?.also {
                albumArtCache.put(cacheKey, it)
            }
        }
    }
    return bmp
}

private fun decodeAlbumArt(context: android.content.Context, uri: String, targetPx: Int): Bitmap? {
    val resolver = context.contentResolver
    val parsed = Uri.parse(uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    try {
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    } catch (_: Throwable) {
    }
    var sample = 1
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    if (longest > 0) {
        while (longest / (sample * 2) >= targetPx) sample *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return try {
        resolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (_: Throwable) {
        try {
            BitmapFactory.decodeFile(uri, options)
        } catch (_: Throwable) {
            null
        }
    }
}

@Composable
fun VlcPlayCircle(isPlaying: Boolean, size: Dp = 56.dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, NothingTextPrimary, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        VlcIcon(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play, size * 0.46f, NothingTextPrimary)
    }
}

@Composable
fun VlcFilledCircleButton(icon: Int, onClick: () -> Unit, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(NothingGold).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        VlcIcon(icon, size * 0.5f, NothingBlack)
    }
}

@Composable
fun Seek10Button(forward: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        VlcIcon(if (forward) R.drawable.ic_forward else R.drawable.ic_replay, 30.dp, NothingTextPrimary)
        Text("10", color = NothingTextPrimary, fontSize = 8.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Hairline seek bar with a small round thumb, like VLC's player progress bar. */
@Composable
fun VlcSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
    activeColor: Color = NothingGold,
    thumbVisible: Boolean = true
) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset -> onSeek((offset.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onFinished() },
                    onDragCancel = { onFinished() }
                ) { change, _ ->
                    onSeek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val radius = 7.dp.toPx()
        val cy = this.size.height / 2f
        val startX = if (thumbVisible) radius else 0f
        val endX = if (thumbVisible) this.size.width - radius else this.size.width
        val span = (endX - startX).coerceAtLeast(1f)
        val px = startX + span * progress.coerceIn(0f, 1f)
        drawLine(NothingSurface2, Offset(startX, cy), Offset(endX, cy), 2.5.dp.toPx(), StrokeCap.Round)
        if (px > startX) {
            drawLine(activeColor, Offset(startX, cy), Offset(px, cy), 2.5.dp.toPx(), StrokeCap.Round)
        }
        if (thumbVisible) {
            drawCircle(activeColor, radius * 0.8f, Offset(px, cy))
        }
    }
}

/** Vertical equalizer band control. */
@Composable
fun VlcBandSlider(
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    Canvas(
        modifier
            .width(24.dp)
            .height(120.dp)
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    onValueChange(max - (offset.y / size.height).coerceIn(0f, 1f) * (max - min))
                    onFinished()
                }
            }
            .pointerInput(min, max) {
                detectVerticalDragGestures(
                    onDragEnd = { onFinished() },
                    onDragCancel = { onFinished() }
                ) { change, _ ->
                    onValueChange(max - (change.position.y / size.height).coerceIn(0f, 1f) * (max - min))
                }
            }
    ) {
        val cx = this.size.width / 2f
        val radius = 6.dp.toPx()
        val top = radius
        val bottom = this.size.height - radius
        val norm = ((value - min) / (max - min)).coerceIn(0f, 1f)
        val cy = bottom - (bottom - top) * norm
        drawLine(NothingTextSecondary, Offset(cx, top), Offset(cx, bottom), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(NothingGold, radius, Offset(cx, cy))
    }
}

@Composable
fun VlcChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) NothingSurface2 else Color.Transparent)
            .border(1.dp, if (selected) NothingGold else NothingDivider, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = if (selected) NothingGold else NothingTextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
fun VlcMenuRow(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VlcIcon(icon, 22.dp, NothingTextPrimary)
        Spacer(Modifier.width(24.dp))
        Text(label, color = NothingTextPrimary, fontSize = 16.sp)
    }
}

@Composable
fun VlcSettingsRow(
    title: String,
    subtitle: String? = null,
    icon: Int? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            VlcIcon(icon, 22.dp, NothingTextSecondary)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = NothingTextPrimary, fontSize = 15.sp)
            if (subtitle != null) {
                Text(subtitle, color = NothingTextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun VlcSectionHeader(title: String) {
    Text(
        title.uppercase(),
        color = NothingGold,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp)
    )
}

@Composable
fun GroupHeader(letter: String) {
    Text(
        letter,
        color = NothingGold,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().background(NothingBlack).padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            VlcIcon(R.drawable.ic_tab_tracks, 44.dp, NothingSurface2)
            Spacer(Modifier.height(12.dp))
            Text(text, color = NothingTextSecondary, fontSize = 14.sp)
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}
