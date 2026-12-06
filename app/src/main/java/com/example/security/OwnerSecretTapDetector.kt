package com.example.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Secret Owner Box entry detector strictly for the Homepage top main YOU DVD logo
 * (supports both mobile touch and computer mouse click).
 *
 * Rules:
 * 1. The user must tap/click the Homepage main logo 11 times within [totalWindowMs] (15,000 ms).
 * 2. After the 11th touch/click, there must be NO additional touch/click for [quietPeriodAfterFinalTapMs] (3,000 ms).
 * 3. Only after those 3 quiet seconds pass without another touch/click does the Owner Box password gate open.
 * 4. An extra touch/click during the 3-second quiet wait cancels the pending open and resets the sequence.
 */
class OwnerSecretTapDetector(
    private val clockMs: () -> Long = { SystemClock.uptimeMillis() },
    val totalWindowMs: Long = DEFAULT_TOTAL_WINDOW_MS,
    val quietPeriodAfterFinalTapMs: Long = DEFAULT_QUIET_PERIOD_MS,
    private val onTriggered: () -> Unit = {}
) {
    companion object {
        const val REQUIRED_TOTAL_TAPS = 11
        const val DEFAULT_TOTAL_WINDOW_MS = 15_000L
        const val DEFAULT_QUIET_PERIOD_MS = 3_000L
    }

    private var sequenceStartMs: Long = 0L
    private var lastTapMs: Long = 0L
    private var tapCount: Int = 0
    private var tokenCounter: Long = 0L
    private var awaitingQuietPeriod: Boolean = false

    private val _quietWaitToken = MutableStateFlow(0L)
    val quietWaitToken: StateFlow<Long> = _quietWaitToken.asStateFlow()

    /**
     * Registers a touch/click on the Homepage main logo.
     * Returns true ONLY if the 11th tap within 15s armed the 3-second quiet wait.
     */
    @Synchronized
    fun registerTap(): Boolean {
        val now = clockMs()

        // Any extra touch/click during the 3-second wait after the 11th tap cancels the trigger.
        if (awaitingQuietPeriod) {
            val elapsedSinceEleventh = now - lastTapMs
            if (elapsedSinceEleventh < quietPeriodAfterFinalTapMs) {
                reset()
                return false
            }
            reset()
        }

        // First tap or 15-second window exceeded -> start fresh at tap #1.
        if (tapCount == 0 || (now - sequenceStartMs) > totalWindowMs) {
            sequenceStartMs = now
            lastTapMs = now
            tapCount = 1
            awaitingQuietPeriod = false
            _quietWaitToken.value = 0L
            return false
        }

        tapCount += 1
        lastTapMs = now
        if (tapCount == REQUIRED_TOTAL_TAPS) {
            awaitingQuietPeriod = true
            tokenCounter += 1L
            _quietWaitToken.value = tokenCounter
            return true
        }
        return false
    }

    /**
     * Triggered once [quietPeriodAfterFinalTapMs] (3,000 ms) passes after the 11th tap with no extra touches.
     */
    @Synchronized
    fun confirmQuietPeriodCompleted(token: Long): Boolean {
        if (!awaitingQuietPeriod || token <= 0L || _quietWaitToken.value != token) {
            return false
        }
        reset()
        onTriggered()
        return true
    }

    /**
     * Clock-based evaluation helper for synchronous unit tests.
     */
    @Synchronized
    fun evaluateElapsedTime(): Boolean {
        if (!awaitingQuietPeriod) return false
        val now = clockMs()
        if ((now - lastTapMs) >= quietPeriodAfterFinalTapMs) {
            reset()
            onTriggered()
            return true
        }
        return false
    }

    @Synchronized
    fun reset() {
        sequenceStartMs = 0L
        lastTapMs = 0L
        tapCount = 0
        awaitingQuietPeriod = false
        _quietWaitToken.value = 0L
    }

    @Synchronized
    fun currentTapCount(): Int = tapCount

    @Synchronized
    fun isAwaitingQuietPeriod(): Boolean = awaitingQuietPeriod
}
