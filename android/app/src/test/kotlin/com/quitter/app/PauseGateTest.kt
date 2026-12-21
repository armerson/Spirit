package com.quitter.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseGateTest {
    private val gate = PauseGate(graceMillis = 60_000)
    private val paused = setOf("x", "insta")

    @Test
    fun pausesOnlyChosenApps() {
        assertTrue(gate.onAppShown("x", paused, 0))
        assertFalse(gate.onAppShown("maps", paused, 1))
    }

    @Test
    fun pausesAgainAfterTurningBack() {
        assertTrue(gate.onAppShown("x", paused, 0))
        assertFalse(gate.onAppShown("home", paused, 1_000))
        assertTrue(gate.onAppShown("x", paused, 2_000))
    }

    @Test
    fun continuingLastsWhileTheAppStaysOpen() {
        gate.grantPass("x")
        assertFalse(gate.onAppShown("x", paused, 1_000))
        assertFalse(gate.onAppShown("x", paused, 3_600_000))
    }

    @Test
    fun shortTripAwayKeepsThePass() {
        gate.grantPass("x")
        gate.onAppShown("home", paused, 10_000)
        assertFalse(gate.onAppShown("x", paused, 70_000))
        assertFalse(gate.onAppShown("x", paused, 500_000))
    }

    @Test
    fun longTripAwayEndsThePass() {
        gate.grantPass("x")
        gate.onAppShown("home", paused, 10_000)
        gate.onAppShown("maps", paused, 60_000)
        assertTrue(gate.onAppShown("x", paused, 70_001))
    }

    @Test
    fun passForOneAppDoesNotCoverAnother() {
        gate.grantPass("x")
        assertTrue(gate.onAppShown("insta", paused, 1_000))
    }

    @Test
    fun unlockingBackIntoTheAppPausesAfterALongBreak() {
        gate.grantPass("x")
        gate.onScreenOff(10_000)
        assertEquals("x", gate.onUnlocked(3_600_000))
        assertTrue(gate.onAppShown("x", paused, 3_600_001))
    }

    @Test
    fun quickUnlockKeepsThePass() {
        gate.grantPass("x")
        gate.onScreenOff(10_000)
        assertNull(gate.onUnlocked(15_000))
        assertFalse(gate.onAppShown("x", paused, 900_000))
    }

    @Test
    fun unlockingIntoAnotherAppDoesNotPause() {
        gate.grantPass("x")
        gate.onAppShown("home", paused, 5_000)
        gate.onScreenOff(10_000)
        assertNull(gate.onUnlocked(3_600_000))
    }
}
