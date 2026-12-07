package com.emran.kereta

import org.json.JSONArray
import org.json.JSONObject

data class LyricLine(val timeMs: Long, val text: String)

/** Lirik: bersegerak (ikut masa) atau biasa. */
data class Lyrics(val synced: List<LyricLine>, val plain: List<String>) {
    val isEmpty get() = synced.isEmpty() && plain.isEmpty()
}

/** Logik tulen (tiada Android) supaya boleh diuji dengan unit test. */
object LyricsLogic {

    private val TAG = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    /** Hurai format LRC: "[01:23.45] baris". Satu baris boleh ada beberapa tag masa. */
    fun parseLrc(lrc: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (raw in lrc.lines()) {
            val tags = TAG.findAll(raw).toList()
            if (tags.isEmpty()) continue
            val text = raw.substring(tags.last().range.last + 1).trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val f = m.groupValues[3]
                val frac = when (f.length) {
                    0 -> 0L
                    1 -> f.toLong() * 100
                    2 -> f.toLong() * 10
                    else -> f.toLong()
                }
                out.add(LyricLine(min * 60_000 + sec * 1000 + frac, text))
            }
        }
        return out.sortedBy { it.timeMs }
    }

    /** Indeks baris yang sedang dinyanyikan (-1 = belum mula). */
    fun indexAt(lines: List<LyricLine>, posMs: Long): Int {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= posMs) idx = i else break
        }
        return idx
    }

    /** Baca jawapan LRCLIB (/api/get = objek, /api/search = senarai). */
    fun fromLrclib(json: String): Lyrics? {
        val t = json.trim()
        val obj = when {
            t.startsWith("[") -> {
                val arr = JSONArray(t)
                var pick: JSONObject? = null
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (!o.isNull("syncedLyrics")) { pick = o; break }
                    if (pick == null && !o.isNull("plainLyrics")) pick = o
                }
                pick
            }
            t.startsWith("{") -> JSONObject(t)
            else -> null
        } ?: return null
        val synced = if (obj.isNull("syncedLyrics")) emptyList() else parseLrc(obj.optString("syncedLyrics"))
        val plain = if (obj.isNull("plainLyrics")) emptyList()
        else obj.optString("plainLyrics").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val l = Lyrics(synced, plain)
        return if (l.isEmpty) null else l
    }

    /** "3:05" */
    fun mmss(ms: Long): String {
        val s = (ms.coerceAtLeast(0) / 1000)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}
