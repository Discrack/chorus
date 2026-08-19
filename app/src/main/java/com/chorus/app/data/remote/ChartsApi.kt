package com.chorus.app.data.remote

import com.chorus.app.data.model.Track
import kotlinx.serialization.Serializable

/**
 * Tab "Trending" ngambil chart resmi Apple Music (gratis, tanpa key).
 *
 * Feed RSS-nya cuma ngasih judul + ID lagu, gak ada URL audio. Tapi ID itu ID
 * iTunes — jadi seluruh chart bisa ditukar jadi lagu lengkap lewat SATU request
 * ke [ItunesApi.lookup], bukan 50 request terpisah.
 */
object ChartsApi {

    @Serializable
    private data class RssResponse(val feed: Feed = Feed())

    @Serializable
    private data class Feed(val results: List<Entry> = emptyList())

    @Serializable
    private data class Entry(val id: String = "")

    suspend fun topSongs(country: String = "id", limit: Int = 50): List<Track> {
        val url = "https://rss.applemarketingtools.com/api/v2/$country/music/most-played/$limit/songs.json"
        val body = Http.getString(url) ?: return emptyList()

        val ids = runCatching { Http.json.decodeFromString<RssResponse>(body) }
            .getOrNull()?.feed?.results?.map { it.id }?.filter { it.isNotBlank() }
            ?: return emptyList()

        // Urutan chart itu informasinya sendiri (peringkat 1, 2, 3...), tapi endpoint
        // lookup gak jamin balikin dengan urutan yang sama — jadi diurutin ulang di sini.
        val rank = ids.withIndex().associate { (index, id) -> id to index }
        return ItunesApi.lookup(ids)
            .sortedBy { rank[it.itunesTrackId?.toString()] ?: Int.MAX_VALUE }
    }
}
