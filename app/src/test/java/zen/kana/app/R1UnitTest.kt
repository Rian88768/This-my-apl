package zen.kana.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import zen.kana.app.data.lyrics.LrcParser
import zen.kana.app.data.lyrics.LyricLine
import zen.kana.app.data.lyrics.LyricsData
import zen.kana.app.data.model.Track
import zen.kana.app.data.player.PlayerQueueManager
import zen.kana.app.data.r1.BackupManager
import zen.kana.app.data.r1.SettingsSearch
import zen.kana.app.data.r1.SettingsSearchEntry
import zen.kana.app.data.r1.SleepFade
import zen.kana.app.data.r1.StatsAggregator

class LrcParserTest {
    @Test
    fun parse_timedLines() {
        val lines = LrcParser.parse("[00:01.00]Halo dunia\n[00:05.50]Baris kedua")
        assertEquals(2, lines.size)
        assertEquals(1000L, lines[0].timeMs)
        assertEquals("Halo dunia", lines[0].text)
        assertEquals(5500L, lines[1].timeMs)
    }

    @Test
    fun parse_offsetApplied() {
        val lines = LrcParser.parse("[offset:+500]\n[00:10.00]Geser")
        assertTrue(lines.isNotEmpty())
        assertEquals(10500L, lines[0].timeMs)
    }

    @Test
    fun currentLineIndex_binarySearch() {
        val data = LyricsData(
            trackId = "x", title = "t", artist = "a",
            lines = listOf(
                LyricLine(0L, "satu"),
                LyricLine(5000L, "dua"),
                LyricLine(10000L, "tiga")
            )
        )
        assertEquals(0, data.getCurrentLineIndex(100L))
        assertEquals(1, data.getCurrentLineIndex(6000L))
        assertEquals(2, data.getCurrentLineIndex(99999L))
    }
}

class PlayerQueueManagerTest {
    private fun track(id: String) = Track(id, "url$id", "Judul $id", "Artis", "", 180L)

    @Test
    fun setQueueAndNext() {
        PlayerQueueManager.setQueue(listOf(track("1"), track("2"), track("3")), 0)
        assertEquals("1", PlayerQueueManager.currentTrack.value?.id)
        assertTrue(PlayerQueueManager.hasNext())
        val next = PlayerQueueManager.getNextTrack(userInitiated = true)
        assertEquals("2", next?.id)
    }

    @Test
    fun addToQueueNext_insertsAfterCurrent() {
        PlayerQueueManager.setQueue(listOf(track("1"), track("3")), 0)
        PlayerQueueManager.addToQueueNext(track("2"))
        val ids = PlayerQueueManager.queueState.value.map { it.id }
        assertEquals(listOf("1", "2", "3"), ids)
    }
}

class R1LogicTest {
    private val entries = listOf(
        SettingsSearchEntry("extra", "Sleep timer", "FITUR TAMBAHAN", "tidur fade"),
        SettingsSearchEntry("audio", "Equalizer", "AUDIO", "eq bass"),
        SettingsSearchEntry("appearance", "Bahasa", "TAMPILAN", "language indonesia")
    )

    @Test
    fun search_synonymAndCaseInsensitive() {
        assertEquals("Sleep timer", SettingsSearch.search(entries, "TIDUR").first().title)
        assertEquals("Equalizer", SettingsSearch.search(entries, "bass").first().title)
        assertTrue(SettingsSearch.search(entries, "tidakada").isEmpty())
        assertTrue(SettingsSearch.search(entries, "  ").isEmpty())
    }

    @Test
    fun search_multiToken() {
        assertEquals(1, SettingsSearch.search(entries, "sleep fade").size)
        assertTrue(SettingsSearch.search(entries, "sleep bass").isEmpty())
    }

    @Test
    fun sleepFade_curve() {
        assertEquals(1f, SleepFade.volumeFactor(120_000L), 0.001f)
        assertEquals(0f, SleepFade.volumeFactor(0L), 0.001f)
        val mid = SleepFade.volumeFactor(30_000L)
        assertTrue(mid in 0.2f..0.3f)
        assertTrue(SleepFade.volumeFactor(10_000L) < mid)
    }

    @Test
    fun stats_aggregate() {
        val summary = StatsAggregator.summarize(
            listOf(
                StatsAggregator.StatsRow("Lagu A", "Artis X", 5, 600_000L),
                StatsAggregator.StatsRow("Lagu B", "Artis X", 3, 300_000L),
                StatsAggregator.StatsRow("Lagu C", "Unknown Artist", 9, 100_000L)
            )
        )
        assertEquals(17, summary.totalPlays)
        assertEquals(1_000_000L, summary.totalListenedMs)
        assertEquals("Lagu C", summary.topTracks.first().first)
        assertEquals(listOf("Artis X" to 8), summary.topArtists)
        assertEquals("16m", StatsAggregator.formatListened(1_000_000L))
        assertEquals("1j 5m", StatsAggregator.formatListened(3_900_000L))
    }

    @Test
    fun backup_codecRoundTrip() {
        val wrapped = BackupManager.encodeValue("halo")!!
        assertEquals("s", wrapped.optString("t"))
        assertEquals("halo", wrapped.optString("v"))
        val wrappedSet = BackupManager.encodeValue(setOf("a", "b"))!!
        assertEquals("ss", wrappedSet.optString("t"))
        assertEquals(2, wrappedSet.optJSONArray("v")!!.length())
        assertTrue(BackupManager.BACKUP_PREFS.none { it.contains("auth", ignoreCase = true) })
    }
}
