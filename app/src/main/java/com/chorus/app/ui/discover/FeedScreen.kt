package com.chorus.app.ui.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.chorus.app.data.Playlist
import com.chorus.app.data.model.Track
import com.chorus.app.data.remote.Lyrics
import com.chorus.app.ui.components.FullBadge
import com.chorus.app.ui.components.PlaylistSheet
import com.chorus.app.ui.theme.ChorusMuted
import com.chorus.app.ui.theme.ChorusPink
import com.chorus.app.ui.theme.ChorusSurface
import com.chorus.app.util.ArtworkPalette
import com.chorus.app.util.ArtworkTone
import com.chorus.app.util.MusicLinks
import com.chorus.app.util.MusicService
import kotlinx.coroutines.delay

private enum class PanelTab { INFO, LYRICS }

@Composable
fun FeedScreen(vm: ChorusViewModel) {
    val state by vm.feed.collectAsStateWithLifecycle()
    val tracks by vm.visibleTracks.collectAsStateWithLifecycle()
    val startIndex by vm.swipeStartIndex.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()

    if (tracks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val message = state.error
                if (message != null) {
                    Text(message, color = ChorusMuted)
                } else {
                    CircularProgressIndicator(color = ChorusPink)
                    Spacer(Modifier.height(16.dp))
                    Text("Nyiapin lagu buat lu...", color = ChorusMuted)
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0)),
        pageCount = { tracks.size },
    )

    LaunchedEffect(pagerState.currentPage) {
        vm.onPageChanged(pagerState.currentPage)
    }

    var playlistTarget by remember { mutableStateOf<Track?>(null) }

    // Geser horizontal ke arah mana pun = balik ke mode list. Pager-nya vertikal,
    // jadi sumbu horizontal nganggur dan bisa dipake buat navigasi.
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> dragAccumulated += delta },
                onDragStopped = {
                    if (kotlin.math.abs(dragAccumulated) > 180f) vm.setViewMode(ViewMode.LIST)
                    dragAccumulated = 0f
                },
            )
    ) {
        VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val track = tracks[page]
            TrackPage(
                track = track,
                isCurrent = page == pagerState.currentPage,
                isPlaying = isPlaying,
                player = vm.player.exo,
                detail = if (page == pagerState.currentPage) detail else TrackDetail(loading = true),
                onPlayPause = vm::togglePlayPause,
                onSeek = vm::seekTo,
                onAddToPlaylist = { playlistTarget = track },
            )
        }

        IconButton(
            onClick = { vm.setViewMode(ViewMode.LIST) },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.List,
                contentDescription = "Balik ke mode list",
                tint = Color.White.copy(alpha = 0.85f),
            )
        }
    }

    playlistTarget?.let { track ->
        PlaylistSheet(
            track = track,
            playlists = playlists,
            onDismiss = { playlistTarget = null },
            onPick = { playlist ->
                vm.addToPlaylist(playlist.id, track)
                playlistTarget = null
            },
            onCreate = { name ->
                vm.createPlaylist(name, track)
                playlistTarget = null
            },
        )
    }
}

@Composable
private fun TrackPage(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    player: ExoPlayer,
    detail: TrackDetail,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val context = LocalContext.current

    // Warna teks ngikutin terang-gelapnya cover: cover cerah -> teks gelap,
    // cover gelap -> teks terang. Dihitung dari rata-rata warna gambarnya.
    val tone by produceState(initialValue = ArtworkTone.Dark, track.artworkUrl) {
        value = ArtworkPalette.tone(track.artworkUrl)
    }
    val textColor by animateColorAsState(tone.textColor, label = "textColor")
    val secondaryColor by animateColorAsState(tone.secondaryTextColor, label = "secondaryColor")
    val scrimColor by animateColorAsState(tone.scrim, label = "scrim")

    var panel by remember { mutableStateOf<PanelTab?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }

    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = track.artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(48.dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(scrimColor)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = track.title + " - " + track.artist,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(ChorusSurface)
                    // Sekali tap = play/pause. Double-tap-to-love udah dibuang,
                    // jadi tap tunggal langsung jalan tanpa jeda nunggu tap kedua.
                    .clickable(onClick = onPlayPause),
            )

            Spacer(Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (track.isFullTrack) {
                    Spacer(Modifier.width(8.dp))
                    FullBadge()
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                track.artist,
                style = MaterialTheme.typography.titleMedium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(16.dp))

            HookProgress(
                isCurrent = isCurrent,
                player = player,
                onSeek = onSeek,
                tone = tone,
                onPosition = { positionMs = it },
            )

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onAddToPlaylist) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Tambah ke playlist",
                        tint = tone.controlColor,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(ChorusPink)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                IconButton(onClick = { panel = PanelTab.LYRICS }) {
                    Icon(Icons.Filled.Lyrics, contentDescription = "Lirik", tint = tone.controlColor)
                }
                IconButton(onClick = { panel = PanelTab.INFO }) {
                    Icon(Icons.Filled.Info, contentDescription = "Info lagu", tint = tone.controlColor)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { MusicLinks.open(context, MusicService.SPOTIFY, track) }) {
                    Text("Spotify", color = textColor)
                }
                OutlinedButton(onClick = { MusicLinks.open(context, MusicService.YOUTUBE_MUSIC, track) }) {
                    Text("YT Music", color = textColor)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Geser atas/bawah ganti lagu · geser samping balik ke list",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }

        // Panel info & lirik: tetep di halaman yang sama, cuma naik dari bawah.
        AnimatedVisibility(
            visible = panel != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            DetailPanel(
                track = track,
                detail = detail,
                tab = panel ?: PanelTab.INFO,
                positionMs = positionMs,
                onTab = { panel = it },
                onClose = { panel = null },
            )
        }
    }
}

@Composable
private fun HookProgress(
    isCurrent: Boolean,
    player: ExoPlayer,
    onSeek: (Long) -> Unit,
    tone: ArtworkTone,
    onPosition: (Long) -> Unit,
) {
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    // Pas user lagi narik slider, angka dari player diabaikan dulu — kalau
    // engga, jempolnya bakal ketarik balik tiap kali polling jalan.
    var dragValue by remember { mutableFloatStateOf(-1f) }

    LaunchedEffect(isCurrent) {
        while (isCurrent) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0 } ?: 0L
            onPosition(positionMs)
            delay(200)
        }
    }

    val fraction = when {
        dragValue >= 0f -> dragValue
        durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        else -> 0f
    }
    val shownMs = if (dragValue >= 0f) (dragValue * durationMs).toLong() else positionMs

    Column(Modifier.fillMaxWidth(0.88f)) {
        Slider(
            value = fraction,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                if (durationMs > 0 && dragValue >= 0f) onSeek((dragValue * durationMs).toLong())
                dragValue = -1f
            },
            colors = SliderDefaults.colors(
                thumbColor = ChorusPink,
                activeTrackColor = ChorusPink,
                inactiveTrackColor = tone.controlColor.copy(alpha = 0.25f),
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatTime(shownMs),
                style = MaterialTheme.typography.labelSmall,
                color = tone.secondaryTextColor,
            )
            Text(
                formatTime(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = tone.secondaryTextColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailPanel(
    track: Track,
    detail: TrackDetail,
    tab: PanelTab,
    positionMs: Long,
    onTab: (PanelTab) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(ChorusSurface)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PanelTab.entries.forEach { option ->
                val active = option == tab
                Box(
                    Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (active) ChorusPink.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable { onTab(option) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (option == PanelTab.INFO) "Info" else "Lirik",
                        color = if (active) ChorusPink else ChorusMuted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Tutup", tint = ChorusMuted)
            }
        }

        Spacer(Modifier.height(4.dp))

        when (tab) {
            PanelTab.INFO -> InfoContent(track, detail)
            PanelTab.LYRICS -> LyricsContent(detail.lyrics, detail.loading, positionMs)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoContent(track: Track, detail: TrackDetail) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        InfoRow("Judul", track.title)
        InfoRow("Artis", track.artist)
        track.album?.let { InfoRow("Album", it) }
        if (track.durationLabel.isNotEmpty()) InfoRow("Durasi", track.durationLabel)
        InfoRow(
            "Sumber audio",
            if (track.isFullTrack) "Audius — lagu utuh" else "iTunes — cuplikan 30 detik",
        )

        val artist = detail.artist
        artist?.originLine?.let { InfoRow("Asal", it) }
        artist?.listeners?.let { InfoRow("Popularitas", it) }

        if (detail.loading && artist == null) {
            Spacer(Modifier.height(10.dp))
            Text("Ngambil info artis...", color = ChorusMuted, style = MaterialTheme.typography.bodySmall)
        }

        val bio = artist?.bio
        if (!bio.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("Tentang artis", color = ChorusMuted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            Text(bio, color = Color.White, style = MaterialTheme.typography.bodySmall)
        }

        val tags = (track.tags + artist?.tags.orEmpty()).distinctBy { it.lowercase() }
        Spacer(Modifier.height(14.dp))
        Text("Genre", color = ChorusMuted, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))
        if (tags.isEmpty()) {
            Text("Belum ada tag genre buat lagu ini.", color = ChorusMuted)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.take(10).forEach { tag ->
                    Box(
                        Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ChorusPink.copy(alpha = 0.18f))
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(tag, color = ChorusPink, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LyricsContent(lyrics: Lyrics?, loading: Boolean, positionMs: Long) {
    when {
        loading && lyrics == null -> Box(
            Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator(color = ChorusPink) }

        lyrics == null || lyrics.isEmpty ->
            Text("Lirik lagu ini belum ada di database LRCLIB.", color = ChorusMuted)

        lyrics.instrumental ->
            Text("Lagu ini instrumental — gak ada liriknya.", color = ChorusMuted)

        lyrics.isSynced -> SyncedLyrics(lyrics, positionMs)

        else -> Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(lyrics.plain.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Lirik ber-timestamp: baris yang lagi dinyanyiin disorot dan digulung sendiri. */
@Composable
private fun SyncedLyrics(lyrics: Lyrics, positionMs: Long) {
    val activeIndex = remember(positionMs, lyrics) {
        lyrics.lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIndex) {
        // Disisain 2 baris di atas biar baris aktifnya gak nempel di pinggir layar
        listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(lyrics.lines) { index, line ->
            val active = index == activeIndex
            Text(
                line.text.ifBlank { "♪" },
                color = if (active) ChorusPink else ChorusMuted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Text(
            label,
            color = ChorusMuted,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
        )
        Text(
            value,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
