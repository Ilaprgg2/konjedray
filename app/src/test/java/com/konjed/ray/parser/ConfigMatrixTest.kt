package com.konjed.ray.parser

import com.konjed.ray.data.Settings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Writes configs for every link type, with each DNS setting, plus chains, for both Xray
 * versions (newest and 26.2.6), into build/cfgtest. A script then checks them all with the
 * real xray binaries ("xray run -test").
 */
class ConfigMatrixTest {
    @Test fun runtimeLoggingOverridesImportedPaths() {
        val raw = """{"log":{"access":"/other","error":"/other"},"outbounds":[]}"""
        for (level in listOf("none", "error", "warning", "info", "debug")) {
            val text = ConfigBuilder.withLog(raw, "/private/xray.log", level)
            val root = Json.parseToJsonElement(text).jsonObject
            val log = root.getValue("log").jsonObject
            assertEquals(level, log.getValue("loglevel").jsonPrimitive.content)
            assertEquals("none", log.getValue("access").jsonPrimitive.content)
            assertEquals(if (level == "none") "none" else "/private/xray.log", log.getValue("error").jsonPrimitive.content)
            assertTrue(root.containsKey("outbounds"))
        }
        assertEquals("warning", Settings().logLevel)
    }

    @Test fun usqueRoundTrip() {
        val keys = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        val encoder = java.util.Base64.getEncoder()
        val priv = encoder.encodeToString(keys.private.encoded)
        val pub = encoder.encodeToString(keys.public.encoded)
        val raw = """{"private_key":"$priv","endpoint_pub_key":"-----BEGIN PUBLIC KEY-----\n$pub\n-----END PUBLIC KEY-----",
            "endpoint_v4":"192.0.2.1","endpoint_h2_v4":"192.0.2.2","access_token":"discard-me","id":"unused-id",
            "ipv4":"172.16.0.2","ipv6":"2001:db8::1"}"""
        for (mode in listOf("h2", "h3")) {
            val base = ServerConfig(proto = "masque", alpn = mode, user = "test", secret = "test",
                masqueOptions = """{"headers":{"X-Test":"ok"}}""")
            val cfg = base.importUsque(raw)
            check(cfg.problem() == null && cfg.user.isEmpty() && cfg.secret.isEmpty())
            check(cfg.host == if (mode == "h2") "192.0.2.2" else "192.0.2.1")
            val link = cfg.toLink()
            check("discard-me" !in link && "unused-id" !in link)
            val restored = ServerConfig.fromLink(link)
            check(restored.warpEnabled && restored.warpPrivate == priv && restored.warpPublic == pub)
            check(restored.warpV4 == "172.16.0.2/32" && restored.warpV6 == "2001:db8::1/128")
            val out = LinkParser.parse(link).outbound
            val opts = out.getValue("streamSettings").jsonObject.getValue("masqueSettings").jsonObject
            check("warp" in opts && "headers" in opts && "user" !in opts)
            check(out == LinkParser.parse(restored.toLink()).outbound)
            val disabled = restored.toggleWarp(false)
            check(priv !in disabled.toLink() && disabled.warpPrivate.isEmpty())
            val legacy = base.copy(user = "", secret = "", masqueOptions = cfg.warpOptions())
            check(legacy.expandWarp().warpPrivate == priv)
            check(runCatching { base.importUsque(raw.replace(priv, "bad")) }.isFailure)
            check(runCatching { base.importUsque(raw.replace("172.16.0.2", "999.1.1.1")) }.isFailure)
        }
    }

    private val links = mapOf(
        "user" to "vless://3f6e2a1c-8b4d-4e7a-9c2f-5d1b0a6e7c84@de.example.com:443?security=reality&encryption=none&pbk=4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4&headerType=&fp=chrome&type=tcp&flow=xtls-rprx-vision&sni=yahoo.com&sid=a1b2c3d4e5f60718#%F0%9F%87%A9%F0%9F%87%AA%20Konjed%C2%B2",
        "xhttp" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@1.2.3.4:443?encryption=none&security=tls&sni=a.example.com&alpn=h2&fp=firefox&type=xhttp&host=a.example.com&path=%2Fxh&mode=packet-up&extra=%7B%22xPaddingBytes%22%3A%22100-1000%22%7D#xhttp",
        "grpc_reality" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@[2001:db8::1]:8443?security=reality&pbk=4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4&sid=ab&sni=www.microsoft.com&type=grpc&serviceName=gun&mode=multi#grpc",
        "ws_tls" to "trojan://pass@t.example.com:443?security=tls&type=ws&path=%2Ftr#trojan-ws",
        "kcp_seed" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:4000?type=kcp&headerType=wechat-video&seed=secret#kcp",
        "kcp_dns" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:4000?type=kcp&headerType=dns&host=d.example.com#kcpdns",
        "kcp_plain" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:4000?type=kcp#kcpplain",
        "hy2_salamander" to "hysteria2://letmein@hy.example.com:443/?sni=hy.example.com&obfs=salamander&obfs-password=obfspw&alpn=h3#hy2",
        "hy2_hop" to "hysteria2://pw@h.example.com:443?sni=h.example.com&mport=20000-30000#hop",
        "wg" to "wireguard://yAnz5TF%2BlXXJte14tji3zlMNq%2BhdfGVQOeH8eL2fLm0%3D@162.159.192.1:2408?publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D&address=172.16.0.2%2F32&mtu=1280#wg",
        "ss2022" to "ss://2022-blake3-aes-256-gcm:YctPZ6U7xPPcU%2Bgp3u%2B0tx%2FtRizJN9K8y%2BuKlW2qjlI%3D@5.6.7.8:8388#ss2022",
        "insecure_ws" to "trojan://pass@t.example.com:443?security=tls&type=ws&path=%2Ftr&allowInsecure=1#i",
        "insecure_hy2" to "hysteria2://pw@hy.example.com:443/?insecure=1#i",
        "socks" to "socks://dXNlcjpwYXNz@10.0.0.1:1080#socks",
    )
    private val outs by lazy { links.mapValues { LinkParser.parse(it.value).outbound } }

    private val dnsVariants = mapOf(
        "leak" to Settings(),
        "doh" to Settings(doh = true, dns = "9.9.9.9"),
        "plain" to Settings(dnsLeak = false, dns = "8.8.8.8"),
    )

    @Test
    fun dumpMatrix() {
        val root = File(System.getProperty("user.dir"), "build/cfgtest").apply { deleteRecursively(); mkdirs() }
        val latest = File(root, "latest").apply { mkdirs() }
        val legacy = File(root, "legacy").apply { mkdirs() }
        fun write(name: String, text: String) {
            File(latest, "$name.json").writeText(text)
            File(legacy, "$name.json").writeText(ConfigBuilder.forLegacy(text))
        }
        for ((ln, o) in outs) for ((dn, s) in dnsVariants) write("${ln}__$dn", ConfigBuilder.fullText(listOf(o), s))
        write("chain3", ConfigBuilder.fullText(listOf(outs["user"]!!, outs["xhttp"]!!, outs["ws_tls"]!!), Settings()))
        write("chain_hy2_last", ConfigBuilder.fullText(listOf(outs["user"]!!, outs["hy2_salamander"]!!), Settings()))
        write("chain_wg_first", ConfigBuilder.fullText(listOf(outs["wg"]!!, outs["user"]!!), Settings()))
        write("chain5", ConfigBuilder.fullText(listOf(outs["user"]!!, outs["xhttp"]!!, outs["grpc_reality"]!!, outs["ws_tls"]!!, outs["ss2022"]!!), Settings(doh = true)))
        write("chain_kcp", ConfigBuilder.fullText(listOf(outs["kcp_seed"]!!, outs["user"]!!), Settings()))
        // sharing over hotspot: what the VPN service actually runs (log file + LAN inbounds)
        for (ln in listOf("user", "hy2_hop", "wg", "kcp_seed")) write("${ln}__lan", ConfigBuilder.withLan(ConfigBuilder.withLog(ConfigBuilder.fullText(listOf(outs[ln]!!), Settings()), "/tmp/x.log")))
        write("chain3__lan", ConfigBuilder.withLan(ConfigBuilder.fullText(listOf(outs["user"]!!, outs["xhttp"]!!, outs["ws_tls"]!!), Settings(doh = true))))
    }

    @Test
    fun lanSharingOpensSocksAndAddsHttp() {
        val o = kotlinx.serialization.json.Json.parseToJsonElement(ConfigBuilder.withLan(ConfigBuilder.fullText(listOf(outs["user"]!!), Settings()))).jsonObject
        val ins = o["inbounds"]!!.jsonArray.map { it.jsonObject }
        val socks = ins.first { it["tag"]!!.jsonPrimitive.content == "socks" }
        assertEquals("0.0.0.0", socks["listen"]!!.jsonPrimitive.content)
        val http = ins.first { it["tag"]!!.jsonPrimitive.content == "lan-http" }
        assertEquals("0.0.0.0", http["listen"]!!.jsonPrimitive.content)
        assertEquals("10809", http["port"]!!.jsonPrimitive.content)
        val rule = o["routing"]!!.jsonObject["rules"]!!.jsonArray.map { it.jsonObject }.first { it["inboundTag"].toString().contains("lan-http") }
        assertEquals("proxy", rule["outboundTag"]!!.jsonPrimitive.content)
        // running it twice doesn't add a second HTTP inbound
        val twice = kotlinx.serialization.json.Json.parseToJsonElement(ConfigBuilder.withLan(ConfigBuilder.withLan(ConfigBuilder.fullText(listOf(outs["user"]!!), Settings())))).jsonObject
        assertEquals(2, twice["inbounds"]!!.jsonArray.size)
        // the normal config stays private to this phone
        val plain = kotlinx.serialization.json.Json.parseToJsonElement(ConfigBuilder.fullText(listOf(outs["user"]!!), Settings())).jsonObject
        assertEquals("127.0.0.1", plain["inbounds"]!!.jsonArray[0].jsonObject["listen"]!!.jsonPrimitive.content)
    }

    @Test
    fun chainLinksEachHopToThePreviousOne() {
        val c = ConfigBuilder.full(listOf(outs["user"]!!, outs["xhttp"]!!, outs["ws_tls"]!!), Settings())
        val obs = (c["outbounds"] as JsonArray).map { it.jsonObject }
        assertEquals("proxy", obs[0]["tag"]!!.jsonPrimitive.content) // last hop first: it's the default
        val byTag = obs.associateBy { it["tag"]!!.jsonPrimitive.content }
        fun dialer(tag: String) = byTag[tag]!!["streamSettings"]?.jsonObject?.get("sockopt")?.jsonObject?.get("dialerProxy")?.jsonPrimitive?.content
        assertEquals(null, dialer("hop1"))
        assertEquals("hop1", dialer("hop2"))
        assertEquals("hop2", dialer("proxy"))
    }

    @Test
    fun legacyConvertsMasks() {
        val hop = Json.parseToJsonElement(ConfigBuilder.forLegacy(ConfigBuilder.fullText(listOf(outs["hy2_hop"]!!), Settings()))) as JsonObject
        val st = (hop["outbounds"] as JsonArray)[0].jsonObject["streamSettings"]!!.jsonObject
        assertEquals("20000-30000", st["hysteriaSettings"]!!.jsonObject["udphop"]!!.jsonObject["port"]!!.jsonPrimitive.content)
        assertFalse("finalmask" in st)
        val kcp = Json.parseToJsonElement(ConfigBuilder.forLegacy(ConfigBuilder.fullText(listOf(outs["kcp_seed"]!!), Settings()))) as JsonObject
        val masks = (kcp["outbounds"] as JsonArray)[0].jsonObject["streamSettings"]!!.jsonObject["finalmask"]!!.jsonObject["udp"] as JsonArray
        assertEquals(listOf("header-wechat", "mkcp-aes128gcm"), masks.map { it.jsonObject["type"]!!.jsonPrimitive.content })
    }

    @Test
    fun dnsLeakProtectionCatchesPort53() {
        val c = ConfigBuilder.fullText(listOf(outs["user"]!!), Settings())
        assertTrue("\"dns-out\"" in c && "\"53\"" in c)
        val off = ConfigBuilder.fullText(listOf(outs["user"]!!), Settings(dnsLeak = false))
        assertFalse("\"dns-out\"" in off)
        assertTrue("https://1.1.1.1/dns-query" in ConfigBuilder.fullText(listOf(outs["user"]!!), Settings(doh = true)))
    }

    @Test
    fun subscriptionNameAndUsage() {
        val r = com.konjed.ray.data.Repository
        assertEquals("My VPN", r.titleFrom("My VPN", ""))
        assertEquals("Konjed ☁", r.titleFrom("base64:" + java.util.Base64.getEncoder().encodeToString("Konjed ☁".toByteArray()), ""))
        assertEquals("FromBody", r.titleFrom(null, "#profile-title: FromBody\nvless://x"))
        assertEquals(null, r.titleFrom(null, "vless://x"))
        val u = r.usageFrom("upload=100; download=200; total=1000; expire=1767225600")
        assertEquals(1000L, u["total"]); assertEquals(1767225600L, u["expire"])
    }

    @Test
    fun geoParses() {
        val body = """{"region":"Hesse","organization":"Example Networks","region_code":"HE","isp":"Example Networks","city":"Frankfurt","asn_organization":"Example Networks GmbH","postal_code":"60311","asn":64500,"latitude":50.1109,"ip":"203.0.113.42","continent_code":"EU","offset":3600,"country":"Germany","timezone":"Europe\/Berlin","country_code":"DE","longitude":8.6821}"""
        val (ip, g) = com.konjed.ray.ui.parseGeo(body)!!
        assertEquals("203.0.113.42", ip)
        assertEquals("Europe/Berlin", g.timezone); assertEquals(64500L, g.asn); assertEquals("DE", g.countryCode)
    }

    @Test fun newestTransports() {
        val masque = ServerConfig(proto = "masque", host = "edge.example.org", user = "a@b",
            secret = "p:/?# +", path = "/connect", hostHdr = "edge.example.org", remoteDNS = "1.1.1.1, ::1",
            masqueOptions = """{"headers":{"X-Test":"1"}}""")
        val drive = ServerConfig(host = "example.org", secret = "b831381d-6324-4d53-ad4f-8cda48b30811",
            transport = "xdrive", sec = "none", encryption = "mlkem768x25519plus.native.0rtt.7tZq8tc-1geoEAplJ8PEEXvj5RsBd9BQT978XY5lB08",
            driveSettings = """{"service":"s3","remoteFolder":"konjed","s3":{"endpoint":"https://storage.example.org","bucket":"test"},"secrets":["id","test+/="]}""")
        val dir = File("build/newest").apply { mkdirs() }
        for ((name, cfg) in mapOf("h2" to masque.copy(alpn = "h2"), "h3" to masque, "s3" to drive,
            "google" to drive.copy(driveSettings = """{"service":"google-drive","remoteFolder":"folder","secrets":["a","b","c"]}"""))) {
            val link = cfg.toLink()
            val ob = LinkParser.parseMany(link).first.single().outbound
            val restored = ServerConfig.fromLink(link)
            assertEquals(cfg.secret, restored.secret)
            assertEquals(ob, LinkParser.parse(restored.toLink()).outbound)
            val stream = ob.getValue("streamSettings").jsonObject
            if (cfg.proto == "masque") {
                assertEquals(name, stream.getValue("tlsSettings").jsonObject.getValue("alpn").jsonArray.single().jsonPrimitive.content)
                assertEquals(cfg.secret, stream.getValue("masqueSettings").jsonObject.getValue("pass").jsonPrimitive.content)
            } else assertEquals(Json.parseToJsonElement(cfg.driveSettings), stream["xdriveSettings"])
            File(dir, "$name.json").writeText(ConfigBuilder.fullText(ob))
        }
        for (link in listOf(drive.copy(encryption = "").toLink(), drive.copy(sec = "reality").toLink(),
            drive.copy(driveSettings = "invalid").toLink(), drive.toLink() + "&flow=xtls-rprx-vision",
            "masque://example.org?security=none", "masque://example.org?alpn=http/1.1")) {
            assertTrue(runCatching { LinkParser.parse(link) }.exceptionOrNull() is ParseException)
        }
    }
}
