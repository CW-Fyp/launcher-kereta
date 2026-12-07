package com.emran.kereta

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Satu hari waktu solat dari API e-Solat JAKIM. */
data class PrayerDay(
    val date: LocalDate,
    val hijri: String,           // "1448-06-26"
    val times: List<Prayer>,     // ikut susunan paparan
)

data class Prayer(val key: String, val label: String, val time: LocalTime, val isSolat: Boolean)

data class NextPrayer(val prayer: Prayer, val at: LocalDateTime)

/** Logik tulen (tiada Android) supaya boleh diuji dengan unit test. */
object PrayerLogic {

    private val API_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH)

    // key API -> label paparan, solat wajib?
    private val FIELDS = listOf(
        Triple("fajr", "Subuh", true),
        Triple("syuruk", "Syuruk", false),
        Triple("dhuhr", "Zohor", true),
        Triple("asr", "Asar", true),
        Triple("maghrib", "Maghrib", true),
        Triple("isha", "Isyak", true),
    )

    /** Hurai JSON e-Solat (period=today/week/month). Hari yang rosak diabaikan. */
    fun parse(json: String): List<PrayerDay> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("prayerTime") ?: return emptyList()
        val out = ArrayList<PrayerDay>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            try {
                val date = LocalDate.parse(o.getString("date"), API_DATE)
                val times = FIELDS.map { (key, label, solat) ->
                    Prayer(key, label, LocalTime.parse(o.getString(key)), solat)
                }
                out.add(PrayerDay(date, o.optString("hijri", ""), times))
            } catch (e: Exception) {
                // abaikan baris rosak
            }
        }
        return out.sortedBy { it.date }
    }

    private val MYT: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")
    private val HMS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    /**
     * Sandaran: api.waktusolat.app (data JAKIM yang sama, masa dalam Unix timestamp).
     * Tukar ke format e-Solat supaya cache & [parse] sama.
     */
    fun fromWaktuSolatApp(json: String): String {
        val root = JSONObject(json)
        val year = root.getInt("year")
        val month = root.getInt("month_number")
        val arr = root.getJSONArray("prayers")
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val d = LocalDate.of(year, month, o.getInt("day"))
            val row = JSONObject()
                .put("date", d.format(API_DATE))
                .put("hijri", o.optString("hijri", ""))
            for ((key, _, _) in FIELDS) {
                val t = Instant.ofEpochSecond(o.getLong(key)).atZone(MYT).toLocalTime()
                row.put(key, t.format(HMS))
            }
            out.put(row)
        }
        return JSONObject().put("prayerTime", out).put("status", "OK!").toString()
    }

    fun dayFor(days: List<PrayerDay>, date: LocalDate): PrayerDay? = days.firstOrNull { it.date == date }

    /** Solat wajib seterusnya selepas [now] (boleh jatuh esok). */
    fun next(days: List<PrayerDay>, now: LocalDateTime): NextPrayer? {
        for (offset in 0L..1L) {
            val d = dayFor(days, now.toLocalDate().plusDays(offset)) ?: continue
            for (p in d.times) {
                if (!p.isSolat) continue
                val at = LocalDateTime.of(d.date, p.time)
                if (at.isAfter(now)) return NextPrayer(p, at)
            }
        }
        return null
    }

    /** "1 jam 5 min" / "12 min" / "< 1 min" */
    fun countdown(now: LocalDateTime, at: LocalDateTime): String {
        val mins = java.time.Duration.between(now, at).toMinutes()
        if (mins < 1) return "< 1 min"
        val h = mins / 60
        val m = mins % 60
        return if (h > 0) "$h jam $m min" else "$m min"
    }

    private val HARI = arrayOf("Isnin", "Selasa", "Rabu", "Khamis", "Jumaat", "Sabtu", "Ahad")
    private val BULAN = arrayOf(
        "Januari", "Februari", "Mac", "April", "Mei", "Jun",
        "Julai", "Ogos", "September", "Oktober", "November", "Disember"
    )
    private val BULAN_HIJRI = arrayOf(
        "Muharam", "Safar", "Rabiulawal", "Rabiulakhir", "Jamadilawal", "Jamadilakhir",
        "Rejab", "Syaaban", "Ramadan", "Syawal", "Zulkaedah", "Zulhijah"
    )

    /** "Ahad, 6 Disember 2026" */
    fun malayDate(d: LocalDate): String =
        "${HARI[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${BULAN[d.monthValue - 1]} ${d.year}"

    /** "1448-06-26" -> "26 Jamadilakhir 1448H" */
    fun hijriText(h: String): String {
        val p = h.split("-")
        if (p.size != 3) return ""
        val m = p[1].toIntOrNull() ?: return ""
        if (m !in 1..12) return ""
        return "${p[2].trimStart('0')} ${BULAN_HIJRI[m - 1]} ${p[0]}H"
    }

    private val BULAN_PENDEK = arrayOf("Jan", "Feb", "Mac", "Apr", "Mei", "Jun", "Jul", "Ogos", "Sep", "Okt", "Nov", "Dis")

    /** "Sabtu, 5 Dis" (untuk kotak jam yang kecil) */
    fun malayDateShort(d: LocalDate): String =
        "${HARI[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${BULAN_PENDEK[d.monthValue - 1]}"

    /**
     * Waktu solat yang SEDANG berjalan (solat wajib terakhir yang dah masuk hari ini).
     * Sebelum Subuh = masih waktu Isyak.
     */
    fun currentKey(day: PrayerDay?, now: LocalTime): String? {
        if (day == null) return null
        val passed = day.times.filter { it.isSolat && !it.time.isAfter(now) }
        return passed.lastOrNull()?.key ?: "isha"
    }
}
