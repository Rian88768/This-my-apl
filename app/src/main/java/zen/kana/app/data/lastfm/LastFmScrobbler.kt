package zen.kana.app.data.lastfm

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import zen.kana.app.data.model.Track
import kotlin.math.min

/**
 * Pelacak pemutaran untuk scrobble Last.fm.
 *
 * PlaybackService memanggil [onPlaybackTick] berkala (tiap beberapa detik
 * dan saat status player berubah). Tracker ini:
 *  - mengirim updateNowPlaying sekali saat lagu mulai benar-benar diputar,
 *  - mengakumulasi waktu dengar nyata (hanya saat isPlaying, jadi pause
 *    dan buffering tidak dihitung; seek maju tidak menambah waktu dengar),
 *  - men-scrobble sekali per putaran setelah waktu dengar mencapai
 *    min(50% durasi, 4 menit), untuk lagu berdurasi > 30 detik,
 *    dengan timestamp = waktu lagu mulai diputar.
 *
 * Semua kegagalan jaringan ditelan di [LastFmManager]; tracker ini tidak
 * pernah melempar exception ke jalur playback.
 */
class LastFmScrobbler(private val manager: LastFmManager) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var currentTrackId: String? = null
    private var currentTrack: Track? = null
    private var startTimestampSeconds: Long = 0L
    private var accumulatedPlayedMs: Long = 0L
    private var lastTickWallMs: Long = 0L
    private var lastPositionMs: Long = 0L
    private var nowPlayingSent: Boolean = false
    private var scrobbled: Boolean = false
    private var startedPlaying: Boolean = false

    @Synchronized
    fun onPlaybackTick(
        track: Track?,
        isPlaying: Boolean,
        positionMs: Long,
        playerDurationMs: Long
    ) {
        runCatching {
            tick(track, isPlaying, positionMs, playerDurationMs)
        }.onFailure { Log.w(TAG, "tick gagal: ${it.message}") }
    }

    private fun tick(
        track: Track?,
        isPlaying: Boolean,
        positionMs: Long,
        playerDurationMs: Long
    ) {
        val nowWallMs = System.currentTimeMillis()

        if (track == null) {
            reset()
            return
        }

        val isReplay = track.id == currentTrackId &&
            scrobbled &&
            positionMs in 0 until REPLAY_POSITION_MS &&
            lastPositionMs > REPLAY_FROM_MS
        if (track.id != currentTrackId || isReplay) {
            startNewInstance(track)
        }
        // Metadata bisa diperbarui di tengah putaran (mis. thumbnail);
        // simpan versi terbaru untuk judul/artis saat scrobble.
        currentTrack = track

        if (isPlaying) {
            if (!startedPlaying) {
                startedPlaying = true
                startTimestampSeconds = nowWallMs / 1000L
            }
            if (lastTickWallMs > 0L) {
                val delta = nowWallMs - lastTickWallMs
                if (delta in 1..MAX_TICK_DELTA_MS) {
                    accumulatedPlayedMs += delta
                }
            }
            if (!nowPlayingSent && manager.isConnected) {
                nowPlayingSent = true
                val snapshot = track
                scope.launch { manager.updateNowPlaying(snapshot) }
            }
        }
        lastTickWallMs = nowWallMs
        lastPositionMs = positionMs

        val durationMs = when {
            playerDurationMs > 0L -> playerDurationMs
            track.durationSeconds > 0L -> track.durationSeconds * 1000L
            else -> 0L
        }
        if (!scrobbled &&
            startedPlaying &&
            durationMs > MIN_TRACK_DURATION_MS &&
            manager.isConnected
        ) {
            val thresholdMs = min(durationMs / 2L, MAX_SCROBBLE_THRESHOLD_MS)
            if (accumulatedPlayedMs >= thresholdMs) {
                scrobbled = true
                val snapshot = currentTrack ?: track
                val timestamp = startTimestampSeconds
                scope.launch { manager.scrobble(snapshot, timestamp) }
            }
        }
    }

    private fun startNewInstance(track: Track) {
        currentTrackId = track.id
        currentTrack = track
        startTimestampSeconds = 0L
        accumulatedPlayedMs = 0L
        lastTickWallMs = 0L
        lastPositionMs = 0L
        nowPlayingSent = false
        scrobbled = false
        startedPlaying = false
    }

    private fun reset() {
        currentTrackId = null
        currentTrack = null
        startTimestampSeconds = 0L
        accumulatedPlayedMs = 0L
        lastTickWallMs = 0L
        lastPositionMs = 0L
        nowPlayingSent = false
        scrobbled = false
        startedPlaying = false
    }

    companion object {
        private const val TAG = "KanaLastFm"
        /** Lagu <= 30 detik tidak di-scrobble (aturan Last.fm). */
        private const val MIN_TRACK_DURATION_MS = 30_000L
        /** Ambang scrobble maksimal 4 menit waktu dengar. */
        private const val MAX_SCROBBLE_THRESHOLD_MS = 4L * 60L * 1000L
        /** Delta antar-tick yang masih masuk akal untuk dihitung. */
        private const val MAX_TICK_DELTA_MS = 15_000L
        /** Deteksi repeat: posisi kembali ke awal setelah jauh berjalan. */
        private const val REPLAY_POSITION_MS = 3_000L
        private const val REPLAY_FROM_MS = 10_000L
    }
}
