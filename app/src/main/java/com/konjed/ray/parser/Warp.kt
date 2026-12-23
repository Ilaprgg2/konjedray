package com.konjed.ray.parser

import kotlinx.serialization.json.*
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Base64

private const val WARP_SNI = "consumer-masque.cloudflareclient.com"

private fun JsonObject.value(key: String) =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()

private fun validIp(ip: String, v6: Boolean): Boolean {
    if (v6) return ':' in ip && ip.matches(Regex("[0-9a-fA-F:.]+")) &&
        runCatching { InetAddress.getByName(ip) is Inet6Address }.getOrDefault(false)
    val parts = ip.split('.')
    return parts.size == 4 && parts.all { it.length in 1..3 && it.all { c -> c in '0'..'9' } && it.toInt() <= 255 }
}

private fun cidr(input: String, v6: Boolean): String {
    val suffix = if (v6) "/128" else "/32"
    val ip = input.trim().removeSuffix(suffix)
    require(validIp(ip, v6)) { if (v6) "Invalid WARP IPv6 address" else "Invalid WARP IPv4 address" }
    return ip + suffix
}

private fun keyBody(input: String) = input.lineSequence()
    .filterNot { it.trim().startsWith("-----") }.joinToString("") { it.trim() }

private fun checkKey(input: String, label: String) {
    val bytes = runCatching { Base64.getDecoder().decode(keyBody(input)) }.getOrNull()
    require(bytes != null && bytes.size in 64..512 && bytes.first().toInt() == 48) {
        "Check the WARP $label key (PEM or base64)"
    }
}

fun ServerConfig.toggleWarp(on: Boolean): ServerConfig =
    if (on) copy(warpEnabled = true, host = host.ifBlank { "162.159.198.2" },
        sni = sni.ifBlank { WARP_SNI }, user = "", secret = "", ech = "", pcs = "", insecure = false,
        hostHdr = "cloudflareaccess.com", path = "/", alpn = alpn.ifBlank { "h2" })
    else copy(warpEnabled = false, warpPrivate = "", warpPublic = "", warpV4 = "", warpV6 = "", hostHdr = "", path = "", sni = if (sni == WARP_SNI) "" else sni)

fun ServerConfig.importUsque(raw: String): ServerConfig {
    require(proto == "masque" && raw.length in 1..65536) { "Copy a Usque config.json first" }
    val data = runCatching { Json.parseToJsonElement(raw.trim()).jsonObject }.getOrNull()
        ?: throw IllegalArgumentException("Clipboard must contain Usque JSON")
    val h2 = alpn == "h2"
    val endpoint = (if (h2) data.value("endpoint_h2_v4") else "")
        .ifBlank { data.value("endpoint_v4") }.ifBlank { data.value("endpoint_v6") }
    require(validIp(endpoint, false) || validIp(endpoint, true)) { "Invalid Usque endpoint" }
    val pub = keyBody(data.value("endpoint_pub_key"))
    checkKey(pub, "public")
    val cfg = toggleWarp(true).copy(title = title.ifBlank { "Cloudflare WARP" },
        host = endpoint, port = "443", sni = WARP_SNI,
        warpPrivate = keyBody(data.value("private_key")), warpPublic = pub,
        warpV4 = cidr(data.value("ipv4"), false),
        warpV6 = data.value("ipv6").let { if (it.isBlank()) "" else cidr(it, true) })
    cfg.warpOptions()
    return cfg
}

internal fun ServerConfig.warpOptions(): String {
    if (!warpEnabled) return masqueOptions
    checkKey(warpPrivate, "private")
    if (warpPublic.isNotBlank()) checkKey(warpPublic, "public")
    else require(pcs.isNotBlank()) { "Enter the WARP endpoint public key" }
    require(warpV4.isNotBlank() || warpV6.isNotBlank()) { "Enter a WARP tunnel address" }
    val options = runCatching { Json.parseToJsonElement(masqueOptions.ifBlank { "{}" }).jsonObject }
        .getOrNull() ?: throw IllegalArgumentException("Invalid MASQUE options JSON")
    require("warp" !in options) { "Remove duplicate warp from advanced JSON" }
    return buildJsonObject {
        options.forEach { (k, v) -> put(k, v) }
        putJsonObject("warp") {
            put("privateKey", keyBody(warpPrivate))
            if (warpPublic.isNotBlank()) put("publicKey", keyBody(warpPublic))
            putJsonArray("address") {
                if (warpV4.isNotBlank()) add(JsonPrimitive(cidr(warpV4, false)))
                if (warpV6.isNotBlank()) add(JsonPrimitive(cidr(warpV6, true)))
            }
        }
    }.toString()
}

// Keep unfamiliar advanced configurations intact in the raw JSON editor.
internal fun ServerConfig.expandWarp(): ServerConfig {
    if (proto != "masque" || warpEnabled || masqueOptions.isBlank()) return this
    val options = runCatching { Json.parseToJsonElement(masqueOptions).jsonObject }.getOrNull() ?: return this
    val warp = options["warp"] as? JsonObject ?: return this
    if (warp.keys.any { it !in setOf("privateKey", "publicKey", "address") }) return this
    val ips = (warp["address"] as? JsonArray)?.map { (it as? JsonPrimitive)?.contentOrNull ?: return this } ?: return this
    val v4 = ips.filterNot { ':' in it }
    val v6 = ips.filter { ':' in it }
    if (v4.size > 1 || v6.size > 1) return this
    return copy(warpEnabled = true, warpPrivate = keyBody(warp.value("privateKey")),
        warpPublic = keyBody(warp.value("publicKey")), warpV4 = v4.firstOrNull().orEmpty(),
        warpV6 = v6.firstOrNull().orEmpty(), masqueOptions = JsonObject(options - "warp").toString().let { if (it == "{}") "" else it })
}
