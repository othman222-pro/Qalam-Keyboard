package com.qalam.keyboard.common

/**
 * Controllable clock interface to support deterministic testing of
 * time-based policies such as the 48-hour clipboard retention rule.
 */
interface Clock {
    fun currentTimeMillis(): Long
}

object SystemClock : Clock {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}

class FakeClock(private var nowMillis: Long) : Clock {
    override fun currentTimeMillis(): Long = nowMillis

    fun advanceByMillis(deltaMillis: Long) {
        nowMillis += deltaMillis
    }

    fun advanceByHours(hours: Long) {
        nowMillis += hours * 60L * 60L * 1000L
    }

    fun setTimeMillis(millis: Long) {
        nowMillis = millis
    }
}
