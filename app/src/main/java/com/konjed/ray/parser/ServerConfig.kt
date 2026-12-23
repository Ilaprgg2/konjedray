package com.konjed.ray.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.util.Base64

/**
 * Every setting the edit form can change. A config always round-trips through a standard
 * share link: [toLink] builds the link and [LinkParser] turns it into Xray JSON, so the
 * editor, sharing and importing all use the same, tested conversion.
 */
@Serializable
data class ServerConfig(
    val proto: String = "vless",
    val title: String = "",
    val host: String = "",
    val port: String = "443",
    val secret: String = "",          // UUID / password / private key
    val user: String = "",            // socks/http username
    val encryption: String = "",      // vless encryption (empty = none)
    val flow: String = "",
    val vmsec: String = "auto",
    val method: String = "2022-blake3-aes-128-gcm",
    val transport: String = "raw",    // raw ws grpc xhttp httpupgrade kcp
    val header: String = "none",      // raw: none/http
    val hostHdr: String = "",
    val path: String = "",            // path, or gRPC service name
    val authority: String = "",
    val multi: Boolean = false,
    val xmode: String = "auto",
    val extra: String = "",
    val kcpHeader: String = "none",
    val seed: String = "",
    val sec: String = "tls",          // none tls reality
    val sni: String = "",
    val fp: String = "chrome",
    val alpn: String = "",
    val ech: String = "",
    val pcs: String = "",
    val insecure: Boolean = false,    // accept any TLS certificate
    val pbk: String = "",
    val sid: String = "",
    val spx: String = "",
    val pqv: String = "",
    val obfs: String = "",
    val obfsPass: String = "",
    val hop: String = "",
    val driveSettings: String = "",
    val warpEnabled: Boolean = false,
    val warpPrivate: String = "",
    val warpPublic: String = "",
    val warpV4: String = "",
    val warpV6: String = "",
    val masqueOptions: String = "",
    val remoteDNS: String = "",
    val wgPub: String = "",
    val wgPsk: String = "",
    val wgAddr: String = "",
    val wgRes: String = "",
    val wgMtu: String = "",
) {
    val streamy get() = proto in listOf("vless", "vmess", "trojan", "shadowsocks")

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun hostPort(): String = (if (':' in host && !host.startsWith("[")) "[$host]" else host) + ":" + port.trim()

    private fun streamParams(): LinkedHashMap<String, String> {
        val p = LinkedHashMap<String, String>()
        if (!streamy && proto != "masque") return p
        p["type"] = when (transport) { "raw" -> "tcp"; else -> transport }
        when (transport) {
            "xdrive" -> p["xdriveSettings"] = driveSettings
            "raw" -> if (header == "http") {
                p["headerType"] = "http"; if (hostHdr.isNotBlank()) p["host"] = hostHdr; if (path.isNotBlank()) p["path"] = path
            }
            "ws", "httpupgrade" -> { if (path.isNotBlank()) p["path"] = path; if (hostHdr.isNotBlank()) p["host"] = hostHdr }
            "grpc" -> {
                p["serviceName"] = path; if (authority.isNotBlank()) p["authority"] = authority
                p["mode"] = if (multi) "multi" else "gun"
            }
            "xhttp" -> {
                if (path.isNotBlank()) p["path"] = path; if (hostHdr.isNotBlank()) p["host"] = hostHdr
                p["mode"] = xmode.ifBlank { "auto" }; if (extra.isNotBlank()) p["extra"] = extra
            }
            "kcp" -> { if (kcpHeader != "none") p["headerType"] = kcpHeader; if (seed.isNotBlank()) p["seed"] = seed }
        }
        if (proto == "shadowsocks") return p
        p["security"] = sec
        if (sec == "tls" || sec == "reality") {
            if (sni.isNotBlank()) p["sni"] = sni
            if (fp.isNotBlank()) p["fp"] = fp
        }
        if (sec == "tls") {
            if (alpn.isNotBlank()) p["alpn"] = alpn.replace(" ", "")
            if (ech.isNotBlank()) p["ech"] = ech
            if (pcs.isNotBlank()) p["pcs"] = pcs
            if (insecure) { p["allowInsecure"] = "1"; p["insecure"] = "1" } // apps read one or the other
        }
        if (sec == "reality") {
            p["pbk"] = pbk; p["sid"] = sid
            if (spx.isNotBlank()) p["spx"] = spx
            if (pqv.isNotBlank()) p["pqv"] = pqv
        }
        return p
    }

    private fun query(p: Map<String, String>) =
        if (p.isEmpty()) "" else "?" + p.entries.joinToString("&") { "${it.key}=${enc(it.value)}" }

    private fun frag() = if (title.isBlank()) "" else "#" + enc(title)

    /** Builds the standard share link for this config. */
    fun toLink(): String = when (proto) {
        "vless" -> {
            val p = LinkedHashMap<String, String>()
            p["encryption"] = encryption.ifBlank { "none" }
            if (flow.isNotBlank() && transport == "raw") p["flow"] = flow
            p.putAll(streamParams())
            "vless://${enc(secret)}@${hostPort()}${query(p)}${frag()}"
        }
        "trojan" -> {
            val p = LinkedHashMap<String, String>()
            p.putAll(streamParams())
            "trojan://${enc(secret)}@${hostPort()}${query(p)}${frag()}"
        }
        "vmess" -> {
            val o = buildJsonObject {
                put("v", "2"); put("ps", title); put("add", host); put("port", port.trim()); put("id", secret)
                put("aid", "0"); put("scy", vmsec)
                put("net", if (transport == "raw") "tcp" else transport)
                when (transport) {
                    "raw" -> { put("type", if (header == "http") "http" else "none"); put("host", hostHdr); put("path", path) }
                    "grpc" -> { put("type", if (multi) "multi" else "gun"); put("host", authority); put("path", path) }
                    "kcp" -> { put("type", kcpHeader); put("path", seed) }
                    "xhttp" -> { put("type", xmode); put("host", hostHdr); put("path", path) }
                    else -> { put("type", "none"); put("host", hostHdr); put("path", path) }
                }
                put("tls", if (sec == "none") "" else sec)
                put("sni", sni); put("alpn", if (sec == "tls") alpn.replace(" ", "") else ""); put("fp", fp)
                if (sec == "tls" && insecure) { put("allowInsecure", "1"); put("insecure", "1") }
                if (sec == "reality") { put("pbk", pbk); put("sid", sid); put("spx", spx) }
            }
            "vmess://" + Base64.getEncoder().encodeToString(Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), o).toByteArray())
        }
        "shadowsocks" -> {
            val userInfo = if (method.startsWith("2022-")) enc("$method:$secret")
            else Base64.getUrlEncoder().withoutPadding().encodeToString("$method:$secret".toByteArray())
            val p = if (transport == "raw" && header == "none") emptyMap() else streamParams()
            "ss://$userInfo@${hostPort()}${query(p)}${frag()}"
        }
        "masque" -> {
            val p = copy(transport = "masque", sec = "tls").streamParams()
            p.remove("type")
            p["alpn"] = alpn.ifBlank { "h3" }
            if (hostHdr.isNotBlank()) p["host"] = hostHdr
            if (path.isNotBlank()) p["path"] = path
            if (remoteDNS.isNotBlank()) p["remoteDNS"] = remoteDNS
            warpOptions().takeIf { it.isNotBlank() }?.let { p["extra"] = it }
            val auth = if (user.isEmpty() && secret.isEmpty()) "" else "${enc(user)}:${enc(secret)}@"
            "masque://$auth${hostPort()}${query(p)}${frag()}"
        }
        "hysteria2" -> {
            val p = LinkedHashMap<String, String>()
            if (sni.isNotBlank()) p["sni"] = sni
            if (obfs == "salamander") { p["obfs"] = "salamander"; p["obfs-password"] = obfsPass }
            if (alpn.isNotBlank()) p["alpn"] = alpn.replace(" ", "")
            if (hop.isNotBlank()) p["mport"] = hop
            if (pcs.isNotBlank()) p["pinSHA256"] = pcs
            if (insecure) p["insecure"] = "1"
            if (ech.isNotBlank()) p["ech"] = ech
            "hysteria2://${enc(secret)}@${hostPort()}/${query(p)}${frag()}"
        }
        "wireguard" -> {
            val p = LinkedHashMap<String, String>()
            p["publickey"] = wgPub
            if (wgPsk.isNotBlank()) p["presharedkey"] = wgPsk
            if (wgAddr.isNotBlank()) p["address"] = wgAddr.replace(" ", "")
            if (wgRes.isNotBlank()) p["reserved"] = wgRes.replace(" ", "")
            if (wgMtu.isNotBlank()) p["mtu"] = wgMtu
            "wireguard://${enc(secret)}@${hostPort()}${query(p)}${frag()}"
        }
        "socks" -> {
            val ui = if (user.isBlank() && secret.isBlank()) "" else
                Base64.getUrlEncoder().withoutPadding().encodeToString("$user:$secret".toByteArray()) + "@"
            "socks://$ui${hostPort()}${frag()}"
        }
        "http" -> {
            val ui = if (user.isBlank() && secret.isBlank()) "" else "${enc(user)}:${enc(secret)}@"
            "http://$ui${hostPort()}${frag()}"
        }
        else -> throw ParseException("Unknown protocol $proto")
    }

    /** Checks required fields; returns a message for the first problem, or null. */
    fun problem(): String? = when {
        host.isBlank() -> "Address is empty"
        port.trim().toIntOrNull()?.let { it in 1..65535 } != true -> "Port must be 1–65535"
        proto in listOf("vless", "vmess") && secret.isBlank() -> "UUID is empty"
        proto in listOf("trojan", "shadowsocks", "hysteria2") && secret.isBlank() -> "Password is empty"
        proto == "masque" && warpEnabled -> runCatching { warpOptions() }.exceptionOrNull()?.message
        proto == "wireguard" && (secret.isBlank() || wgPub.isBlank()) -> "Private key and peer public key are needed"
        streamy && proto != "shadowsocks" && sec == "reality" && pbk.isBlank() -> "REALITY needs a public key"
        else -> null
    }

    companion object {
        private fun normType(t: String?) = when ((t ?: "tcp").lowercase().ifBlank { "tcp" }) {
            "tcp", "raw" -> "raw"; "splithttp" -> "xhttp"; "websocket" -> "ws"; "mkcp" -> "kcp"; else -> t!!.lowercase()
        }

        private fun ServerConfig.withStream(p: Map<String, String>, defaultSec: String): ServerConfig {
            val tr = normType(p["type"])
            var c = copy(transport = tr, sec = p["security"]?.lowercase()?.ifBlank { null } ?: defaultSec,
                sni = p["sni"].orEmpty(), fp = p["fp"].orEmpty(), alpn = p["alpn"].orEmpty(), ech = p["ech"].orEmpty(),
                pcs = p["pcs"].orEmpty(), pbk = p["pbk"].orEmpty(), sid = p["sid"].orEmpty(), spx = p["spx"].orEmpty(),
                pqv = p["pqv"].orEmpty(), insecure = LinkParser.insecure(p), hostHdr = p["host"].orEmpty(), path = p["path"].orEmpty())
            c = when (tr) {
                "raw" -> c.copy(header = if (p["headerType"].equals("http", true)) "http" else "none")
                "grpc" -> c.copy(path = p["serviceName"] ?: p["path"].orEmpty(), authority = p["authority"].orEmpty(),
                    multi = p["mode"].equals("multi", true), hostHdr = "")
                "xdrive" -> c.copy(driveSettings = (p["xdriveSettings"] ?: p["extra"]).orEmpty())
                "xhttp" -> c.copy(xmode = p["mode"]?.ifBlank { null } ?: "auto", extra = p["extra"].orEmpty())
                "kcp" -> c.copy(kcpHeader = p["headerType"]?.ifBlank { null } ?: "none", seed = p["seed"].orEmpty(), hostHdr = "", path = "")
                else -> c
            }
            return c
        }

        /** Reads a share link into editable fields. */
        fun fromLink(link: String): ServerConfig {
            val l = link.trim()
            val parsed = LinkParser.parse(l) // validates and gives the display name
            val scheme = l.substringBefore("://").lowercase()
            return when (scheme) {
                "vless" -> {
                    val u = LinkParser.parseUrl(l)
                    ServerConfig(proto = "vless", title = parsed.name, host = u.host, port = u.port.toString(),
                        secret = LinkParser.percentDecode(u.userInfo.orEmpty()),
                        encryption = u.params["encryption"]?.takeIf { it != "none" }.orEmpty(),
                        flow = u.params["flow"].orEmpty()).withStream(u.params, "none")
                }
                "trojan" -> {
                    val u = LinkParser.parseUrl(l)
                    ServerConfig(proto = "trojan", title = parsed.name, host = u.host, port = u.port.toString(),
                        secret = LinkParser.percentDecode(u.userInfo.orEmpty())).withStream(u.params, "tls")
                }
                "vmess" -> {
                    val body = l.substringAfter("://").substringBefore('#')
                    val dec = LinkParser.decodeBase64OrNull(body)
                    if (dec == null || !dec.trimStart().startsWith("{")) {
                        val u = LinkParser.parseUrl(l)
                        ServerConfig(proto = "vmess", title = parsed.name, host = u.host, port = u.port.toString(),
                            secret = LinkParser.percentDecode(u.userInfo.orEmpty()),
                            vmsec = u.params["encryption"]?.ifBlank { null } ?: "auto").withStream(u.params, "none")
                    } else {
                        val o = Json.parseToJsonElement(dec).jsonObject
                        fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                        val net = normType(s("net"))
                        val p = HashMap<String, String>()
                        p["type"] = net; p["security"] = s("tls").ifEmpty { "none" }
                        p["sni"] = s("sni"); p["fp"] = s("fp"); p["alpn"] = s("alpn"); p["host"] = s("host"); p["path"] = s("path")
                        p["pbk"] = s("pbk"); p["sid"] = s("sid"); p["spx"] = s("spx")
                        p["allowInsecure"] = s("allowInsecure").ifEmpty { s("insecure") }
                        when (net) {
                            "grpc" -> { p["serviceName"] = s("path"); p["mode"] = s("type"); p["authority"] = s("host") }
                            "kcp" -> { p["headerType"] = s("type"); p["seed"] = s("path") }
                            "xhttp" -> p["mode"] = s("type")
                            else -> p["headerType"] = s("type")
                        }
                        ServerConfig(proto = "vmess", title = parsed.name, host = s("add"), port = s("port").ifEmpty { "443" },
                            secret = s("id"), vmsec = s("scy").ifEmpty { "auto" }).withStream(p, "none")
                    }
                }
                "ss" -> {
                    val ob = parsed.outbound["settings"]!!.jsonObject
                    val st = parsed.outbound["streamSettings"]!!.jsonObject
                    val method = ob["method"]!!.jsonPrimitive().content
                    val pass = ob["password"]!!.jsonPrimitive().content
                    val q = l.substringAfter('?', "").substringBefore('#')
                    val params = LinkedHashMap<String, String>()
                    if (q.isNotEmpty()) q.split('&').filter { it.isNotEmpty() }.forEach {
                        params[LinkParser.percentDecode(it.substringBefore('='))] = LinkParser.percentDecode(it.substringAfter('=', ""))
                    }
                    var c = ServerConfig(proto = "shadowsocks", title = parsed.name, host = parsed.address, port = parsed.port.toString(),
                        secret = pass, method = method, sec = "none")
                    val hdr = st["rawSettings"]?.jsonObject?.get("header")
                    c = if (params.containsKey("type")) c.withStream(params, "none").copy(sec = "none")
                    else if (hdr != null) {
                        val req = hdr.jsonObject["request"]?.jsonObject
                        c.copy(header = "http",
                            hostHdr = req?.get("headers")?.jsonObject?.get("Host")?.let { (it as kotlinx.serialization.json.JsonArray).joinToString(",") { e -> e.jsonPrimitive().content } }.orEmpty(),
                            path = req?.get("path")?.let { (it as kotlinx.serialization.json.JsonArray).joinToString(",") { e -> e.jsonPrimitive().content } }.orEmpty())
                    } else c
                    c
                }
                "masque" -> {
                    val u = LinkParser.parseUrl(l)
                    val p = u.params
                    val auth = u.userInfo.orEmpty()
                    ServerConfig(proto = "masque", title = parsed.name, host = u.host, port = u.port.toString(),
                        user = LinkParser.percentDecode(auth.substringBefore(':')),
                        secret = LinkParser.percentDecode(auth.substringAfter(':', "")),
                        remoteDNS = p["remoteDNS"].orEmpty(), masqueOptions = p["extra"].orEmpty())
                        .withStream(p + ("type" to "raw"), "tls")
                        .copy(path = p["path"] ?: LinkParser.percentDecode(u.path), alpn = p["alpn"] ?: "h3").expandWarp()
                }
                "hysteria2", "hy2" -> {
                    val u = LinkParser.parseUrl(l)
                    val p = u.params
                    ServerConfig(proto = "hysteria2", title = parsed.name, host = u.host, port = u.port.toString(),
                        secret = LinkParser.percentDecode(u.userInfo.orEmpty()), sec = "tls",
                        sni = p["sni"].orEmpty(), alpn = p["alpn"].orEmpty(), obfs = p["obfs"]?.lowercase()?.takeIf { it == "salamander" }.orEmpty(),
                        obfsPass = p["obfs-password"].orEmpty(), hop = p["mport"].orEmpty(), pcs = (p["pinSHA256"] ?: p["pcs"]).orEmpty(),
                        ech = p["ech"].orEmpty(), insecure = LinkParser.insecure(p), fp = "")
                }
                "wireguard", "wg" -> {
                    val u = LinkParser.parseUrl(l, 51820)
                    val p = u.params
                    ServerConfig(proto = "wireguard", title = parsed.name, host = u.host, port = u.port.toString(),
                        secret = LinkParser.percentDecode(u.userInfo ?: p["privatekey"].orEmpty()),
                        wgPub = (p["publickey"] ?: p["publicKey"]).orEmpty(), wgPsk = (p["presharedkey"] ?: p["preSharedKey"]).orEmpty(),
                        wgAddr = (p["address"] ?: p["ip"]).orEmpty(), wgRes = p["reserved"].orEmpty(), wgMtu = p["mtu"].orEmpty(), sec = "none")
                }
                "socks", "socks5", "http", "https" -> {
                    val s = parsed.outbound["settings"]!!.jsonObject
                    ServerConfig(proto = if (scheme.startsWith("socks")) "socks" else "http", title = parsed.name,
                        host = parsed.address, port = parsed.port.toString(),
                        user = (s["user"] as? JsonPrimitive)?.content.orEmpty(), secret = (s["pass"] as? JsonPrimitive)?.content.orEmpty(), sec = "none")
                }
                else -> throw ParseException("Unsupported link")
            }
        }

        private fun kotlinx.serialization.json.JsonElement.jsonPrimitive() = this as JsonPrimitive
    }
}
