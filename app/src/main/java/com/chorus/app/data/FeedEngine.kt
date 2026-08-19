package com.chorus.app.data

import com.chorus.app.data.model.Candidate
import com.chorus.app.data.model.Track
import com.chorus.app.data.remote.ItunesApi
import com.chorus.app.data.remote.LastFmApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Mesin personalisasi versi 1.
 *
 * Cara kerjanya sederhana dan sengaja gitu: kita simpen "bobot" per artis.
 * Artis yang lu pilih pas onboarding dapet bobot tinggi, artis mirip dapet
 * bobot lebih rendah. Tiap mau nyari lagu baru, kita ambil satu artis secara
 * acak-berbobot — makin gede bobotnya makin sering kepilih.
 *
 * Nge-like sebuah lagu naikin bobot artisnya DAN nyuntik lagu-lagu mirip
 * langsung ke antrean. Nge-skip cepet (belum ada 5 detik) nurunin bobotnya.
 * Jadi makin lama dipake, feed-nya makin nyondong ke selera lu.
 *
 * Ini belum machine learning — dan emang belum perlu. Instagram bisa canggih
 * karena punya jutaan user; kita mulai dari nol, jadi sinyal eksplisit
 * (pilihan onboarding + like/skip) jauh lebih berguna daripada model rumit.
 */
class FeedEngine(private val taste: TasteStore) {

    private val artistWeights = linkedMapOf<String, Double>()
    private val servedIds = mutableSetOf<String>()
    private val queue = ArrayDeque<Candidate>()
    private val lock = Mutex()
    private val exhaustedArtists = mutableSetOf<String>()

    var isSeeded = false
        private set

    /** Dipanggil sekali pas app kebuka, pake artis pilihan user. */
    suspend fun seed(seedArtists: Collection<String>) = lock.withLock {
        if (isSeeded) return@withLock
        servedIds += taste.seenTracks()

        seedArtists.forEach { artistWeights[it] = 1.0 }
        // Artis yang lagunya pernah dimasukin playlist ikut dihitung
        taste.favoredArtists().forEach { artistWeights.merge(it, 1.2, Double::plus) }

        // Perluas: tiap seed dicariin artis miripnya biar feed gak cuma muter 5 artis
        seedArtists.forEach { seedArtist ->
            LastFmApi.similarArtists(seedArtist, limit = 10).forEach { similar ->
                artistWeights.merge(similar, 0.45, Double::plus)
            }
        }
        isSeeded = true
    }

    /**
     * Ambil satu lagu berikutnya yang beneran punya audio.
     * Bisa balik null kalau internet mati atau kandidatnya habis.
     */
    suspend fun nextTrack(maxAttempts: Int = 8): Track? {
        repeat(maxAttempts) {
            val candidate = popCandidate() ?: return null
            if (candidate.id in servedIds) return@repeat

            val track = ItunesApi.resolve(candidate)
            if (track != null) {
                servedIds += candidate.id
                servedIds += track.id
                taste.markSeen(track.id)
                return track
            }
            // Gak ada preview di iTunes -> tandain biar gak dicoba lagi
            servedIds += candidate.id
        }
        return null
    }

    /** Tag genre diambil belakangan biar lagu pertama muncul lebih cepet. */
    suspend fun enrichTags(track: Track): Track {
        val tags = LastFmApi.trackTags(track.artist, track.title)
        if (tags.isEmpty()) return track
        val merged = (tags + track.tags).distinctBy { it.lowercase() }
        return track.copy(tags = merged)
    }

    /** Dipanggil pas lagu dimasukin ke playlist — sinyal suka paling kuat. */
    suspend fun onFavored(track: Track) {
        taste.markFavored(track.artist)
        lock.withLock {
            artistWeights.merge(track.artist, 1.5, Double::plus)
        }
        // Suntik lagu mirip supaya efek like-nya kerasa langsung di feed
        val similar = LastFmApi.similarTracks(track.artist, track.title, limit = 8)
            .filter { it.id !in servedIds }
        lock.withLock {
            similar.reversed().forEach { queue.addFirst(it) }
            similar.forEach { artistWeights.merge(it.artist, 0.3, Double::plus) }
        }
    }

    /** Skip di bawah 5 detik = sinyal kuat kalau lagunya gak cocok. */
    suspend fun onSkip(track: Track, playedMs: Long) {
        if (playedMs > 5_000) return
        lock.withLock {
            val current = artistWeights[track.artist] ?: return@withLock
            artistWeights[track.artist] = (current * 0.6).coerceAtLeast(0.05)
        }
    }

    private suspend fun popCandidate(): Candidate? {
        lock.withLock { queue.removeFirstOrNull() }?.let { return it }
        refill()
        return lock.withLock { queue.removeFirstOrNull() }
    }

    private suspend fun refill() {
        repeat(4) {
            val artist = lock.withLock { pickWeightedArtist() } ?: return
            val fresh = LastFmApi.topTracks(artist, limit = 15)
                .filter { it.id !in servedIds }
                .shuffled()
                .take(6)

            lock.withLock {
                if (fresh.isEmpty()) {
                    exhaustedArtists += artist
                } else {
                    queue.addAll(fresh)
                }
            }
            if (fresh.isNotEmpty()) return
        }
    }

    /** Pilih artis acak, tapi yang bobotnya gede lebih sering kepilih. */
    private fun pickWeightedArtist(): String? {
        val pool = artistWeights.filterKeys { it !in exhaustedArtists }
        if (pool.isEmpty()) return null
        val total = pool.values.sum()
        if (total <= 0.0) return pool.keys.random()
        var roll = Random.nextDouble() * total
        for ((artist, weight) in pool) {
            roll -= weight
            if (roll <= 0) return artist
        }
        return pool.keys.last()
    }
}
