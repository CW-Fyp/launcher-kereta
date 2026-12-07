package com.emran.kereta

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Outline
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.DragEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : Activity() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val clockFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val Int.dp get() = this * resources.displayMetrics.density

    // ---- data ----
    private lateinit var prayers: PrayerRepository
    private lateinit var slots: SlotStore
    private lateinit var music: MusicController
    private val lyricsRepo = LyricsRepository()
    private var apps: List<AppEntry> = emptyList()
    private var days: List<PrayerDay> = emptyList()
    private var shownDate: LocalDate? = null
    private var fetching = false
    private var lastTry = 0L

    // ---- muzik ----
    private var now: NowPlaying? = null
    private var songKey = ""
    private var lyrics: Lyrics? = null
    private var lyricsState = ""          // mesej bila tiada lirik
    private var shownLyricIdx = Int.MIN_VALUE

    // ---- views ----
    private lateinit var tiles: List<View>
    private lateinit var allTile: View
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var zoneChip: TextView
    private lateinit var prayerRow: LinearLayout
    private lateinit var prayerMsg: TextView
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var art: ImageView
    private lateinit var artPlaceholder: ImageView
    private lateinit var lyricPrev: TextView
    private lateinit var lyricCur: TextView
    private lateinit var lyricNext: TextView
    private lateinit var grantMedia: TextView
    private lateinit var progress: ProgressBar
    private lateinit var pos: TextView
    private lateinit var dur: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var dropZones: View
    private lateinit var zoneLeft: View
    private lateinit var zoneRight: View
    private lateinit var picker: View
    private lateinit var pickerKicker: TextView
    private lateinit var pickerTitle: TextView
    private lateinit var pickerFooter: View
    private lateinit var pickerAdapter: PickerAdapter

    // ---- seret ----
    private var downX = 0f
    private var downY = 0f
    private var dragMoved = false
    private var dragSlot = -1
    private var dropHandled = false
    private var lastAccessCheck = 0L

    // ---- panel tukar app: -1 = mod "Semua app" (tekan = buka) ----
    private var pickerSlot = -1

    private val tick = object : Runnable {
        override fun run() {
            refreshClockAndPrayers()
            refreshMusicProgress()
            if (!music.hasAccess && System.currentTimeMillis() - lastAccessCheck > 5_000L) {
                lastAccessCheck = System.currentTimeMillis()
                music.stop(); music.start()
            }
            main.postDelayed(this, 500L)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = loadApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prayers = PrayerRepository(this)
        slots = SlotStore(this)
        music = MusicController(this) { onNowPlaying(it) }

        bindViews()
        setupMusicButtons()
        setupTiles()
        setupDropZones()
        setupPicker()

        zoneChip.setOnClickListener { pickZone() }
        updateZoneChip()

        registerReceiver(pkgReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })

        days = prayers.cached()
    }

    override fun onStart() {
        super.onStart()
        music.start()
        grantMedia.visibility = if (music.hasAccess) View.GONE else View.VISIBLE
    }

    override fun onStop() {
        super.onStop()
        music.stop()
    }

    override fun onResume() {
        super.onResume()
        loadApps()
        main.removeCallbacks(tick)
        main.post(tick)
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(tick)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(pkgReceiver) } catch (_: Exception) {}
        io.shutdownNow()
    }

    // Ini launcher: Back hanya tutup panel
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (picker.visibility == View.VISIBLE) closePicker()
    }

    private fun bindViews() {
        tiles = listOf(R.id.slot0, R.id.slot1, R.id.slot2, R.id.slot3, R.id.slot4).map { findViewById(it) }
        allTile = findViewById(R.id.all_apps)
        clock = findViewById(R.id.clock)
        date = findViewById(R.id.date)
        zoneChip = findViewById(R.id.zone)
        prayerRow = findViewById(R.id.prayer_row)
        prayerMsg = findViewById(R.id.prayer_msg)
        title = findViewById(R.id.title)
        artist = findViewById(R.id.artist)
        art = findViewById(R.id.art)
        artPlaceholder = findViewById(R.id.art_placeholder)
        lyricPrev = findViewById(R.id.lyric_prev)
        lyricCur = findViewById(R.id.lyric_cur)
        lyricNext = findViewById(R.id.lyric_next)
        grantMedia = findViewById(R.id.grant_media)
        progress = findViewById(R.id.progress)
        pos = findViewById(R.id.pos)
        dur = findViewById(R.id.dur)
        btnPlay = findViewById(R.id.btn_play)
        dropZones = findViewById(R.id.drop_zones)
        zoneLeft = findViewById(R.id.zone_left)
        zoneRight = findViewById(R.id.zone_right)
        picker = findViewById(R.id.picker)
        pickerKicker = findViewById(R.id.picker_kicker)
        pickerTitle = findViewById(R.id.picker_title)
        pickerFooter = findViewById(R.id.picker_footer)

        // Cover album bucu bulat
        val artBox = findViewById<View>(R.id.art_box)
        artBox.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, 28.dp)
        }
        artBox.clipToOutline = true
    }

    // ======================= MUZIK =======================

    private fun setupMusicButtons() {
        findViewById<View>(R.id.btn_prev).setOnClickListener { bounce(it); music.prev() }
        findViewById<View>(R.id.btn_next).setOnClickListener { bounce(it); music.next() }
        btnPlay.setOnClickListener { bounce(it); music.playPause() }
        grantMedia.setOnClickListener {
            openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        // Tekan kotak muzik (bukan butang) = buka app muzik
        findViewById<View>(R.id.lyrics_box).setOnClickListener {
            val pkg = now?.packageName ?: return@setOnClickListener
            packageManager.getLaunchIntentForPackage(pkg)?.let { safeStart(it) }
        }
    }

    private fun onNowPlaying(np: NowPlaying?) {
        now = np
        grantMedia.visibility = if (music.hasAccess) View.GONE else View.VISIBLE
        if (np == null || np.title.isBlank()) {
            title.text = if (music.hasAccess) "Tiada lagu dimainkan" else "Perlukan akses notifikasi"
            artist.text = if (music.hasAccess) "Buka YT Music untuk mula" else "Untuk baca lagu dari YT Music"
            art.visibility = View.GONE
            artPlaceholder.visibility = View.VISIBLE
            btnPlay.setImageResource(R.drawable.ic_play)
            songKey = ""
            lyrics = null
            lyricsState = if (music.hasAccess) "Lirik akan keluar di sini" else "Tekan butang di bawah untuk benarkan"
            shownLyricIdx = Int.MIN_VALUE
            renderLyrics(0L, force = true)
            return
        }
        title.text = np.title
        artist.text = np.artist
        if (np.art != null) {
            art.setImageBitmap(np.art)
            art.visibility = View.VISIBLE
            artPlaceholder.visibility = View.GONE
        } else {
            art.visibility = View.GONE
            artPlaceholder.visibility = View.VISIBLE
        }
        btnPlay.setImageResource(if (np.playing) R.drawable.ic_pause else R.drawable.ic_play)
        dur.text = LyricsLogic.mmss(np.durationMs)

        val key = "${np.artist}|${np.title}"
        if (key != songKey) {
            songKey = key
            lyrics = null
            lyricsState = "Mencari lirik…"
            shownLyricIdx = Int.MIN_VALUE
            renderLyrics(0L, force = true)
            val t = np.title; val a = np.artist; val d = np.durationMs / 1000
            io.execute {
                val found = lyricsRepo.find(t, a, d)
                main.post {
                    if (songKey != key) return@post
                    lyrics = found
                    lyricsState = if (found == null) "Lirik tidak dijumpai" else ""
                    shownLyricIdx = Int.MIN_VALUE
                    renderLyrics(music.positionMs(), force = true)
                }
            }
        }
    }

    private fun refreshMusicProgress() {
        val np = now ?: run { progress.progress = 0; pos.text = "0:00"; dur.text = "0:00"; return }
        val p = music.positionMs()
        pos.text = LyricsLogic.mmss(p)
        progress.progress = if (np.durationMs > 0) ((p * 1000) / np.durationMs).toInt().coerceIn(0, 1000) else 0
        renderLyrics(p, force = false)
    }

    private fun renderLyrics(posMs: Long, force: Boolean) {
        val l = lyrics
        if (l == null || l.isEmpty) {
            if (force) { lyricPrev.text = ""; lyricCur.text = lyricsState; lyricNext.text = "" }
            return
        }
        if (l.synced.isNotEmpty()) {
            val idx = LyricsLogic.indexAt(l.synced, posMs)
            if (!force && idx == shownLyricIdx) return
            shownLyricIdx = idx
            fun line(i: Int) = l.synced.getOrNull(i)?.text?.ifBlank { "♪" } ?: ""
            lyricPrev.text = line(idx - 1)
            lyricCur.text = if (idx < 0) "♪" else line(idx)
            lyricNext.text = line(idx + 1)
        } else if (force) {
            // Lirik tanpa masa: tunjuk 3 baris pertama
            lyricPrev.text = ""
            lyricCur.text = l.plain.getOrElse(0) { "" }
            lyricNext.text = l.plain.drop(1).take(2).joinToString("\n")
        }
    }

    // ======================= KOTAK APP =======================

    private fun loadApps() {
        io.execute {
            val list = try { AppRepository.load(this) } catch (e: Exception) { emptyList() }
            main.post {
                apps = list
                renderTiles()
                if (picker.visibility == View.VISIBLE) pickerAdapter.submit(apps)
            }
        }
    }

    private fun setupTiles() {
        tiles.forEachIndexed { i, tile ->
            tile.setOnTouchListener(touchBounce)
            tile.setOnClickListener {
                val app = slots.resolve(i, apps)
                if (app == null) openPicker(i) else safeStart(app.launch)
            }
            tile.setOnLongClickListener { startTileDrag(it, i); true }
        }
        // "Semua App"
        allTile.backgroundTintList = ColorStateList.valueOf(getColor(R.color.card2))
        allTile.findViewById<View>(R.id.t_box).backgroundTintList = ColorStateList.valueOf(getColor(R.color.btn))
        allTile.findViewById<ImageView>(R.id.t_icon).apply {
            setImageResource(R.drawable.ic_grid)
            setPadding(6.dp.toInt(), 6.dp.toInt(), 6.dp.toInt(), 6.dp.toInt())
        }
        allTile.findViewById<TextView>(R.id.t_label).apply {
            text = "Semua App"
            setTextColor(getColor(R.color.text))
        }
        allTile.contentDescription = "Semua app"
        allTile.setOnTouchListener(touchBounce)
        allTile.setOnClickListener { openPicker(-1) }
    }

    private fun renderTiles() {
        tiles.forEachIndexed { i, tile ->
            val def = Slots.DEFAULTS[i]
            val app = slots.resolve(i, apps)
            tile.backgroundTintList = ColorStateList.valueOf(def.color)
            val icon = tile.findViewById<ImageView>(R.id.t_icon)
            val label = tile.findViewById<TextView>(R.id.t_label)
            if (app != null) {
                icon.setImageDrawable(app.icon)
                icon.setPadding(0, 0, 0, 0)
                label.text = app.label
                tile.contentDescription = "Buka ${app.label}. Tekan lama untuk tukar atau split view"
            } else {
                icon.setImageResource(R.drawable.ic_plus)
                icon.setPadding(8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt(), 8.dp.toInt())
                label.text = "Pilih app"
                tile.contentDescription = "Kotak kosong. Tekan untuk pilih app"
            }
        }
    }

    /** Kesan "melantun" bila ditekan. Tidak makan sentuhan (klik & tekan lama tetap jalan). */
    private val touchBounce = View.OnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).setInterpolator(null).start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(3f)).start()
        }
        false
    }

    private fun bounce(v: View) {
        v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(3f)).start()
        }.start()
    }

    // ======================= HOLD + SERET → SPLIT VIEW =======================

    private fun startTileDrag(tile: View, slot: Int) {
        dragMoved = false
        dragSlot = slot
        dropHandled = false
        // Kawasan KIRI/KANAN sentiasa ada (lutsinar, tidak makan sentuhan);
        // hanya muncul bila jari mula bergerak.
        dropZones.animate().cancel()
        dropZones.alpha = 0f
        zoneLeft.isActivated = false
        zoneRight.isActivated = false
        tile.animate().scaleX(1f).scaleY(1f).setDuration(0).start()
        val ok = tile.startDragAndDrop(
            ClipData.newPlainText("slot", slot.toString()),
            View.DragShadowBuilder(tile),
            slot,
            0
        )
        if (!ok) openPicker(slot)
    }

    private fun setupDropZones() {
        val listener = View.OnDragListener { z, e ->
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED -> e.localState is Int
                DragEvent.ACTION_DRAG_ENTERED -> { if (dragMoved) z.isActivated = true; true }
                DragEvent.ACTION_DRAG_EXITED -> { z.isActivated = false; true }
                DragEvent.ACTION_DRAG_LOCATION -> {
                    if (!dragMoved) {
                        val (x, y) = screenXY(z, e)
                        if (hypot(x - downX, y - downY) > 48.dp) {
                            dragMoved = true
                            z.isActivated = true
                            dropZones.animate().alpha(1f).setDuration(150).start()
                        }
                    }
                    true
                }
                DragEvent.ACTION_DROP -> {
                    val slot = e.localState as Int
                    val (x, y) = screenXY(z, e)
                    val moved = dragMoved || hypot(x - downX, y - downY) > 48.dp
                    dropHandled = true
                    // Hold & lepas di tempat sama = Tukar app. Hold & seret = split view.
                    main.post { if (moved) launchSplit(slot, toRight = z === zoneRight) else openPicker(slot) }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    z.isActivated = false
                    dropZones.animate().alpha(0f).setDuration(120).start()
                    // Hold & lepas tanpa sampai ke kawasan drop = Tukar app (sekali sahaja)
                    if (!dropHandled && !dragMoved && dragSlot >= 0) {
                        dropHandled = true
                        val s = dragSlot
                        main.post { openPicker(s) }
                    }
                    true
                }
                else -> true
            }
        }
        zoneLeft.setOnDragListener(listener)
        zoneRight.setOnDragListener(listener)
    }

    private fun screenXY(v: View, e: DragEvent): Pair<Float, Float> {
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        return Pair(loc[0] + e.x, loc[1] + e.y)
    }

    /**
     * Buka app, kemudian minta sistem masuk split view Samsung.
     * Sisi yang satu lagi akan papar recent apps untuk dipilih.
     */
    private fun launchSplit(slot: Int, toRight: Boolean) {
        val app = slots.resolve(slot, apps) ?: return openPicker(slot)
        val svc = SplitService.instance
        if (svc == null) {
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Hidupkan split view")
                .setMessage(
                    "Untuk buka split view terus, hidupkan \"Launcher Kereta – Split view\" dalam " +
                        "Settings › Accessibility › Installed apps.\n\nApp akan dibuka biasa dahulu."
                )
                .setPositiveButton("Buka Settings") { _, _ -> openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
                .setNegativeButton("Buka app saja") { _, _ -> safeStart(app.launch) }
                .show()
            return
        }
        if (!safeStart(app.launch)) return
        main.postDelayed({
            val ok = SplitService.instance?.toggleSplit() == true
            if (!ok) toast("Split view tak dapat dibuka. Cuba guna butang split pada app.")
            else if (toRight) toast("Untuk alih ${app.label} ke kanan: tekan garis tengah → ikon tukar.")
        }, 900)
    }

    // ======================= PANEL TUKAR APP / SEMUA APP =======================

    private fun setupPicker() {
        pickerAdapter = PickerAdapter { app ->
            if (pickerSlot < 0) {
                closePicker()
                safeStart(app.launch)
            } else {
                pickerAdapter.selected = app.packageName
            }
        }
        findViewById<RecyclerView>(R.id.picker_grid).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 4)
            adapter = pickerAdapter
            itemAnimator = null
        }
        findViewById<View>(R.id.picker_close).setOnClickListener { closePicker() }
        picker.setOnClickListener { closePicker() }   // tekan luar panel = tutup
        findViewById<View>(R.id.picker_save).setOnClickListener {
            val sel = pickerAdapter.selected
            if (pickerSlot >= 0 && sel != null) {
                slots.save(pickerSlot, sel)
                renderTiles()
            }
            closePicker()
        }
    }

    private fun openPicker(slot: Int) {
        pickerSlot = slot
        if (slot < 0) {
            pickerKicker.text = "SEMUA APP"
            pickerTitle.text = "Pilih app untuk dibuka"
            pickerFooter.visibility = View.GONE
            pickerAdapter.selected = null
        } else {
            pickerKicker.text = "TUKAR APP"
            pickerTitle.text = "Pilih app untuk kotak ${Slots.DEFAULTS[slot].label}"
            pickerFooter.visibility = View.VISIBLE
            pickerAdapter.selected = slots.resolve(slot, apps)?.packageName
        }
        pickerAdapter.submit(apps)
        findViewById<RecyclerView>(R.id.picker_grid).scrollToPosition(0)
        picker.alpha = 0f
        picker.visibility = View.VISIBLE
        picker.animate().alpha(1f).setDuration(150).start()
    }

    private fun closePicker() {
        picker.animate().alpha(0f).setDuration(120).withEndAction { picker.visibility = View.GONE }.start()
    }

    // ======================= JAM & WAKTU SOLAT =======================

    private fun refreshClockAndPrayers() {
        val nowT = LocalDateTime.now()
        val today = nowT.toLocalDate()
        clock.text = nowT.format(clockFmt)

        // Muat turun bila perlu. Gagal: cuba semula 30 saat (tiada data) atau 5 minit (ada cache).
        val sinceTry = System.currentTimeMillis() - lastTry
        val wait = if (days.isEmpty()) 30_000L else 5 * 60_000L
        if (!fetching && sinceTry > wait && prayers.needsRefresh(days, today)) {
            fetching = true
            lastTry = System.currentTimeMillis()
            io.execute {
                val ok = prayers.fetch()
                main.post {
                    fetching = false
                    if (ok) { days = prayers.cached(); shownDate = null }
                }
            }
        }

        val day = PrayerLogic.dayFor(days, today)
        if (shownDate != today) {
            shownDate = today
            date.text = PrayerLogic.malayDateShort(today)
            buildPrayerRow(day)
        }
        prayerMsg.visibility = if (day == null) View.VISIBLE else View.GONE
        highlight(PrayerLogic.currentKey(day, nowT.toLocalTime()))
    }

    private fun buildPrayerRow(day: PrayerDay?) {
        prayerRow.removeAllViews()
        if (day == null) return
        val inf = LayoutInflater.from(this)
        for (p in day.times.filter { it.isSolat }) {
            val v = inf.inflate(R.layout.item_prayer, prayerRow, false)
            v.tag = p.key
            v.findViewById<TextView>(R.id.p_label).text = p.label
            v.findViewById<TextView>(R.id.p_time).text = p.time.format(clockFmt)
            prayerRow.addView(v)
        }
    }

    private fun highlight(key: String?) {
        for (i in 0 until prayerRow.childCount) {
            val v = prayerRow.getChildAt(i)
            v.isActivated = v.tag == key
        }
    }

    private fun pickZone() {
        val all = Zones.ALL
        val labels = all.map { "${it.code} · ${it.state} — ${it.areas}" }.toTypedArray()
        val current = all.indexOfFirst { it.code == prayers.zone }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Pilih lokasi waktu solat")
            .setSingleChoiceItems(labels, current) { dlg, which ->
                prayers.zone = all[which].code
                days = prayers.cached()
                shownDate = null
                lastTry = 0L
                updateZoneChip()
                refreshClockAndPrayers()
                dlg.dismiss()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun updateZoneChip() {
        val z = Zones.find(prayers.zone)
        zoneChip.text = "${z?.state ?: ""} · ${prayers.zone}"
        zoneChip.contentDescription = "Lokasi waktu solat ${z?.areas ?: ""}. Tekan untuk tukar"
    }

    // ======================= UTIL =======================

    private fun safeStart(i: Intent): Boolean = try {
        startActivity(i); true
    } catch (e: ActivityNotFoundException) {
        toast("App tak dapat dibuka"); false
    } catch (e: SecurityException) {
        toast("App tak dapat dibuka"); false
    }

    private fun openSettings(action: String) {
        if (!safeStart(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            safeStart(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
