package com.focusgate.core.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** A snapshot of what the protection service is currently doing. */
data class ServiceState(
    /** True while the accessibility service is connected and receiving events. */
    val connected: Boolean = false,
    /** The package of the application that is currently in the foreground. */
    val foregroundPackage: String? = null,
    /** Timestamp of the last handled accessibility event. */
    val lastEventAt: Long = 0L,
    /** True when the user has enabled the protection in the app. */
    val protectionEnabled: Boolean = false,
    /** Number of interventions performed since the service started. */
    val interventionCount: Int = 0,
)

/**
 * Lets the UI observe the live state of the accessibility service.
 *
 * The service writes into this holder; the dashboard and the settings screens read from
 * it. It is the only way the UI learns about a service that was killed or restarted by
 * the system.
 */
@Singleton
class FocusGateServiceState @Inject constructor() {

    private val _state = MutableStateFlow(ServiceState())
    val state: StateFlow<ServiceState> = _state.asStateFlow()

    fun setConnected(connected: Boolean) {
        _state.value = _state.value.copy(connected = connected, lastEventAt = System.currentTimeMillis())
    }

    fun setProtectionEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(protectionEnabled = enabled)
    }

    fun setForegroundPackage(packageName: String?) {
        _state.value = _state.value.copy(
            foregroundPackage = packageName,
            lastEventAt = System.currentTimeMillis(),
        )
    }

    fun recordEvent() {
        _state.value = _state.value.copy(lastEventAt = System.currentTimeMillis())
    }

    fun recordIntervention() {
        _state.value = _state.value.copy(
            interventionCount = _state.value.interventionCount + 1,
            lastEventAt = System.currentTimeMillis(),
        )
    }

    fun reset() {
        _state.value = ServiceState(protectionEnabled = _state.value.protectionEnabled)
    }
}
