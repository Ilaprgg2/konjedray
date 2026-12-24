package com.konjed.ray.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.konjed.ray.core.Status
import com.konjed.ray.core.VpnState
import com.konjed.ray.data.Profile
import com.konjed.ray.data.Repository
import com.konjed.ray.data.Subscription
import com.konjed.ray.core.Core
import com.konjed.ray.data.Settings
import com.konjed.ray.parser.ConfigBuilder
import com.konjed.ray.parser.LinkParser
import com.konjed.ray.parser.ServerConfig
import com.konjed.ray.service.RayVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject

const val TEST_URL = "https://www.gstatic.com/generate_204"
const val TAB_ALL = "all"
const val GEO_URL = "https://api.ip.sb/geoip"

/** Reads api.ip.sb's answer. Returns null if it isn't usable. */
fun parseGeo(body: String?): Pair<String, Geo>? = runCatching {
    val o = kotlinx.serialization.json.Json.parseToJsonElement(body ?: return null) as JsonObject
    fun str(k: String) = (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content?.trim()?.takeIf { it.isNotEmpty() }
    fun num(k: String) = (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull()
    val ip = str("ip") ?: return null
    ip to Geo(str("city"), str("region"), str("region_code"), str("postal_code"), str("country"), str("country_code"), str("continent_code"),
        str("isp"), str("organization") ?: str("asn_organization"), num("asn")?.toLong(), str("timezone"), num("latitude"), num("longitude"))
}.getOrNull()
const val TAB_MANUAL = "manual"
private const val CHECK_TIMEOUT_MS = 10_000L

sealed interface Check {
    data object Idle : Check
    data object Loading : Check
    data class Ok(val ms: Long) : Check
    data class Failed(val reason: String) : Check
}

/** The public IP the VPN gives, learned through the tunnel. */
sealed interface Exit {
    data object None : Exit
    data object Loading : Exit
    data class Known(val ip: String, val country: String?, val geo: Geo? = null) : Exit
    data object Failed : Exit
}

/** Where the VPN's IP appears to be, from api.ip.sb/geoip. */
data class Geo(
    val city: String?, val region: String?, val regionCode: String?, val postal: String?,
    val country: String?, val countryCode: String?, val continent: String?,
    val isp: String?, val org: String?, val asn: Long?, val timezone: String?,
    val lat: Double?, val lon: Double?,
)

/** One-off events the UI turns into a toast and a vibration. */
data class UiEvent(val message: String, val kind: Kind = Kind.Info, val atTop: Boolean = false) {
    enum class Kind { Info, Success, Error }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val store = Repository.store
    val delays = Repository.delays
    val status = VpnState.status
    val traffic = VpnState.traffic
    val connectedSince = VpnState.connectedSince

    val blockedReason = VpnState.blockedReason

    /** True once the VPN's IP is known (or definitely couldn't be found): only then does the card say "Connected". */
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()

    private val _exit = MutableStateFlow<Exit>(Exit.None)
    val exit = _exit.asStateFlow()
    private var exitJob: kotlinx.coroutines.Job? = null

    private val _check = MutableStateFlow<Check>(Check.Idle)
    val check = _check.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    /** The version of the Xray core that's chosen in Settings. */
    val coreVersion: String get() = Core.version(store.value.settings.legacyCore)

    init {
        viewModelScope.launch {
            var last = status.value
            status.collect { s ->
                if (s != last) {
                    _check.value = Check.Idle
                    last = s
                }
            }
        }
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(status, connectedSince) { s, t -> s to t }.collect { (s, _) ->
                _ready.value = false
                if (s == Status.Connected) fetchExit() else { exitJob?.cancel(); _exit.value = Exit.None }
            }
        }
        viewModelScope.launch {
            VpnState.error.collect { e -> if (e != null) { emit(e, UiEvent.Kind.Error); VpnState.error.value = null } }
        }
    }

    fun emit(msg: String, kind: UiEvent.Kind = UiEvent.Kind.Info, atTop: Boolean = false) { _events.tryEmit(UiEvent(msg, kind, atTop)) }

    fun select(p: Profile) {
        if (store.value.selectedId == p.id && status.value != Status.Blocked) return
        Repository.select(p.id)
        _check.value = Check.Idle
        if (status.value == Status.Connected || status.value == Status.Blocked) RayVpnService.reload(getApplication())
    }

    /** Asks Cloudflare (through the tunnel) which IP and country the world sees. */
    fun fetchExit() {
        exitJob?.cancel()
        _exit.value = Exit.Loading
        exitJob = viewModelScope.launch {
            // ask both at once: api.ip.sb gives the details, Cloudflare's trace is the quick fallback
            val geo = async(Dispatchers.IO) { parseGeo(runCatching { Core.fetchRunning(GEO_URL) }.getOrNull()) }
            val trace = async(Dispatchers.IO) {
                listOf("https://www.cloudflare.com/cdn-cgi/trace", "https://1.1.1.1/cdn-cgi/trace").firstNotNullOfOrNull { url ->
                    val body = runCatching { Core.fetchRunning(url) }.getOrNull() ?: return@firstNotNullOfOrNull null
                    val kv = body.lines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1].trim() } }.toMap()
                    kv["ip"]?.takeIf { it.isNotBlank() }?.let { Exit.Known(it, kv["loc"]?.lowercase()?.takeIf { c -> c.length == 2 && c != "xx" && c != "t1" }) }
                }
            }
            val g = geo.await()
            val result: Exit = g?.let { (ip, info) -> Exit.Known(ip, info.countryCode?.lowercase(), info) } ?: trace.await() ?: Exit.Failed
            trace.cancel()
            if (status.value == Status.Connected) { _exit.value = result; _ready.value = true }
        }
    }

    private fun friendly(t: Throwable?): String {
        val m = (t?.message ?: "failed").lowercase()
        return when {
            t == null -> t("Timed out after 10 s")
            "timeout" in m || "deadline" in m -> t("Timed out after 10 s")
            "connection refused" in m -> t("Server refused the connection")
            "no such host" in m || "lookup" in m -> t("Couldn't find the server address")
            "reality" in m -> t("REALITY handshake failed")
            "tls" in m || "certificate" in m || "x509" in m -> t("TLS handshake failed")
            "eof" in m || "reset" in m -> t("Connection was closed")
            "unexpected status" in m -> "Got a wrong reply (${t.message?.substringAfterLast(' ')})"
            "prohibited unless" in m -> t("Xray blocks this config without TLS")
            else -> (t.message ?: "Failed").substringAfterLast(" > ").take(60)
        }
    }

    /** Runs a blocking measurement with the 10 s limit. */
    private suspend fun measure(block: () -> Long): Result<Long> = withContext(Dispatchers.IO) {
        val job = async { runCatching(block) }
        withTimeoutOrNull(CHECK_TIMEOUT_MS) { job.await() } ?: Result.failure(java.util.concurrent.TimeoutException("timeout"))
    }

    /** The bottom card: checks the live connection through the tunnel. */
    fun runCheck() {
        if (status.value != Status.Connected || _check.value == Check.Loading) return
        val p = Repository.selected ?: return
        _check.value = Check.Loading
        viewModelScope.launch {
            val r = measure { Core.measureRunning(TEST_URL) }
            r.onSuccess { _check.value = Check.Ok(it); Repository.setDelay(p.id, it); if (_exit.value !is Exit.Known) fetchExit() }
                .onFailure { _check.value = Check.Failed(friendly(it)); Repository.setDelay(p.id, -1) }
        }
    }

    /** Latency test of any server (uses a temporary core, works while disconnected). */
    fun testOne(p: Profile) {
        Repository.setDelay(p.id, -2)
        viewModelScope.launch {
            val r = measure { delayOf(p) }
            Repository.setDelay(p.id, r.getOrDefault(-1L))
            emit(if (r.isSuccess) "${p.name}: ${r.getOrNull()} ms" else "${p.name}: ${friendly(r.exceptionOrNull())}",
                if (r.isSuccess) UiEvent.Kind.Success else UiEvent.Kind.Error)
        }
    }

    private fun delayOf(p: Profile): Long {
        val s = Repository.settings
        return Core.measureDelay(Repository.runtimeConfig(p, s), TEST_URL, s.legacyCore)
    }

    fun testAll() = testList(store.value.profiles)

    /** Tests the given servers, 4 at a time; each row shows its own spinner meanwhile. */
    fun testList(list: List<Profile>) {
        list.forEach { Repository.setDelay(it.id, -2) }
        viewModelScope.launch {
            val sem = Semaphore(4)
            list.map { p -> launch { sem.withPermit {
                val r = measure { delayOf(p) }
                Repository.setDelay(p.id, r.getOrDefault(-1L))
            } } }.forEach { it.join() }
        }
    }

    /**
     * Pull-to-refresh on a tab. A subscription tab downloads its list again first;
     * then every server on the tab gets a fresh ping test. Returns once the list is updated
     * (the tests carry on, with spinners in the rows).
     */
    suspend fun pullRefresh(tab: String) {
        val sub = store.value.subs.firstOrNull { it.id == tab }
        if (sub != null) {
            val result = Repository.refreshSubscription(sub)
            if (store.value.subs.none { it.id == sub.id }) return
            result.onFailure { emit("${sub.name}: ${it.message}", UiEvent.Kind.Error, atTop = true) }
        } else kotlinx.coroutines.delay(450)
        testList(profilesFor(tab))
    }

    /** The servers shown on a tab: "all", "manual" or a subscription id. */
    fun profilesFor(tab: String): List<Profile> = store.value.profiles.filter { p ->
        when (tab) { TAB_ALL -> true; TAB_MANUAL -> p.subId == null; else -> p.subId == tab }
    }

    fun importText(text: String) {
        if (text.isBlank()) { emit(t("Clipboard is empty"), UiEvent.Kind.Error); return }
        val t = text.trim()
        if ((t.startsWith("http://") || t.startsWith("https://")) && '\n' !in t && '@' !in t) { addSubscription("", t); return }
        val (n, errors) = Repository.importText(t)
        when {
            n > 0 && errors.isEmpty() -> emit(if (n > 1) t("Added %d servers", n) else t("Added 1 server"), UiEvent.Kind.Success)
            n > 0 -> emit(t("Added %d, skipped %d", n, errors.size), UiEvent.Kind.Success)
            else -> emit(errors.firstOrNull() ?: t("Nothing to import"), UiEvent.Kind.Error)
        }
    }

    fun addSubscription(name: String, url: String) {
        val sub = runCatching { Repository.addSubscription(name, url.trim()) }.getOrElse { emit(t("Invalid URL"), UiEvent.Kind.Error); return }
        refresh(sub)
    }

    fun refresh(sub: Subscription) {
        viewModelScope.launch {
            emit(t("Updating %s…", sub.name), atTop = true)
            val result = Repository.refreshSubscription(sub)
            if (store.value.subs.none { it.id == sub.id }) return@launch
            result.onSuccess { emit(t("%s: %d servers", sub.name, it), UiEvent.Kind.Success, atTop = true) }
                .onFailure { emit("${sub.name}: ${it.message}", UiEvent.Kind.Error, atTop = true) }
        }
    }

    /** Validates edited fields with the real core, then saves. Returns an error message, or null when saved. */
    suspend fun save(cfg: ServerConfig, base: Profile?): String? = withContext(Dispatchers.IO) {
        val p = runCatching { Repository.buildFromConfig(cfg, base) }.getOrElse { return@withContext it.message ?: "Invalid settings" }
        val err = check(Repository.configText(p.copy(customConfig = null)))
        if (err != null) return@withContext err
        Repository.saveProfile(p)
        reloadIfActive(p.id)
        null
    }

    /** Checks a full config with the chosen core. Returns a readable error, or null when it's fine. */
    private fun check(config: String): String? {
        val s = Repository.settings
        val text = if (s.legacyCore) ConfigBuilder.forLegacy(config) else config
        val err = Core.validate(text, s.legacyCore)
        return if (err.isEmpty()) null else friendlyValidation(err)
    }

    private fun reloadIfActive(id: String) {
        val active = status.value == Status.Connected || status.value == Status.Blocked
        if (!active) return
        val sel = Repository.selected ?: return
        if (sel.id == id || sel.chain?.contains(id) == true) RayVpnService.reload(getApplication())
    }

    /** Saves hand-edited JSON after the core accepts it. Returns an error, or null when saved. */
    suspend fun saveJson(p: Profile, text: String): String? = withContext(Dispatchers.IO) {
        val obj = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(text) as JsonObject }
            .getOrElse { return@withContext t("That isn't valid JSON: %s", it.message?.substringBefore('\n')?.take(120)) }
        if (obj["outbounds"] !is kotlinx.serialization.json.JsonArray) return@withContext t("The JSON needs an \"outbounds\" list")
        check(text)?.let { return@withContext it }
        Repository.saveJson(p.id, ConfigBuilder.prettyText(obj))
        reloadIfActive(p.id)
        null
    }

    /** Throws away hand-edited JSON and goes back to the config the app generates. */
    fun resetJson(p: Profile) {
        Repository.updateCustomConfig(p.id, null)
        reloadIfActive(p.id)
    }

    /** Saves a chain of 2–5 servers after the core accepts it. Returns an error, or null when saved. */
    suspend fun saveChain(name: String, ids: List<String>, base: Profile?): String? = withContext(Dispatchers.IO) {
        if (ids.size < 2) return@withContext t("Pick at least 2 servers")
        if (ids.size > 5) return@withContext t("A chain can have up to 5 servers")
        val all = store.value.profiles
        val hops = ids.map { id -> all.firstOrNull { it.id == id } ?: return@withContext t("A server in this chain was deleted") }
        if (hops.any { it.isChain }) return@withContext t("A chain can't contain another chain")
        val config = runCatching { ConfigBuilder.fullText(hops.map { Repository.outboundOf(it) }, Repository.settings) }
            .getOrElse { return@withContext it.message ?: t("Couldn't build the chain") }
        check(config)?.let { return@withContext it }
        val title = name.ifBlank { hops.joinToString(" → ") { com.konjed.ray.ui.components.splitFlag(it.name).second.ifBlank { it.name }.take(12) } }
        val p = Repository.saveChain(title, ids, base)
        reloadIfActive(p.id)
        null
    }

    /**
     * Changes settings. [rebuild] = the VPN itself must be rebuilt (app list, DNS server);
     * otherwise only the core restarts with the new config.
     */
    fun updateSettings(rebuild: Boolean = false, f: (Settings) -> Settings) {
        val before = Repository.settings
        Repository.updateSettings(f)
        if (Repository.settings == before) return
        if (status.value == Status.Connected || status.value == Status.Blocked) {
            if (rebuild) RayVpnService.restart(getApplication()) else RayVpnService.reload(getApplication())
        }
    }

    private fun friendlyValidation(e: String): String = when {
        "prohibited unless" in e -> t("Xray doesn't allow this without TLS or REALITY to a public server")
        else -> Core.errorText(e).substringAfterLast(" > ").take(140)
    }

    /** Used by screenshot tests to show a check result. */
    internal fun previewCheck(c: Check) { _check.value = c }
    internal fun previewExit(e: Exit) { exitJob?.cancel(); _exit.value = e; _ready.value = e is Exit.Known || e is Exit.Failed }

    private fun stopIfRemovingActive(ids: Set<String>) {
        val selected = Repository.selected ?: return
        if (selected.id !in ids && selected.chain.orEmpty().none { it in ids }) return
        if (status.value in listOf(Status.Connected, Status.Connecting, Status.Blocked)) {
            RayVpnService.stop(getApplication())
        }
        _check.value = Check.Idle
    }

    fun deleteSubscription(id: String) {
        val ids = store.value.profiles.filter { it.subId == id }.mapTo(hashSetOf()) { it.id }
        stopIfRemovingActive(ids)
        Repository.deleteSubscription(id)
    }

    fun delete(p: Profile) {
        stopIfRemovingActive(setOf(p.id))
        Repository.delete(p.id)
    }
    fun restore(p: Profile, index: Int) = Repository.restore(p, index)
}
