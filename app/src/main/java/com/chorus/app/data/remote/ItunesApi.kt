package com.chorus.app.data.remote

import com.chorus.app.data.model.Candidate
import com.chorus.app.data.model.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder

/**
 * iTunes Search API: gratis, tanpa API key, dan (per Agustus 2026) masih jadi
 * satu-satunya sumber preview 30 detik yang gampang diakses.
 * Spotify udah matiin preview_url buat app developer baru sejak akhir 2024.
 */
object ItunesApi {

    private const val COUNTRY = "ID"

    @Serializable
    private data class SearchResponse(val resultCount: Int = 0, val results: List<Item> = emptyList())

    @Serializable
    private data class Item(
        val trackId: Long? = null,
        val trackName: String? = null,
        val artistName: String? = null,
        val collectionName: String? = null,
        val artworkUrl100: String? = null,
        val previewUrl: String? = null,
        val trackViewUrl: String? = null,
        val trackTimeMillis: Long? = null,
        @SerialName("primaryGenreName") val genre: String? = null,
    )

    private fun Item.toTrack(fallbackId: String? = null): Track? {
        val preview = previewUrl ?: return null
        val name = trackName ?: return null
        val who = artistName ?: return null
        return Track(
            id = fallbackId ?: Track.makeId(who, name),
            title = name,
            artist = who,
            album = collectionName,
            // artworkUrl100 itu 100x100 dan pecah di layar HP; ganti angkanya biar HD
            artworkUrl = artworkUrl100?.replace("100x100bb", "600x600bb"),
            previewUrl = preview,
            durationMs = trackTimeMillis ?: 0L,
            tags = listOfNotNull(genre),
            itunesUrl = trackViewUrl,
            itunesTrackId = trackId,
        )
    }

    private suspend fun request(url: String): List<Item> {
        val body = Http.getString(url) ?: return emptyList()
        return runCatching { Http.json.decodeFromString<SearchResponse>(body) }
            .getOrNull()?.results ?: emptyList()
    }

    /**
     * Cari satu kandidat lagu dan balikin Track lengkap dengan URL audio.
     * Null kalau lagunya gak ketemu atau gak punya preview (lumayan sering
     * kejadian buat lagu underground / rilisan indie).
     */
    suspend fun resolve(candidate: Candidate): Track? {
        val term = URLEncoder.encode(candidate.artist + " " + candidate.title, "UTF-8")
        val results = request(
            "https://itunes.apple.com/search?term=$term&entity=song&limit=8&country=$COUNTRY"
        )

        val hit = results.firstOrNull { item ->
            item.previewUrl != null &&
                item.trackName != null &&
                titleMatches(item.trackName, candidate.title) &&
                artistMatches(item.artistName, candidate.artist)
        } ?: results.firstOrNull { it.previewUrl != null } ?: return null

        return hit.toTrack(fallbackId = candidate.id)
    }

    /** Kolom search di layar list: user ngetik bebas, hasilnya lagu yang bisa langsung diputer. */
    suspend fun search(query: String, limit: Int = 25): List<Track> {
        if (query.isBlank()) return emptyList()
        val term = URLEncoder.encode(query, "UTF-8")
        return request("https://itunes.apple.com/search?term=$term&entity=song&limit=$limit&country=$COUNTRY")
            .mapNotNull { it.toTrack() }
            .distinctBy { it.id }
    }

    /**
     * Ambil banyak lagu sekaligus pake ID iTunes-nya.
     *
     * Ini penting buat tab Trending: chart Apple ngasih 50 ID lagu. Kalau tiap
     * lagu dicari satu-satu itu 50 request dan langsung kena rate limit.
     * Endpoint lookup nerima ID dipisah koma — 50 lagu jadi 1 request.
     */
    suspend fun lookup(trackIds: List<String>): List<Track> {
        if (trackIds.isEmpty()) return emptyList()
        val ids = trackIds.take(180).joinToString(",")
        return request("https://itunes.apple.com/lookup?id=$ids&country=$COUNTRY&entity=song")
            .mapNotNull { it.toTrack() }
            .distinctBy { it.id }
    }

    // Pencocokan longgar: iTunes sering nambahin "(Remastered 2011)", "- Single Version", dll.
    private fun normalize(s: String) = s.lowercase()
        .replace(Regex("""\(.*?\)|\[.*?]"""), "")
        .replace(Regex("[^a-z0-9 ]"), "")
        .trim()

    private fun titleMatches(found: String, wanted: String): Boolean {
        val a = normalize(found); val b = normalize(wanted)
        return a == b || a.startsWith(b) || b.startsWith(a)
    }

    private fun artistMatches(found: String?, wanted: String): Boolean {
        if (found == null) return false
        val a = normalize(found); val b = normalize(wanted)
        return a.contains(b) || b.contains(a)
    }
}
