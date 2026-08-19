package com.chorus.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ChorusPink = Color(0xFFFF4D6B)
val ChorusInk = Color(0xFF0B0B0F)
val ChorusSurface = Color(0xFF16161C)
val ChorusMuted = Color(0xFF9A9AA8)

private val DarkScheme = darkColorScheme(
    primary = ChorusPink,
    onPrimary = Color.White,
    background = ChorusInk,
    onBackground = Color.White,
    surface = ChorusSurface,
    onSurface = Color.White,
    surfaceVariant = ChorusSurface,
    onSurfaceVariant = ChorusMuted,
)

/**
 * Chorus dark-only buat sekarang. Feed audio full-bleed dengan artwork gede
 * jauh lebih enak diliat di background gelap, dan ini nyingkat kerjaan
 * ketimbang ngurus dua palet sekaligus.
 */
@Composable
fun ChorusTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = DarkScheme, content = content)
}
