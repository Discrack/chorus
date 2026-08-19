package com.chorus.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.chorus.app.data.model.Track
import java.net.URLEncoder

/** Ke mana user dilempar buat dengerin lagu full-nya. */
enum class MusicService(val label: String) {
    SPOTIFY("Spotify"),
    YOUTUBE_MUSIC("YouTube Music"),
    APPLE_MUSIC("Apple Music"),
}

object MusicLinks {

    fun open(context: Context, service: MusicService, track: Track) {
        val query = URLEncoder.encode("${track.artist} ${track.title}", "UTF-8")

        // Coba buka app-nya langsung dulu, kalau gak ada baru lewat browser.
        val appUri: Uri? = when (service) {
            MusicService.SPOTIFY -> Uri.parse("spotify:search:$query")
            MusicService.YOUTUBE_MUSIC -> null
            MusicService.APPLE_MUSIC -> track.itunesUrl?.let(Uri::parse)
        }
        val webUri: Uri = when (service) {
            MusicService.SPOTIFY -> Uri.parse("https://open.spotify.com/search/$query")
            MusicService.YOUTUBE_MUSIC -> Uri.parse("https://music.youtube.com/search?q=$query")
            MusicService.APPLE_MUSIC ->
                Uri.parse(track.itunesUrl ?: "https://music.apple.com/search?term=$query")
        }

        if (appUri != null && launch(context, appUri)) return
        if (launch(context, webUri)) return
        Toast.makeText(context, "Gak ada app yang bisa buka link ini", Toast.LENGTH_SHORT).show()
    }

    private fun launch(context: Context, uri: Uri): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
