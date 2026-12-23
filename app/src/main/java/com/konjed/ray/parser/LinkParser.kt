package com.konjed.ray.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.Base64

class ParseException(message: String) : Exception(message)

/** Result of parsing one share link: a display name plus the Xray outbound (tag "proxy"). */
data class ParsedLink(
    val name: String,
    val protocol: String,
    val address: String,
    val port: Int,
    val outbound: JsonObject,
    val link: String = "",
)

/**
 * Converts Xray share links (vless, vmess, trojan, ss, masque, hysteria2, wireguard, socks, http)
 * into Xray-core outbound JSON, following the Xray VLESS share-link standard (XTLS/Xray-core#716).
 */
object LinkParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val supportedSchemes = listOf(
        "vless", "vmess", "trojan", "ss", "masque", "hysteria2", "hy2",
        "wireguard", "wg", "socks", "socks5", "http", "https",
    )

    fun isLink(text: String): Boolean {
        val t = text.trim()
        val i = t.indexOf("://")
        return i > 0 && t.substring(0, i).lowercase() in supportedSchemes
    }

    /** Parses text that may hold many links, or a base64 subscription body. */
    fun parseMany(text: String): Pair<List<ParsedLink>, List<String>> {
        var body = text.trim()
        if (!body.lines().any { isLink(it) }) {
            decodeBase64OrNull(body.replace("\n", "").replace("\r", ""))?.let { body = it }
        }
        val ok = mutableListOf<ParsedLink>()
        val errors = mutableListOf<String>()
        for (line in body.lines().map { it.trim() }.filter { it.isNotEmpty() }) {
            if (!isLink(line)) continue
            try {
                ok += parse(line)
            } catch (e: Exception) {
                errors += "${line.substringBefore("://")}… → ${e.message}"
            }
        }
        return ok to errors
    }

    fun parse(link: String): ParsedLink {
        val l = link.trim()
        val scheme = l.substringBefore("://").lowercase()
        val parsed = when (scheme) {
            "masque" -> parseMasque(l)
            "vless" -> parseVless(l)
            "vmess" -> parseVmess(l)
            "trojan" -> parseTrojan(l)
            "ss" -> parseShadowsocks(l)
            "hysteria2", "hy2" -> parseHysteria2(l)
            "wireguard", "wg" -> parseWireguard(l)
            "socks", "socks5" -> parseSocks(l)
            "http", "https" -> parseHttp(l)
            else -> throw ParseException("Unsupported link type: $scheme")
        }
        return parsed.copy(link = l)
    }

    // ---------------------------------------------------------------- URL helpers

    class Url(
        val scheme: String,
        val userInfo: String?,
        val host: String,
        val port: Int,
        val path: String,
        val params: Map<String, String>,
        val fragment: String,
    )

    fun parseUrl(link: String, defaultPort: Int = 443): Url {
        val scheme = link.substringBefore("://").lowercase()
        var rest = link.substringAfter("://")
        var fragment = ""
        rest.indexOf('#').takeIf { it >= 0 }?.let {
            fragment = percentDecode(rest.substring(it + 1)); rest = rest.substring(0, it)
        }
        var query = ""
        rest.indexOf('?').takeIf { it >= 0 }?.let {
            query = rest.substring(it + 1); rest = rest.substring(0, it)
        }
        var path = ""
        rest.indexOf('/').takeIf { it >= 0 }?.let {
            path = rest.substring(it); rest = rest.substring(0, it)
        }
        var userInfo: String? = null
        rest.lastIndexOf('@').takeIf { it >= 0 }?.let {
            userInfo = rest.substring(0, it); rest = rest.substring(it + 1)
        }
        val host: String
        var port = defaultPort
        if (rest.startsWith("[")) {
            val end = rest.indexOf(']')
            if (end < 0) throw ParseException("Bad IPv6 address")
            host = rest.substring(1, end)
            val after = rest.substring(end + 1)
            if (after.startsWith(":")) port = after.substring(1).toIntOrNull() ?: throw ParseException("Bad port")
        } else {
            val c = rest.lastIndexOf(':')
            if (c >= 0) {
                host = rest.substring(0, c)
                port = rest.substring(c + 1).toIntOrNull() ?: throw ParseException("Bad port")
            } else host = rest
        }
        if (host.isBlank()) throw ParseException("Missing server address")
        val params = LinkedHashMap<String, String>()
        if (query.isNotEmpty()) {
            for (pair in query.split('&')) {
                if (pair.isEmpty()) continue
                val k = percentDecode(pair.substringBefore('='))
                val v = if ('=' in pair) percentDecode(pair.substringAfter('=')) else ""
                params[k] = v
            }
        }
        return Url(scheme, userInfo, host, port, path, params, fragment)
    }

    fun percentDecode(s: String): String {
        if ('%' !in s) return s
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length + 1 && i + 3 <= s.length) {
                val b = s.substring(i + 1, i + 3).toIntOrNull(16)
                if (b != null) { out.write(b); i += 3; continue }
            }
            val cp = s.codePointAt(i)
            out.write(String(Character.toChars(cp)).toByteArray(Charsets.UTF_8))
            i += Character.charCount(cp)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    fun decodeBase64OrNull(s: String): String? {
        val t = s.trim()
        if (t.isEmpty() || !t.all { it.isLetterOrDigit() || it in "+/=-_" }) return null
        val padded = t.trimEnd('=').let { it + "=".repeat((4 - it.length % 4) % 4) }
        return try {
            String(Base64.getDecoder().decode(padded.replace('-', '+').replace('_', '/')), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    private fun nameOr(fragment: String, host: String, port: Int) =
        fragment.ifBlank { "$host:$port" }

    private fun csv(v: String?): List<String> =
        v?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

    /** allowInsecure=1 (or insecure=1): accept any certificate. See libkray/insecure.go for how it works. */
    fun insecure(p: Map<String, String>): Boolean =
        listOf("allowInsecure", "insecure", "allow_insecure", "allowinsecure").any { k -> p[k]?.lowercase() in listOf("1", "true") }

    private fun strArray(items: List<String>) = buildJsonArray { items.forEach { add(JsonPrimitive(it)) } }

    // ------------------------------------------------------------ stream settings

    /**
     * Builds streamSettings from standard share-link params:
     * type, security, sni, fp, alpn, pbk, sid, spx, pqv, ech, pcs, vcn, path, host,
     * mode, serviceName, authority, headerType, seed, extra, allowInsecure (or insecure).
     */
    fun buildStream(p: Map<String, String>, address: String, defaultSecurity: String = "none", vless: Boolean = false): JsonObject {
        val network = when (val t = (p["type"] ?: "tcp").lowercase().ifBlank { "tcp" }) {
            "raw" -> "tcp"
            "splithttp" -> "xhttp"
            "websocket" -> "ws"
            "mkcp" -> "kcp"
            "h2", "http" -> throw ParseException("HTTP/2 transport was removed from Xray (use XHTTP)")
            "quic" -> throw ParseException("QUIC transport was removed from Xray (use XHTTP H3)")
            else -> t
        }
        val security = (p["security"]?.lowercase()?.ifBlank { null } ?: defaultSecurity)
        val host = p["host"].orEmpty()
        val path = p["path"].orEmpty()
        val udpMasks = mutableListOf<JsonObject>()

        return buildJsonObject {
            put("network", network)
            when (network) {
                "xdrive" -> {
                    if (!vless || security !in listOf("none", "tls") || !p["flow"].isNullOrBlank())
                        throw ParseException("XDrive requires VLESS without flow or REALITY")
                    if (p["encryption"].isNullOrBlank() || p["encryption"].equals("none", true))
                        throw ParseException("XDrive requires VLESS encryption")
                    val drive = settingsObject(p["xdriveSettings"] ?: p["extra"], "XDrive")
                    val service = (drive["service"] as? JsonPrimitive)?.content
                    when (service) {
                        "google-drive", "Google Drive", "s3" -> {
                            if ((drive["remoteFolder"] as? JsonPrimitive)?.contentOrNull.isNullOrBlank())
                                throw ParseException("XDrive needs a remoteFolder")
                            val keys = drive["secrets"] as? JsonArray
                            val count = if (service == "s3") 2..3 else 3..3
                            if (keys == null || keys.size !in count || keys.any { (it as? JsonPrimitive)?.contentOrNull.isNullOrBlank() })
                                throw ParseException("Invalid XDrive secrets for $service")
                            if (service == "s3" && drive["s3"] !is JsonObject)
                                throw ParseException("Missing XDrive s3 settings")
                        }
                        "template" -> if (drive["template"] !is JsonObject)
                            throw ParseException("Missing XDrive template")
                        else -> throw ParseException("Choose google-drive, s3 or template in XDrive settings")
                    }
                    put("xdriveSettings", drive)
                }
                "tcp" -> {
                    if (p["headerType"].equals("http", true)) {
                        put("rawSettings", buildJsonObject {
                            put("header", buildJsonObject {
                                put("type", "http")
                                put("request", buildJsonObject {
                                    put("path", strArray(csv(path).ifEmpty { listOf("/") }))
                                    put("headers", buildJsonObject {
                                        if (host.isNotEmpty()) put("Host", strArray(csv(host)))
                                    })
                                })
                            })
                        })
                    }
                }
                "ws" -> put("wsSettings", buildJsonObject {
                    put("path", path.ifEmpty { "/" })
                    if (host.isNotEmpty()) put("host", host)
                })
                "httpupgrade" -> put("httpupgradeSettings", buildJsonObject {
                    put("path", path.ifEmpty { "/" })
                    if (host.isNotEmpty()) put("host", host)
                })
                "grpc" -> put("grpcSettings", buildJsonObject {
                    put("serviceName", p["serviceName"] ?: path.removePrefix("/"))
                    p["authority"]?.takeIf { it.isNotEmpty() }?.let { put("authority", it) }
                    if (p["mode"].equals("multi", true)) put("multiMode", true)
                })
                "xhttp" -> {
                    val extra = p["extra"]?.takeIf { it.isNotBlank() }?.let {
                        runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull()
                    }
                    put("xhttpSettings", buildJsonObject {
                        put("path", path.ifEmpty { "/" })
                        if (host.isNotEmpty()) put("host", host)
                        put("mode", p["mode"]?.ifBlank { null } ?: "auto")
                        extra?.forEach { (k, v) -> put(k, v) }
                    })
                }
                "kcp" -> {
                    put("kcpSettings", buildJsonObject { })
                    val header = p["headerType"]?.lowercase()?.let { if (it == "wechat-video") "wechat" else it }
                    if (!header.isNullOrEmpty() && header != "none") {
                        udpMasks += buildJsonObject {
                            put("type", "mkcp-legacy")
                            put("settings", buildJsonObject {
                                put("header", header)
                                if (header == "dns" && host.isNotEmpty()) put("value", host)
                            })
                        }
                    }
                    udpMasks += buildJsonObject {
                        put("type", "mkcp-legacy")
                        p["seed"]?.takeIf { it.isNotEmpty() }?.let { s ->
                            put("settings", buildJsonObject { put("value", s) })
                        }
                    }
                }
                else -> throw ParseException("Unknown transport type: $network")
            }

            when (security) {
                "tls" -> {
                    put("security", "tls")
                    put("tlsSettings", buildJsonObject {
                        val sni = p["sni"]?.ifBlank { null } ?: host.substringBefore(',').ifBlank { null }
                        sni?.let { put("serverName", it) }
                        p["fp"]?.takeIf { it.isNotBlank() }?.let { put("fingerprint", it) }
                        csv(p["alpn"]).takeIf { it.isNotEmpty() }?.let { put("alpn", strArray(it)) }
                        p["ech"]?.takeIf { it.isNotBlank() }?.let { put("echConfigList", it) }
                        p["pcs"]?.takeIf { it.isNotBlank() }?.let { put("pinnedPeerCertSha256", it) }
                        p["vcn"]?.takeIf { it.isNotBlank() }?.let { put("verifyPeerCertByName", it) }
                        if (insecure(p)) put("allowInsecure", true)
                    })
                }
                "reality" -> {
                    if (network !in listOf("tcp", "xhttp", "grpc"))
                        throw ParseException("REALITY only works with RAW, XHTTP or gRPC")
                    put("security", "reality")
                    put("realitySettings", buildJsonObject {
                        put("serverName", p["sni"]?.ifBlank { null } ?: address)
                        put("fingerprint", p["fp"]?.ifBlank { null } ?: "chrome")
                        put("password", p["pbk"]?.ifBlank { null } ?: throw ParseException("REALITY link is missing pbk (public key)"))
                        put("shortId", p["sid"].orEmpty())
                        p["spx"]?.takeIf { it.isNotBlank() }?.let { put("spiderX", it) }
                        p["pqv"]?.takeIf { it.isNotBlank() }?.let { put("mldsa65Verify", it) }
                    })
                }
                "none", "" -> put("security", "none")
                else -> throw ParseException("Unknown security: $security")
            }

            if (udpMasks.isNotEmpty()) {
                put("finalmask", buildJsonObject { put("udp", JsonArray(udpMasks)) })
            }
        }
    }

    private fun outbound(protocol: String, settings: JsonObject, stream: JsonObject) = buildJsonObject {
        put("tag", "proxy")
        put("protocol", protocol)
        put("settings", settings)
        put("streamSettings", stream)
    }

    // ------------------------------------------------------------------- VLESS

    private fun parseVless(link: String): ParsedLink {
        val u = parseUrl(link)
        val id = percentDecode(u.userInfo ?: throw ParseException("VLESS link is missing the user ID"))
        val settings = buildJsonObject {
            put("address", u.host)
            put("port", u.port)
            put("id", id)
            put("encryption", u.params["encryption"]?.ifBlank { null } ?: "none")
            u.params["flow"]?.takeIf { it.isNotBlank() }?.let { put("flow", it) }
        }
        val stream = buildStream(u.params, u.host, vless = true)
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "vless", u.host, u.port, outbound("vless", settings, stream))
    }

    // ------------------------------------------------------------------- VMess

    private fun parseVmess(link: String): ParsedLink {
        val body = link.substringAfter("://").substringBefore('#')
        val decoded = decodeBase64OrNull(body)
        if (decoded == null || !decoded.trimStart().startsWith("{")) {
            // newer URI format: vmess://uuid@host:port?type=...&security=...
            val u = parseUrl(link)
            val id = percentDecode(u.userInfo ?: throw ParseException("VMess link is missing the user ID"))
            val settings = buildJsonObject {
                put("address", u.host); put("port", u.port); put("id", id)
                put("security", u.params["encryption"]?.ifBlank { null } ?: "auto")
            }
            return ParsedLink(nameOr(u.fragment, u.host, u.port), "vmess", u.host, u.port,
                outbound("vmess", settings, buildStream(u.params, u.host)))
        }
        val o = json.parseToJsonElement(decoded).jsonObject
        fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val host = s("add").ifEmpty { throw ParseException("VMess link is missing the address") }
        val port = s("port").toIntOrNull() ?: 443
        val net = s("net").ifEmpty { "tcp" }
        val p = HashMap<String, String>()
        p["type"] = net
        p["security"] = s("tls").ifEmpty { "none" }
        p["sni"] = s("sni")
        p["fp"] = s("fp")
        p["alpn"] = s("alpn")
        p["host"] = s("host")
        p["path"] = s("path")
        p["pbk"] = s("pbk"); p["sid"] = s("sid"); p["spx"] = s("spx")
        p["allowInsecure"] = s("allowInsecure").ifEmpty { s("insecure") }
        when (net) {
            "grpc" -> { p["serviceName"] = s("path"); p["mode"] = s("type") ; p["authority"] = s("host") }
            "kcp", "mkcp" -> { p["headerType"] = s("type"); p["seed"] = s("path") }
            "xhttp", "splithttp" -> { p["mode"] = s("type") }
            else -> p["headerType"] = s("type")
        }
        val settings = buildJsonObject {
            put("address", host); put("port", port); put("id", s("id"))
            put("security", s("scy").ifEmpty { "auto" })
        }
        return ParsedLink(s("ps").ifEmpty { "$host:$port" }, "vmess", host, port,
            outbound("vmess", settings, buildStream(p, host)))
    }

    // ------------------------------------------------------------------ Trojan

    private fun parseTrojan(link: String): ParsedLink {
        val u = parseUrl(link)
        val password = percentDecode(u.userInfo ?: throw ParseException("Trojan link is missing the password"))
        val settings = buildJsonObject {
            put("address", u.host); put("port", u.port); put("password", password)
            u.params["flow"]?.takeIf { it.isNotBlank() }?.let { put("flow", it) }
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "trojan", u.host, u.port,
            outbound("trojan", settings, buildStream(u.params, u.host, defaultSecurity = "tls")))
    }

    // ------------------------------------------------------------- Shadowsocks

    private fun parseShadowsocks(link: String): ParsedLink {
        var body = link.substringAfter("://")
        val fragment = body.substringAfter('#', "").let { percentDecode(it) }
        body = body.substringBefore('#')
        val u: Url
        val method: String
        val password: String
        if ('@' in body.substringBefore('?')) {
            u = parseUrl("ss://$body")
            val ui = u.userInfo!!
            val plain = percentDecode(ui)
            val creds = if (':' in plain) plain else decodeBase64OrNull(ui) ?: throw ParseException("Bad Shadowsocks credentials")
            method = creds.substringBefore(':'); password = creds.substringAfter(':')
        } else {
            // legacy: ss://base64(method:password@host:port)
            val main = body.substringBefore('?').trimEnd('/')
            val decoded = decodeBase64OrNull(main) ?: throw ParseException("Bad Shadowsocks link")
            val query = body.substringAfter('?', "")
            u = parseUrl("ss://$decoded" + if (query.isNotEmpty()) "?$query" else "")
            val creds = u.userInfo ?: throw ParseException("Bad Shadowsocks link")
            method = creds.substringBefore(':'); password = creds.substringAfter(':')
        }
        if (u.params.containsKey("plugin")) {
            // Xray has no SIP003 plugins; simple-obfs http is equal to an HTTP header on RAW
            val plugin = u.params["plugin"].orEmpty()
            if (!plugin.contains("obfs=http")) throw ParseException("Shadowsocks plugins are not supported by Xray")
        }
        val settings = buildJsonObject {
            put("address", u.host); put("port", u.port)
            put("method", method.lowercase()); put("password", password)
        }
        val p = HashMap(u.params)
        p["plugin"]?.takeIf { it.contains("obfs=http") }?.let { plugin ->
            p["type"] = "tcp"; p["headerType"] = "http"
            plugin.split(';').firstOrNull { it.startsWith("obfs-host=") }?.let { p["host"] = it.substringAfter('=') }
        }
        return ParsedLink(nameOr(fragment, u.host, u.port), "shadowsocks", u.host, u.port,
            outbound("shadowsocks", settings, buildStream(p, u.host)))
    }

    // --------------------------------------------------------------- MASQUE

    private fun settingsObject(raw: String?, label: String): JsonObject =
        runCatching { Json.parseToJsonElement(raw.orEmpty()).jsonObject }.getOrNull()
            ?: throw ParseException("$label settings must be a JSON object")

    private fun parseMasque(link: String): ParsedLink {
        val u = parseUrl(link)
        val p = u.params
        val alpn = p["alpn"].orEmpty().ifBlank { "h3" }
        if (alpn !in listOf("h2", "h3") || (p["security"] ?: "tls") != "tls")
            throw ParseException("MASQUE requires TLS with h2 or h3")
        val path = p["path"] ?: percentDecode(u.path)
        if (path.isNotEmpty() && !path.startsWith("/")) throw ParseException("MASQUE path must start with /")
        val extra = p["extra"]?.let { settingsObject(it, "MASQUE") }
        val opts = buildJsonObject {
            extra?.let { options ->
                options.forEach { (k, v) ->
                    if (k !in listOf("headers", "warp", "xmux")) throw ParseException("Unsupported MASQUE option")
                    put(k, v)
                }
            }
            u.userInfo?.let {
                if (extra?.containsKey("warp") == true || ':' !in it) throw ParseException("Use user:password or WARP credentials")
                put("user", percentDecode(it.substringBefore(':')))
                put("pass", percentDecode(it.substringAfter(':')))
            }
            p["host"]?.takeIf { it.isNotBlank() }?.let { put("host", it) }
            if (path.isNotBlank()) put("path", path)
        }
        val settings = buildJsonObject {
            put("address", u.host)
            put("port", u.port)
            csv(p["remoteDNS"]).takeIf { it.isNotEmpty() }?.let { put("remoteDNS", strArray(it)) }
        }
        val tls = buildStream(p + mapOf("type" to "tcp", "alpn" to alpn), u.host, "tls")
        val stream = buildJsonObject {
            put("network", "masque")
            put("security", "tls")
            put("tlsSettings", tls.getValue("tlsSettings"))
            put("masqueSettings", opts)
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "masque", u.host, u.port, outbound("masque", settings, stream))
    }

    // --------------------------------------------------------------- Hysteria2
    private fun parseHysteria2(link: String): ParsedLink {
        val u = parseUrl(link)
        val auth = percentDecode(u.userInfo.orEmpty())
        val p = u.params
        val settings = buildJsonObject {
            put("version", 2); put("address", u.host); put("port", u.port)
        }
        val udpMasks = mutableListOf<JsonObject>()
        when (p["obfs"]?.lowercase()) {
            null, "", "none" -> {}
            "salamander" -> udpMasks += buildJsonObject {
                put("type", "salamander")
                put("settings", buildJsonObject { put("password", p["obfs-password"].orEmpty()) })
            }
            else -> throw ParseException("Unsupported Hysteria2 obfs: ${p["obfs"]}")
        }
        p["mport"]?.takeIf { it.isNotBlank() }?.let { ports ->
            udpMasks += buildJsonObject {
                put("type", "udphop")
                put("settings", buildJsonObject { put("mode", "intervalRemote"); put("interval", 30); put("remotePorts", ports) })
            }
        }
        val stream = buildJsonObject {
            put("network", "hysteria")
            put("hysteriaSettings", buildJsonObject { put("version", 2); put("auth", auth) })
            put("security", "tls")
            put("tlsSettings", buildJsonObject {
                put("serverName", p["sni"]?.ifBlank { null } ?: u.host)
                put("alpn", strArray(csv(p["alpn"]).ifEmpty { listOf("h3") }))
                (p["pinSHA256"] ?: p["pcs"])?.takeIf { it.isNotBlank() }?.let { put("pinnedPeerCertSha256", it) }
                p["ech"]?.takeIf { it.isNotBlank() }?.let { put("echConfigList", it) }
                if (insecure(p)) put("allowInsecure", true)
            })
            if (udpMasks.isNotEmpty()) put("finalmask", buildJsonObject { put("udp", JsonArray(udpMasks)) })
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "hysteria2", u.host, u.port, outbound("hysteria", settings, stream))
    }

    // --------------------------------------------------------------- WireGuard

    private fun parseWireguard(link: String): ParsedLink {
        val u = parseUrl(link, defaultPort = 51820)
        val p = u.params
        val secret = percentDecode(u.userInfo ?: p["privatekey"] ?: throw ParseException("WireGuard link is missing the private key"))
        val endpointHost = if (':' in u.host) "[${u.host}]" else u.host
        val settings = buildJsonObject {
            put("secretKey", secret)
            put("address", strArray(csv(p["address"] ?: p["ip"]).ifEmpty { listOf("10.0.0.2/32") }))
            put("peers", buildJsonArray {
                add(buildJsonObject {
                    put("publicKey", p["publickey"] ?: p["publicKey"] ?: throw ParseException("WireGuard link is missing publickey"))
                    put("endpoint", "$endpointHost:${u.port}")
                    (p["presharedkey"] ?: p["preSharedKey"])?.takeIf { it.isNotBlank() }?.let { put("preSharedKey", it) }
                    p["keepalive"]?.toIntOrNull()?.let { put("keepAlive", it) }
                })
            })
            p["mtu"]?.toIntOrNull()?.let { put("mtu", it) }
            csv(p["reserved"]).mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }?.let { r ->
                put("reserved", buildJsonArray { r.forEach { add(JsonPrimitive(it)) } })
            }
            put("noKernelTun", true)
        }
        val ob = buildJsonObject {
            put("tag", "proxy"); put("protocol", "wireguard"); put("settings", settings)
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "wireguard", u.host, u.port, ob)
    }

    // ------------------------------------------------------------ SOCKS / HTTP

    private fun creds(userInfo: String?): Pair<String, String>? {
        if (userInfo.isNullOrEmpty()) return null
        val plain = percentDecode(userInfo)
        val c = if (':' in plain) plain else decodeBase64OrNull(userInfo) ?: plain
        return c.substringBefore(':') to c.substringAfter(':', "")
    }

    private fun parseSocks(link: String): ParsedLink {
        val u = parseUrl(link, defaultPort = 1080)
        val c = creds(u.userInfo)
        val settings = buildJsonObject {
            put("address", u.host); put("port", u.port)
            c?.let { put("user", it.first); put("pass", it.second) }
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "socks", u.host, u.port,
            outbound("socks", settings, buildStream(u.params, u.host)))
    }

    private fun parseHttp(link: String): ParsedLink {
        val tls = link.lowercase().startsWith("https")
        val u = parseUrl(link, defaultPort = if (tls) 443 else 80)
        val c = creds(u.userInfo)
        val settings = buildJsonObject {
            put("address", u.host); put("port", u.port)
            c?.let { put("user", it.first); put("pass", it.second) }
        }
        return ParsedLink(nameOr(u.fragment, u.host, u.port), "http", u.host, u.port,
            outbound("http", settings, buildStream(u.params, u.host, defaultSecurity = if (tls) "tls" else "none")))
    }
}
