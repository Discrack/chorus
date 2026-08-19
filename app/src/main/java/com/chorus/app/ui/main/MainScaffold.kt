package com.chorus.app.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chorus.app.data.model.Track
import com.chorus.app.ui.components.CenterMessage
import com.chorus.app.ui.components.MiniPlayer
import com.chorus.app.ui.components.PlaylistSheet
import com.chorus.app.ui.components.SearchField
import com.chorus.app.ui.components.TabChips
import com.chorus.app.ui.components.TrackRow
import com.chorus.app.ui.discover.ChorusViewModel
import com.chorus.app.ui.discover.HomeTab
import com.chorus.app.ui.discover.NavTab
import com.chorus.app.ui.discover.ViewMode
import com.chorus.app.ui.theme.ChorusInk
import com.chorus.app.ui.theme.ChorusMuted
import com.chorus.app.ui.theme.ChorusPink
import com.chorus.app.ui.theme.ChorusSurface

/**
 * Kerangka utama app: isi layar di atas, menu navigasi di bawah, dan bar mini
 * yang nyempil di antaranya kalau ada lagu jalan.
 *
 * Sheet "tambah ke playlist" ditaro di sini, bukan di masing-masing layar,
 * supaya bisa dipanggil dari tab mana pun tanpa ditulis empat kali.
 */
@Composable
fun MainScaffold(vm: ChorusViewModel) {
    val nav by vm.nav.collectAsStateWithLifecycle()
    val playing by vm.nowPlaying.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    var playlistTarget by remember { mutableStateOf<Track?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (nav) {
                NavTab.HOME -> HomeScreen(vm) { playlistTarget = it }
                NavTab.SEARCH -> SearchScreen(vm) { playlistTarget = it }
                NavTab.LIBRARY -> LibraryScreen(vm) { playlistTarget = it }
                NavTab.PROFILE -> ProfileScreen(vm)
            }
        }

        playing?.let { track ->
            MiniPlayer(
                track = track,
                isPlaying = isPlaying,
                onPlayPause = vm::togglePlayPause,
                onNext = vm::playNext,
                onExpand = { vm.setViewMode(ViewMode.SWIPE) },
            )
        }

        BottomNav(selected = nav, onSelect = vm::setNav)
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
private fun BottomNav(selected: NavTab, onSelect: (NavTab) -> Unit) {
    NavigationBar(containerColor = ChorusSurface, contentColor = Color.White) {
        NavTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = when (tab) {
                            NavTab.HOME -> Icons.Filled.Home
                            NavTab.SEARCH -> Icons.Filled.Search
                            NavTab.LIBRARY -> Icons.Filled.LibraryMusic
                            NavTab.PROFILE -> Icons.Filled.Person
                        },
                        contentDescription = tab.label,
                    )
                },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ChorusPink,
                    selectedTextColor = ChorusPink,
                    indicatorColor = ChorusInk,
                    unselectedIconColor = ChorusMuted,
                    unselectedTextColor = ChorusMuted,
                ),
            )
        }
    }
}

@Composable
private fun HomeScreen(vm: ChorusViewModel, onAddToPlaylist: (Track) -> Unit) {
    val homeState by vm.home.collectAsStateWithLifecycle()
    val feedState by vm.feed.collectAsStateWithLifecycle()
    val tracks by vm.visibleTracks.collectAsStateWithLifecycle()
    val playing by vm.nowPlaying.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            "Chorus",
            style = MaterialTheme.typography.headlineSmall,
            color = ChorusPink,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
        )

        TabChips(
            options = HomeTab.entries,
            selected = homeState.tab,
            label = { it.label },
            onSelect = vm::setHomeTab,
        )

        Spacer(Modifier.height(6.dp))

        TrackList(
            tracks = tracks,
            playingId = playing?.id,
            loading = homeState.loading || feedState.loadingMore,
            emptyText = feedState.error ?: "Gak ada lagu di sini.",
            onTap = vm::onTrackTapped,
            onAddToPlaylist = onAddToPlaylist,
            onEndReached = vm::onListEndReached,
        )
    }
}

@Composable
private fun SearchScreen(vm: ChorusViewModel, onAddToPlaylist: (Track) -> Unit) {
    val searchState by vm.search.collectAsStateWithLifecycle()
    val tracks by vm.visibleTracks.collectAsStateWithLifecycle()
    val playing by vm.nowPlaying.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            "Cari",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp),
        )

        SearchField(
            query = searchState.query,
            onChange = vm::onSearchQueryChange,
            placeholder = "Judul lagu atau nama artis...",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        )

        TrackList(
            tracks = tracks,
            playingId = playing?.id,
            loading = searchState.loading,
            emptyText = if (searchState.query.isBlank())
                "Cari lagu atau artis. Lagu utuh dari Audius bakal ditaro paling " +
                    "atas, disusul katalog iTunes yang cuma cuplikan 30 detik."
            else "Gak ada yang cocok sama pencarian itu.",
            onTap = vm::onTrackTapped,
            onAddToPlaylist = onAddToPlaylist,
            onEndReached = {},
        )
    }
}

/** Daftar lagu yang dipake semua tab, biar perilakunya seragam. */
@Composable
fun TrackList(
    tracks: List<Track>,
    playingId: String?,
    loading: Boolean,
    emptyText: String,
    onTap: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onEndReached: () -> Unit,
    header: (@Composable () -> Unit)? = null,
    trailingFor: (@Composable (Track) -> Unit)? = null,
) {
    val scrollState = rememberLazyListState()
    val lastVisible by remember {
        derivedStateOf { scrollState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
    }
    LaunchedEffect(lastVisible, tracks.size) {
        if (tracks.isNotEmpty() && lastVisible >= tracks.size - 4) onEndReached()
    }

    when {
        tracks.isEmpty() && loading ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChorusPink)
            }

        tracks.isEmpty() -> CenterMessage(emptyText)

        else -> LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            header?.let { item { it() } }
            items(tracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isPlaying = playingId == track.id,
                    onTap = { onTap(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    trailing = trailingFor?.let { { it(track) } },
                )
            }
        }
    }
}

/** Baris judul + aksi kecil, dipake di Library dan Profil. */
@Composable
fun SectionHeader(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        action?.invoke()
    }
}

@Composable
fun BottomSpacer() {
    Spacer(
        Modifier
            .navigationBarsPadding()
            .height(8.dp)
    )
}
