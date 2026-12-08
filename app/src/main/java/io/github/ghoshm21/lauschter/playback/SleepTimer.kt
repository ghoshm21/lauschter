package io.github.ghoshm21.lauschter.playback

/**
 * Sleep timer rules, free of Android classes so they can be unit-tested with a fake clock.
 * [clock] must keep counting while the device sleeps (the service passes SystemClock.elapsedRealtime).
 */
class SleepTimer(private val clock: () -> Long) {
    /** Clock time at which playback should pause; 0 when the timer is off. */
    var deadline = 0L
        private set

    val isSet: Boolean get() = deadline != 0L

    /** minutes > 0 starts the timer, 0 cancels it. */
    fun set(minutes: Int) {
        deadline = if (minutes > 0) clock() + minutes * 60_000L else 0L
    }

    fun remainingMs(): Long = if (deadline == 0L) 0L else (deadline - clock()).coerceAtLeast(0L)

    /** True when the timer has run out, using the same small grace as everywhere else. */
    private fun hasRunOut(): Boolean = isSet && remainingMs() <= GRACE_MS

    /**
     * The scheduled callback ran. Returns true when playback should pause now (the timer is then off);
     * false when it fired early (timers can drift) and should be scheduled again for [remainingMs].
     */
    fun onAlarm(): Boolean {
        if (!hasRunOut()) return false
        deadline = 0L
        return true
    }

    /**
     * Playback just started. A timer that ran out (or is about to) while paused is cancelled, so it
     * can't stop the playback the listener just started.
     */
    fun onPlaybackStarted() {
        if (hasRunOut()) deadline = 0L
    }

    companion object {
        const val GRACE_MS = 1_000L
    }
}
