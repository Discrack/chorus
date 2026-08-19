package com.chorus.app.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chorus.app.data.model.Track
import com.chorus.app.ui.components.CenterMessage
import com.chorus.app.ui.components.TabChips
import com.chorus.app.ui.discover.ChorusViewModel
import com.chorus.app.ui.discover.LibraryTab
import com.chorus.app.ui.theme.ChorusMuted
import com.chorus.app.ui.theme.ChorusPink
import com.chorus.app.ui.theme.ChorusSurface

/**
 * Library punya dua isi: playlist bikinan sendiri dan riwayat dengar.
 *
 * Kalau satu playlist dibuka, layar ini berubah jadi isi playlist itu —
 * bukan pindah halaman baru, biar tombol back-nya gampang diurus.
 */
@Composable
fun LibraryScreen(vm: ChorusViewModel, onAddToPlaylist: (Track) -> Unit) {
    val libraryState by vm.library.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val tracks by vm.visibleTracks.collectAsStateWithLifecycle()
    val playing by vm.nowPlaying.collectAsStateWithLifecycle()

    val openPlaylist = libraryState.openPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (openPlaylist != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.openPlaylist(null) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Balik",
                        tint = Color.White,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        openPlaylist.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        openPlaylist.tracks.size.toString() + " lagu",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChorusMuted,
                    )
                }
                IconButton(onClick = { vm.deletePlaylist(openPlaylist.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Hapus playlist", tint = ChorusMuted)
                }
            }

            TrackList(
                tracks = tracks,
                playingId = playing?.id,
                loading = false,
                emptyText = "Playlist ini masih kosong.",
                onTap = vm::onTrackTapped,
                onAddToPlaylist = onAddToPlaylist,
                onEndReached = {},
                trailingFor = { track ->
                    IconButton(onClick = { vm.removeFromPlaylist(openPlaylist.id, track.id) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Keluarin dari playlist",
                            tint = ChorusMuted,
                        )
                    }
                },
            )
            return@Column
        }

        Text(
            "Library",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
        )

        TabChips(
            options = LibraryTab.entries,
            selected = libraryState.tab,
            label = { it.label },
            onSelect = vm::setLibraryTab,
        )

        Spacer(Modifier.height(8.dp))

        when (libraryState.tab) {
            LibraryTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    CenterMessage(
                        "Belum ada playlist. Tap ikon ➕ di lagu mana pun buat bikin yang pertama."
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(playlists, key = { it.id }) { playlist ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.openPlaylist(playlist.id) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = playlist.cover,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ChorusSurface),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        playlist.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        playlist.tracks.size.toString() + " lagu",
                                        color = ChorusMuted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(ChorusPink.copy(alpha = 0.2f))
                                        .clickable {
                                            vm.openPlaylist(playlist.id)
                                            playlist.tracks.firstOrNull()?.let(vm::onTrackTapped)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "Puter playlist",
                                        tint = ChorusPink,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.HISTORY -> {
                TrackList(
                    tracks = tracks,
                    playingId = playing?.id,
                    loading = false,
                    emptyText = "Belum ada riwayat. Puter lagu dulu.",
                    onTap = vm::onTrackTapped,
                    onAddToPlaylist = onAddToPlaylist,
                    onEndReached = {},
                    header = {
                        SectionHeader("Terakhir didenger") {
                            TextButton(onClick = vm::clearHistory) {
                                Text("Bersihin", color = ChorusMuted)
                            }
                        }
                    },
                )
            }
        }
    }
}
