package com.quitter.app

/**
 * Decides when opening an app should show the pause screen.
 *
 * Choosing to continue grants that app a pass. The pass survives short trips
 * away, such as a share sheet or a quick reply, and ends once the user has been
 * gone for longer than [graceMillis].
 */
internal class PauseGate(private val graceMillis: Long = 60_000) {
    private var passFor: String? = null
    private var leftAt: Long? = null
    private var foreground: String? = null

    /** Records that [app] came to the front, and returns whether to pause it. */
    fun onAppShown(app: String, pausedApps: Set<String>, now: Long): Boolean {
        foreground = app
        if (app == passFor) {
            if (withinGrace(now)) {
                leftAt = null
                return false
            }
            passFor = null
            leftAt = null
        } else {
            markLeft(now)
        }
        return app in pausedApps
    }

    fun grantPass(app: String) {
        passFor = app
        leftAt = null
        foreground = app
    }

    fun onScreenOff(now: Long) = markLeft(now)

    /**
     * Returns the app to pause when the phone is unlocked straight back into it
     * after the pass has run out, or null.
     */
    fun onUnlocked(now: Long): String? {
        val app = passFor ?: return null
        if (app != foreground) return null
        val expired = !withinGrace(now)
        leftAt = null
        if (!expired) return null
        passFor = null
        return app
    }

    private fun markLeft(now: Long) {
        if (passFor != null && leftAt == null) leftAt = now
    }

    private fun withinGrace(now: Long): Boolean {
        val left = leftAt ?: return true
        return now - left <= graceMillis
    }
}
