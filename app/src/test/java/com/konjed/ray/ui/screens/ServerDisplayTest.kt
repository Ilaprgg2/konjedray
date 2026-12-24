package com.konjed.ray.ui.screens

import com.konjed.ray.data.Profile
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerDisplayTest {
    private val profile = Profile(name = "Sample", protocol = "vless", address = "example.org",
        port = 443, link = "", outbound = """{"streamSettings":{"security":"tls"}}""")

    @Test fun endpointMetadata() {
        assertEquals("443 · TLS", endpointDetail(profile))
        assertEquals("443", endpointDetail(profile.copy(outbound = "{}")))
        assertEquals("443", endpointDetail(profile.copy(outbound = """{"streamSettings":{"security":"none"}}""")))
        assertEquals("", endpointDetail(profile.copy(chain = listOf("a", "b"))))
        val json = """{"outbounds":[{"protocol":"freedom"},{"protocol":"vless",
            "settings":{"vnext":[{"port":8443}]},"streamSettings":{"security":"reality"}}]}"""
        assertEquals("8443 · REALITY", endpointDetail(profile.copy(customConfig = json)))
    }

    @Test fun logColorsPreserveCopyableText() {
        val lines = listOf("Debug", "Info", "Warning", "Error").joinToString("\n") { "[$it] example" }
        for (dark in listOf(true, false)) {
            val result = colorLog(lines, dark)
            assertEquals(lines, result.text)
            assertEquals(4, result.spanStyles.map { it.item.color }.distinct().size)
        }
    }
}
