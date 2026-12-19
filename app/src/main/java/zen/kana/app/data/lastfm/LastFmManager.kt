package zen.kana.app.data.lastfm

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import zen.kana.app.data.model.Track
import zen.kana.app.data.remote.HttpClientProvider
import java.security.MessageDigest

/** Keadaan koneksi Last.fm yang diamati UI pengaturan. */
data class LastFmState(
    val apiKey: String = "",
    val sharedSecret: String = "",
    val username: String = "",
    val connected: Boolean = false,
    val pendingToken: String = ""
) {
    val hasCredentials: Boolean
        get() = apiKey.isNotBlank() && sharedSecret.isNotBlank()
    val awaitingAuthorization: Boolean
        get() = pendingToken.isNotBlank() && !connected
}

/**
 * Scrobbling Last.fm dengan API key milik pengguna sendiri.
 *
 * Kana adalah aplikasi publik, jadi tidak ada API key bawaan: setiap
 * pengguna membuat API account sendiri di last.fm/api/account/create lalu
 * mengisi API key + shared secret di Pengaturan. Kredensial dan session
 * key hanya tersimpan di SharedPreferences perangkat ini.
 *
 * Alur auth (desktop auth Last.fm):
 *  1. auth.getToken  -> token
 *  2. pengguna membuka https://www.last.fm/api/auth/?api_key=..&token=..
 *     di browser dan mengizinkan aplikasi
 *  3. auth.getSession -> session key + username, disimpan lokal
 *
 * Semua request ditandatangani api_sig = md5(concat nama+nilai parameter
 * terurut alfabet, tanpa format/callback/api_sig + shared secret).
 */
class LastFmManager private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<LastFmState> = _state.asStateFlow()

    private fun readState(): LastFmState = LastFmState(
        apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
        sharedSecret = prefs.getString(KEY_SHARED_SECRET, "").orEmpty(),
        username = prefs.getString(KEY_USERNAME, "").orEmpty(),
        connected = prefs.getString(KEY_SESSION, "").orEmpty().isNotBlank(),
        pendingToken = prefs.getString(KEY_PENDING_TOKEN, "").orEmpty()
    )

    private fun publish() {
        _state.value = readState()
    }

    val isConnected: Boolean
        get() = _state.value.connected && _state.value.hasCredentials

    /**
     * Simpan kredensial dari form pengaturan. Kalau API key berubah,
     * session lama tidak berlaku untuk key baru, jadi dibersihkan.
     */
    fun saveCredentials(apiKey: String, sharedSecret: String) {
        val key = apiKey.trim()
        val secret = sharedSecret.trim()
        val editor = prefs.edit()
            .putString(KEY_API_KEY, key)
            .putString(KEY_SHARED_SECRET, secret)
        if (key != _state.value.apiKey) {
            editor.remove(KEY_SESSION).remove(KEY_USERNAME).remove(KEY_PENDING_TOKEN)
        }
        editor.apply()
        publish()
    }

    /** Putuskan akun: hapus session + token pending, kredensial tetap. */
    fun disconnect() {
        prefs.edit()
            .remove(KEY_SESSION)
            .remove(KEY_USERNAME)
            .remove(KEY_PENDING_TOKEN)
            .apply()
        publish()
    }

    /** Langkah 1 auth: minta token, simpan sebagai pending. */
    suspend fun requestToken(): Result<String> {
        val current = _state.value
        if (!current.hasCredentials) {
            return Result.failure(IllegalStateException("Isi API Key dan Shared Secret dulu."))
        }
        val result = apiCall(
            mapOf("method" to "auth.getToken"),
            signed = true
        )
        return result.mapCatching { json ->
            val token = json.optString("token")
            if (token.isBlank()) throw IllegalStateException("Last.fm tidak mengembalikan token.")
            prefs.edit().putString(KEY_PENDING_TOKEN, token).apply()
            publish()
            token
        }
    }

    /** URL halaman otorisasi untuk token pending saat ini. */
    fun authorizationUrl(): String? {
        val current = _state.value
        if (current.apiKey.isBlank() || current.pendingToken.isBlank()) return null
        return "https://www.last.fm/api/auth/?api_key=${current.apiKey}&token=${current.pendingToken}"
    }

    /** Langkah 3 auth: tukar token yang sudah diizinkan jadi session. */
    suspend fun completeAuth(): Result<String> {
        val current = _state.value
        if (!current.hasCredentials) {
            return Result.failure(IllegalStateException("Isi API Key dan Shared Secret dulu."))
        }
        if (current.pendingToken.isBlank()) {
            return Result.failure(IllegalStateException("Belum ada token. Ketuk Hubungkan Akun dulu."))
        }
        val result = apiCall(
            mapOf(
                "method" to "auth.getSession",
                "token" to current.pendingToken
            ),
            signed = true
        )
        return result.mapCatching { json ->
            val session = json.optJSONObject("session")
                ?: throw IllegalStateException("Respons Last.fm tidak berisi session.")
            val sessionKey = session.optString("key")
            val name = session.optString("name")
            if (sessionKey.isBlank()) throw IllegalStateException("Session key kosong dari Last.fm.")
            prefs.edit()
                .putString(KEY_SESSION, sessionKey)
                .putString(KEY_USERNAME, name)
                .remove(KEY_PENDING_TOKEN)
                .apply()
            publish()
            name
        }
    }

    /** track.updateNowPlaying — gagal diam-diam, tidak mengganggu playback. */
    suspend fun updateNowPlaying(track: Track) {
        if (!isConnected) return
        val artist = cleanArtist(track.artist)
        val title = track.title.trim()
        if (artist.isBlank() || title.isBlank()) return
        val params = mutableMapOf(
            "method" to "track.updateNowPlaying",
            "artist" to artist,
            "track" to title
        )
        if (track.durationSeconds > 0) params["duration"] = track.durationSeconds.toString()
        apiCall(params, signed = true, withSession = true)
            .onFailure { Log.w(TAG, "updateNowPlaying gagal: ${it.message}") }
    }

    /** track.scrobble — gagal diam-diam, tidak mengganggu playback. */
    suspend fun scrobble(track: Track, startTimestampSeconds: Long) {
        if (!isConnected) return
        val artist = cleanArtist(track.artist)
        val title = track.title.trim()
        if (artist.isBlank() || title.isBlank()) return
        val params = mutableMapOf(
            "method" to "track.scrobble",
            "artist" to artist,
            "track" to title,
            "timestamp" to startTimestampSeconds.toString()
        )
        if (track.durationSeconds > 0) params["duration"] = track.durationSeconds.toString()
        apiCall(params, signed = true, withSession = true)
            .onFailure { Log.w(TAG, "scrobble gagal: ${it.message}") }
    }

    private suspend fun apiCall(
        params: Map<String, String>,
        signed: Boolean,
        withSession: Boolean = false
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val current = _state.value
            val all = params.toMutableMap()
            all["api_key"] = current.apiKey
            if (withSession) {
                val sessionKey = prefs.getString(KEY_SESSION, "").orEmpty()
                if (sessionKey.isBlank()) throw IllegalStateException("Belum terhubung ke Last.fm.")
                all["sk"] = sessionKey
            }
            if (signed) {
                all["api_sig"] = sign(all, current.sharedSecret)
            }
            all["format"] = "json"

            val bodyBuilder = FormBody.Builder()
            all.forEach { (k, v) -> bodyBuilder.add(k, v) }
            val request = Request.Builder()
                .url(API_BASE)
                .post(bodyBuilder.build())
                .header("User-Agent", USER_AGENT)
                .build()
            HttpClientProvider.baseClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrElse {
                    throw IllegalStateException("Respons Last.fm tidak valid (HTTP ${response.code}).")
                }
                val errorCode = json.optInt("error", 0)
                if (errorCode != 0) {
                    val message = json.optString("message").ifBlank { "Error $errorCode" }
                    throw LastFmApiException(errorCode, friendlyError(errorCode, message))
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Last.fm HTTP ${response.code}.")
                }
                json
            }
        }
    }

    private fun friendlyError(code: Int, message: String): String = when (code) {
        4 -> "Otorisasi gagal. Pastikan token sudah diizinkan di browser."
        9 -> "Session Last.fm tidak valid. Hubungkan ulang akunmu."
        10 -> "API Key tidak valid. Periksa kembali isianmu."
        13 -> "Tanda tangan request tidak valid. Periksa Shared Secret-mu."
        14 -> "Token belum diizinkan. Buka halaman otorisasi Last.fm dan izinkan dulu, lalu coba lagi."
        15 -> "Token sudah kedaluwarsa. Ketuk Hubungkan Akun untuk membuat token baru."
        26 -> "API Key ditangguhkan oleh Last.fm."
        29 -> "Terlalu banyak request ke Last.fm. Coba lagi nanti."
        else -> "Last.fm: $message"
    }

    companion object {
        private const val TAG = "KanaLastFm"
        private const val PREF_NAME = "kana_lastfm"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_SHARED_SECRET = "shared_secret"
        private const val KEY_SESSION = "session_key"
        private const val KEY_USERNAME = "username"
        private const val KEY_PENDING_TOKEN = "pending_token"
        private const val API_BASE = "https://ws.audioscrobbler.com/2.0/"
        private const val USER_AGENT = "KanaMusic/4.0 (Android)"

        @Volatile
        private var instance: LastFmManager? = null

        fun getInstance(context: Context): LastFmManager =
            instance ?: synchronized(this) {
                instance ?: LastFmManager(context).also { instance = it }
            }

        /** api_sig Last.fm: md5 dari parameter terurut + shared secret. */
        internal fun sign(params: Map<String, String>, sharedSecret: String): String {
            val base = params.entries
                .filter { it.key != "format" && it.key != "callback" && it.key != "api_sig" }
                .sortedBy { it.key }
                .joinToString("") { it.key + it.value } + sharedSecret
            val digest = MessageDigest.getInstance("MD5").digest(base.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        /** Bersihkan nama artis dari suffix kanal YouTube " - Topic". */
        internal fun cleanArtist(artist: String): String {
            var cleaned = artist.trim()
            val suffix = " - Topic"
            if (cleaned.endsWith(suffix, ignoreCase = true)) {
                cleaned = cleaned.dropLast(suffix.length).trim()
            }
            return cleaned
        }
    }
}

class LastFmApiException(val code: Int, message: String) : Exception(message)
