package com.chorus.app.util

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import com.chorus.app.data.remote.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Warna rata-rata sebuah cover, dipake buat nentuin teks di atasnya harus
 * terang atau gelap.
 *
 * @param isLight true kalau cover-nya cerah (jadi teks harus gelap)
 */
data class ArtworkTone(
    val average: Color,
    val isLight: Boolean,
) {
    val textColor: Color get() = if (isLight) Color(0xFF101014) else Color.White
    val secondaryTextColor: Color get() =
        if (isLight) Color(0xFF44444E) else Color(0xFFCFCFD8)
    /** Selimut di atas cover yang diblur, biar teks tetep kebaca. */
    val scrim: Color get() = if (isLight) Color.White.copy(alpha = 0.62f) else Color.Black.copy(alpha = 0.66f)
    val controlColor: Color get() = if (isLight) Color(0xFF101014) else Color.White

    companion object {
        val Dark = ArtworkTone(Color(0xFF16161C), isLight = false)
    }
}

/**
 * Kenapa gambarnya diunduh sendiri dan bukan nebeng bitmap dari Coil:
 * iTunes ngizinin kita minta ukuran apa aja lewat nama file-nya. Buat ngitung
 * rata-rata warna, versi 80x80 udah lebih dari cukup dan hasilnya identik sama
 * versi 600x600 — cuma jauh lebih ringan dan gak ganggu cache gambar layar.
 */
object ArtworkPalette {

    private val cache = mutableMapOf<String, ArtworkTone>()
    private val lock = Mutex()

    suspend fun tone(artworkUrl: String?): ArtworkTone {
        if (artworkUrl.isNullOrBlank()) return ArtworkTone.Dark
        lock.withLock { cache[artworkUrl] }?.let { return it }

        val small = artworkUrl.replace("600x600bb", "80x80bb")
        val computed = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(small).build()
                val bytes = Http.client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) null else res.body?.bytes()
                } ?: return@runCatching ArtworkTone.Dark

                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@runCatching ArtworkTone.Dark
                averageTone(bitmap)
            }.getOrDefault(ArtworkTone.Dark)
        }

        lock.withLock { cache[artworkUrl] = computed }
        return computed
    }

    private fun averageTone(bitmap: android.graphics.Bitmap): ArtworkTone {
        val step = (minOf(bitmap.width, bitmap.height) / 16).coerceAtLeast(1)
        var r = 0L; var g = 0L; var b = 0L; var count = 0

        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                r += (pixel shr 16) and 0xFF
                g += (pixel shr 8) and 0xFF
                b += pixel and 0xFF
                count++
                x += step
            }
            y += step
        }
        if (count == 0) return ArtworkTone.Dark

        val avgR = (r / count).toInt()
        val avgG = (g / count).toInt()
        val avgB = (b / count).toInt()

        // Rumus luminance yang dipake standar aksesibilitas: mata manusia jauh
        // lebih sensitif ke hijau daripada biru, jadi bobotnya gak rata.
        val luminance = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB) / 255.0

        return ArtworkTone(
            average = Color(avgR, avgG, avgB),
            isLight = luminance > 0.55,
        )
    }
}
