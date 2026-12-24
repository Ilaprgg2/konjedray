package com.konjed.ray.parser

import com.konjed.ray.data.Settings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Wraps proxy outbounds into a full Xray config, the same way v2rayNG does:
 * a local SOCKS inbound (that the TUN forwards into) and every connection sent to "proxy".
 *
 * A chain is several outbounds: each one dials through the one before it
 * (streamSettings.sockopt.dialerProxy), and the last one is "proxy".
 */
object ConfigBuilder {
    const val SOCKS_PORT = 10808
    const val HTTP_PORT = 10809

    val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    private fun str(vararg v: String) = JsonArray(v.map { JsonPrimitive(it) })

    /** A valid IPv4/IPv6 literal for the DNS setting, or Cloudflare. */
    fun dnsIp(s: Settings): String = s.dns.trim().takeIf { isIp(it) } ?: "1.1.1.1"

    fun isIp(v: String): Boolean =
        Regex("""^((25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(25[0-5]|2[0-4]\d|1?\d?\d)$""").matches(v) ||
            (v.contains(':') && Regex("""^[0-9a-fA-F:]+$""").matches(v))

    /** Links the outbounds into a chain: tags hop1…hopN-1 and "proxy" for the last one. */
    fun chain(outbounds: List<JsonObject>): List<JsonObject> {
        if (outbounds.size <= 1) return outbounds.map { JsonObject(it + ("tag" to JsonPrimitive("proxy"))) }
        val tags = outbounds.indices.map { i -> if (i == outbounds.lastIndex) "proxy" else "hop${i + 1}" }
        return outbounds.mapIndexed { i, o ->
            val m = o.toMutableMap()
            m["tag"] = JsonPrimitive(tags[i])
            if (i > 0) {
                val stream = (o["streamSettings"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
                val sock = (stream["sockopt"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
                sock["dialerProxy"] = JsonPrimitive(tags[i - 1])
                stream["sockopt"] = JsonObject(sock)
                m["streamSettings"] = JsonObject(stream)
            }
            m.remove("proxySettings")
            JsonObject(m)
        }
    }

    fun full(outbounds: List<JsonObject>, s: Settings = Settings(), logFile: String? = null): JsonObject {
        val hops = chain(outbounds)
        // the main outbound ("proxy") goes first, so it's also Xray's default
        val ordered = hops.filter { (it["tag"] as? JsonPrimitive)?.content == "proxy" } + hops.filter { (it["tag"] as? JsonPrimitive)?.content != "proxy" }
        val ip = dnsIp(s)
        val hijack = s.dnsLeak || s.doh
        val dnsServer = if (s.doh) "https://${if (':' in ip) "[$ip]" else ip}/dns-query" else ip
        return buildJsonObject {
            put("log", if (logFile == null) buildJsonObject { put("loglevel", "warning") }
                else runtimeLog(logFile, s.logLevel))
            put("dns", buildJsonObject {
                put("servers", str(dnsServer))
                put("tag", "dns-module")
            })
            put("inbounds", buildJsonArray {
                add(buildJsonObject {
                    put("tag", "socks")
                    put("listen", "127.0.0.1")
                    put("port", SOCKS_PORT)
                    put("protocol", "socks")
                    put("settings", buildJsonObject { put("auth", "noauth"); put("udp", true) })
                    put("sniffing", buildJsonObject {
                        put("enabled", true)
                        put("destOverride", str("http", "tls", "quic"))
                    })
                })
            })
            put("outbounds", buildJsonArray {
                ordered.forEach { add(it) }
                add(buildJsonObject { put("tag", "direct"); put("protocol", "freedom") })
                add(buildJsonObject { put("tag", "block"); put("protocol", "blackhole") })
                if (hijack) add(buildJsonObject {
                    put("tag", "dns-out"); put("protocol", "dns")
                    put("settings", buildJsonObject { put("nonIPQuery", "reject") })
                })
            })
            put("routing", buildJsonObject {
                put("domainStrategy", "AsIs")
                put("rules", buildJsonArray {
                    // DNS leak protection: every DNS query from every app, whatever server it was
                    // meant for, is answered by Xray's DNS — which asks your DNS server through the proxy.
                    if (hijack) add(buildJsonObject {
                        put("inboundTag", str("socks")); put("port", "53"); put("outboundTag", "dns-out")
                    })
                    add(buildJsonObject { put("inboundTag", str("dns-module")); put("outboundTag", "proxy") })
                    add(buildJsonObject { put("inboundTag", str("socks")); put("outboundTag", "proxy") })
                })
            })
        }
    }

    fun fullText(outbounds: List<JsonObject>, s: Settings = Settings(), logFile: String? = null): String =
        pretty.encodeToString(JsonObject.serializer(), full(outbounds, s, logFile))

    fun fullText(outbound: JsonObject, logFile: String? = null): String = fullText(listOf(outbound), Settings(), logFile)

    fun prettyText(o: JsonObject): String = pretty.encodeToString(JsonObject.serializer(), o)

    val logLevels = listOf("none", "error", "warning", "info", "debug")

    private fun runtimeLog(path: String, level: String) = buildJsonObject {
        put("loglevel", level.takeIf { it in logLevels } ?: "warning")
        put("error", if (level == "none") "none" else path)
        put("access", "none")
    }

    /** Replaces or adds the log file in a user-edited config before running it. */
    fun withLog(configText: String, logFile: String, level: String = "warning"): String {
        val o = runCatching { Json.parseToJsonElement(configText) as JsonObject }.getOrNull() ?: return configText
        val log = runtimeLog(logFile, level)
        return Json.encodeToString(JsonObject.serializer(), JsonObject(o + ("log" to log)))
    }

    /**
     * Sharing over hotspot / Wi-Fi: the SOCKS inbound listens on every network (not just this phone),
     * and an HTTP proxy inbound is added on [HTTP_PORT] — that's what a phone's or laptop's
     * "Proxy: Manual" Wi-Fi setting uses. Both go to "proxy", like everything else.
     */
    fun withLan(configText: String): String {
        val o = runCatching { Json.parseToJsonElement(configText) as JsonObject }.getOrNull() ?: return configText
        val ins = (o["inbounds"] as? JsonArray)?.toMutableList() ?: mutableListOf()
        fun portOf(e: JsonElement) = ((e as? JsonObject)?.get("port") as? JsonPrimitive)?.contentOrNull
        val opened = ins.map { el ->
            val ib = el as? JsonObject ?: return@map el
            val proto = (ib["protocol"] as? JsonPrimitive)?.contentOrNull
            if (proto == "socks" && portOf(ib) == SOCKS_PORT.toString()) JsonObject(ib + ("listen" to JsonPrimitive("0.0.0.0"))) else ib
        }.toMutableList()
        val hasHttp = opened.any { portOf(it) == HTTP_PORT.toString() }
        if (!hasHttp) opened += buildJsonObject {
            put("tag", "lan-http")
            put("listen", "0.0.0.0")
            put("port", HTTP_PORT)
            put("protocol", "http")
            put("settings", buildJsonObject { })
            put("sniffing", buildJsonObject {
                put("enabled", true)
                put("destOverride", str("http", "tls", "quic"))
            })
        }
        var out = JsonObject(o + ("inbounds" to JsonArray(opened)))
        val hasProxy = (o["outbounds"] as? JsonArray)?.any { ((it as? JsonObject)?.get("tag") as? JsonPrimitive)?.contentOrNull == "proxy" } == true
        if (!hasHttp && hasProxy) {
            val routing = (o["routing"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            val rules = (routing["rules"] as? JsonArray)?.toMutableList() ?: mutableListOf()
            rules += buildJsonObject { put("inboundTag", str("lan-http")); put("outboundTag", "proxy") }
            routing["rules"] = JsonArray(rules)
            out = JsonObject(out + ("routing" to JsonObject(routing)))
        }
        return Json.encodeToString(JsonObject.serializer(), out)
    }

    // ------------------------------------------------------------------ Xray 26.2.6

    /**
     * Xray 26.2.6 writes a few things differently from the newest version:
     *  - mKCP header/seed masks are "header-<name>" / "mkcp-original" / "mkcp-aes128gcm" (newest: "mkcp-legacy")
     *  - Hysteria2 port hopping lives in hysteriaSettings.udphop (newest: a "udphop" finalmask)
     * This converts a config written for the newest version so 26.2.6 accepts it.
     */
    fun forLegacy(configText: String): String {
        val o = runCatching { Json.parseToJsonElement(configText) as JsonObject }.getOrNull() ?: return configText
        val outs = o["outbounds"] as? JsonArray ?: return configText
        val fixed = JsonArray(outs.map { el -> (el as? JsonObject)?.let { legacyOutbound(it) } ?: el })
        return Json.encodeToString(JsonObject.serializer(), JsonObject(o + ("outbounds" to fixed)))
    }

    private fun legacyOutbound(ob: JsonObject): JsonObject {
        val stream = ob["streamSettings"] as? JsonObject ?: return ob
        val fm = stream["finalmask"] as? JsonObject ?: return ob
        val udp = fm["udp"] as? JsonArray ?: return ob
        val st = stream.toMutableMap()
        val masks = mutableListOf<JsonElement>()
        for (m in udp) {
            val mo = m as? JsonObject ?: continue
            val type = (mo["type"] as? JsonPrimitive)?.contentOrNull
            val set = mo["settings"] as? JsonObject
            when (type) {
                "mkcp-legacy" -> {
                    val header = (set?.get("header") as? JsonPrimitive)?.contentOrNull
                    val value = (set?.get("value") as? JsonPrimitive)?.contentOrNull
                    when {
                        header != null -> masks += buildJsonObject {
                            put("type", "header-$header")
                            if (header == "dns" && !value.isNullOrEmpty()) put("settings", buildJsonObject { put("domain", value) })
                        }
                        !value.isNullOrEmpty() -> masks += buildJsonObject {
                            put("type", "mkcp-aes128gcm"); put("settings", buildJsonObject { put("password", value) })
                        }
                        else -> masks += buildJsonObject { put("type", "mkcp-original") }
                    }
                }
                "udphop" -> {
                    val hy = (st["hysteriaSettings"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
                    hy["udphop"] = buildJsonObject {
                        set?.get("remotePorts")?.let { put("port", it) } ?: set?.get("ports")?.let { put("port", it) }
                        put("interval", set?.get("interval") ?: JsonPrimitive(30))
                    }
                    st["hysteriaSettings"] = JsonObject(hy)
                }
                else -> masks += mo
            }
        }
        val newFm = fm.toMutableMap()
        if (masks.isEmpty()) newFm.remove("udp") else newFm["udp"] = JsonArray(masks)
        if (newFm.isEmpty()) st.remove("finalmask") else st["finalmask"] = JsonObject(newFm)
        return JsonObject(ob + ("streamSettings" to JsonObject(st)))
    }
}
