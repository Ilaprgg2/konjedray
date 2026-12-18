package com.konjed.ray.data

import android.content.Context
import com.konjed.ray.core.VpnState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** Bytes sent and received. */
@Serializable
data class Bytes(val up: Long = 0, val down: Long = 0) {
    val sum: Long get() = up + down
    operator fun plus(o: Bytes) = Bytes(up + o.up, down + o.down)
}

/** What's kept on the phone: one entry per day (about two months), plus everything ever counted. */
@Serializable
data class UsageLog(val days: Map<String, Bytes> = emptyMap(), val total: Bytes = Bytes()) {
    fun add(day: LocalDate, b: Bytes): UsageLog {
        val key = day.toString()
        val oldest = day.minusDays(62).toString()
        val kept = if (key in days) days else days.filterKeys { it >= oldest }
        return UsageLog(kept + (key to ((days[key] ?: Bytes()) + b)), total + b)
    }
    fun today(day: LocalDate) = days[day.toString()] ?: Bytes()
    fun month(day: LocalDate): Bytes {
        val prefix = day.toString().take(8) // "2026-12-"
        return days.entries.filter { it.key.startsWith(prefix) }.fold(Bytes()) { a, e -> a + e.value }
    }
}

data class UsageView(val session: Bytes = Bytes(), val today: Bytes = Bytes(), val month: Bytes = Bytes(), val total: Bytes = Bytes())

/** Counts VPN traffic for this session, today, this month and in total, and keeps it across restarts. */
object Usage {
    private val json = Json { ignoreUnknownKeys = true }
    private const val SAVE_EVERY_MS = 10_000L
    private var file: File? = null
    private var prefs: android.content.SharedPreferences? = null
    private var log = UsageLog()
    private var session = Bytes()
    private var savedAt = 0L

    private val _view = MutableStateFlow(UsageView())
    val view: StateFlow<UsageView> = _view.asStateFlow()

    /** The choices for how often the speeds update, in ms. */
    val speedChoices = listOf(1000, 500, 250)

    @Synchronized fun init(context: Context) {
        file = File(context.filesDir, "usage.json")
        log = runCatching { json.decodeFromString(UsageLog.serializer(), file!!.readText()) }.getOrDefault(UsageLog())
        prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
        VpnState.setStep(prefs!!.getInt("speed_ms", 1000).takeIf { it in speedChoices } ?: 1000)
        publish()
    }

    fun setSpeedStep(ms: Int) {
        VpnState.setStep(ms)
        prefs?.edit()?.putInt("speed_ms", ms)?.apply()
    }

    @Synchronized fun startSession() { session = Bytes(); publish() }

    @Synchronized fun add(up: Long, down: Long) {
        if (up <= 0 && down <= 0) return
        val b = Bytes(up.coerceAtLeast(0), down.coerceAtLeast(0))
        session += b
        log = log.add(LocalDate.now(), b)
        publish()
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - savedAt >= SAVE_EVERY_MS) { savedAt = now; save() }
    }

    /** Recalculates "today" and "this month", in case the date changed while nothing was counted. */
    @Synchronized fun refresh() = publish()

    @Synchronized fun save() {
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, "usage.json.tmp")
            tmp.writeText(json.encodeToString(UsageLog.serializer(), log))
            tmp.renameTo(f)
        }
    }

    private fun publish() {
        val d = LocalDate.now()
        _view.value = UsageView(session, log.today(d), log.month(d), log.total)
    }

    /** Screenshot tests only. */
    internal fun previewForTest(v: UsageView) { _view.value = v }
}
