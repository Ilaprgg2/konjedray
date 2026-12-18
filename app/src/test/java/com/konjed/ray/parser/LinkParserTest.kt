package com.konjed.ray.parser

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Base64

class LinkParserTest {

    private val userLink = "vless://3f6e2a1c-8b4d-4e7a-9c2f-5d1b0a6e7c84@de.example.com:443?security=reality&encryption=none&pbk=4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4&headerType=&fp=chrome&type=tcp&flow=xtls-rprx-vision&sni=yahoo.com&sid=a1b2c3d4e5f60718#%F0%9F%87%A9%F0%9F%87%AA%20Konjed%C2%B2"

    private val vmessJson = """{"v":"2","ps":"vm ws tls","add":"example.com","port":"443","id":"b831381d-6324-4d53-ad4f-8cda48b30811","aid":"0","scy":"auto","net":"ws","type":"none","host":"cdn.example.com","path":"/ray?ed=2048","tls":"tls","sni":"cdn.example.com","alpn":"h2,http/1.1","fp":"chrome"}"""

    private val samples = mapOf(
        "user_vless_reality" to userLink,
        "vless_xhttp_tls" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@1.2.3.4:443?encryption=none&security=tls&sni=a.example.com&alpn=h2&fp=firefox&type=xhttp&host=a.example.com&path=%2Fxh&mode=packet-up&extra=%7B%22xPaddingBytes%22%3A%22100-1000%22%7D#xhttp",
        "vless_grpc_reality" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@[2001:db8::1]:8443?security=reality&pbk=4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4&sid=ab&sni=www.microsoft.com&type=grpc&serviceName=gun&mode=multi#grpc",
        "vless_ws_none" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:80?type=ws&path=%2Fws&host=h.example.com#ws",
        "vless_httpupgrade" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@1.2.3.4:443?type=httpupgrade&path=%2Fhu&host=h.example.com&security=tls&sni=h.example.com#hu",
        "vless_kcp_seed" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:4000?type=kcp&headerType=wechat-video&seed=secret#kcp",
        "vless_tcp_http_header" to "vless://b831381d-6324-4d53-ad4f-8cda48b30811@192.168.1.10:80?type=tcp&headerType=http&host=bing.com&path=%2F#httpheader",
        "vmess_ws_tls" to "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray()),
        "trojan_tls" to "trojan://p%40ss@t.example.com:443?sni=t.example.com&type=tcp#trojan",
        "trojan_ws" to "trojan://pass@t.example.com:443?security=tls&type=ws&path=%2Ftr#trojan-ws",
        "ss_sip002" to "ss://" + Base64.getUrlEncoder().withoutPadding().encodeToString("aes-256-gcm:pa:ss".toByteArray()) + "@5.6.7.8:8388#ss",
        "ss_2022_plain" to "ss://2022-blake3-aes-256-gcm:YctPZ6U7xPPcU%2Bgp3u%2B0tx%2FtRizJN9K8y%2BuKlW2qjlI%3D@5.6.7.8:8388#ss2022",
        "ss_legacy" to "ss://" + Base64.getEncoder().encodeToString("chacha20-ietf-poly1305:pw@5.6.7.8:8388".toByteArray()) + "#legacy",
        "hy2_salamander" to "hysteria2://letmein@hy.example.com:443/?sni=hy.example.com&obfs=salamander&obfs-password=obfspw&alpn=h3#hy2",
        "hy2_short" to "hy2://pw@9.9.9.9:8443?sni=real.example.com#hy2b",
        "wireguard" to "wireguard://yAnz5TF%2BlXXJte14tji3zlMNq%2BhdfGVQOeH8eL2fLm0%3D@162.159.192.1:2408?publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D&address=172.16.0.2%2F32%2C2606%3A4700%3A110%3A8f1a%3A%3A1%2F128&reserved=1%2C2%2C3&mtu=1280#wg",
        "socks_auth" to "socks://" + Base64.getEncoder().encodeToString("user:pass".toByteArray()) + "@10.0.0.1:1080#socks",
        "http_plain" to "http://user:pass@10.0.0.1:8080#http",
    )

    @Test
    fun userLinkMapsCorrectly() {
        val p = LinkParser.parse(userLink)
        assertEquals("🇩🇪 Konjed²", p.name)
        val s = p.outbound["settings"]!!.jsonObject
        assertEquals("de.example.com", s["address"]!!.jsonPrimitive.content)
        assertEquals(443, s["port"]!!.jsonPrimitive.int)
        assertEquals("xtls-rprx-vision", s["flow"]!!.jsonPrimitive.content)
        val r = p.outbound["streamSettings"]!!.jsonObject["realitySettings"]!!.jsonObject
        assertEquals("yahoo.com", r["serverName"]!!.jsonPrimitive.content)
        assertEquals("a1b2c3d4e5f60718", r["shortId"]!!.jsonPrimitive.content)
        assertEquals("chrome", r["fingerprint"]!!.jsonPrimitive.content)
    }

    @Test
    fun subscriptionBase64() {
        val body = Base64.getEncoder().encodeToString(samples.values.joinToString("\n").toByteArray())
        val (ok, errors) = LinkParser.parseMany(body)
        assertEquals(errors.joinToString(), samples.size, ok.size)
    }

    @Test
    fun editableRoundTrip() {
        for ((name, link) in samples) {
            val cfg = ServerConfig.fromLink(link)
            val again = cfg.toLink()
            val a = LinkParser.parse(link)
            val b = LinkParser.parse(again)
            assertEquals("$name: $again", a.outbound, b.outbound)
            assertEquals(name, a.name, b.name)
        }
    }

    private val manual = mapOf(
        "m_vless_reality" to ServerConfig(proto = "vless", title = "Manual R", host = "1.2.3.4", port = "443", secret = "b831381d-6324-4d53-ad4f-8cda48b30811", flow = "xtls-rprx-vision", sec = "reality", sni = "www.microsoft.com", pbk = "4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4", sid = "ab", spx = "/x"),
        "m_vmess_grpc" to ServerConfig(proto = "vmess", title = "Manual VM", host = "a.example.com", secret = "b831381d-6324-4d53-ad4f-8cda48b30811", vmsec = "aes-128-gcm", transport = "grpc", path = "gun", multi = true, sni = "a.example.com", fp = "firefox", alpn = "h2"),
        "m_trojan_xhttp" to ServerConfig(proto = "trojan", title = "Manual T", host = "t.example.com", secret = "p@ss:word", transport = "xhttp", path = "/x", hostHdr = "t.example.com", xmode = "packet-up", extra = "{\"xPaddingBytes\":\"100-1000\"}", sni = "t.example.com"),
        "m_ss_2022" to ServerConfig(proto = "shadowsocks", title = "Manual SS", host = "5.6.7.8", port = "8388", method = "2022-blake3-aes-256-gcm", secret = "YctPZ6U7xPPcU+gp3u+0tx/tRizJN9K8y+uKlW2qjlI=", sec = "none"),
        "m_hy2" to ServerConfig(proto = "hysteria2", title = "Manual H", host = "h.example.com", port = "443", secret = "pw", obfs = "salamander", obfsPass = "o", hop = "20000-30000", sni = "h.example.com"),
        "m_wg" to ServerConfig(proto = "wireguard", title = "Manual W", host = "162.159.192.1", port = "2408", secret = "yAnz5TF+lXXJte14tji3zlMNq+hdfGVQOeH8eL2fLm0=", wgPub = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=", wgAddr = "172.16.0.2/32", wgRes = "1,2,3", wgMtu = "1280"),
        "m_socks" to ServerConfig(proto = "socks", title = "Manual S", host = "10.0.0.1", port = "1080", user = "u", secret = "p"),
        "m_vless_kcp" to ServerConfig(proto = "vless", title = "Manual K", host = "192.168.1.10", port = "4000", secret = "b831381d-6324-4d53-ad4f-8cda48b30811", transport = "kcp", kcpHeader = "srtp", seed = "s", sec = "none"),
    )

    @Test
    fun dumpConfigs() {
        val mdir = File(System.getProperty("user.dir"), "build/linktest").apply { mkdirs() }
        for ((name, cfg) in manual) {
            val again = ServerConfig.fromLink(cfg.toLink())
            assertEquals(name, cfg.toLink(), again.toLink())
            File(mdir, "$name.json").writeText(ConfigBuilder.fullText(LinkParser.parse(cfg.toLink()).outbound))
        }
        val dir = File(System.getProperty("user.dir"), "build/linktest").apply { mkdirs() }
        for ((name, link) in samples) {
            val p = LinkParser.parse(link)
            File(dir, "$name.json").writeText(ConfigBuilder.fullText(p.outbound))
            File(dir, "$name.name").writeText(p.name)
        }
    }

    @Test
    fun allowInsecure() {
        fun flag(link: String) = LinkParser.parse(link).outbound["streamSettings"]!!.jsonObject["tlsSettings"]!!.jsonObject["allowInsecure"]?.toString()
        fun vm(extra: String) = "vmess://" + java.util.Base64.getEncoder().encodeToString(
            """{"v":"2","ps":"a","add":"a.com","port":"443","id":"b831381d-6324-4d53-ad4f-8cda48b30811","net":"ws","tls":"tls"$extra}""".toByteArray())
        val id = "b831381d-6324-4d53-ad4f-8cda48b30811"
        for (on in listOf("vless://$id@a.com:443?security=tls&allowInsecure=1#a", "trojan://p@a.com:443?insecure=1#a", "trojan://p@a.com:443?allowInsecure=true#a",
            "hy2://p@a.com:443?insecure=1#a", vm(",\"allowInsecure\":true"), vm(",\"insecure\":\"1\""))) {
            assertEquals(on, "true", flag(on))
            // the editor keeps it, and turning it off removes it
            val cfg = ServerConfig.fromLink(on)
            assertEquals(on, true, cfg.insecure)
            assertEquals(on, "true", flag(cfg.toLink()))
            assertEquals(on, null, flag(cfg.copy(insecure = false).toLink()))
        }
        for (off in listOf("vless://$id@a.com:443?security=tls#a", "vless://$id@a.com:443?security=tls&allowInsecure=0#a", "hy2://p@a.com:443?insecure=0#a", vm("")))
            assertEquals(off, null, flag(off))
    }

    @Test
    fun serversSavedByOlderVersionsGetAllowInsecure() {
        val link = "trojan://p@a.com:443?allowInsecure=1#a"
        val old = com.konjed.ray.data.Profile(id = "x", name = "a", protocol = "trojan", address = "a.com", port = 443, link = link,
            outbound = LinkParser.parse("trojan://p@a.com:443#a").outbound.toString(), config = ServerConfig.fromLink(link).copy(insecure = false))
        val new = com.konjed.ray.data.Repository.readInsecure(old)
        assertEquals(true, "allowInsecure" in new.outbound && new.config!!.insecure && new.id == "x")
        val plain = old.copy(link = "trojan://p@a.com:443#a")
        assertEquals(plain, com.konjed.ray.data.Repository.readInsecure(plain))
    }

    @Test
    fun automaticUpdatesAreDueOnTime() {
        val h = 3_600_000L; val now = 1_800_000_000_000L
        fun due(hours: Int, age: Long) = com.konjed.ray.service.AutoUpdate.due(
            listOf(com.konjed.ray.data.Subscription(name = "s", url = "https://x", updatedAt = now - age)), hours, now).size
        assertEquals(0, due(0, 1000 * h)); assertEquals(0, due(24, 10 * h)); assertEquals(1, due(24, 24 * h)); assertEquals(1, due(1, h)); assertEquals(0, due(1, h / 2))
        assertEquals(1, due(6, now)); assertEquals(1, due(6, -5 * h))
    }

    @Test
    fun updatingASubscriptionKeepsEdits() {
        val repo = com.konjed.ray.data.Repository
        fun parse(vararg l: String) = l.map { LinkParser.parse(it) }
        val a = "trojan://p@a.com:443?security=tls#a"; val b = "trojan://p@b.com:443?security=tls#b"
        val first = repo.mergeSub(emptyList(), parse(a, b), "s")
        val edited = repo.buildFromConfig(first[0].config!!.copy(insecure = true, host = "1.2.3.4"), first[0])
        assertEquals(a, edited.subLink)
        val again = repo.mergeSub(listOf(edited, first[1]), parse(b, a), "s")
        assertEquals(listOf(first[1].id, first[0].id), again.map { it.id })
        assertEquals(edited, again[1])
        // the provider changed the server: its new version wins, under the same id
        val changed = repo.mergeSub(listOf(first[0]), parse("trojan://new@a.com:443?security=tls#a"), "s")
        assertEquals(first[0].id, changed[0].id); assertEquals("new", changed[0].config!!.secret)
    }

    @Test
    fun alpnMenu() {
        val cfg = ServerConfig.fromLink("trojan://p@a.com:443?security=tls&alpn=h2%2C%20http%2F1.1#a")
        with(com.konjed.ray.ui.FieldOptions) { assertEquals(true, alpn.any { it.first == "h2,http/1.1" }) }
        fun out(v: String) = LinkParser.parse(cfg.copy(alpn = v).toLink()).outbound["streamSettings"]!!.jsonObject["tlsSettings"]!!.jsonObject["alpn"]?.toString()
        assertEquals("[\"h3\",\"h2\",\"http/1.1\"]", out("h3,h2,http/1.1")); assertEquals(null, out(""))
    }
}
