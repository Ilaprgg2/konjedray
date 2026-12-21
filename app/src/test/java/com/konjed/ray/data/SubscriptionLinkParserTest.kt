package com.konjed.ray.data

import java.net.URL
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class SubscriptionLinkParserTest {
    private val url = URL("https://example.org:8443/sub/sample.token/?key=a%2Bb#Title")
    private val link = "vless://11111111-1111-4111-8111-111111111111@example.org:443?security=tls#Test"

    @Test fun panelFormats() {
        for (body in listOf("""[{"outbounds":[]}]""", "<html>Dashboard</html>")) {
            val requests = mutableListOf<String>()
            val (response, links) = SubscriptionLoader.load(url) {
                requests += it.toString()
                if (requests.size == 1) SubscriptionLoader.Response(body, "Title", "total=5")
                else SubscriptionLoader.Response(link)
            }
            assertEquals(listOf(url.toString(), "https://example.org:8443/sub/sample.token/links?key=a%2Bb"), requests)
            assertEquals("Title", response.title)
            assertEquals("total=5", response.usage)
            assertEquals(link, links.single().link)
        }
    }

    @Test fun directAndEncodedFeedsNeedOneRequest() {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(link.toByteArray())
        for (body in listOf(link, encoded, "\uFEFF#profile-title: Test\r\n" + encoded.chunked(30).joinToString(" \n"))) {
            val (_, links) = SubscriptionLoader.load(url) {
                assertEquals(url.toString(), it.toString())
                SubscriptionLoader.Response(body)
            }
            assertEquals(link, links.single().link)
        }
    }

    @Test fun noRetryForExplicitFormatsOrUnrelatedPaths() {
        for (path in listOf("/feed", "/sub/token/links")) {
            val (_, links) = SubscriptionLoader.load(URL(url, path)) {
                assertEquals(path, it.path)
                SubscriptionLoader.Response("empty")
            }
            assertTrue(links.isEmpty())
        }
    }
}
