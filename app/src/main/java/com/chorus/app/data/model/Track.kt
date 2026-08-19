package com.chorus.app.data.model

import kotlinx.serialization.Serializable

/**
 * Satu lagu yang siap diputar di feed.
 *
 * Catatan penting soal [hookStartMs]:
 * preview dari iTunes itu potongan ~30 detik yang DIPILIH Apple (biasanya sekitar
 * tengah lagu), bukan hook yang kita tentuin sendiri. Jadi di MVP nilainya 0.
 * Field ini sengaja udah ada dari sekarang supaya pas nanti ada sumber audio full
 * + timestamp dari kontributor, player-nya gak perlu dirombak.
 *
 * @Serializable dipasang biar lagu yang di-save bisa disimpen sebagai JSON
 * di HP, dan nanti gampang dikirim ke Supabase tanpa bikin model baru.
 */
/** Dari mana audio sebuah lagu diambil. Nentuin utuh apa engga. */
@Serializable
enum class TrackSource {
    /** Potongan 30 detik dari iTunes. Katalog mainstream, tapi cuma cuplikan. */
    ITUNES_PREVIEW,

    /** Lagu UTUH dari Audius. Katalog independen, streaming-nya legal dan gratis. */
    AUDIUS_FULL,
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUrl: String? = null,
    val previewUrl: String,
    val hookStartMs: Long = 0L,
    val durationMs: Long = 0L,
    val tags: List<String> = emptyList(),
    val itunesUrl: String? = null,
    val itunesTrackId: Long? = null,
    val source: TrackSource = TrackSource.ITUNES_PREVIEW,
) {
    val isFullTrack: Boolean get() = source == TrackSource.AUDIUS_FULL
    val displayTags: List<String> get() = tags.take(4)

    /** Durasi lagu aslinya dalam format "3:27", kayak di list Instagram. */
    val durationLabel: String
        get() {
            if (durationMs <= 0) return ""
            val totalSeconds = durationMs / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return "%d:%02d".format(minutes, seconds)
        }

    companion object {
        fun makeId(artist: String, title: String) =
            (artist.trim() + "|" + title.trim()).lowercase()
    }
}

/** Kandidat lagu dari Last.fm yang belum punya URL audio. */
data class Candidate(
    val artist: String,
    val title: String,
) {
    val id: String get() = Track.makeId(artist, title)
}
