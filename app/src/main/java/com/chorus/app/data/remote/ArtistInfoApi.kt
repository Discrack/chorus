package com.chorus.app.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URLEncoder

data class ArtistInfo(
    val name: String,
    val country: String? = null,
    val city: String? = null,
    val formedYear: String? = null,
    val type: String? = null,
    val listeners: String? = null,
    val bio: String? = null,
    val tags: List<String> = emptyList(),
) {
    /** "Grup dari Jakarta, Indonesia · sejak 2011" */
    val originLine: String?
        get() {
            val place = listOfNotNull(city, country).distinct().joinToString(", ")
            if (place.isBlank() && formedYear == null) return null
            val who = when (type) {
                "Person" -> "Solo"
                "Group" -> "Grup"
                else -> null
            }
            return buildString {
                who?.let { append(it).append(" ") }
                if (place.isNotBlank()) append(if (who != null) "dari " else "").append(place)
                formedYear?.let { append(if (isNotBlank()) " · sejak " else "sejak ").append(it) }
            }.trim().replaceFirstChar { it.uppercase() }
        }
}

/**
 * Info artis digabung dari dua sumber, karena masing-masing punya kelemahan:
 *
 * - **Last.fm** kuat di bio dan jumlah pendengar, tapi gak nyimpen asal negara.
 * - **MusicBrainz** punya negara, kota asal, dan tahun terbentuk, tapi
 *   pencariannya lewat nama gampang salah orang — cari "Tulus" di sana yang
 *   keluar malah band black metal Norwegia.
 *
 * Solusinya: ambil MBID (ID unik MusicBrainz) dari Last.fm dulu, baru pake ID
 * itu buat nembak MusicBrainz. Jadi gak ada tebak-tebakan nama sama sekali.
 * Kalau Last.fm gak punya MBID-nya, ya udah, info negaranya dilewatin —
 * lebih baik kosong daripada salah.
 */
object ArtistInfoApi {

    private val cache = mutableMapOf<String, ArtistInfo>()

    suspend fun load(artist: String): ArtistInfo {
        cache[artist]?.let { return it }

        val facts = LastFmApi.artistInfo(artist)
        var info = ArtistInfo(
            name = artist,
            listeners = facts?.listeners?.let(::formatListeners),
            bio = facts?.bio,
            tags = facts?.tags.orEmpty(),
        )

        val mbid = facts?.mbid
        if (!mbid.isNullOrBlank()) {
            musicBrainz(mbid)?.let { mb -> info = info.copy(
                country = mb.country,
                city = mb.city,
                formedYear = mb.formedYear,
                type = mb.type,
            ) }
        }

        cache[artist] = info
        return info
    }

    private data class MbFacts(
        val country: String?,
        val city: String?,
        val formedYear: String?,
        val type: String?,
    )

    private suspend fun musicBrainz(mbid: String): MbFacts? {
        val id = URLEncoder.encode(mbid, "UTF-8")
        val body = Http.getString("https://musicbrainz.org/ws/2/artist/$id?fmt=json") ?: return null
        val root = runCatching { Http.json.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return null

        fun str(vararg path: String): String? {
            var node: Any? = root
            for (key in path) {
                node = (node as? JsonObject)?.get(key) ?: return null
            }
            return (node as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }
        }

        return MbFacts(
            country = str("area", "name"),
            city = str("begin-area", "name"),
            formedYear = str("life-span", "begin")?.take(4),
            type = str("type"),
        )
    }

    /** 12345678 -> "12,3 juta pendengar" */
    private fun formatListeners(raw: String): String? {
        val n = raw.toLongOrNull() ?: return null
        return when {
            n >= 1_000_000 -> "%.1f juta pendengar".format(n / 1_000_000.0).replace('.', ',')
            n >= 1_000 -> "%.0f ribu pendengar".format(n / 1_000.0)
            else -> "$n pendengar"
        }
    }
}
