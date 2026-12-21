package com.konjed.ray.data

import com.konjed.ray.parser.LinkParser
import com.konjed.ray.parser.ParsedLink
import java.net.HttpURLConnection
import java.net.URL

internal object SubscriptionLoader {
    data class Response(val body: String, val title: String? = null, val usage: String? = null)

    private fun download(url: URL): Response {
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("User-Agent", "v2rayNG/1.10 KonjedRay")
            // Android's default Accept can include text/html, which selects the panel's web UI.
            conn.setRequestProperty("Accept", "text/plain, application/octet-stream, */*")
            val status = conn.responseCode
            if (status !in 200..299) error("HTTP $status")
            return Response(
                conn.inputStream.bufferedReader().use { it.readText() },
                conn.getHeaderField("profile-title"),
                conn.getHeaderField("subscription-userinfo"),
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(body: String): List<ParsedLink> {
        val clean = body.trim().removePrefix("\uFEFF").trim()
        val payload = clean.lineSequence().map { it.trim() }
            .filterNot { it.startsWith("#") }.joinToString("\n")
        if (payload.lineSequence().any { LinkParser.isLink(it) }) return LinkParser.parseMany(payload).first
        val decoded = LinkParser.decodeBase64OrNull(payload.filterNot { it.isWhitespace() })
            ?: return emptyList()
        return LinkParser.parseMany(decoded.trim().removePrefix("\uFEFF")).first
    }

    fun load(url: URL, fetch: (URL) -> Response = ::download): Pair<Response, List<ParsedLink>> {
        val first = fetch(url)
        val links = parse(first.body)
        val path = url.path.trimEnd('/')
        // PasarGuard can select Xray JSON for v2rayNG. Only retry unqualified subscription URLs.
        if (links.isNotEmpty() || !Regex("""/sub/[^/]+$""").containsMatchIn(path)) return first to links
        val base = url.toExternalForm().substringBefore('#').substringBefore('?').trimEnd('/')
        val query = url.query?.let { "?$it" }.orEmpty()
        val fallback = fetch(URL("$base/links$query"))
        return fallback.copy(title = fallback.title ?: first.title, usage = fallback.usage ?: first.usage) to
            parse(fallback.body)
    }
}
