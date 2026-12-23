package com.konjed.ray.ui

import com.konjed.ray.parser.ServerConfig
import com.konjed.ray.parser.toggleWarp

/** One row of the edit form. */
sealed interface Field {
    val key: String
    data class Section(val label: String) : Field { override val key = "§$label" }
    data class Text(override val key: String, val label: String, val mono: Boolean = false, val placeholder: String = "", val number: Boolean = false) : Field
    data class Select(override val key: String, val label: String, val options: List<Pair<String, String>>) : Field
    data class Toggle(override val key: String, val label: String, val hint: String = "") : Field
}

object FieldOptions {
    val proto = listOf("vless" to "VLESS", "vmess" to "VMess", "trojan" to "Trojan", "shadowsocks" to "Shadowsocks",
        "masque" to "MASQUE", "hysteria2" to "Hysteria2", "wireguard" to "WireGuard", "socks" to "SOCKS", "http" to "HTTP")
    val transport = listOf("raw" to "RAW (TCP)", "ws" to "WebSocket", "grpc" to "gRPC", "xhttp" to "XHTTP",
        "httpupgrade" to "HTTPUpgrade", "kcp" to "mKCP")
    val flow = listOf("" to t("None"), "xtls-rprx-vision" to "xtls-rprx-vision", "xtls-rprx-vision-udp443" to "xtls-rprx-vision-udp443")
    val vmsec = listOf("auto", "aes-128-gcm", "chacha20-poly1305", "none", "zero").map { it to it }
    val method = listOf("2022-blake3-aes-128-gcm", "2022-blake3-aes-256-gcm", "2022-blake3-chacha20-poly1305",
        "aes-128-gcm", "aes-256-gcm", "chacha20-ietf-poly1305", "xchacha20-ietf-poly1305").map { it to it }
    val header = listOf("none" to t("None"), "http" to "HTTP")
    val xmode = listOf("auto", "packet-up", "stream-up", "stream-one").map { it to it }
    val kcpHeader = listOf("none", "srtp", "utp", "wechat-video", "dtls", "wireguard", "dns").map { it to it }
    val sec = listOf("none" to t("None"), "tls" to "TLS", "reality" to "REALITY")
    val fp = listOf("chrome" to "Chrome", "firefox" to "Firefox", "safari" to "Safari", "ios" to "iOS", "android" to "Android",
        "edge" to "Edge", "360" to "360", "qq" to "QQ", "random" to t("Random"), "randomized" to t("Randomized"), "" to t("None"))
    val alpn = listOf("" to t("None"), "h3" to "h3", "h2" to "h2", "http/1.1" to "http/1.1",
        "h3,h2,http/1.1" to "h3,h2,http/1.1", "h3,h2" to "h3,h2", "h2,http/1.1" to "h2,http/1.1")
    val obfs = listOf("" to t("None"), "salamander" to "Salamander")
    val protoLabel = mapOf("vless" to "VLESS", "vmess" to "VMESS", "trojan" to "TROJAN", "shadowsocks" to "SS",
        "masque" to "MASQUE", "hysteria2" to "HY2", "wireguard" to "WG", "socks" to "SOCKS", "http" to "HTTP", "custom" to "JSON", "chain" to "CHAIN")
}

/** Which settings to show for this config — mirrors the design's schema. */
fun schema(d: ServerConfig, adding: Boolean): List<Field> {
    val f = mutableListOf<Field>()
    fun t(k: String, l: String, mono: Boolean = false, ph: String = "", num: Boolean = false) { f += Field.Text(k, l, mono, ph, num) }
    fun s(k: String, l: String, o: List<Pair<String, String>>) { f += Field.Select(k, l, o) }
    val p = d.proto
    if (adding) s("proto", t("PROTOCOL"), FieldOptions.proto)
    t("title", t("NAME"), ph = t("My server")); t("host", t("ADDRESS"), ph = "example.com"); t("port", t("PORT"), num = true)
    when (p) {
        "vless" -> { t("secret", "UUID", mono = true); t("encryption", t("ENCRYPTION"), mono = true, ph = "none") }
        "vmess" -> { t("secret", "UUID", mono = true); s("vmsec", t("CIPHER"), FieldOptions.vmsec) }
        "trojan" -> t("secret", t("PASSWORD"))
        "shadowsocks" -> { s("method", t("METHOD"), FieldOptions.method); t("secret", t("PASSWORD")) }
        "socks", "http" -> { t("user", t("USERNAME"), ph = "optional"); t("secret", t("PASSWORD"), ph = "optional") }
        "masque" -> {
            f += Field.Section("MASQUE · Newest")
            f += Field.Toggle("warpEnabled", "Cloudflare WARP", "Use a registered WARP device")
            if (d.warpEnabled) {
                t("warpPrivate", "WARP PRIVATE KEY", mono = true)
                t("warpPublic", "ENDPOINT PUBLIC KEY", mono = true)
                t("warpV4", "TUNNEL IPv4", ph = "172.16.0.2/32")
                t("warpV6", "TUNNEL IPv6", ph = "optional, /128")
            } else {
                t("user", t("USERNAME"), ph = "optional")
                t("secret", t("PASSWORD"), ph = "optional")
            }
            t("hostHdr", t("HOST"), ph = "optional")
            t("path", t("PATH"), ph = "optional")
            t("remoteDNS", "REMOTE DNS", ph = "1.1.1.1, 9.9.9.9")
            t("masqueOptions", if (d.warpEnabled) "HEADERS / XMUX (JSON)" else "HEADERS / WARP / XMUX (JSON)", mono = true, ph = "{ }")
        }
        "hysteria2" -> {
            t("secret", t("AUTH PASSWORD")); s("obfs", t("OBFUSCATION"), FieldOptions.obfs)
            if (d.obfs.isNotBlank()) t("obfsPass", t("OBFS PASSWORD")); t("hop", t("PORT HOPPING"), ph = "e.g. 20000-30000")
        }
        "wireguard" -> {
            t("secret", t("PRIVATE KEY"), mono = true); t("wgPub", t("PEER PUBLIC KEY"), mono = true)
            t("wgPsk", t("PRE-SHARED KEY"), mono = true, ph = "optional"); t("wgAddr", t("LOCAL ADDRESSES"), ph = "10.0.0.2/32, fd00::2/128")
            t("wgRes", t("RESERVED"), ph = "e.g. 1,2,3"); t("wgMtu", "MTU", ph = "1420", num = true)
        }
    }
    if (d.streamy) {
        f += Field.Section(t("Transport")); s("transport", t("TRANSPORT"), if (p == "vless") FieldOptions.transport + ("xdrive" to "XDrive") else FieldOptions.transport)
        when (d.transport) {
            "raw" -> { s("header", t("HEADER"), FieldOptions.header); if (d.header == "http") { t("hostHdr", t("HOST")); t("path", t("PATH"), ph = "/") } }
            "ws", "httpupgrade" -> { t("path", t("PATH"), ph = "/"); t("hostHdr", t("HOST"), ph = "optional") }
            "grpc" -> { t("path", t("SERVICE NAME")); t("authority", t("AUTHORITY"), ph = "optional"); f += Field.Toggle("multi", t("Multi mode")) }
            "xdrive" -> t("driveSettings", "XDRIVE SETTINGS (JSON)", mono = true, ph = """{"service":"s3","remoteFolder":"konjed","s3":{},"secrets":[]}""")
            "xhttp" -> { t("path", t("PATH"), ph = "/"); t("hostHdr", t("HOST"), ph = "optional"); s("xmode", t("MODE"), FieldOptions.xmode); t("extra", t("EXTRA (JSON)"), mono = true, ph = "{ }") }
            "kcp" -> { s("kcpHeader", t("HEADER"), FieldOptions.kcpHeader); t("seed", t("SEED"), ph = "optional") }
        }
        if (p == "vless" && d.transport == "raw") s("flow", t("FLOW"), FieldOptions.flow)
    }
    if (d.streamy && p != "shadowsocks") { f += Field.Section(t("Security")); s("sec", t("SECURITY"), FieldOptions.sec.filterNot { d.transport == "xdrive" && it.first == "reality" }) }
    if (p == "hysteria2" || p == "masque") f += Field.Section("TLS")
    val tls = (d.streamy && p != "shadowsocks" && d.sec == "tls") || p == "hysteria2" || p == "masque"
    val rea = d.streamy && p != "shadowsocks" && d.sec == "reality"
    if (tls || rea) { t("sni", "SNI (SERVER NAME)"); if (p != "hysteria2" && (p != "masque" || d.alpn == "h2")) s("fp", t("FINGERPRINT"), FieldOptions.fp) }
    if (tls) { s("alpn", "ALPN", if (p == "masque") listOf("h3" to "HTTP/3", "h2" to "HTTP/2") else FieldOptions.alpn); t("ech", "ECH CONFIG", mono = true, ph = "optional"); t("pcs", "PINNED CERT SHA-256", mono = true, ph = "optional")
        // a pinned certificate is stricter, so there the switch would do nothing
        if (d.pcs.isBlank() && d.transport != "xdrive" && p != "masque") f += Field.Toggle("insecure", t("Allow insecure"), t("Accepts any certificate, even a self-signed or expired one. Only use it for servers you trust.")) }
    if (rea) { t("pbk", t("PUBLIC KEY"), mono = true); t("sid", "SHORT ID", mono = true); t("spx", "SPIDER X", ph = "/"); t("pqv", "ML-DSA-65 VERIFY", mono = true, ph = "optional") }
    return f
}

fun ServerConfig.get(key: String): String = when (key) {
    "warpEnabled" -> warpEnabled.toString()
    "warpPrivate" -> warpPrivate; "warpPublic" -> warpPublic
    "warpV4" -> warpV4; "warpV6" -> warpV6
    "driveSettings" -> driveSettings; "masqueOptions" -> masqueOptions; "remoteDNS" -> remoteDNS
    "proto" -> proto; "title" -> title; "host" -> host; "port" -> port; "secret" -> secret; "user" -> user
    "encryption" -> encryption; "flow" -> flow; "vmsec" -> vmsec; "method" -> method; "transport" -> transport
    "header" -> header; "hostHdr" -> hostHdr; "path" -> path; "authority" -> authority; "multi" -> multi.toString()
    "xmode" -> xmode; "extra" -> extra; "kcpHeader" -> kcpHeader; "seed" -> seed; "sec" -> sec; "sni" -> sni; "fp" -> fp
    "alpn" -> alpn.replace(" ", ""); "ech" -> ech; "pcs" -> pcs; "insecure" -> insecure.toString(); "pbk" -> pbk; "sid" -> sid; "spx" -> spx; "pqv" -> pqv
    "obfs" -> obfs; "obfsPass" -> obfsPass; "hop" -> hop; "wgPub" -> wgPub; "wgPsk" -> wgPsk; "wgAddr" -> wgAddr
    "wgRes" -> wgRes; "wgMtu" -> wgMtu; else -> ""
}

fun ServerConfig.with(key: String, v: String): ServerConfig = when (key) {
    "warpEnabled" -> toggleWarp(v == "true")
    "warpPrivate" -> copy(warpPrivate = v); "warpPublic" -> copy(warpPublic = v)
    "warpV4" -> copy(warpV4 = v); "warpV6" -> copy(warpV6 = v)
    "driveSettings" -> copy(driveSettings = v)
    "masqueOptions" -> copy(masqueOptions = v)
    "remoteDNS" -> copy(remoteDNS = v)
    "proto" -> if (v == "masque" || proto == "masque" || transport == "xdrive")
        ServerConfig(proto = v, title = title, host = host, port = port, alpn = if (v == "masque") "h3" else "")
    else copy(proto = v, sec = if (v in listOf("vless", "vmess", "trojan")) sec else if (v == "hysteria2") "tls" else "none")
    "title" -> copy(title = v); "host" -> copy(host = v.trim()); "port" -> copy(port = v.filter { it.isDigit() }.take(5))
    "secret" -> copy(secret = v); "user" -> copy(user = v); "encryption" -> copy(encryption = v); "flow" -> copy(flow = v)
    "vmsec" -> copy(vmsec = v); "method" -> copy(method = v); "transport" -> if (v == "xdrive")
        copy(transport = v, flow = "", sec = "none", insecure = false) else copy(transport = v); "header" -> copy(header = v)
    "hostHdr" -> copy(hostHdr = v); "path" -> copy(path = v); "authority" -> copy(authority = v); "multi" -> copy(multi = v == "true")
    "xmode" -> copy(xmode = v); "extra" -> copy(extra = v); "kcpHeader" -> copy(kcpHeader = v); "seed" -> copy(seed = v)
    "sec" -> copy(sec = v); "sni" -> copy(sni = v.trim()); "fp" -> copy(fp = v); "alpn" -> copy(alpn = v); "ech" -> copy(ech = v)
    "pcs" -> copy(pcs = v); "insecure" -> copy(insecure = v == "true"); "pbk" -> copy(pbk = v.trim()); "sid" -> copy(sid = v.trim()); "spx" -> copy(spx = v); "pqv" -> copy(pqv = v)
    "obfs" -> copy(obfs = v); "obfsPass" -> copy(obfsPass = v); "hop" -> copy(hop = v); "wgPub" -> copy(wgPub = v.trim())
    "wgPsk" -> copy(wgPsk = v.trim()); "wgAddr" -> copy(wgAddr = v); "wgRes" -> copy(wgRes = v); "wgMtu" -> copy(wgMtu = v.filter { it.isDigit() })
    else -> this
}
