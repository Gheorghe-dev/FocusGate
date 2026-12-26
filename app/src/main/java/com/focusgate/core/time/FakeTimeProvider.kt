package com.focusgate.core.time

/** A time provider whose value is controlled by the test. */
class FakeTimeProvider(private var current: Long = 0L) : TimeProvider {
    override fun now(): Long = current

    fun set(value: Long) {
        current = value
    }

    fun advance(millis: Long) {
        current += millis
    }
}
