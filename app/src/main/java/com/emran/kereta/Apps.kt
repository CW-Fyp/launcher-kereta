package com.emran.kereta

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val launch: Intent,
)

/** Senarai app yang dipasang dan boleh dibuka (ikut abjad). */
object AppRepository {
    fun load(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val self = context.packageName
        val seen = LinkedHashMap<String, AppEntry>()
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(q, 0)) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == self || seen.containsKey(pkg)) continue
            val launch = pm.getLaunchIntentForPackage(pkg) ?: continue
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            seen[pkg] = AppEntry(pkg, ri.loadLabel(pm).toString().trim(), ri.loadIcon(pm), launch)
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }
}

/** Kotak app lalai. Warna ikut lakaran Bento. */
data class SlotDef(
    val label: String,
    val color: Int,
    val packages: List<String>,   // cuba ikut susunan
    val keywords: List<String>,   // sandaran: cari ikut nama app
)

object Slots {
    val DEFAULTS = listOf(
        SlotDef("YT Music", 0xFFFF8A7A.toInt(),
            listOf("app.revanced.android.apps.youtube.music", "com.google.android.apps.youtube.music"),
            listOf("yt music", "youtube music")),
        SlotDef("Google Maps", 0xFF7EE0B0.toInt(),
            listOf("com.google.android.apps.maps"), listOf("maps")),
        SlotDef("Waze", 0xFF7CC4FF.toInt(),
            listOf("com.waze"), listOf("waze")),
        SlotDef("YouTube", 0xFFFFD36E.toInt(),
            listOf("app.revanced.android.youtube", "com.google.android.youtube"), listOf("youtube")),
        SlotDef("XEQ Equalizer", 0xFFB9A6FF.toInt(),
            emptyList(), listOf("xeq", "equalizer")),
    )

    /** Cari app lalai untuk kotak: ikut nama pakej dahulu, kemudian nama app. */
    fun resolveDefault(def: SlotDef, apps: List<AppEntry>): AppEntry? {
        for (p in def.packages) apps.firstOrNull { it.packageName == p }?.let { return it }
        for (k in def.keywords) apps.firstOrNull { it.label.equals(k, ignoreCase = true) }?.let { return it }
        for (k in def.keywords) apps.firstOrNull { it.label.contains(k, ignoreCase = true) }?.let { return it }
        return null
    }
}

/** Simpan pilihan app untuk setiap kotak (kekal walaupun tablet restart). */
class SlotStore(context: Context) {
    private val prefs = context.getSharedPreferences("slots", Context.MODE_PRIVATE)

    fun saved(i: Int): String? = prefs.getString("slot_$i", null)
    fun save(i: Int, pkg: String) = prefs.edit().putString("slot_$i", pkg).apply()

    fun resolve(i: Int, apps: List<AppEntry>): AppEntry? {
        saved(i)?.let { pkg -> apps.firstOrNull { it.packageName == pkg }?.let { return it } }
        return Slots.resolveDefault(Slots.DEFAULTS[i], apps)
    }
}
