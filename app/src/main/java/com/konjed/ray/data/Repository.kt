package com.konjed.ray.data

import com.konjed.ray.ui.t

import android.content.Context
import com.konjed.ray.parser.ConfigBuilder
import com.konjed.ray.parser.LinkParser
import com.konjed.ray.parser.ParsedLink
import com.konjed.ray.parser.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.net.URL
import java.util.UUID

@Serializable
data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val protocol: String,
    val address: String,
    val port: Int,
    val link: String,
    val outbound: String,
    val customConfig: String? = null,
    val subId: String? = null,
    val config: ServerConfig? = null,
    /** For a chain: the ids of its servers, in order (traffic goes 1 → 2 → … → last → internet). */
    val chain: List<String>? = null,
    /** For a subscription's server whose fields you edited: the link the subscription gave, so updates keep your edits. */
    val subLink: String? = null,
) {
    val isChain: Boolean get() = chain != null
    /** A server whose JSON was edited by hand, or a pasted JSON config. */
    val isCustom: Boolean get() = customConfig != null
}

/** App-wide connection settings. */
@Serializable
data class Settings(
    /** all = every app uses the VPN; only = just [apps]; bypass = every app except [apps]. */
    val appMode: String = "all",
    val apps: List<String> = emptyList(),
    /** DNS server (an IP address) your apps use, answered through the proxy. */
    val dns: String = "1.1.1.1",
    /** Ask the DNS server over HTTPS (encrypted) instead of plain DNS. */
    val doh: Boolean = false,
    /** Catch every DNS query from every app (even ones that use their own DNS server) and answer it through the proxy. */
    val dnsLeak: Boolean = true,
    /** Run Xray 26.2.6 instead of the newest version. */
    val legacyCore: Boolean = false,
    /** Update subscriptions automatically every this many hours; 0 = off. See service/AutoUpdate.kt. */
    val autoUpdateHours: Int = 0,
    /** Let other devices on your hotspot or Wi-Fi use the VPN by setting a proxy (SOCKS 10808 / HTTP 10809). */
    val shareLan: Boolean = false,
    val logLevel: String = "warning",
)

@Serializable
data class Subscription(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val updatedAt: Long = 0,
    /** true once you rename it yourself; then the name the server sends is ignored. */
    val userNamed: Boolean = false,
    /** From the "subscription-userinfo" header, when the provider sends it (bytes / unix seconds; 0 = unknown). */
    val upload: Long = 0,
    val download: Long = 0,
    val total: Long = 0,
    val expire: Long = 0,
)

@Serializable
data class Store(
    val profiles: List<Profile> = emptyList(),
    val subs: List<Subscription> = emptyList(),
    val selectedId: String? = null,
    val settings: Settings = Settings(),
    /** Which upgrades of stored servers were done (1 = "allow insecure" from links that had it). */
    val rev: Int = 0,
)

internal fun Store.withoutServers(ids: Set<String>): Store {
    val remaining = profiles.filterNot { it.id in ids }
    // Preserve user-created chains for repair, but don't select one with a missing hop.
    val available = remaining.mapTo(hashSetOf()) { it.id }
    val valid = remaining.filter { profile -> profile.chain.orEmpty().all { it in available } }
    val selected = valid.firstOrNull { it.id == selectedId } ?: valid.firstOrNull()
    return copy(profiles = remaining, selectedId = selected?.id)
}

internal fun Store.withoutSubscription(id: String): Store {
    val removed = profiles.filter { it.subId == id }.mapTo(hashSetOf()) { it.id }
    return withoutServers(removed).copy(subs = subs.filterNot { it.id == id })
}

internal fun Store.restoreServer(profile: Profile, index: Int): Store {
    if (profile.subId != null && subs.none { it.id == profile.subId }) return this
    if (profiles.any { it.id == profile.id }) return this
    val restored = profiles.toMutableList()
    restored.add(index.coerceIn(0, restored.size), profile)
    return copy(profiles = restored, selectedId = selectedId ?: profile.id)
}

/** Simple file-backed store for servers, subscriptions and settings. */
object Repository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var file: File
    private lateinit var appContext: Context

    private val _store = MutableStateFlow(Store())
    val store: StateFlow<Store> = _store.asStateFlow()

    /** Delay results in ms: null = untested, -1 = failed, -2 = testing. */
    private val _delays = MutableStateFlow<Map<String, Long>>(emptyMap())
    val delays: StateFlow<Map<String, Long>> = _delays.asStateFlow()

    val logFile: File get() = File(appContext.filesDir, "xray.log")

    @Synchronized
    fun clearLog(): Boolean = runCatching { logFile.writeText("") }.isSuccess

    @Synchronized
    fun trimLog() {
        if (logFile.length() > 2_000_000L) runCatching { logFile.writeText(logTail()) }
    }

    fun logTail(): String = runCatching {
        java.io.RandomAccessFile(logFile, "r").use { file ->
            val length = file.length()
            val bytes = ByteArray(minOf(length, 20000L).toInt())
            file.seek(length - bytes.size)
            file.readFully(bytes)
            bytes.decodeToString()
        }
    }.getOrDefault("")

    fun init(context: Context) {
        appContext = context.applicationContext
        file = File(appContext.filesDir, "store.json")
        if (file.exists()) {
            runCatching { _store.value = json.decodeFromString(Store.serializer(), file.readText()) }
        }
        if (_store.value.rev < 1) mutate { s -> s.copy(rev = 1, profiles = s.profiles.map { readInsecure(it) }) }
    }

    /** Versions before 2.5 ignored "allowInsecure=1" in links; servers saved back then get it now. */
    internal fun readInsecure(p: Profile): Profile {
        if (p.link.isBlank()) return p
        return runCatching {
            val parsed = LinkParser.parse(p.link)
            val text = Json.encodeToString(JsonObject.serializer(), parsed.outbound)
            if ("\"allowInsecure\"" !in text) p else p.copy(outbound = text, config = ServerConfig.fromLink(p.link))
        }.getOrDefault(p)
    }

    /** Writes happen one at a time on their own thread: with hundreds of servers they'd make the screen stutter. */
    private val writer = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "store-writer") }
    @Volatile private var written: Store? = null

    private fun save() {
        val target = file
        writer.execute {
            val s = _store.value
            if (s === written) return@execute // an earlier write already included this change
            runCatching {
                val tmp = File(target.parentFile, "store.json.tmp")
                tmp.writeText(json.encodeToString(Store.serializer(), s))
                if (tmp.renameTo(target)) written = s
            }
        }
    }

    /** Screenshot tests only: show a prepared list without touching the disk. */
    internal fun replaceForTest(s: Store) { _store.value = s }

    private fun mutate(f: (Store) -> Store) {
        _store.update(f); save()
    }

    val selected: Profile?
        get() = _store.value.let { s -> s.profiles.firstOrNull { it.id == s.selectedId } ?: s.profiles.firstOrNull() }

    fun select(id: String) = mutate { it.copy(selectedId = id) }

    private fun ParsedLink.toProfile(subId: String? = null) = Profile(
        name = name, protocol = protocol, address = address, port = port, link = link,
        outbound = Json.encodeToString(JsonObject.serializer(), outbound), subId = subId,
        config = runCatching { ServerConfig.fromLink(link) }.getOrNull(),
    )

    /** Imports links from text. Returns (added count, error messages). */
    fun importText(text: String): Pair<Int, List<String>> {
        val trimmed = text.trim()
        if (trimmed.startsWith("{")) {
            // a full Xray JSON config pasted directly
            return runCatching {
                val o = Json.parseToJsonElement(trimmed) as JsonObject
                val p = Profile(
                    name = (o["remarks"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "Custom JSON",
                    protocol = "custom", address = "", port = 0, link = "",
                    outbound = "{}", customConfig = trimmed,
                )
                mutate { s -> s.copy(profiles = s.profiles + p, selectedId = s.selectedId ?: p.id) }
                1 to emptyList<String>()
            }.getOrElse { 0 to listOf(t("Invalid JSON: %s", it.message)) }
        }
        val (parsed, errors) = LinkParser.parseMany(trimmed)
        if (parsed.isEmpty()) return 0 to errors.ifEmpty { listOf("No supported links found") }
        val newProfiles = parsed.map { it.toProfile() }
        mutate { s -> s.copy(profiles = s.profiles + newProfiles, selectedId = s.selectedId ?: newProfiles.first().id) }
        return newProfiles.size to errors
    }

    fun delete(id: String) = mutate { it.withoutServers(setOf(id)) }

    fun restore(p: Profile, index: Int) = mutate { it.restoreServer(p, index) }

    fun updateCustomConfig(id: String, config: String?) = mutate { s ->
        s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(customConfig = config) else it })
    }

    /** The editable fields for a profile (older entries are converted from their link on demand). */
    fun editable(p: Profile): ServerConfig? = p.config ?: runCatching { ServerConfig.fromLink(p.link) }.getOrNull()

    /** Builds a profile from edited fields. Throws with a readable message when the fields are invalid. */
    fun buildFromConfig(cfg: ServerConfig, base: Profile? = null): Profile {
        cfg.problem()?.let { throw IllegalArgumentException(it) }
        val link = cfg.toLink()
        val parsed = LinkParser.parse(link)
        val fields = Profile(name = parsed.name, protocol = parsed.protocol, address = parsed.address, port = parsed.port,
            link = link, outbound = Json.encodeToString(JsonObject.serializer(), parsed.outbound), config = cfg)
        return base?.copy(name = fields.name, protocol = fields.protocol, address = fields.address, port = fields.port,
            link = fields.link, outbound = fields.outbound, config = cfg, customConfig = null,
            subLink = if (base.subId != null) base.subLink ?: base.link else null) ?: fields
    }

    /** Saves an edited or new profile; selects it if nothing is selected. */
    fun saveProfile(p: Profile) = mutate { s ->
        val exists = s.profiles.any { it.id == p.id }
        s.copy(profiles = if (exists) s.profiles.map { if (it.id == p.id) p else it } else s.profiles + p,
            selectedId = s.selectedId ?: p.id)
    }

    fun rename(id: String, name: String) = mutate { s ->
        s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(name = name) else it })
    }

    val settings: Settings get() = _store.value.settings

    fun updateSettings(f: (Settings) -> Settings) = mutate { it.copy(settings = f(it.settings)) }

    /** The proxy outbound of a single (non-chain) server. */
    fun outboundOf(p: Profile): JsonObject {
        p.customConfig?.let { c ->
            val o = Json.parseToJsonElement(c) as JsonObject
            val outs = o["outbounds"] as? kotlinx.serialization.json.JsonArray ?: error("${p.name}: its JSON has no outbounds")
            return (outs.firstOrNull { (it as? JsonObject)?.get("tag")?.let { t -> (t as? kotlinx.serialization.json.JsonPrimitive)?.content } == "proxy" }
                ?: outs.first()) as JsonObject
        }
        return Json.parseToJsonElement(p.outbound) as JsonObject
    }

    /** The servers of a chain, in order. Throws with a readable message if one was deleted. */
    fun hops(p: Profile): List<Profile> {
        val all = _store.value.profiles
        return p.chain.orEmpty().map { id -> all.firstOrNull { it.id == id } ?: error(t("A server in this chain was deleted. Edit the chain and pick it again.")) }
    }

    /** The full Xray config for a profile, as shown to the user and in the JSON editor (no log file). */
    fun configText(p: Profile, s: Settings = settings): String = when {
        p.customConfig != null -> p.customConfig
        p.isChain -> ConfigBuilder.fullText(hops(p).map { outboundOf(it) }, s)
        else -> ConfigBuilder.fullText(listOf(Json.parseToJsonElement(p.outbound) as JsonObject), s)
    }

    /** The config actually run by the core (may connect to the server, see Core.pinInsecure): with logging to our log file, adapted for Xray 26.2.6 when chosen. */
    fun runtimeConfig(p: Profile, s: Settings = settings, lan: Boolean = false): String {
        val base = ConfigBuilder.withLog(configText(p, s), logFile.absolutePath, s.logLevel)
        // sharing over hotspot/Wi-Fi: only for the real connection, never for a test core
        val text = if (lan) ConfigBuilder.withLan(base) else base
        // the newest core does this itself; 26.2.6 is a separate program, so its config has to be ready
        return if (s.legacyCore) ConfigBuilder.forLegacy(com.konjed.ray.core.Core.pinInsecure(text)) else text
    }

    /** Saves hand-edited JSON for a server (already checked by the core). */
    fun saveJson(id: String, text: String) = mutate { s ->
        s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(customConfig = text) else it })
    }

    /** Adds or updates a chain made of [ids] (2 to 5 servers). */
    fun saveChain(name: String, ids: List<String>, base: Profile? = null): Profile {
        val p = (base ?: Profile(name = name, protocol = "chain", address = "", port = 0, link = "", outbound = "{}"))
            .copy(name = name, chain = ids, customConfig = null)
        mutate { s ->
            val exists = s.profiles.any { it.id == p.id }
            s.copy(profiles = if (exists) s.profiles.map { if (it.id == p.id) p else it } else s.profiles + p, selectedId = s.selectedId ?: p.id)
        }
        return p
    }

    fun setDelay(id: String, ms: Long?) = _delays.update { m ->
        if (ms == null) m - id else m + (id to ms)
    }

    // ------------------------------------------------------------ subscriptions

    fun addSubscription(name: String, url: String): Subscription {
        val u = URL(url)
        val fromLink = u.ref?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }?.trim()?.takeIf { it.isNotEmpty() }
        val sub = Subscription(name = name.trim().ifBlank { fromLink ?: u.host }, url = url, userNamed = name.isNotBlank())
        mutate { it.copy(subs = it.subs + sub) }
        return sub
    }

    fun renameSubscription(id: String, name: String) = mutate { s ->
        s.copy(subs = s.subs.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }, userNamed = true) else it })
    }

    /** The name a subscription server sends: "profile-title" header (plain or "base64:…"), or a "#profile-title:" line. */
    internal fun titleFrom(header: String?, body: String): String? {
        fun clean(v: String): String? {
            val t = v.trim()
            val dec = if (t.startsWith("base64:", ignoreCase = true)) runCatching {
                String(java.util.Base64.getDecoder().decode(t.substring(7).trim()), Charsets.UTF_8)
            }.getOrNull() else t
            return dec?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 }
        }
        header?.let { h -> clean(h)?.let { return it } }
        fun find(text: String) = text.lineSequence().take(30).firstOrNull { it.trim().startsWith("#profile-title:", ignoreCase = true) }
        val line = find(body) ?: runCatching {
            String(java.util.Base64.getMimeDecoder().decode(body.trim()), Charsets.UTF_8)
        }.getOrNull()?.let { find(it) } ?: return null
        return clean(line.trim().substringAfter(':'))
    }

    /** "upload=1; download=2; total=3; expire=4" */
    internal fun usageFrom(header: String?): Map<String, Long> =
        header.orEmpty().split(';').mapNotNull { part ->
            val kv = part.split('=', limit = 2).map { it.trim() }
            if (kv.size == 2) kv[1].toDoubleOrNull()?.let { kv[0].lowercase() to it.toLong() } else null
        }.toMap()

    fun deleteSubscription(id: String) = mutate { it.withoutSubscription(id) }

    /** The servers of a fresh download; ones that were there before keep their id and your edits. */
    internal fun mergeSub(old: List<Profile>, parsed: List<ParsedLink>, subId: String): List<Profile> {
        val used = HashSet<String>()
        return parsed.map { pl ->
            val fresh = pl.toProfile(subId)
            fun sent(p: Profile) = p.subLink ?: p.link // what the subscription gave last time
            val same = old.firstOrNull { sent(it) == pl.link && it.id !in used }
                ?: old.firstOrNull { it.address == pl.address && it.port == pl.port && it.protocol == pl.protocol && it.id !in used }
            when {
                same == null -> fresh
                sent(same) == pl.link && same.subLink != null -> { used += same.id; same }
                else -> { used += same.id; fresh.copy(id = same.id, customConfig = same.customConfig?.takeIf { sent(same) == pl.link }) }
            }
        }
    }

    /** Waits until everything changed so far is on disk (before a background job ends). */
    fun awaitSaved() { runCatching { writer.submit {}.get(5, java.util.concurrent.TimeUnit.SECONDS) } }

    suspend fun refreshSubscription(sub: Subscription): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val (response, parsed) = SubscriptionLoader.load(URL(sub.url))
            val title = titleFrom(response.title, response.body)
            val usage = usageFrom(response.usage)
            if (parsed.isEmpty()) error(t("No servers found in subscription"))
            val old = _store.value.profiles.filter { it.subId == sub.id }
            val profiles = mergeSub(old, parsed, sub.id)
            mutate { s ->
                if (s.subs.none { it.id == sub.id }) return@mutate s // deleted while it was downloading
                val others = s.profiles.filterNot { it.subId == sub.id }
                val at = s.profiles.indexOfFirst { it.subId == sub.id }.let { i -> if (i < 0) others.size else s.profiles.take(i).count { it.subId != sub.id } }
                val merged = others.take(at) + profiles + others.drop(at)
                val keepSelected = s.selectedId?.takeIf { id -> merged.any { it.id == id } }
                s.copy(
                    profiles = merged,
                    subs = s.subs.map {
                        if (it.id != sub.id) it else it.copy(
                            updatedAt = System.currentTimeMillis(),
                            name = if (!it.userNamed && title != null) title else it.name,
                            upload = usage["upload"] ?: 0, download = usage["download"] ?: 0,
                            total = usage["total"] ?: 0, expire = usage["expire"] ?: 0,
                        )
                    },
                    selectedId = keepSelected ?: profiles.first().id,
                )
            }
            profiles.size
        }
    }
}
