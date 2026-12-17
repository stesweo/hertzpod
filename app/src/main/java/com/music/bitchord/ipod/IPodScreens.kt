package com.music.bitchord.ipod

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.PlayerState
import kotlin.math.abs

private val highlight = Brush.verticalGradient(listOf(Color(0xFF63B1F2), Color(0xFF1D6FD0)))

private val screenBackground get() = if (IPodSettings.darkScreen) Color(0xFF0C0C0D) else Color.White
private val ink get() = if (IPodSettings.darkScreen) Color(0xFFEDEDED) else Color(0xFF111111)
private val subtle get() = if (IPodSettings.darkScreen) Color(0xFF9A9A9A) else Color(0xFF666666)

@Composable
internal fun IPodScreen(
    title: String,
    isPlaying: Boolean,
    entry: PageEntry,
    items: List<MenuItem>,
    albums: List<Pair<String, List<Song>>>,
    player: PlayerState,
    mode: NowPlayingMode?,
    scrubMs: Long,
    volume: Float,
    lyrics: List<LyricLine>?,
    lyricsChecked: Boolean,
    onTap: (Int) -> Unit,
    onOptions: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(screenBackground)) {
        TitleBar(title, isPlaying)
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            key(entry) {
                when (entry.page) {
                    Page.Home -> Row(Modifier.fillMaxSize()) {
                        MenuList(entry, items, onTap, Modifier.weight(1f))
                        Artwork(
                            player.song?.thumbnailUrl ?: albums.firstOrNull()?.second?.firstOrNull()?.thumbnailUrl,
                            Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    Page.CoverFlow -> CoverFlow(entry.selected, albums, onTap)
                    Page.NowPlaying -> NowPlaying(player, mode, scrubMs, volume, onOptions)
                    Page.Lyrics -> Lyrics(entry, lyrics, lyricsChecked)
                    else -> if (items.isEmpty()) Empty("Nothing here yet") else MenuList(entry, items, onTap)
                }
            }
        }
    }
}

@Composable
private fun TitleBar(title: String, isPlaying: Boolean) {
    val dark = IPodSettings.darkScreen
    Box(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .background(
                Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF38393C), Color(0xFF1C1D1F))
                    else listOf(Color(0xFFF7F7F7), Color(0xFFC9CCD1)),
                ),
            )
            .padding(horizontal = 10.dp),
    ) {
        Icon(
            if (isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            null,
            tint = Color(0xFF2F7FD8),
            modifier = Modifier.align(Alignment.CenterStart).size(20.dp),
        )
        Text(
            title,
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MenuList(
    entry: PageEntry,
    items: List<MenuItem>,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    LaunchedEffect(entry.selected, items.size) {
        if (items.isEmpty()) return@LaunchedEffect
        if (entry.selected > items.lastIndex) entry.selected = items.lastIndex
        val visible = state.layoutInfo.visibleItemsInfo
        val viewportEnd = state.layoutInfo.viewportEndOffset
        val fully = visible.filter { it.offset >= 0 && it.offset + it.size <= viewportEnd }
        val first = fully.firstOrNull()?.index ?: 0
        val last = fully.lastOrNull()?.index ?: -1
        when {
            entry.selected < first || last < 0 -> state.scrollToItem(entry.selected)
            entry.selected > last -> state.scrollToItem((entry.selected - (last - first)).coerceAtLeast(0))
        }
    }
    LazyColumn(modifier.fillMaxHeight(), state = state) {
        itemsIndexed(items) { index, item ->
            val selected = index == entry.selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .then(if (selected) Modifier.background(highlight) else Modifier)
                    .clickable { onTap(index) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.label,
                    color = if (selected) Color.White else ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = if (selected) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).then(if (selected) Modifier.basicMarquee() else Modifier),
                )
                item.detail?.let {
                    Text(it, color = if (selected) Color.White else subtle, fontSize = 13.sp)
                }
                if (item.arrow) {
                    Text(
                        "  ›",
                        color = if (selected) Color.White else subtle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun Artwork(url: String?, modifier: Modifier) {
    Box(
        modifier.background(Color(0xFF2A2B2E)).clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFF6B6D72), modifier = Modifier.size(48.dp))
        if (url != null) {
            AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Empty(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, color = subtle, fontSize = 14.sp)
    }
}

@Composable
private fun CoverFlow(selected: Int, albums: List<Pair<String, List<Song>>>, onTap: (Int) -> Unit) {
    if (albums.isEmpty()) {
        Empty("No albums found")
        return
    }
    val position by animateFloatAsState(selected.toFloat(), label = "coverflow")
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val size: Dp = min(maxWidth * 0.48f, maxHeight * 0.58f)
        val centre = position.toInt()
        for (index in (centre - 5)..(centre + 6)) {
            val album = albums.getOrNull(index) ?: continue
            key(index) {
                val offset = index - position
                val side = offset.coerceIn(-1f, 1f)
                val extra = offset - side
                val x = size * (side * 0.72f + extra * 0.26f)
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = x, y = maxHeight * 0.07f)
                        .zIndex(-abs(offset))
                        .graphicsLayer {
                            rotationY = -side * 58f
                            cameraDistance = 14f * density
                            val scale = 1f - 0.16f * abs(side)
                            scaleX = scale
                            scaleY = scale
                        },
                ) {
                    Artwork(
                        album.second.firstOrNull()?.thumbnailUrl,
                        Modifier.size(size).clickable { onTap(index) },
                    )
                    // Reflection
                    Box(Modifier.size(size, size * 0.35f).clipToBounds()) {
                        Artwork(
                            album.second.firstOrNull()?.thumbnailUrl,
                            Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(size).graphicsLayer {
                                scaleY = -1f
                                alpha = 0.35f
                            },
                        )
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Black)),
                            ),
                        )
                    }
                }
            }
        }
        albums.getOrNull(selected)?.let { (name, tracks) ->
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(10f)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    tracks.firstOrNull()?.artist.orEmpty(),
                    color = Color(0xFFAAAAAA),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NowPlaying(
    player: PlayerState,
    mode: NowPlayingMode?,
    scrubMs: Long,
    volume: Float,
    onOptions: () -> Unit,
) {
    val song = player.song
    if (song == null) {
        Empty("Nothing playing")
        return
    }
    val liked = OfflinePlaylists.isLiked(song)
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                if (player.queue.isEmpty()) "" else "${player.queueIndex + 1} of ${player.queue.size}",
                color = subtle,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (liked) "♥  Options" else "Options",
                color = Color(0xFF2F7FD8),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onOptions).padding(start = 12.dp, bottom = 6.dp),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Artwork(song.thumbnailUrl, Modifier.size(min(maxWidth, maxHeight)))
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                song.title,
                color = ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(song.artist, color = subtle, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            song.albumName?.let {
                Text(it, color = subtle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            player.error?.let {
                Text(it, color = Color(0xFFD63A3F), fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(10.dp))
        val duration = player.durationMs.coerceAtLeast(0L)
        if (mode == NowPlayingMode.Volume) {
            Bar(volume, scrubbing = false)
            Text(
                "Volume",
                color = subtle,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        } else {
            val shown = if (mode == NowPlayingMode.Scrub) scrubMs else player.position.positionMs
            Bar(
                if (duration > 0) shown.toFloat() / duration else 0f,
                scrubbing = mode == NowPlayingMode.Scrub,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(time(shown), color = subtle, fontSize = 11.sp)
                Text("-" + time((duration - shown).coerceAtLeast(0L)), color = subtle, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, scrubbing: Boolean) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .background(if (IPodSettings.darkScreen) Color(0xFF2B2C2F) else Color(0xFFDDE0E4)),
    ) {
        val value = fraction.coerceIn(0f, 1f)
        if (scrubbing) {
            Box(
                Modifier
                    .offset(x = (maxWidth - 12.dp) * value)
                    .width(12.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF1D6FD0)),
            )
        } else {
            Box(Modifier.fillMaxWidth(value).fillMaxHeight().background(highlight))
        }
    }
}

@Composable
private fun Lyrics(entry: PageEntry, lyrics: List<LyricLine>?, checked: Boolean) {
    when {
        lyrics.isNullOrEmpty() -> Empty(if (checked) "No lyrics found" else "Looking for lyrics…")
        else -> {
            val state = rememberLazyListState()
            LaunchedEffect(entry.selected) {
                state.animateScrollToItem(entry.selected.coerceIn(0, lyrics.lastIndex))
            }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), state = state) {
                itemsIndexed(lyrics) { _, line ->
                    Text(
                        line.text.ifEmpty { "♪" },
                        color = ink,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 5.dp),
                    )
                }
            }
        }
    }
}

private fun time(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
