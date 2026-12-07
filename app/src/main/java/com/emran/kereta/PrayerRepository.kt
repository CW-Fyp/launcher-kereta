package com.emran.kereta

import android.content.Context
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * Ambil waktu solat sebulan dari e-Solat JAKIM dan simpan cache (ikut zon),
 * supaya waktu tetap keluar walaupun TV tiada internet.
 */
class PrayerRepository(context: Context) {

    companion object {
        private const val URL_MONTH =
            "https://www.e-solat.gov.my/index.php?r=esolatApi/TakwimSolat&period=month&zone="
        // Sandaran jika e-Solat tak dapat dicapai (data JAKIM yang sama)
        private const val URL_BACKUP = "https://api.waktusolat.app/v2/solat/"
        private const val PREF = "prayer_cache"
    }

    private val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** Zon yang dipilih (lalai: KDH01 Jitra). */
    var zone: String
        get() = prefs.getString("zone", null)?.takeIf { Zones.find(it) != null } ?: Zones.DEFAULT
        set(value) { prefs.edit().putString("zone", value).apply() }

    /** Data dari cache untuk zon semasa (boleh kosong). */
    fun cached(): List<PrayerDay> {
        val json = prefs.getString("json_$zone", null) ?: return emptyList()
        return try { PrayerLogic.parse(json) } catch (e: Exception) { emptyList() }
    }

    /** Perlu muat turun? Tiada data untuk hari ini, atau cache lebih 12 jam. */
    fun needsRefresh(days: List<PrayerDay>, today: LocalDate): Boolean {
        if (PrayerLogic.dayFor(days, today) == null) return true
        val age = System.currentTimeMillis() - prefs.getLong("time_$zone", 0L)
        return age > 12 * 60 * 60 * 1000L
    }

    /** Muat turun (panggil dari background thread). Cuba JAKIM dahulu, kemudian sandaran. */
    fun fetch(): Boolean {
        val z = zone
        val body = get(URL_MONTH + z)?.takeIf { valid(it) }
            ?: get(URL_BACKUP + z)?.let { try { PrayerLogic.fromWaktuSolatApp(it) } catch (e: Exception) { null } }
                ?.takeIf { valid(it) }
            ?: return false
        Log.i("Kereta", "Waktu solat $z dikemas kini")
        prefs.edit()
            .putString("json_$z", body)
            .putLong("time_$z", System.currentTimeMillis())
            .apply()
        return true
    }

    private fun valid(json: String) = try { PrayerLogic.parse(json).isNotEmpty() } catch (e: Exception) { false }

    private fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "LauncherKereta/1.0 (Android)")
            }
            if (conn.responseCode != 200) { Log.w("Kereta", "HTTP ${conn.responseCode}: $url"); null }
            else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w("Kereta", "GET gagal: $url", e)
            null
        } finally {
            conn?.disconnect()
        }
    }
}
