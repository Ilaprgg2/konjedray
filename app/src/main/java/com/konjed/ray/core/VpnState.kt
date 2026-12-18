package com.konjed.ray.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Status { Disconnected, Connecting, Connected, Disconnecting,
    /** Kill switch: the VPN stays up but nothing gets through, because Xray couldn't run the server. */
    Blocked }

data class Traffic(
    val upSpeed: Long = 0, val downSpeed: Long = 0,
    val upTotal: Long = 0, val downTotal: Long = 0,
    val history: List<Pair<Long, Long>> = emptyList(),
)

/** Process-wide connection state shared between the VPN service and the UI. */
object VpnState {
    val status = MutableStateFlow(Status.Disconnected)
    val connectedSince = MutableStateFlow(0L)
    val error = MutableStateFlow<String?>(null)
    /** Why the kill switch is on (shown in the bottom card). */
    val blockedReason = MutableStateFlow<String?>(null)
    val activeProfileId = MutableStateFlow<String?>(null)
    private val _traffic = MutableStateFlow(Traffic())
    val traffic: StateFlow<Traffic> = _traffic.asStateFlow()

    /** How often the speeds update, in ms (1000, 500 or 250). One graph point = one step. */
    private val _stepMs = MutableStateFlow(1000)
    val stepMs: StateFlow<Int> = _stepMs.asStateFlow()
    /** True while the app is on screen; otherwise the speeds are only read once a second, to save battery. */
    @Volatile var uiVisible = false

    /** Adds a speed reading (bytes per second) that covers [points] steps of the graph. */
    @Synchronized fun pushTraffic(up: Long, down: Long, upTotal: Long, downTotal: Long, points: Int = 1) {
        val add = List(points.coerceIn(1, 8)) { up to down }
        _traffic.value = Traffic(up, down, upTotal, downTotal, (_traffic.value.history + add).takeLast(60_000 / _stepMs.value))
    }

    /** Changes the update speed and stretches or squeezes the graph, so it still shows the last 60 seconds. */
    @Synchronized fun setStep(ms: Int) {
        val old = _stepMs.value
        if (ms == old) return
        _stepMs.value = ms
        val h = _traffic.value.history
        val scaled = if (ms < old) h.flatMap { p -> List(old / ms) { p } }
        else h.chunked(ms / old).map { c -> c.sumOf { it.first } / c.size to c.sumOf { it.second } / c.size }
        _traffic.value = _traffic.value.copy(history = scaled.takeLast(60_000 / ms))
    }

    fun resetTraffic() { _traffic.value = Traffic() }
}

fun formatSpeed(bytesPerSec: Long): String = formatBytes(bytesPerSec) + "/s"

fun formatBytes(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> "%.1f KB".format(b / 1024.0)
    b < 1024L * 1024 * 1024 -> "%.1f MB".format(b / 1048576.0)
    else -> "%.2f GB".format(b / 1073741824.0)
}
