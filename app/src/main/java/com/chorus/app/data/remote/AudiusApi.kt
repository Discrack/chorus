package com.chorus.app.data.remote

import com.chorus.app.data.model.Track
import com.chorus.app.data.model.TrackSource
import kotlinx.serialization.Serializable
import java.net.URLEncoder

/**
 * Audius — satu-satunya sumber LAGU UTUH yang bisa dipake tanpa lisensi.
 *
 * Kenapa ini penting: iTunes cuma ngasih 30 detik, dan itu batas hukum, bukan
 * batas teknis. Audius isinya musik yang artisnya sendiri yang publikasiin ke
 * platform terbuka, jadi streaming penuhnya emang diizinin — gratis, tanpa
 * kunci API, tanpa iklan.
 *
 * Konsekuensinya jujur: katalognya independen/underground, bukan Ariana Grande.
 * Tapi buat lagu dari sini, hook timestamp akhirnya jadi masuk akal — kita
 * pegang audio utuhnya, jadi bisa mulai di detik ke berapa pun.
 */
object AudiusApi {

    private const val HOST = "https://discoveryprovider.audius.co"
    private const val APP = "Chorus"

    @Serializable
    private data class Response(val data: List<Item> = emptyList())

    @Serializable
    private data class Item(
        val id: String = "",
        val title: String = "",
        val duration: Int = 0,
        val genre: String? = null,
        val mood: String? = null,
        val user: User = User(),
        val artwork: Artwork? = null,
        val is_stream_gated: Boolean = false,
    )

    @Serializable
    private data class User(val name: String = "", val location: String? = null)

    @Serializable
    private data class Artwork(
        val `150x150`: String? = null,
        val `480x480`: String? = null,
        val `1000x1000`: String? = null,
    )

    private fun Item.toTrack(): Track? {
        if (id.isBlank() || title.isBlank()) return null
        // Lagu bergembok butuh NFT/token buat didenger — lewatin.
        if (is_stream_gated) return null
        val artistName = user.name.ifBlank { "Unknown" }
        return Track(
            id = "audius|$id",
            title = title,
            artist = artistName,
            album = null,
            artworkUrl = artwork?.`1000x1000` ?: artwork?.`480x480` ?: artwork?.`150x150`,
            previewUrl = "$HOST/v1/tracks/$id/stream?app_name=$APP",
            durationMs = duration * 1000L,
            tags = listOfNotNull(genre, mood),
            source = TrackSource.AUDIUS_FULL,
        )
    }

    private suspend fun fetch(path: String): List<Track> {
        val body = Http.getString("$HOST$path") ?: return emptyList()
        return runCatching { Http.json.decodeFromString<Response>(body) }
            .getOrNull()?.data?.mapNotNull { it.toTrack() } ?: emptyList()
    }

    suspend fun search(query: String, limit: Int = 20): List<Track> {
        if (query.isBlank()) return emptyList()
        val q = URLEncoder.encode(query, "UTF-8")
        return fetch("/v1/tracks/search?query=$q&limit=$limit&app_name=$APP")
    }

    suspend fun trending(genre: String? = null, limit: Int = 30): List<Track> {
        val genreParam = genre?.let { "&genre=" + URLEncoder.encode(it, "UTF-8") } ?: ""
        return fetch("/v1/tracks/trending?limit=$limit&app_name=$APP$genreParam")
    }
}
