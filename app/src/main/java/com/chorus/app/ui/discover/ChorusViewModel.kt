package com.chorus.app.ui.discover

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chorus.app.data.FeedEngine
import com.chorus.app.data.Playlist
import com.chorus.app.data.PlaylistStore
import com.chorus.app.data.TasteStore
import com.chorus.app.data.model.Track
import com.chorus.app.data.remote.ArtistInfo
import com.chorus.app.data.remote.ArtistInfoApi
import com.chorus.app.data.remote.AudiusApi
import com.chorus.app.data.remote.ChartsApi
import com.chorus.app.data.remote.ItunesApi
import com.chorus.app.data.remote.LastFmApi
import com.chorus.app.data.remote.Lyrics
import com.chorus.app.data.remote.LyricsApi
import com.chorus.app.player.HookPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Screen { LOADING, ONBOARDING, MAIN }

/** Menu navigasi bawah. */
enum class NavTab(val label: String) {
    HOME("Home"),
    SEARCH("Cari"),
    LIBRARY("Library"),
    PROFILE("Profil"),
}

enum class HomeTab(val label: String) {
    FOR_YOU("For you"),
    TRENDING("Trending"),
    FULL_SONGS("Lagu utuh"),
}

enum class LibraryTab(val label: String) {
    PLAYLISTS("Playlist"),
    HISTORY("Riwayat"),
}

/** Dua cara ngeliat lagu yang sama: list, atau swipe layar penuh. */
enum class ViewMode { LIST, SWIPE }

data class OnboardingState(
    val query: String = "",
    val results: List<String> = emptyList(),
    val selected: Set<String> = emptySet(),
    val searching: Boolean = false,
) {
    val canContinue: Boolean get() = selected.size >= 3
}

data class FeedState(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

data class HomeState(
    val tab: HomeTab = HomeTab.FOR_YOU,
    val trending: List<Track> = emptyList(),
    val fullSongs: List<Track> = emptyList(),
    val loading: Boolean = false,
)

data class SearchState(
    val query: String = "",
    val results: List<Track> = emptyList(),
    val loading: Boolean = false,
)

data class LibraryState(
    val tab: LibraryTab = LibraryTab.PLAYLISTS,
    val openPlaylistId: String? = null,
)

data class ProfileState(
    val displayName: String = "",
    val seedArtists: Set<String> = emptySet(),
    val songsHeard: Int = 0,
    val playlistCount: Int = 0,
)

/** Isi panel info di mode swipe. */
data class TrackDetail(
    val artist: ArtistInfo? = null,
    val lyrics: Lyrics? = null,
    val loading: Boolean = true,
)

class ChorusViewModel(app: Application) : AndroidViewModel(app) {

    private val taste = TasteStore(app)
    private val playlistStore = PlaylistStore(app)
    private val engine = FeedEngine(taste)
    val player = HookPlayer(app)

    private val _screen = MutableStateFlow(Screen.LOADING)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _nav = MutableStateFlow(NavTab.HOME)
    val nav: StateFlow<NavTab> = _nav.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    private val _onboarding = MutableStateFlow(OnboardingState())
    val onboarding: StateFlow<OnboardingState> = _onboarding.asStateFlow()

    private val _feed = MutableStateFlow(FeedState())
    val feed: StateFlow<FeedState> = _feed.asStateFlow()

    private val _home = MutableStateFlow(HomeState())
    val home: StateFlow<HomeState> = _home.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _library = MutableStateFlow(LibraryState())
    val library: StateFlow<LibraryState> = _library.asStateFlow()

    private val _profile = MutableStateFlow(ProfileState())
    val profile: StateFlow<ProfileState> = _profile.asStateFlow()

    private val _detail = MutableStateFlow(TrackDetail())
    val detail: StateFlow<TrackDetail> = _detail.asStateFlow()

    val playlists: StateFlow<List<Playlist>> = playlistStore.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<Track>> = taste.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Semua lagu yang pernah keliatan, buat nyari objek Track dari ID-nya. */
    private val knownTracks = MutableStateFlow<Map<String, Track>>(emptyMap())

    val nowPlaying: StateFlow<Track?> = combine(player.nowPlayingId, knownTracks) { id, known ->
        id?.let(known::get)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isPlaying: StateFlow<Boolean> = player.isPlaying

    private val listSources = combine(_home, _search, _feed) { home, search, feed ->
        Triple(home, search, feed)
    }

    /**
     * Daftar lagu yang lagi keliatan — dihitung sekali di sini, dipake bareng
     * sama mode list dan mode swipe. Itu yang bikin pindah mode mulus: dua-duanya
     * nampilin daftar yang persis sama, cuma beda bentuk.
     */
    val visibleTracks: StateFlow<List<Track>> =
        combine(_nav, listSources, _library, playlists, history) { nav, sources, lib, lists, hist ->
            val (home, search, feed) = sources
            when (nav) {
                NavTab.SEARCH -> search.results
                NavTab.LIBRARY -> when {
                    lib.openPlaylistId != null ->
                        lists.firstOrNull { it.id == lib.openPlaylistId }?.tracks.orEmpty()
                    lib.tab == LibraryTab.HISTORY -> hist
                    else -> emptyList()
                }
                NavTab.PROFILE -> emptyList()
                NavTab.HOME -> when (home.tab) {
                    HomeTab.FOR_YOU -> feed.tracks
                    HomeTab.TRENDING -> home.trending
                    HomeTab.FULL_SONGS -> home.fullSongs
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Posisi awal pas pindah ke mode swipe, biar mendarat di lagu yang lagi bunyi. */
    private val _swipeStartIndex = MutableStateFlow(0)
    val swipeStartIndex: StateFlow<Int> = _swipeStartIndex.asStateFlow()

    private var artistSearchJob: Job? = null
    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var trendingJob: Job? = null
    private var fullSongsJob: Job? = null
    private var detailJob: Job? = null
    private var currentTrackStartedAt = 0L

    init {
        viewModelScope.launch {
            val seeds = taste.seedArtists.first()
            _profile.update { it.copy(seedArtists = seeds, displayName = taste.displayName.first()) }
            if (seeds.isEmpty()) _screen.value = Screen.ONBOARDING else startMain(seeds)
        }
        viewModelScope.launch {
            combine(playlists, history) { lists, hist -> lists.size to hist.size }
                .collect { (playlistCount, heard) ->
                    _profile.update { it.copy(playlistCount = playlistCount, songsHeard = heard) }
                }
        }
        viewModelScope.launch {
            playlists.collect { lists -> remember(lists.flatMap { it.tracks }) }
        }
        viewModelScope.launch { history.collect { remember(it) } }
    }

    private fun remember(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        knownTracks.update { current -> current + tracks.associateBy { it.id } }
    }

    // ---------- Onboarding ----------

    fun onQueryChange(q: String) {
        _onboarding.update { it.copy(query = q, searching = q.isNotBlank()) }
        artistSearchJob?.cancel()
        if (q.isBlank()) {
            _onboarding.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        // Debounce: tunggu user berhenti ngetik 350ms baru nembak API.
        artistSearchJob = viewModelScope.launch {
            delay(350)
            val results = LastFmApi.searchArtists(q)
            _onboarding.update { it.copy(results = results, searching = false) }
        }
    }

    fun toggleArtist(artist: String) {
        _onboarding.update { state ->
            val next = if (artist in state.selected) state.selected - artist else state.selected + artist
            state.copy(selected = next)
        }
    }

    fun finishOnboarding() {
        val selected = _onboarding.value.selected
        if (selected.size < 3) return
        viewModelScope.launch {
            taste.setSeedArtists(selected)
            _profile.update { it.copy(seedArtists = selected) }
            startMain(selected)
        }
    }

    // ---------- Home ----------

    private suspend fun startMain(seeds: Set<String>) {
        _screen.value = Screen.MAIN
        engine.seed(seeds)
        loadMore(count = 6)
    }

    fun setNav(tab: NavTab) {
        _nav.value = tab
        if (tab == NavTab.LIBRARY) _library.update { it.copy(openPlaylistId = null) }
    }

    fun setHomeTab(tab: HomeTab) {
        _home.update { it.copy(tab = tab) }
        when (tab) {
            HomeTab.TRENDING -> if (_home.value.trending.isEmpty()) loadTrending()
            HomeTab.FULL_SONGS -> if (_home.value.fullSongs.isEmpty()) loadFullSongs()
            HomeTab.FOR_YOU -> if (_feed.value.tracks.size < 6) loadMore(count = 6)
        }
    }

    private fun loadTrending() {
        if (trendingJob?.isActive == true) return
        trendingJob = viewModelScope.launch {
            _home.update { it.copy(loading = true) }
            val songs = ChartsApi.topSongs()
            remember(songs)
            _home.update { it.copy(trending = songs, loading = false) }
        }
    }

    private fun loadFullSongs() {
        if (fullSongsJob?.isActive == true) return
        fullSongsJob = viewModelScope.launch {
            _home.update { it.copy(loading = true) }
            val songs = AudiusApi.trending(limit = 40)
            remember(songs)
            _home.update { it.copy(fullSongs = songs, loading = false) }
        }
    }

    private fun loadMore(count: Int) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _feed.update { it.copy(loadingMore = true, error = null) }
            var added = 0
            repeat(count) {
                val track = engine.nextTrack() ?: return@repeat
                added++
                remember(listOf(track))
                _feed.update { it.copy(tracks = it.tracks + track) }
                player.preload(listOf(track))
                enrichLater(track)
            }
            _feed.update {
                it.copy(
                    loadingMore = false,
                    error = if (it.tracks.isEmpty() && added == 0)
                        "Gak ada lagu yang kebuka. Cek koneksi internet lu."
                    else null,
                )
            }
        }
    }

    /** Tag genre nyusul belakangan supaya lagu bisa muncul di layar duluan. */
    private fun enrichLater(track: Track) {
        viewModelScope.launch {
            val enriched = engine.enrichTags(track)
            if (enriched.tags == track.tags) return@launch
            remember(listOf(enriched))
            _feed.update { state ->
                state.copy(tracks = state.tracks.map { if (it.id == track.id) enriched else it })
            }
        }
    }

    fun onListEndReached() {
        if (_nav.value == NavTab.HOME && _home.value.tab == HomeTab.FOR_YOU) loadMore(count = 5)
    }

    // ---------- Cari ----------

    fun onSearchQueryChange(q: String) {
        _search.update { it.copy(query = q, loading = q.isNotBlank()) }
        searchJob?.cancel()
        if (q.isBlank()) {
            _search.update { it.copy(results = emptyList(), loading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350)
            // Dua katalog ditembak barengan, bukan gantian — hasilnya nyampe
            // secepat sumber yang paling lambat, bukan jumlah waktu dua-duanya.
            val itunesJob = async { ItunesApi.search(q, limit = 20) }
            val audiusJob = async { AudiusApi.search(q, limit = 15) }
            // Lagu utuh ditaro duluan — itu yang lebih berharga buat user.
            val merged = (audiusJob.await() + itunesJob.await()).distinctBy { it.id }
            remember(merged)
            _search.update { it.copy(results = merged, loading = false) }
        }
    }

    // ---------- Library ----------

    fun setLibraryTab(tab: LibraryTab) {
        _library.update { it.copy(tab = tab, openPlaylistId = null) }
    }

    fun openPlaylist(playlistId: String?) {
        _library.update { it.copy(openPlaylistId = playlistId) }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            playlistStore.delete(playlistId)
            _library.update { it.copy(openPlaylistId = null) }
        }
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch { playlistStore.removeTrack(playlistId, trackId) }
    }

    fun clearHistory() {
        viewModelScope.launch { taste.clearHistory() }
    }

    // ---------- Profil ----------

    fun setDisplayName(name: String) {
        _profile.update { it.copy(displayName = name) }
        viewModelScope.launch { taste.setDisplayName(name) }
    }

    fun restartOnboarding() {
        _onboarding.value = OnboardingState(selected = _profile.value.seedArtists)
        _screen.value = Screen.ONBOARDING
    }

    // ---------- Pemutaran ----------

    fun setViewMode(mode: ViewMode) {
        if (mode == ViewMode.SWIPE) {
            val playingId = player.nowPlayingId.value
            _swipeStartIndex.value =
                visibleTracks.value.indexOfFirst { it.id == playingId }.coerceAtLeast(0)
        }
        _viewMode.value = mode
    }

    fun onPageChanged(index: Int) {
        val tracks = visibleTracks.value
        val next = tracks.getOrNull(index) ?: return
        val previous = tracks.getOrNull(_feed.value.currentIndex)

        if (previous != null && previous.id != next.id) {
            val playedMs = System.currentTimeMillis() - currentTrackStartedAt
            viewModelScope.launch { engine.onSkip(previous, playedMs) }
        }

        _feed.update { it.copy(currentIndex = index) }
        playTrack(next)

        if (index >= tracks.size - 3) onListEndReached()
    }

    fun onTrackTapped(track: Track) {
        remember(listOf(track))
        if (player.nowPlayingId.value == track.id) {
            player.toggle(track)
        } else {
            playTrack(track)
        }
    }

    private fun playTrack(track: Track) {
        remember(listOf(track))
        player.play(track)
        currentTrackStartedAt = System.currentTimeMillis()
        viewModelScope.launch { taste.recordListen(track) }
        loadDetail(track)
    }

    fun playNext() {
        val tracks = visibleTracks.value
        val currentId = player.nowPlayingId.value
        val index = tracks.indexOfFirst { it.id == currentId }
        val next = tracks.getOrNull(index + 1) ?: tracks.firstOrNull() ?: return
        playTrack(next)
    }

    fun togglePlayPause() {
        player.setPlaying(!player.isPlaying.value)
    }

    fun seekTo(positionMs: Long) {
        player.exo.seekTo(positionMs)
    }

    // ---------- Detail lagu (info artis + lirik) ----------

    private fun loadDetail(track: Track) {
        detailJob?.cancel()
        _detail.value = TrackDetail(loading = true)
        detailJob = viewModelScope.launch {
            val infoJob = async { ArtistInfoApi.load(track.artist) }
            val lyricsJob = async { LyricsApi.forTrack(track.artist, track.title, track.album) }
            _detail.value = TrackDetail(
                artist = infoJob.await(),
                lyrics = lyricsJob.await(),
                loading = false,
            )
        }
    }

    // ---------- Playlist ----------

    fun addToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            playlistStore.addTrack(playlistId, track)
            engine.onFavored(track)
        }
    }

    fun createPlaylist(name: String, withTrack: Track?) {
        viewModelScope.launch {
            playlistStore.create(name, withTrack)
            withTrack?.let { engine.onFavored(it) }
        }
    }

    // ---------- Siklus hidup ----------

    fun onAppBackground() = player.onAppBackground()

    fun onAppForeground() = player.onAppForeground()

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
