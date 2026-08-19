package com.chorus.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chorus.app.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "chorus_taste")

/**
 * Selera user disimpen lokal dulu (fase 1). Fase 2 nanti isi yang sama
 * disinkronin ke Supabase biar profil ikut pindah kalau ganti HP.
 *
 * Catatan: konsep "love/favorite" udah dibuang. Sinyal suka sekarang dateng
 * dari satu aksi aja — masukin lagu ke playlist. Alesannya, dua tombol yang
 * artinya mirip ("suka" dan "simpan") cuma bikin bingung, dan masukin ke
 * playlist itu sinyal yang lebih kuat: user rela mikir mau ditaro di mana.
 */
class TasteStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val seedArtistsKey = stringSetPreferencesKey("seed_artists")
    private val seenKey = stringSetPreferencesKey("seen_tracks")
    private val favoredArtistsKey = stringSetPreferencesKey("favored_artists")
    private val historyKey = stringPreferencesKey("history_json")
    private val displayNameKey = stringPreferencesKey("display_name")

    val seedArtists: Flow<Set<String>> =
        context.dataStore.data.map { it[seedArtistsKey] ?: emptySet() }

    val displayName: Flow<String> =
        context.dataStore.data.map { it[displayNameKey] ?: "" }

    /** Riwayat dengar, terbaru di atas. */
    val history: Flow<List<Track>> =
        context.dataStore.data.map { decode(it[historyKey]) }

    suspend fun setSeedArtists(artists: Set<String>) {
        context.dataStore.edit { it[seedArtistsKey] = artists }
    }

    suspend fun setDisplayName(name: String) {
        context.dataStore.edit { it[displayNameKey] = name.trim() }
    }

    suspend fun markSeen(trackId: String) {
        context.dataStore.edit { p -> p[seenKey] = (p[seenKey] ?: emptySet()) + trackId }
    }

    suspend fun seenTracks(): Set<String> = read(seenKey)

    suspend fun favoredArtists(): Set<String> = read(favoredArtistsKey)

    /** Dipanggil pas lagu beneran diputer, bukan cuma lewat di layar. */
    suspend fun recordListen(track: Track) {
        context.dataStore.edit { p ->
            val current = decode(p[historyKey]).filterNot { it.id == track.id }
            // Dibatesin 300 lagu — riwayat yang lebih tua dari itu udah gak
            // kepake buat apa-apa dan cuma bikin file-nya makin berat dibaca.
            p[historyKey] = encode((listOf(track) + current).take(300))
        }
    }

    /** Masukin ke playlist = sinyal suka. Artisnya dicatet buat personalisasi. */
    suspend fun markFavored(artist: String) {
        context.dataStore.edit { p ->
            p[favoredArtistsKey] = (p[favoredArtistsKey] ?: emptySet()) + artist
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it[historyKey] = encode(emptyList()) }
    }

    private fun decode(payload: String?): List<Track> {
        if (payload.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(Track.serializer()), payload)
        }.getOrDefault(emptyList())
    }

    private fun encode(tracks: List<Track>): String =
        json.encodeToString(ListSerializer(Track.serializer()), tracks)

    private suspend fun read(key: Preferences.Key<Set<String>>): Set<String> =
        context.dataStore.data.first()[key] ?: emptySet()
}
