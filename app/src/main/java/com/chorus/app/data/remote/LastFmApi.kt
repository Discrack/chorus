package com.chorus.app.data.remote

import com.chorus.app.BuildConfig
import com.chorus.app.data.model.Candidate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder

/**
 * Last.fm dipake buat dua hal: cari "artis/lagu yang mirip" (dasar personalisasi)
 * dan ngambil tag genre (yang crowdsourced, jadi jauh lebih detail dari "Pop").
 *
 * Kenapa JSON-nya dibaca manual pake JsonObject dan bukan @Serializable data class:
 * respons Last.fm bentuknya gak konsisten. Kalau hasilnya kosong, field yang
 * biasanya array kadang balik jadi string kosong "". Data class bakal langsung
 * crash; navigasi manual tinggal balikin list kosong.
 */
object LastFmApi {

    private const val BASE = "https://ws.audioscrobbler.com/2.0/"
    private val key: String get() = BuildConfig.LASTFM_API_KEY

    private fun url(vararg params: Pair<String, String>): String {
        val q = params.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v, "UTF-8") }
        return "$BASE?$q&api_key=$key&format=json"
    }

    private suspend fun fetch(url: String): JsonObject? {
        val body = Http.getString(url) ?: return null
        return runCatching { Http.json.parseToJsonElement(body) as? JsonObject }.getOrNull()
    }

    // --- helper kecil buat baca JSON yang bentuknya gak bisa dipercaya ---

    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.arr(): List<JsonElement> = when (this) {
        is JsonArray -> this
        is JsonObject -> listOf(this)   // Last.fm kadang kirim 1 item sebagai objek, bukan array
        else -> emptyList()
    }
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNullSafe()
    private fun JsonPrimitive.contentOrNullSafe(): String? =
        if (this.content.isBlank()) null else this.content

    /** Artis yang mirip sama [artist]. Ini mesin utama personalisasi kita. */
    suspend fun similarArtists(artist: String, limit: Int = 12): List<String> {
        val root = fetch(url("method" to "artist.getsimilar", "artist" to artist, "limit" to "$limit"))
            ?: return emptyList()
        return root["similarartists"].obj()?.get("artist").arr()
            .mapNotNull { it.obj()?.get("name").str() }
    }

    /** Lagu terpopuler dari satu artis. Sumber kandidat lagu. */
    suspend fun topTracks(artist: String, limit: Int = 12): List<Candidate> {
        val root = fetch(url("method" to "artist.gettoptracks", "artist" to artist, "limit" to "$limit"))
            ?: return emptyList()
        return root["toptracks"].obj()?.get("track").arr().mapNotNull { el ->
            val o = el.obj() ?: return@mapNotNull null
            val title = o["name"].str() ?: return@mapNotNull null
            val a = o["artist"].obj()?.get("name").str() ?: artist
            Candidate(artist = a, title = title)
        }
    }

    /** Lagu yang mirip sama satu lagu tertentu. Dipake pas user nge-like sesuatu. */
    suspend fun similarTracks(artist: String, title: String, limit: Int = 10): List<Candidate> {
        val root = fetch(
            url("method" to "track.getsimilar", "artist" to artist, "track" to title, "limit" to "$limit")
        ) ?: return emptyList()
        return root["similartracks"].obj()?.get("track").arr().mapNotNull { el ->
            val o = el.obj() ?: return@mapNotNull null
            val t = o["name"].str() ?: return@mapNotNull null
            val a = o["artist"].obj()?.get("name").str() ?: return@mapNotNull null
            Candidate(artist = a, title = t)
        }
    }

    /** Tag genre buat satu lagu — ini cikal bakal "genre detail ala everynoise". */
    suspend fun trackTags(artist: String, title: String, limit: Int = 6): List<String> {
        val root = fetch(url("method" to "track.gettoptags", "artist" to artist, "track" to title))
            ?: return emptyList()
        return root["toptags"].obj()?.get("tag").arr()
            .mapNotNull { it.obj()?.get("name").str() }
            .filterNot { it.equals("seen live", true) || it.equals("favorites", true) }
            .take(limit)
    }

    /** Data mentah artis dari Last.fm: bio, jumlah pendengar, dan MBID. */
    data class ArtistFacts(
        val mbid: String?,
        val listeners: String?,
        val bio: String?,
        val tags: List<String>,
    )

    suspend fun artistInfo(artist: String): ArtistFacts? {
        val root = fetch(url("method" to "artist.getinfo", "artist" to artist)) ?: return null
        val a = root["artist"].obj() ?: return null
        return ArtistFacts(
            mbid = a["mbid"].str(),
            listeners = a["stats"].obj()?.get("listeners").str(),
            // Bio-nya HTML dan diakhiri tautan "Read more" — dibuang biar rapi.
            bio = a["bio"].obj()?.get("summary").str()
                ?.substringBefore("<a href")
                ?.replace(Regex("<[^>]*>"), "")
                ?.trim()
                ?.takeIf { it.isNotBlank() },
            tags = a["tags"].obj()?.get("tag").arr().mapNotNull { it.obj()?.get("name").str() },
        )
    }

    /** Autocomplete pas user ngetik artis favoritnya di onboarding. */
    suspend fun searchArtists(query: String, limit: Int = 8): List<String> {
        if (query.isBlank()) return emptyList()
        val root = fetch(url("method" to "artist.search", "artist" to query, "limit" to "$limit"))
            ?: return emptyList()
        return root["results"].obj()?.get("artistmatches").obj()?.get("artist").arr()
            .mapNotNull { it.obj()?.get("name").str() }
    }
}
