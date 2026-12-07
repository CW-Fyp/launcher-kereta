package com.emran.kereta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class LyricsLogicTest {

    private val lrc = """
        [ti:Contoh]
        [00:05.20] Baris satu
        [00:10.5]Baris dua
        [00:15.123] Baris tiga
        [00:20.00][00:30.00] Korus
    """.trimIndent()

    @Test fun parseLrc_timesAndText() {
        val l = LyricsLogic.parseLrc(lrc)
        assertEquals(5, l.size)
        assertEquals(LyricLine(5_200, "Baris satu"), l[0])
        assertEquals(10_500L, l[1].timeMs)
        assertEquals(15_123L, l[2].timeMs)
        assertEquals("Korus", l[3].text)
        assertEquals(30_000L, l[4].timeMs)
    }

    @Test fun indexAt_positions() {
        val l = LyricsLogic.parseLrc(lrc)
        assertEquals(-1, LyricsLogic.indexAt(l, 1_000))
        assertEquals(0, LyricsLogic.indexAt(l, 5_200))
        assertEquals(1, LyricsLogic.indexAt(l, 12_000))
        assertEquals(4, LyricsLogic.indexAt(l, 99_000))
    }

    @Test fun fromLrclib_object_and_search() {
        val obj = """{"syncedLyrics":"[00:01.00] A\n[00:02.00] B","plainLyrics":"A\nB"}"""
        val a = LyricsLogic.fromLrclib(obj)
        assertNotNull(a); assertEquals(2, a!!.synced.size); assertEquals(listOf("A", "B"), a.plain)

        val arr = """[{"syncedLyrics":null,"plainLyrics":"X"},{"syncedLyrics":"[00:03.00] Y","plainLyrics":"Y"}]"""
        val b = LyricsLogic.fromLrclib(arr)
        assertEquals("Y", b!!.synced[0].text)

        assertNull(LyricsLogic.fromLrclib("""{"syncedLyrics":null,"plainLyrics":null,"instrumental":true}"""))
        assertNull(LyricsLogic.fromLrclib("[]"))
    }

    @Test fun mmss() {
        assertEquals("0:00", LyricsLogic.mmss(0))
        assertEquals("3:05", LyricsLogic.mmss(185_400))
    }

    @Test fun prayer_currentKey_and_shortDate() {
        val day = PrayerDay(
            LocalDate.of(2026, 12, 5), "",
            listOf(
                Prayer("fajr", "Subuh", LocalTime.of(5, 58), true),
                Prayer("syuruk", "Syuruk", LocalTime.of(7, 10), false),
                Prayer("dhuhr", "Zohor", LocalTime.of(13, 16), true),
                Prayer("asr", "Asar", LocalTime.of(16, 39), true),
                Prayer("maghrib", "Maghrib", LocalTime.of(19, 13), true),
                Prayer("isha", "Isyak", LocalTime.of(20, 27), true),
            )
        )
        assertEquals("isha", PrayerLogic.currentKey(day, LocalTime.of(21, 12)))
        assertEquals("isha", PrayerLogic.currentKey(day, LocalTime.of(4, 0)))
        assertEquals("fajr", PrayerLogic.currentKey(day, LocalTime.of(7, 30)))   // Syuruk bukan solat
        assertEquals("asr", PrayerLogic.currentKey(day, LocalTime.of(16, 39)))
        assertNull(PrayerLogic.currentKey(null, LocalTime.NOON))
        assertEquals("Sabtu, 5 Dis", PrayerLogic.malayDateShort(LocalDate.of(2026, 12, 5)))
        assertTrue(Zones.find(Zones.DEFAULT) != null)
    }
}
