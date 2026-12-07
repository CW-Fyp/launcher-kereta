package com.emran.kereta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PrayerLogicTest {

    // Bentuk sama seperti jawapan sebenar e-Solat JAKIM (JHR02, 6 Dis 2026)
    private val json = """
        {"prayerTime":[
          {"hijri":"1448-06-26","date":"06-Dec-2026","day":"Sunday","imsak":"05:32:00","fajr":"05:42:00",
           "syuruk":"06:55:00","dhuha":"07:22:00","dhuhr":"12:58:00","asr":"16:22:00","maghrib":"18:58:00","isha":"20:13:00"},
          {"hijri":"1448-06-27","date":"07-Dec-2026","day":"Monday","imsak":"05:33:00","fajr":"05:43:00",
           "syuruk":"06:56:00","dhuha":"07:23:00","dhuhr":"12:59:00","asr":"16:22:00","maghrib":"18:59:00","isha":"20:14:00"},
          {"date":"rosak"}
        ],"status":"OK!","serverTime":"2026-12-06 13:31:59","periodType":"month","lang":"ms_my","zone":"JHR02"}
    """.trimIndent()

    @Test fun parse_twoValidDays() {
        val days = PrayerLogic.parse(json)
        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 12, 6), days[0].date)
        assertEquals(listOf("Subuh", "Syuruk", "Zohor", "Asar", "Maghrib", "Isyak"), days[0].times.map { it.label })
    }

    @Test fun next_afternoon_isAsar() {
        val n = PrayerLogic.next(PrayerLogic.parse(json), LocalDateTime.of(2026, 12, 6, 13, 30))!!
        assertEquals("Asar", n.prayer.label)
        assertEquals("2 jam 52 min", PrayerLogic.countdown(LocalDateTime.of(2026, 12, 6, 13, 30), n.at))
    }

    @Test fun next_skipsSyuruk() {
        val n = PrayerLogic.next(PrayerLogic.parse(json), LocalDateTime.of(2026, 12, 6, 6, 0))!!
        assertEquals("Zohor", n.prayer.label)
    }

    @Test fun next_afterIsyak_isSubuhTomorrow() {
        val n = PrayerLogic.next(PrayerLogic.parse(json), LocalDateTime.of(2026, 12, 6, 21, 0))!!
        assertEquals("Subuh", n.prayer.label)
        assertEquals(LocalDate.of(2026, 12, 7), n.at.toLocalDate())
    }

    @Test fun next_noData_isNull() {
        assertNull(PrayerLogic.next(emptyList(), LocalDateTime.of(2026, 12, 6, 13, 0)))
    }

    @Test fun malayDates() {
        assertEquals("Ahad, 6 Disember 2026", PrayerLogic.malayDate(LocalDate.of(2026, 12, 6)))
        assertEquals("26 Jamadilakhir 1448H", PrayerLogic.hijriText("1448-06-26"))
        assertEquals("", PrayerLogic.hijriText("x"))
    }

    @Test fun zones_valid() {
        assertEquals("KDH01", Zones.DEFAULT)
        assertEquals("Kedah", Zones.find(Zones.DEFAULT)!!.state)
        assertEquals(60, Zones.ALL.size)
        assertEquals(60, Zones.ALL.map { it.code }.toSet().size)
    }

    @Test fun backup_waktusolatApp_converted() {
        val backup = """{"zone":"KDH01","year":2026,"month":"DEC","month_number":12,"prayers":[
            {"day":1,"hijri":"1448-06-21","imsak":1796075460,"fajr":1796076060,"syuruk":1796080320,"dhuha":1796081940,
             "dhuhr":1796101800,"asr":1796113860,"maghrib":1796122980,"isha":1796127420}]}"""
        val days = PrayerLogic.parse(PrayerLogic.fromWaktuSolatApp(backup))
        assertEquals(1, days.size)
        assertEquals(LocalDate.of(2026, 12, 1), days[0].date)
        assertEquals(listOf("06:01", "07:12", "13:10", "16:31", "19:03", "20:17"),
            days[0].times.map { it.time.toString() })
    }
}
