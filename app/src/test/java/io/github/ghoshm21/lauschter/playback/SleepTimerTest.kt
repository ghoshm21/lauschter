package io.github.ghoshm21.lauschter.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    private var now = 1_000_000L
    private val timer = SleepTimer { now }

    @Test
    fun pausesWhenTheTimeIsUp() {
        timer.set(10)
        assertEquals(600_000L, timer.remainingMs())
        now += 600_000L
        assertTrue(timer.onAlarm())
        assertFalse(timer.isSet)
    }

    @Test
    fun anEarlyAlarmAsksToBeScheduledAgain() {
        timer.set(10)
        now += 300_000L // e.g. the handler's clock ran differently
        assertFalse(timer.onAlarm())
        assertTrue(timer.isSet)
        assertEquals(300_000L, timer.remainingMs())
    }

    @Test
    fun resumingAfterTheTimerRanOutWhilePausedCancelsIt() {
        timer.set(10)
        now += 700_000L
        timer.onPlaybackStarted()
        assertFalse(timer.isSet)
    }

    @Test
    fun resumingInTheLastSecondCancelsInsteadOfPausingRightAway() {
        timer.set(10)
        now += 600_000L - 500L // half a second left
        timer.onPlaybackStarted()
        assertFalse(timer.isSet)
        assertFalse(timer.onAlarm())
    }

    @Test
    fun resumingWithTimeLeftKeepsTheTimer() {
        timer.set(10)
        now += 60_000L
        timer.onPlaybackStarted()
        assertTrue(timer.isSet)
        assertEquals(540_000L, timer.remainingMs())
    }

    @Test
    fun zeroCancels() {
        timer.set(10)
        timer.set(0)
        assertFalse(timer.isSet)
        assertEquals(0L, timer.remainingMs())
    }
}
