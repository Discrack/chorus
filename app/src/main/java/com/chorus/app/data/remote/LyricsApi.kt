package com.chorus.app.data.remote

import kotlinx.serialization.Serializable
import java.net.URLEncoder

/** Satu baris lirik beserta detik kemunculannya. */
data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(
    val plain: String?,
    val lines: List<LyricLine>,
    val instrumental: Boolean = false,
) {
    val isSynced: Boolean get() = lines.isNotEmpty()
    val isEmpty: Boolean get() = plain.isNullOrBlank() && lines.isEmpty() && !instrumental
}

/**
 * LRCLIB — database lirik komunitas, gratis dan tanpa kunci API.
 *
 * Yang bikin ini pas banget buat Chorus: liriknya bukan cuma teks, tapi
 * ber-timestamp per baris (format LRC). Jadi liriknya bisa jalan ngikutin lagu,
 * dan nanti timestamp itu juga bisa jadi petunjuk otomatis di mana reff-nya —
 * baris yang paling sering diulang biasanya hook-nya.
 */
object LyricsApi {

    @Serializable
    private data class Response(
        val plainLyrics: String? = null,
        val syncedLyrics: String? = null,
        val instrumental: Boolean = false,
    )

    suspend fun forTrack(artist: String, title: String, album: String? = null): Lyrics? {
        val params = buildString {
            append("artist_name=").append(URLEncoder.encode(artist, "UTF-8"))
            append("&track_name=").append(URLEncoder.encode(title, "UTF-8"))
            if (!album.isNullOrBlank()) {
                append("&album_name=").append(URLEncoder.encode(album, "UTF-8"))
            }
        }
        val body = Http.getString("https://lrclib.net/api/get?$params") ?: return null
        val parsed = runCatching { Http.json.decodeFromString<Response>(body) }.getOrNull()
            ?: return null

        return Lyrics(
            plain = parsed.plainLyrics,
            lines = parseLrc(parsed.syncedLyrics),
            instrumental = parsed.instrumental,
        )
    }

    /**
     * Ubah format LRC ("[00:12.34] baris lirik") jadi daftar baris + waktu.
     * Baris tanpa timestamp dilewatin — biasanya itu metadata kayak [ar: ...].
     */
    private fun parseLrc(lrc: String?): List<LyricLine> {
        if (lrc.isNullOrBlank()) return emptyList()
        val pattern = Regex("""^\[(\d{1,2}):(\d{2})[.:](\d{2,3})]\s?(.*)$""")

        return lrc.lineSequence().mapNotNull { line ->
            val match = pattern.find(line.trim()) ?: return@mapNotNull null
            val (minutes, seconds, fraction, text) = match.destructured
            val fractionMs = when (fraction.length) {
                2 -> fraction.toLong() * 10
                else -> fraction.toLong()
            }
            val timeMs = minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fractionMs
            LyricLine(timeMs, text.trim())
        }.toList()
    }
}
