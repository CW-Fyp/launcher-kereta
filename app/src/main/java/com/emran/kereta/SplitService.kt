package com.emran.kereta

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Accessibility service yang hanya "tekan" butang split view sistem (Samsung).
 * Tidak membaca kandungan skrin (canRetrieveWindowContent = false).
 */
class SplitService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: SplitService? = null
            private set
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    /** Masuk split view: app di depan ke satu sisi, sisi lain papar recent apps. */
    @Suppress("DEPRECATION")
    fun toggleSplit(): Boolean = performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
}
