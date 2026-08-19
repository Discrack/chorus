package com.chorus.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chorus.app.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
) {
    val cover: String? get() = tracks.firstOrNull()?.artworkUrl
}

private val Context.playlistDataStore by preferencesDataStore(name = "chorus_playlists")

/**
 * Playlist bikinan user, disimpen lokal sebagai JSON.
 *
 * Lagu disimpen utuh (bukan cuma ID) supaya playlist tetep bisa diputer tanpa
 * nembak API lagi — penting kalau sinyal lagi jelek. Konsekuensinya file-nya
 * agak lebih gede, tapi buat ratusan lagu masih jauh dari masalah.
 */
class PlaylistStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey("playlists_json")

    val playlists: Flow<List<Playlist>> =
        context.playlistDataStore.data.map { decode(it[key]) }

    suspend fun create(name: String, firstTrack: Track? = null): Playlist {
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Playlist baru" },
            tracks = listOfNotNull(firstTrack),
        )
        context.playlistDataStore.edit { p ->
            p[key] = encode(decode(p[key]) + playlist)
        }
        return playlist
    }

    suspend fun addTrack(playlistId: String, track: Track) {
        context.playlistDataStore.edit { p ->
            val updated = decode(p[key]).map { playlist ->
                if (playlist.id != playlistId || playlist.tracks.any { it.id == track.id }) playlist
                else playlist.copy(tracks = playlist.tracks + track)
            }
            p[key] = encode(updated)
        }
    }

    suspend fun removeTrack(playlistId: String, trackId: String) {
        context.playlistDataStore.edit { p ->
            val updated = decode(p[key]).map { playlist ->
                if (playlist.id != playlistId) playlist
                else playlist.copy(tracks = playlist.tracks.filterNot { it.id == trackId })
            }
            p[key] = encode(updated)
        }
    }

    suspend fun delete(playlistId: String) {
        context.playlistDataStore.edit { p ->
            p[key] = encode(decode(p[key]).filterNot { it.id == playlistId })
        }
    }

    private fun decode(payload: String?): List<Playlist> {
        if (payload.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(Playlist.serializer()), payload)
        }.getOrDefault(emptyList())
    }

    private fun encode(playlists: List<Playlist>): String =
        json.encodeToString(ListSerializer(Playlist.serializer()), playlists)
}
