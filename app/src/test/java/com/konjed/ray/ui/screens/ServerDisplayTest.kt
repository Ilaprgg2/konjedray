package com.konjed.ray.ui.screens

import com.konjed.ray.data.Profile
import com.konjed.ray.data.Store
import com.konjed.ray.data.Subscription
import com.konjed.ray.data.withoutSubscription
import com.konjed.ray.data.restoreServer
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerDisplayTest {
    private val profile = Profile(name = "Sample", protocol = "vless", address = "example.org",
        port = 443, link = "", outbound = """{"streamSettings":{"security":"tls"}}""")

    @Test fun subscriptionRemovalRepairsSelectionAndRejectsLateUndo() {
        val sub = Subscription(name = "Servers", url = "https://example.org")
        val second = sub.copy(id = "other")
        val first = profile.copy(id = "first", subId = sub.id)
        val keep = profile.copy(id = "keep", subId = second.id)
        val store = Store(profiles = listOf(first, keep), subs = listOf(sub, second), selectedId = first.id)
        val after = store.withoutSubscription(sub.id)
        assertEquals(listOf(second), after.subs)
        assertEquals(listOf(keep), after.profiles)
        assertEquals(keep.id, after.selectedId)
        assertEquals(after, after.restoreServer(first, 0))
        assertEquals(after, store.copy(selectedId = keep.id).withoutSubscription(sub.id))
        assertEquals(null, after.withoutSubscription(second.id).selectedId)
    }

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
