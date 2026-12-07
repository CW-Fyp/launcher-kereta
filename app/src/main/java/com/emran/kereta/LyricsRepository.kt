package com.emran.kereta

import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Cari lirik dari LRCLIB (percuma, tiada kunci API). Cache dalam memori. */
class LyricsRepository {

    private val cache = HashMap<String, Lyrics?>()

    /** Panggil dari background thread. null = tiada lirik. */
    fun find(title: String, artist: String, durationSec: Long): Lyrics? {
        val key = "$artist|$title"
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        val t = enc(title)
        val a = enc(artist)
        var result: Lyrics? = null
        if (artist.isNotBlank()) {
            val d = if (durationSec > 0) "&duration=$durationSec" else ""
            result = get("https://lrclib.net/api/get?track_name=$t&artist_name=$a$d")
                ?.let { runCatching { LyricsLogic.fromLrclib(it) }.getOrNull() }
        }
        if (result == null) {
            val q = if (artist.isNotBlank()) "track_name=$t&artist_name=$a" else "q=$t"
            result = get("https://lrclib.net/api/search?$q")
                ?.let { runCatching { LyricsLogic.fromLrclib(it) }.getOrNull() }
        }
        synchronized(cache) { cache[key] = result }
        return result
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", "LauncherKereta/1.0 (https://github.com/CW-Fyp/launcher-kereta)")
            }
            if (conn.responseCode != 200) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w("Kereta", "Lirik gagal: $url", e)
            null
        } finally {
            conn?.disconnect()
        }
    }
}
