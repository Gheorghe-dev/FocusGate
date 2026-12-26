package com.focusgate.core.model

/** Lifecycle of a focus session. */
enum class FocusSessionStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED,
    INTERRUPTED,
}

/**
 * A focus session: a period during which FocusGate protects the user more strictly.
 */
data class FocusSession(
    val id: Long = 0L,
    val startedAt: Long,
    val endedAt: Long? = null,
    val plannedDurationMinutes: Int = 30,
    /** Applications that are blocked entirely during this session. */
    val blockedPackages: Set<String> = emptySet(),
    val status: FocusSessionStatus = FocusSessionStatus.ACTIVE,
    /** Number of times the user tried to leave a blocked surface during the session. */
    val interruptions: Int = 0,
    val note: String = "",
) {
    fun isActive(now: Long): Boolean {
        if (status != FocusSessionStatus.ACTIVE) return false
        val end = endedAt ?: (startedAt + plannedDurationMinutes * 60_000L)
        return now < end
    }

    fun remainingMillis(now: Long): Long {
        if (status != FocusSessionStatus.ACTIVE) return 0L
        val end = endedAt ?: (startedAt + plannedDurationMinutes * 60_000L)
        return (end - now).coerceAtLeast(0L)
    }

    fun progress(now: Long): Float {
        val total = plannedDurationMinutes * 60_000L
        if (total <= 0) return 1f
        val elapsed = now - startedAt
        return (elapsed.toFloat() / total).coerceIn(0f, 1f)
    }
}
