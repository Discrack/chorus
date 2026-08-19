package com.chorus.app.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.chorus.app.data.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pembungkus ExoPlayer.
 *
 * Tiga keputusan penting di sini:
 *
 * 1. Semua lagu dimasukin ke SATU playlist ExoPlayer, bukan bikin player baru
 *    tiap ganti lagu. Alasannya ExoPlayer otomatis nge-buffer item berikutnya
 *    di playlist — jadi pas user swipe, audionya udah siap dan langsung bunyi.
 *    Inilah yang bikin rasanya "instant" kayak Instagram, bukan loading dulu.
 *
 * 2. Lagu dicari pake ID-nya, bukan nomor urut. Dulu pake nomor urut dan itu
 *    aman selama cuma ada satu daftar. Begitu ada mode list (For you / Trending /
 *    Saved / hasil search), nomor urut di layar gak lagi sama dengan nomor urut
 *    di playlist player — jadi ID yang jadi patokan.
 *
 * 3. REPEAT_MODE_ONE: potongan 30 detik diulang terus selama user diem di
 *    lagu itu. Kalau habis terus senyap, feed-nya berasa mati.
 */
class HookPlayer(context: Context) {

    val exo: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            /* handleAudioFocus = */ true,
        )
        repeatMode = Player.REPEAT_MODE_ONE
        // Sengaja false. Begitu lagu pertama dimasukin ke playlist, ExoPlayer
        // bakal langsung bunyi kalau ini true — di mode list itu salah, harusnya
        // diem sampe user nge-tap. play() yang nyalain.
        playWhenReady = false
    }

    private val loadedIds = mutableListOf<String>()

    private val _nowPlayingId = MutableStateFlow<String?>(null)
    val nowPlayingId: StateFlow<String?> = _nowPlayingId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                _isPlaying.value = playing
            }
        })
    }

    /** Masukin lagu ke playlist kalau belum ada, balikin posisinya. */
    private fun ensure(track: Track): Int {
        val existing = loadedIds.indexOf(track.id)
        if (existing >= 0) return existing
        loadedIds += track.id
        exo.addMediaItem(
            MediaItem.Builder()
                .setUri(track.previewUrl)
                .setMediaId(track.id)
                .build()
        )
        return loadedIds.lastIndex
    }

    /** Tambahin beberapa lagu ke playlist tanpa ganggu yang lagi jalan. */
    fun preload(tracks: List<Track>) {
        tracks.forEach { ensure(it) }
        if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
    }

    /** Puter satu lagu, mulai dari titik hook-nya. */
    fun play(track: Track) {
        val index = ensure(track)
        if (exo.currentMediaItemIndex != index) {
            exo.seekTo(index, track.hookStartMs)
        } else if (track.hookStartMs > 0 && exo.currentPosition < track.hookStartMs) {
            exo.seekTo(track.hookStartMs)
        }
        _nowPlayingId.value = track.id
        exo.playWhenReady = true
        if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
    }

    /** Tap lagu yang lagi jalan = pause, tap lagi = lanjut. */
    fun toggle(track: Track) {
        if (_nowPlayingId.value == track.id) {
            exo.playWhenReady = !exo.playWhenReady
        } else {
            play(track)
        }
    }

    fun setPlaying(playing: Boolean) {
        if (playing && _nowPlayingId.value == null) return
        exo.playWhenReady = playing
    }

    private var wasPlayingBeforeBackground = false

    /** App ditinggal ke background: audio berhenti, tapi diinget tadi lagi jalan apa engga. */
    fun onAppBackground() {
        wasPlayingBeforeBackground = exo.playWhenReady
        exo.playWhenReady = false
    }

    /** Balik ke app: cuma lanjut kalau tadi emang lagi bunyi. */
    fun onAppForeground() {
        if (wasPlayingBeforeBackground) exo.playWhenReady = true
    }

    fun release() {
        exo.release()
        loadedIds.clear()
    }
}
