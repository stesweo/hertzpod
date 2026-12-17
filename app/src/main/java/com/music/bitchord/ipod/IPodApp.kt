package com.music.bitchord.ipod

import android.Manifest
import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.Song
import com.music.bitchord.playback.SleepTimer
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.playback.toggleShuffle
import com.music.bitchord.ui.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal sealed interface Page {
    data object Home : Page
    data object Music : Page
    data object CoverFlow : Page
    data object Playlists : Page
    data object Artists : Page
    data object Albums : Page
    data object Songs : Page
    data class Artist(val name: String) : Page
    data class Album(val name: String) : Page
    data class Playlist(val id: String) : Page
    data object NowPlaying : Page
    data object Options : Page
    data object Queue : Page
    data object Lyrics : Page
    data object Sleep : Page
    data object Settings : Page
}

internal class PageEntry(val page: Page) {
    var selected by mutableIntStateOf(0)
}

internal data class MenuItem(
    val label: String,
    val detail: String? = null,
    val arrow: Boolean = true,
    val onSelect: () -> Unit,
)

internal enum class NowPlayingMode { Volume, Scrub }

private const val MAX_QUEUE = 500

@Composable
fun IPodApp(onOpenHertz: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = rememberMediaController()
    val player = rememberPlayerState(controller)
    val viewModel: MainViewModel = viewModel()
    val playlists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
    val liked by OfflinePlaylists.liked.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val lyricsChecked by viewModel.lyricsChecked.collectAsStateWithLifecycle()

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { reload++ }
    LaunchedEffect(Unit) {
        if (!LocalMediaRepository.hasStoragePermission(context)) permissionLauncher.launch(permission)
    }
    LaunchedEffect(reload) {
        songs = runCatching { LocalMediaRepository.getLocalMusic(context) }
            .getOrDefault(emptyList())
            .sortedBy { it.title.lowercase() }
    }
    val albums = remember(songs) {
        songs.groupBy { it.albumName ?: "Unknown Album" }
            .mapValues { (_, tracks) -> tracks.sortedBy { it.trackNumber ?: Int.MAX_VALUE } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    val artists = remember(songs) {
        songs.groupBy { it.artist }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    val stack = remember { mutableStateListOf(PageEntry(Page.Home)) }
    fun open(page: Page) {
        stack.add(PageEntry(page))
    }
    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
    BackHandler(enabled = stack.size > 1) { back() }

    fun play(list: List<Song>, index: Int) {
        val c = controller ?: return
        if (list.isEmpty()) return
        // Keep very large libraries from being sent to the session in one go.
        val from = (index - MAX_QUEUE / 2).coerceIn(0, maxOf(0, list.size - MAX_QUEUE))
        val window = list.subList(from, minOf(list.size, from + MAX_QUEUE)).toList()
        scope.launch {
            c.playSongs(window, index - from)
            open(Page.NowPlaying)
        }
    }

    fun songItems(list: List<Song>) = list.mapIndexed { i, song ->
        MenuItem(song.title, arrow = false) { play(list, i) }
    }

    val entry = stack.last()
    val page = entry.page
    val song = player.song

    var mode by remember { mutableStateOf<NowPlayingMode?>(null) }
    var modeTouch by remember { mutableIntStateOf(0) }
    var scrubMs by remember { mutableStateOf(0L) }
    LaunchedEffect(mode, modeTouch) {
        val current = mode ?: return@LaunchedEffect
        delay(if (current == NowPlayingMode.Volume) 2000 else 4000)
        mode = null
    }
    LaunchedEffect(page, song?.videoId) { mode = null }

    LaunchedEffect(page, song?.videoId, player.durationMs) {
        if (page == Page.Lyrics && song != null) {
            viewModel.loadLyrics(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                durationMs = player.durationMs,
                album = song.albumName,
                localUri = song.localUri,
            )
        }
    }

    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    val items: List<MenuItem> = when (page) {
        Page.Home -> buildList {
            add(MenuItem("Music") { open(Page.Music) })
            add(MenuItem("Cover Flow") { open(Page.CoverFlow) })
            add(MenuItem("Shuffle Songs", arrow = false) {
                if (songs.isNotEmpty()) play(songs.shuffled(), 0)
            })
            if (song != null) add(MenuItem("Now Playing") { open(Page.NowPlaying) })
            add(MenuItem("Settings") { open(Page.Settings) })
            add(MenuItem("Hertz") { onOpenHertz() })
        }
        Page.Music -> listOf(
            MenuItem("Playlists") { open(Page.Playlists) },
            MenuItem("Artists") { open(Page.Artists) },
            MenuItem("Albums") { open(Page.Albums) },
            MenuItem("Songs") { open(Page.Songs) },
        )
        Page.Songs -> songItems(songs)
        Page.Artists -> artists.keys.map { name -> MenuItem(name) { open(Page.Artist(name)) } }
        Page.Albums -> albums.keys.map { name -> MenuItem(name) { open(Page.Album(name)) } }
        is Page.Artist -> songItems(artists[page.name].orEmpty())
        is Page.Album -> songItems(albums[page.name].orEmpty())
        Page.Playlists -> playlists.map { p ->
            MenuItem(p.title, detail = p.songs.size.toString()) { open(Page.Playlist(p.id)) }
        }
        is Page.Playlist -> songItems(playlists.firstOrNull { it.id == page.id }?.songs.orEmpty())
        Page.Queue -> player.queue.mapIndexed { i, queued ->
            MenuItem(queued.title, detail = if (i == player.queueIndex) "♪" else null, arrow = false) {
                controller?.seekToDefaultPosition(i)
                controller?.play()
                back()
            }
        }
        Page.Options -> buildList {
            if (song?.localUri != null) {
                val isLiked = song.localUri in liked
                add(MenuItem(if (isLiked) "Remove from Liked" else "Add to Liked", arrow = false) {
                    OfflinePlaylists.toggleLike(song)
                })
            }
            add(MenuItem("Lyrics") { open(Page.Lyrics) })
            add(MenuItem("Up Next") { open(Page.Queue) })
            add(MenuItem("Shuffle", arrow = false) { controller?.toggleShuffle() })
            val repeat = when (player.repeatMode) {
                1 -> "One"
                2 -> "All"
                else -> "Off"
            }
            add(MenuItem("Repeat", detail = repeat, arrow = false) {
                // Media3: 0 off, 1 one, 2 all.
                controller?.let {
                    it.repeatMode = when (it.repeatMode) {
                        0 -> 2
                        2 -> 1
                        else -> 0
                    }
                }
            })
            add(MenuItem("Sleep Timer") { open(Page.Sleep) })
            add(MenuItem("Equalizer & more in Hertz") { onOpenHertz() })
        }
        Page.Sleep -> buildList {
            add(MenuItem("Off", arrow = false) { SleepTimer.cancel(); back() })
            SleepTimer.PRESETS.forEach { minutes ->
                add(MenuItem("$minutes minutes", arrow = false) { SleepTimer.start(minutes); back() })
            }
            add(MenuItem("End of song", arrow = false) { SleepTimer.startAfterTrack(); back() })
        }
        Page.Settings -> listOf(
            MenuItem("Body Color", IPodSettings.body.label, false) { IPodSettings.nextBody() },
            MenuItem("Dark Screen", onOff(IPodSettings.darkScreen), false) { IPodSettings.toggleDark() },
            MenuItem("Click Sounds", onOff(IPodSettings.clicks), false) { IPodSettings.toggleClicks() },
            MenuItem("Vibration", onOff(IPodSettings.haptics), false) { IPodSettings.toggleHaptics() },
            MenuItem("Refresh Library", "${songs.size}", false) {
                if (LocalMediaRepository.hasStoragePermission(context)) reload++
                else permissionLauncher.launch(permission)
            },
            MenuItem("All Settings in Hertz") { onOpenHertz() },
        )
        Page.CoverFlow, Page.NowPlaying, Page.Lyrics -> emptyList()
    }

    val albumList = remember(albums) { albums.entries.map { it.key to it.value } }
    val count = when (page) {
        Page.CoverFlow -> albumList.size
        Page.Lyrics -> lyrics?.size ?: 0
        else -> items.size
    }

    fun select() {
        when (page) {
            Page.CoverFlow -> albumList.getOrNull(entry.selected)?.let { open(Page.Album(it.first)) }
            Page.NowPlaying -> {
                if (mode == NowPlayingMode.Scrub) {
                    controller?.seekTo(scrubMs)
                    mode = null
                } else {
                    scrubMs = player.position.positionMs
                    mode = NowPlayingMode.Scrub
                    modeTouch++
                }
            }
            Page.Lyrics -> Unit
            else -> items.getOrNull(entry.selected)?.onSelect?.invoke()
        }
    }

    fun scroll(direction: Int) {
        if (page == Page.NowPlaying) {
            if (mode == NowPlayingMode.Scrub) {
                scrubMs = (scrubMs + direction * 5000L).coerceIn(0L, player.durationMs.coerceAtLeast(0L))
            } else {
                mode = NowPlayingMode.Volume
                audio.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    0,
                )
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            modeTouch++
        } else if (count > 0) {
            entry.selected = (entry.selected + direction).coerceIn(0, count - 1)
        }
    }

    fun button(which: WheelButton) {
        when (which) {
            WheelButton.Menu -> back()
            WheelButton.Select -> select()
            WheelButton.Next -> controller?.seekToNext()
            WheelButton.Previous -> controller?.seekToPrevious()
            WheelButton.PlayPause -> controller?.let { if (it.isPlaying) it.pause() else it.play() }
        }
    }

    val body = IPodSettings.body
    val title = when (page) {
        Page.Home -> "HertzPod"
        Page.Music -> "Music"
        Page.CoverFlow -> "Cover Flow"
        Page.Playlists -> "Playlists"
        Page.Artists -> "Artists"
        Page.Albums -> "Albums"
        Page.Songs -> "Songs"
        is Page.Artist -> page.name
        is Page.Album -> page.name
        is Page.Playlist -> playlists.firstOrNull { it.id == page.id }?.title ?: "Playlist"
        Page.NowPlaying -> "Now Playing"
        Page.Options -> "Options"
        Page.Queue -> "Up Next"
        Page.Lyrics -> "Lyrics"
        Page.Sleep -> "Sleep Timer"
        Page.Settings -> "Settings"
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(body.top, body.bottom)))
            .safeDrawingPadding(),
    ) {
        val landscape = maxWidth > maxHeight
        val screen: @Composable (Modifier) -> Unit = { modifier ->
            Box(
                modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(4.dp, Color(0xFF101010), RoundedCornerShape(12.dp))
                    .padding(4.dp),
            ) {
                IPodScreen(
                    title = title,
                    isPlaying = player.isPlaying,
                    entry = entry,
                    items = items,
                    albums = albumList,
                    player = player,
                    mode = mode,
                    scrubMs = scrubMs,
                    volume = volume.toFloat() / maxVolume,
                    lyrics = lyrics,
                    lyricsChecked = lyricsChecked,
                    onTap = { index ->
                        entry.selected = index
                        select()
                    },
                    onOptions = { open(Page.Options) },
                )
            }
        }
        if (landscape) {
            val wheelSize = min(maxHeight * 0.85f, maxWidth * 0.38f)
            val screenWidth = maxWidth - wheelSize - 56.dp
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                screen(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(screenWidth)
                        .fillMaxSize(),
                )
                ClickWheel(wheelSize, body, ::scroll, ::button, Modifier.align(Alignment.CenterEnd))
            }
        } else {
            val wheelSize = min(maxWidth * 0.78f, maxHeight * 0.42f)
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                screen(Modifier.fillMaxWidth().weight(1f))
                Spacer(Modifier.height(24.dp))
                ClickWheel(wheelSize, body, ::scroll, ::button)
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun onOff(value: Boolean) = if (value) "On" else "Off"
