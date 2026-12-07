package com.emran.kereta

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Maklumat lagu semasa untuk dipaparkan. */
data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val durationMs: Long,
    val playing: Boolean,
)

/**
 * Baca & kawal lagu yang sedang dimainkan oleh app lain (YT Music ReVanced diutamakan)
 * melalui MediaSession Android. Tiada pemain muzik sendiri.
 */
class MusicController(
    private val context: Context,
    private val onChange: (NowPlaying?) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val msm = context.getSystemService(MediaSessionManager::class.java)
    private val listenerComp = ComponentName(context, MediaListener::class.java)
    private var controller: MediaController? = null

    /** false = pengguna belum benarkan "Notification access". */
    var hasAccess = false
        private set

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        pick(list ?: emptyList())
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = emit()
        override fun onPlaybackStateChanged(state: PlaybackState?) = emit()
        override fun onSessionDestroyed() {
            refresh()
        }
    }

    fun start() {
        val sessions = try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, listenerComp, main)
            msm.getActiveSessions(listenerComp)
        } catch (e: SecurityException) {
            null
        }
        hasAccess = sessions != null
        if (sessions != null) pick(sessions) else onChange(null)
    }

    fun stop() {
        try { msm.removeOnActiveSessionsChangedListener(sessionsListener) } catch (_: Exception) {}
        controller?.unregisterCallback(callback)
        controller = null
    }

    fun refresh() {
        try { pick(msm.getActiveSessions(listenerComp)) } catch (_: SecurityException) {}
    }

    private fun isYtMusic(pkg: String) = pkg.contains("youtube.music")

    private fun pick(list: List<MediaController>) {
        val best = list.firstOrNull { isYtMusic(it.packageName) }
            ?: list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, main)
        }
        emit()
    }

    private fun emit() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) {
            onChange(null)
            return
        }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        onChange(
            NowPlaying(
                packageName = c.packageName,
                title = title,
                artist = artist,
                art = art,
                durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
                playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            )
        )
    }

    /** Kedudukan lagu sekarang (ms), dikira dari masa kemas kini terakhir. */
    fun positionMs(): Long {
        val st = controller?.playbackState ?: return 0L
        var pos = st.position
        if (st.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0) {
            pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        }
        return pos.coerceAtLeast(0L)
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun prev() { controller?.transportControls?.skipToPrevious() }
}
