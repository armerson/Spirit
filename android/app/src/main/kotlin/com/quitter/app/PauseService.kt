package com.quitter.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONException

/**
 * Shows [PauseActivity] when the user opens an app they chose to pause before.
 *
 * It only learns which app is in front. `res/xml/pause_service.xml` leaves
 * `canRetrieveWindowContent` off, so Android never lets it read the screen.
 */
class PauseService : AccessibilityService() {
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = SystemClock.elapsedRealtime()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> gate.onScreenOff(now)
                Intent.ACTION_USER_PRESENT -> {
                    val app = gate.onUnlocked(now) ?: return
                    if (app in pausedApps()) showPause(app)
                }
            }
        }
    }
    private var receiverRegistered = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(screenReceiver)
        receiverRegistered = false
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val app = event.packageName?.toString() ?: return
        val window = event.className?.toString() ?: return
        if (window == PauseActivity::class.java.name) return
        if (!isActivity(app, window)) return

        if (gate.onAppShown(app, pausedApps(), SystemClock.elapsedRealtime())) {
            showPause(app)
        }
    }

    override fun onInterrupt() = Unit

    /** Keyboards, dialogs and the notification shade also open windows. */
    private fun isActivity(app: String, window: String): Boolean = try {
        packageManager.getActivityInfo(ComponentName(app, window), 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun pausedApps(): Set<String> {
        val stored = getSharedPreferences("FlutterSharedPreferences", MODE_PRIVATE)
            .getString("flutter.pause_apps", null) ?: return emptySet()
        return try {
            val apps = JSONArray(stored)
            (0 until apps.length()).map(apps::getString).toSet() - packageName
        } catch (_: JSONException) {
            emptySet()
        }
    }

    private fun showPause(app: String) = startActivity(PauseActivity.intent(this, app))

    companion object {
        internal val gate = PauseGate()
    }
}
