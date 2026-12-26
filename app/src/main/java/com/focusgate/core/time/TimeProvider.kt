package com.focusgate.core.time

import javax.inject.Inject
import javax.inject.Singleton

/** Abstracts the system clock so that time dependent logic can be unit tested. */
interface TimeProvider {
    fun now(): Long
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun now(): Long = System.currentTimeMillis()
}
