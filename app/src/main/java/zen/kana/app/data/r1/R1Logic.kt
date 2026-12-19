package zen.kana.app.data.r1

/**
 * Logika murni fitur tambahan r1 (tanpa dependensi Android) agar bisa
 * di-unit-test: pencarian pengaturan, kurva fade sleep timer, dan
 * agregasi statistik dengar.
 */

/** Satu entri indeks pencarian pengaturan. */
data class SettingsSearchEntry(
    val sectionKey: String,
    val title: String,
    val sectionTitle: String,
    val keywords: String = ""
)

object SettingsSearch {
    /**
     * Cocokkan [query] ke indeks: case-insensitive, semua token harus cocok
     * (substring) di judul/bagian/kata kunci. Judul yang diawali token
     * pertama diberi peringkat lebih tinggi.
     */
    fun search(entries: List<SettingsSearchEntry>, query: String): List<SettingsSearchEntry> {
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        return entries
            .mapNotNull { entry ->
                val haystack = "${entry.title} ${entry.sectionTitle} ${entry.keywords}".lowercase()
                if (!tokens.all { haystack.contains(it) }) return@mapNotNull null
                val titleLower = entry.title.lowercase()
                val score = when {
                    titleLower.startsWith(tokens.first()) -> 0
                    titleLower.contains(tokens.first()) -> 1
                    else -> 2
                }
                entry to score
            }
            .sortedBy { it.second }
            .map { it.first }
    }
}

object SleepFade {
    /** Durasi fade-out di akhir sleep timer (ms). */
    const val FADE_MS: Long = 60_000L

    /**
     * Faktor volume 0..1 untuk sisa waktu [remainingMs]: penuh di atas
     * jendela fade, menurun halus (ease-out kuadrat) sampai 0 di akhir.
     */
    fun volumeFactor(remainingMs: Long, fadeMs: Long = FADE_MS): Float {
        if (remainingMs >= fadeMs) return 1f
        if (remainingMs <= 0L) return 0f
        val t = remainingMs.toFloat() / fadeMs.toFloat()
        return (t * t).coerceIn(0f, 1f)
    }
}

/** Ringkasan statistik dengar untuk layar statistik r1. */
data class StatsSummary(
    val totalListenedMs: Long,
    val totalPlays: Int,
    val topTracks: List<Triple<String, String, Int>>,
    val topArtists: List<Pair<String, Int>>
)

object StatsAggregator {
    /**
     * Agregasi dari daftar (judul, artis, plays, listenedMs).
     * Artis kosong/"Unknown Artist" dikecualikan dari artis teratas.
     */
    fun summarize(
        rows: List<StatsRow>,
        topLimit: Int = 10
    ): StatsSummary {
        val totalMs = rows.sumOf { it.listenedMs }
        val totalPlays = rows.sumOf { it.plays }
        val topTracks = rows
            .sortedWith(compareByDescending<StatsRow> { it.plays }.thenByDescending { it.listenedMs })
            .take(topLimit)
            .map { Triple(it.title, it.artist, it.plays) }
        val artistPlays = LinkedHashMap<String, Int>()
        val artistDisplay = HashMap<String, String>()
        for (row in rows) {
            val artist = row.artist.trim()
            if (artist.isEmpty() || artist.equals("Unknown Artist", ignoreCase = true)) continue
            val key = artist.lowercase()
            artistPlays[key] = (artistPlays[key] ?: 0) + row.plays
            if (!artistDisplay.containsKey(key)) artistDisplay[key] = artist
        }
        val topArtists = artistPlays.entries
            .sortedByDescending { it.value }
            .take(topLimit)
            .map { (artistDisplay[it.key] ?: it.key) to it.value }
        return StatsSummary(totalMs, totalPlays, topTracks, topArtists)
    }

    data class StatsRow(
        val title: String,
        val artist: String,
        val plays: Int,
        val listenedMs: Long
    )

    /** Format durasi dengar: "3j 25m", "45m", "30d". */
    fun formatListened(ms: Long): String {
        val totalMinutes = ms / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}j ${minutes}m"
            minutes > 0L -> "${minutes}m"
            else -> "${(ms / 1000L).coerceAtLeast(0L)}d"
        }
    }
}
