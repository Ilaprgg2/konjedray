package com.konjed.ray.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.konjed.ray.core.Status
import com.konjed.ray.core.VpnState
import com.konjed.ray.data.Repository
import com.konjed.ray.parser.ServerConfig
import com.konjed.ray.ui.screens.EditDialog
import com.konjed.ray.ui.screens.MainActions
import com.konjed.ray.ui.screens.MainScreen
import com.konjed.ray.ui.screens.ShareDialog
import com.konjed.ray.ui.theme.KonjedTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val links = listOf(
        "vless://3f6e2a1c-8b4d-4e7a-9c2f-5d1b0a6e7c84@de.example.com:443?security=reality&encryption=none&pbk=4A1NeZ8ui61tzgHhhyTzR-sRekoojRE2WZQCMCyQMR4&headerType=&fp=chrome&type=tcp&flow=xtls-rprx-vision&sni=yahoo.com&sid=a1b2c3d4e5f60718#%F0%9F%87%A9%F0%9F%87%AA%20Konjed%C2%B2",
        "trojan://pass@nl.example.com:443?security=tls&type=ws&path=%2Ftr#%F0%9F%87%B3%F0%9F%87%B1%20Amsterdam",
        "hy2://pw@fi.example.com:8443?sni=fi.example.com#%F0%9F%87%AB%F0%9F%87%AE%20Helsinki",
        "vless://b831381d-6324-4d53-ad4f-8cda48b30811@tr.example.com:443?encryption=none&security=tls&sni=tr.example.com&type=xhttp&path=%2Fxh#%F0%9F%87%B9%F0%9F%87%B7%20Istanbul",
        "vmess://eyJ2IjoiMiIsInBzIjoi8J+HrPCfh6cgTG9uZG9uIiwiYWRkIjoidWsuZXhhbXBsZS5jb20iLCJwb3J0IjoiNDQzIiwiaWQiOiJiODMxMzgxZC02MzI0LTRkNTMtYWQ0Zi04Y2RhNDhiMzA4MTEiLCJuZXQiOiJncnBjIiwicGF0aCI6Imd1biIsInRscyI6InRscyJ9",
        "wireguard://yAnz5TF%2BlXXJte14tji3zlMNq%2BhdfGVQOeH8eL2fLm0%3D@162.159.192.1:2408?publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D&address=172.16.0.2%2F32#%F0%9F%87%AF%F0%9F%87%B5%20Tokyo",
    )

    private fun vm(): AppViewModel {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        if (Repository.store.value.profiles.isEmpty()) Repository.importText(links.joinToString("\n"))
        val ps = Repository.store.value.profiles
        Repository.setDelay(ps[0].id, 142); Repository.setDelay(ps[1].id, 512); Repository.setDelay(ps[2].id, 96); Repository.setDelay(ps[5].id, -1)
        return AppViewModel(app)
    }

    private val noop = MainActions({}, {}, {}, {}, {}, {}, { _, _ -> })

    private fun show(palette: String, content: @Composable () -> Unit) {
        rule.setContent { KonjedTheme(palette) { content() } }
        rule.mainClock.advanceTimeBy(1500)
    }

    @Test fun connectedOkExpanded() {
        VpnState.status.value = Status.Connected
        VpnState.connectedSince.value = System.currentTimeMillis() - 754000
        var up = 0L; var down = 0L
        repeat(45) { i ->
            val u = (20000 + 15000 * kotlin.math.sin(i / 3.0)).toLong().coerceAtLeast(1000)
            val d = (300000 + 200000 * kotlin.math.sin(i / 5.0 + 1)).toLong().coerceAtLeast(5000)
            up += u; down += d; VpnState.pushTraffic(u, d, up, down)
        }
        val v = vm(); v.previewCheck(Check.Ok(142)); v.previewExit(Exit.Known("198.51.100.7", "de"))
        show("paper") { MainScreen(v, noop) }
        rule.onNodeWithText("UPLOAD").performClick()
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle(); usage(); rule.mainClock.advanceTimeBy(300)
        captureScreenRoboImage("build/shots/1_connected_ok_expanded.png")
        VpnState.status.value = Status.Disconnected
    }

    @Test fun failedCharcoal() {
        VpnState.status.value = Status.Blocked
        VpnState.blockedReason.value = "Xray doesn't allow VLESS without TLS"
        val v = vm()
        show("charcoal") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/2_failed_charcoal.png")
        VpnState.status.value = Status.Disconnected
    }

    @Test fun disconnectedOcean() {
        VpnState.status.value = Status.Disconnected
        val v = vm()
        show("ocean") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/3_disconnected_ocean.png")
    }

    @Test fun editDialog() {
        val v = vm()
        val prof = Repository.store.value.profiles[0]
        show("paper") { MainScreen(v, noop); EditDialog(v, prof, Repository.editable(prof)!!, {}, {}) }
        captureScreenRoboImage("build/shots/4_edit.png")
    }

    @Test fun addDialog() {
        val v = vm()
        show("sage") { EditDialog(v, null, ServerConfig(), {}, {}) }
        rule.onNodeWithText("VLESS").performClick()
        rule.mainClock.advanceTimeBy(800)
        captureScreenRoboImage("build/shots/5_add_dropdown.png")
    }

    @Test fun shareDialog() {
        val v = vm()
        val prof = Repository.store.value.profiles[0]
        show("paper") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White)) {
                com.konjed.ray.ui.screens.QrCode(prof.link, androidx.compose.ui.Modifier.padding(40.dp).size(300.dp))
            }
        }
        captureScreenRoboImage("build/shots/6_share_qr.png")
    }

    private fun withSubs(): Pair<com.konjed.ray.data.Subscription, com.konjed.ray.data.Subscription> {
        vm()
        val st = Repository.store.value
        val a = com.konjed.ray.data.Subscription(id = "s1", name = "My provider", url = "https://example.com/a")
        val b = com.konjed.ray.data.Subscription(id = "s2", name = "FreeSub", url = "https://example.com/b")
        val ps = st.profiles.mapIndexed { i, p -> if (i in 1..3) p.copy(subId = "s1") else if (i == 4) p.copy(subId = "s2") else p }
        val chain = com.konjed.ray.data.Profile(id = "chain1", name = "Konjed → Amsterdam", protocol = "chain", address = "", port = 0,
            link = "", outbound = "{}", chain = listOf(ps[0].id, ps[1].id, ps[2].id))
        Repository.replaceForTest(st.copy(profiles = ps.filter { it.id != "chain1" } + chain, subs = listOf(a, b), selectedId = ps[0].id))
        Repository.setDelay("chain1", 388)
        return a to b
    }

    @Test fun twoRowsWithTabs() {
        withSubs()
        com.konjed.ray.ui.theme.ThemePrefs.twoRows.value = true
        VpnState.status.value = Status.Connected
        VpnState.connectedSince.value = System.currentTimeMillis() - 65000
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        v.previewExit(Exit.Known("198.51.100.7", "de"))
        show("paper") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/7_two_rows_tabs.png")
        com.konjed.ray.ui.theme.ThemePrefs.twoRows.value = false
        VpnState.status.value = Status.Disconnected
    }

    @Test fun oneRowSubscriptionTab() {
        withSubs()
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        show("charcoal") { MainScreen(v, noop) }
        rule.onNodeWithText("My provider").performClick()
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        captureScreenRoboImage("build/shots/8_one_row_sub_tab.png")
    }

    @Test fun editMenu() {
        val v = vm()
        val prof = Repository.store.value.profiles[0]
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.EditMenu(prof, rememberHaptics(), {}, {}, {}) }
        captureScreenRoboImage("build/shots/9_edit_menu.png")
    }

    @Test fun jsonEditor() {
        val v = vm()
        val prof = Repository.store.value.profiles[0]
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.JsonDialog(v, prof, {}, {}) }
        captureScreenRoboImage("build/shots/10_json.png")
    }

    @Test fun chainDialog() {
        withSubs()
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        val chain = Repository.store.value.profiles.first { it.isChain }
        show("sage") { com.konjed.ray.ui.screens.ChainDialog(v, chain, {}, {}) }
        captureScreenRoboImage("build/shots/11_chain.png")
    }

    @Test fun dnsDialog() {
        val v = vm()
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.DnsDialog(v) {} }
        captureScreenRoboImage("build/shots/12_dns.png")
    }

    @Test fun appsDialog() {
        val v = vm()
        Repository.updateSettings { it.copy(appMode = "bypass") }
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.AppsDialog(v) {} }
        captureScreenRoboImage("build/shots/13_apps.png")
        Repository.updateSettings { it.copy(appMode = "all") }
    }

    @Test fun settingsSheet() {
        val v = vm()
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.SettingsSheet(v, {}, {}) }
        rule.mainClock.advanceTimeBy(1500)
        captureScreenRoboImage("build/shots/14_settings.png")
    }

    @Test fun hotspotSharing() {
        val v = vm()
        VpnState.status.value = Status.Connected
        com.konjed.ray.service.LanShare.preview = listOf(
            com.konjed.ray.service.LanShare.Addr("192.168.43.1", com.konjed.ray.service.LanShare.Kind.Hotspot, "wlan1"))
        Repository.updateSettings { it.copy(shareLan = true) }
        show("ocean") { MainScreen(v, noop); com.konjed.ray.ui.screens.SettingsSheet(v, {}, {}) }
        rule.mainClock.advanceTimeBy(2500)
        rule.onNodeWithText("Share over hotspot").performScrollTo(); rule.mainClock.advanceTimeBy(800)
        captureScreenRoboImage("build/shots/50_hotspot.png")
        com.konjed.ray.service.LanShare.preview = listOf<com.konjed.ray.service.LanShare.Addr>()
        VpnState.status.value = Status.Disconnected
        rule.onNodeWithText("Share over hotspot").performClick(); rule.mainClock.advanceTimeBy(600)
        org.junit.Assert.assertFalse(Repository.settings.shareLan)
        rule.onNodeWithText("Share over hotspot").performClick(); rule.mainClock.advanceTimeBy(2500)
        org.junit.Assert.assertTrue(Repository.settings.shareLan)
        captureScreenRoboImage("build/shots/51_hotspot_off_network.png")
        org.junit.Assert.assertEquals(0, rule.onAllNodesWithText("Test all servers").fetchSemanticsNodes().size)
        Repository.updateSettings { it.copy(shareLan = false) }
        com.konjed.ray.service.LanShare.preview = null
        VpnState.status.value = Status.Disconnected
    }

    @Test fun pullToTestLabel() {
        val v = vm()
        show("paper") { MainScreen(v, noop) }
        rule.onNodeWithText("Amsterdam", substring = true).performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(0f, 120f)); moveBy(androidx.compose.ui.geometry.Offset(0f, 120f)) }
        rule.mainClock.advanceTimeBy(400)
        captureScreenRoboImage("build/shots/52_pull_half.png")
        rule.onNodeWithText("Amsterdam", substring = true).performTouchInput { moveBy(androidx.compose.ui.geometry.Offset(0f, 300f)); moveBy(androidx.compose.ui.geometry.Offset(0f, 200f)) }
        rule.mainClock.advanceTimeBy(400)
        captureScreenRoboImage("build/shots/53_pull_release.png")
        rule.onNodeWithText("Amsterdam", substring = true).performTouchInput { up() }
        rule.mainClock.advanceTimeBy(300)
        captureScreenRoboImage("build/shots/54_pull_testing.png")
    }

    @Test fun appearanceSheet() {
        val v = vm()
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.AppearanceSheet {} }
        rule.mainClock.advanceTimeBy(1500)
        captureScreenRoboImage("build/shots/15_appearance.png")
    }

    @Test fun logoFrames() {
        show("paper") {
            androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.background(com.konjed.ray.ui.theme.LocalPalette.current.bg).padding(16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                val p = com.konjed.ray.ui.theme.LocalPalette.current
                listOf(com.konjed.ray.ui.components.BirdMood.Idle to 0.8f, com.konjed.ray.ui.components.BirdMood.Busy to 0.15f,
                    com.konjed.ray.ui.components.BirdMood.Happy to 0.12f, com.konjed.ray.ui.components.BirdMood.Happy to 0.3f,
                    com.konjed.ray.ui.components.BirdMood.Happy to 3.85f).forEach { (m, t) ->
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(64.dp)
                        .background(p.ink, androidx.compose.foundation.shape.RoundedCornerShape(18.dp))) {
                        com.konjed.ray.ui.components.Cockatiel(p.accent, androidx.compose.ui.Modifier.size(64.dp), m, previewAt = t)
                    }
                }
            }
        }
        captureScreenRoboImage("build/shots/16_logo_frames.png")
    }

    private fun usage() = com.konjed.ray.data.Usage.previewForTest(com.konjed.ray.data.UsageView(
        com.konjed.ray.data.Bytes(8_400_000, 131_000_000), com.konjed.ray.data.Bytes(52_000_000, 913_000_000),
        com.konjed.ray.data.Bytes(1_900_000_000, 28_700_000_000), com.konjed.ray.data.Bytes(11_200_000_000, 214_000_000_000)))

    @Test fun emptyList() {
        vm()
        val st = Repository.store.value
        Repository.replaceForTest(com.konjed.ray.data.Store())
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        show("paper") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/30_empty.png")
        Repository.replaceForTest(st)
    }

    @Test fun logoOpensKonjed() {
        val v = vm()
        rule.setContent { KonjedTheme("charcoal") {
            val open = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            MainScreen(v, noop.copy(onLogo = { open.value = true }))
            if (open.value) com.konjed.ray.ui.screens.KonjedDialog { open.value = false }
        } }
        rule.onNodeWithTag("logo").performClick()
        repeat(8) { rule.waitForIdle(); rule.mainClock.advanceTimeBy(200) }
        rule.onNodeWithText("Hey! I am konjed!").assertExists()
        captureScreenRoboImage("build/shots/31_logo_hello.png")
        rule.mainClock.advanceTimeBy(4000)
        rule.onNodeWithText("Hey! I am konjed!").assertDoesNotExist()
    }

    @Test fun usagePersian() {
        withSubs(); I18n.set("fa"); com.konjed.ray.data.Usage.setSpeedStep(500)
        val v = AppViewModel(ApplicationProvider.getApplicationContext()); connected(v)
        show("ocean") { MainScreen(v, noop) }
        rule.onNodeWithText("آپلود").performClick(); rule.mainClock.advanceTimeBy(700); usage(); rule.mainClock.advanceTimeBy(1500)
        captureScreenRoboImage("build/shots/32_usage_fa.png")
        I18n.set("en"); com.konjed.ray.data.Usage.setSpeedStep(1000); VpnState.status.value = Status.Disconnected
    }

    @Test fun readme1() = readmeShot("paper", "graph", 1)
    @Test fun readme2() = readmeShot("ocean", "conn", 2)
    @Test fun readme3() = readmeShot("sage", "conn", 3)
    @Test fun readme4() = readmeShot("plum", "graph", 4)
    @Test fun readme5() = readmeShot("apricot", "off", 5)
    @Test fun readme6() = readmeShot("midnight", "conn", 6)

    /** The pictures on the GitHub page. */
    private fun readmeShot(palette: String, mode: String, n: Int) {
        com.konjed.ray.core.Core.previewVersion = "26.12.22"
        val v = vm()
        if (mode != "off") {
            VpnState.status.value = Status.Connected
            VpnState.connectedSince.value = System.currentTimeMillis() - 754000
            var up = 0L; var down = 0L
            repeat(45) { i ->
                val u = (20000 + 15000 * kotlin.math.sin(i / 3.0)).toLong().coerceAtLeast(1000)
                val d = (300000 + 200000 * kotlin.math.sin(i / 5.0 + 1)).toLong().coerceAtLeast(5000)
                up += u; down += d; VpnState.pushTraffic(u, d, up, down)
            }
            v.previewCheck(Check.Ok(142)); v.previewExit(Exit.Known("198.51.100.7", "de"))
        }
        show(palette) { MainScreen(v, noop) }
        if (mode == "graph") { rule.onNodeWithText("UPLOAD").performClick(); rule.mainClock.advanceTimeBy(2000); rule.waitForIdle(); usage() }
        rule.mainClock.advanceTimeBy(1500)
        if (mode != "off") { connected(v); rule.mainClock.advanceTimeBy(1500) }
        captureScreenRoboImage("build/shots/readme_$n.png")
        VpnState.status.value = Status.Disconnected
        com.konjed.ray.core.Core.previewVersion = null
    }

    /** Every home screen icon opens the app through LauncherActivity, so switching icons can't close the app. */
    @Test fun iconsOpenThroughLauncher() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val launchers = ctx.packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER).setPackage(ctx.packageName), android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS)
        org.junit.Assert.assertEquals(com.konjed.ray.ui.theme.Palettes.all.size, launchers.size)
        launchers.forEach { org.junit.Assert.assertEquals("com.konjed.ray.LauncherActivity", it.activityInfo.targetActivity) }
        val a = org.robolectric.Robolectric.buildActivity(com.konjed.ray.LauncherActivity::class.java).create().get()
        val next = org.robolectric.Shadows.shadowOf(a).nextStartedActivity
        org.junit.Assert.assertEquals("com.konjed.ray.MainActivity", next.component!!.className)
        org.junit.Assert.assertTrue(next.flags and android.content.Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        org.junit.Assert.assertTrue(a.isFinishing)
    }

    @Test fun konjedPersianAndAbout() {
        val v = vm(); I18n.set("fa")
        rule.setContent { KonjedTheme("ocean") {
            val open = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            MainScreen(v, noop.copy(onLogo = { open.value = true }))
            if (open.value) com.konjed.ray.ui.screens.KonjedDialog { open.value = false }
        } }
        rule.onNodeWithTag("appName").performClick()
        repeat(8) { rule.waitForIdle(); rule.mainClock.advanceTimeBy(200) }
        rule.onNodeWithText("سلام! من کنجدم!", substring = true).assertExists()
        rule.onNodeWithText("دانلود آخرین نسخه").assertExists()
        org.junit.Assert.assertEquals(0, rule.onAllNodesWithText("کانال تلگرام").fetchSemanticsNodes().size)
        captureScreenRoboImage("build/shots/55_konjed_fa.png")
        I18n.set("en")
    }

    @Test fun konjedAboutEnglish() {
        val v = vm()
        rule.setContent { KonjedTheme("paper") {
            val open = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            MainScreen(v, noop.copy(onLogo = { open.value = true }))
            if (open.value) com.konjed.ray.ui.screens.KonjedDialog { open.value = false }
        } }
        rule.onNodeWithTag("appName").performClick()
        repeat(8) { rule.waitForIdle(); rule.mainClock.advanceTimeBy(200) }
        rule.onNodeWithText("Made with ❤️ using Claude").assertExists()
        captureScreenRoboImage("build/shots/56_konjed_about.png")
    }

    /** Going back from Rename must be finished in well under half a second. */
    @Test fun renameBackIsQuick() {
        withSubs()
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.SubscriptionMenu(v, Repository.store.value.subs[0], {}, {}) }
        rule.onNodeWithText("Rename").performClick(); repeat(6) { rule.waitForIdle(); rule.mainClock.advanceTimeBy(100) }
        captureScreenRoboImage("build/shots/33_rename.png")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Save").performClick()
        rule.mainClock.advanceTimeBy(320)
        rule.onNodeWithText("Save").assertDoesNotExist()
        rule.onNodeWithText("Rename").assertExists()
        captureScreenRoboImage("build/shots/34_rename_back.png")
        rule.mainClock.autoAdvance = true
    }

    @Test fun iconSwitching() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun entries() = ctx.packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER).setPackage(ctx.packageName), 0).map { it.activityInfo.name.substringAfterLast('.') }
        for (id in listOf("ocean", "paper") + com.konjed.ray.ui.theme.Palettes.all.map { it.id } + "paper") {
            com.konjed.ray.ui.theme.AppIcon.apply(ctx, id)
            org.junit.Assert.assertEquals(listOf("Icon" + id.replaceFirstChar { it.uppercase() }), entries())
        }
        com.konjed.ray.ui.theme.AppIcon.apply(ctx, "rose")
        com.konjed.ray.ui.theme.HomeIcon.pin(ctx, "rose"); com.konjed.ray.ui.theme.HomeIcon.update(ctx, "paper")
        com.konjed.ray.ui.theme.AppIcon.apply(ctx, "paper")
    }

    @Test fun iconFollowsThemeOrStays() {
        val prefs = com.konjed.ray.ui.theme.ThemePrefs
        fun check(id: String) { org.junit.Assert.assertEquals(id, prefs.iconId) }
        prefs.set("mocha"); check("mocha")
        prefs.setIconFollows(false); prefs.set("sky"); check("mocha")
        prefs.setIcon("rose"); check("rose"); prefs.set("paper"); check("rose")
        prefs.setIconFollows(true); check("paper")
    }

    @Test fun iconPicker() {
        val v = vm()
        show("midnight") { MainScreen(v, noop); com.konjed.ray.ui.screens.AppearanceSheet {} }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Bordeaux")).performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        captureScreenRoboImage("build/shots/40_icon_picker.png")
        org.junit.Assert.assertEquals("bordeaux", com.konjed.ray.ui.theme.ThemePrefs.iconId); com.konjed.ray.ui.theme.ThemePrefs.setIconFollows(true)
    }

    @Test fun newThemes() {
        withSubs(); VpnState.status.value = Status.Disconnected
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        val id = androidx.compose.runtime.mutableStateOf("sky")
        rule.setContent { KonjedTheme(id.value) { MainScreen(v, noop) } }
        for (n in listOf("sky", "lavender", "apricot", "forest", "mocha", "midnight", "burgundy", "bordeaux")) {
            id.value = n; rule.waitForIdle(); rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
            captureScreenRoboImage("build/shots/41_$n.png")
        }
    }

    @Test fun autoUpdateMenu() {
        val v = vm(); val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        show("burgundy") { MainScreen(v, noop); com.konjed.ray.ui.screens.SettingsSheet(v, {}, {}) }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithText("Off").performScrollTo().performClick(); rule.mainClock.advanceTimeBy(800); rule.waitForIdle()
        captureScreenRoboImage("build/shots/43_auto_update.png")
        rule.onNodeWithText("Every 12 hours").performScrollTo().performClick(); rule.waitForIdle()
        val js = ctx.getSystemService(android.app.job.JobScheduler::class.java)
        org.junit.Assert.assertEquals(listOf(4 * 3_600_000L), js.allPendingJobs.map { it.intervalMillis })
        org.junit.Assert.assertTrue(js.allPendingJobs[0].isPersisted)
        com.konjed.ray.service.AutoUpdate.set(ctx, 0)
        org.junit.Assert.assertEquals(0, js.allPendingJobs.size)
    }

    @Test fun alpnDropdown() {
        val v = vm()
        show("bordeaux") { EditDialog(v, null, ServerConfig(alpn = "h2, http/1.1"), {}, {}) }
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[0].performScrollToNode(androidx.compose.ui.test.hasText("ALPN"))
        rule.onNodeWithText("h2,http/1.1").performClick(); rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        captureScreenRoboImage("build/shots/44_alpn.png")
    }

    @Test fun allowInsecureToggle() {
        val v = vm()
        show("lavender") { EditDialog(v, null, ServerConfig(insecure = true), {}, {}) }
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction())[0].performScrollToNode(androidx.compose.ui.test.hasText("Allow insecure"))
        rule.mainClock.advanceTimeBy(800); rule.waitForIdle()
        captureScreenRoboImage("build/shots/42_allow_insecure.png")
    }

    private val geo = Geo("Frankfurt", "Hesse", "HE", "60311", "Germany", "DE", "EU", "Example Networks", "Example Networks GmbH", 64500,
        "Europe/Berlin", 50.1109, 8.6821)

    private fun connected(v: AppViewModel) {
        VpnState.status.value = Status.Connected
        VpnState.connectedSince.value = System.currentTimeMillis() - 125000
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(300); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        v.previewExit(Exit.Known("203.0.113.42", "de", geo))
    }

    @Test fun ipDetailsOpen() {
        val v = vm(); connected(v)
        show("paper") { MainScreen(v, noop) }
        rule.onNodeWithTag("ipHandle").performClick()
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        captureScreenRoboImage("build/shots/17_ip_details.png")
        VpnState.status.value = Status.Disconnected
    }

    @Test fun connectingUntilIp() {
        val v = vm()
        VpnState.status.value = Status.Connected
        org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(300); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        v.previewExit(Exit.Loading)
        show("ocean") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/18_connecting_until_ip.png")
        VpnState.status.value = Status.Disconnected
    }

    @Test fun subscriptionMenu() {
        withSubs()
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        val st = Repository.store.value
        Repository.replaceForTest(st.copy(subs = st.subs.map { if (it.id == "s1") it.copy(updatedAt = System.currentTimeMillis() - 300000,
            upload = 2_000_000_000, download = 17_500_000_000, total = 100_000_000_000, expire = 1_800_000_000) else it }))
        show("paper") { MainScreen(v, noop); com.konjed.ray.ui.screens.SubscriptionMenu(v, Repository.store.value.subs[0], {}, {}) }
        captureScreenRoboImage("build/shots/19_sub_menu.png")
    }

    @Test fun persianConnected() {
        withSubs()
        I18n.set("fa")
        val v = AppViewModel(ApplicationProvider.getApplicationContext()); connected(v)
        show("paper") { MainScreen(v, noop) }
        rule.onNodeWithTag("ipHandle").performClick()
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        captureScreenRoboImage("build/shots/20_persian.png")
        I18n.set("en"); VpnState.status.value = Status.Disconnected
    }

    @Test fun compactAndLarge() {
        withSubs()
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        com.konjed.ray.ui.theme.ThemePrefs.size.value = 0
        show("charcoal") { MainScreen(v, noop) }
        captureScreenRoboImage("build/shots/21_compact.png")
        com.konjed.ray.ui.theme.ThemePrefs.size.value = 2
        rule.mainClock.advanceTimeBy(1500); rule.waitForIdle()
        captureScreenRoboImage("build/shots/22_large.png")
        com.konjed.ray.ui.theme.ThemePrefs.size.value = 1
    }

    @Test fun chineseAppearance() {
        val v = vm()
        I18n.set("zh")
        show("plum") { MainScreen(v, noop); com.konjed.ray.ui.screens.AppearanceSheet {} }
        rule.mainClock.advanceTimeBy(1500)
        captureScreenRoboImage("build/shots/23_appearance_zh.png")
        I18n.set("en")
    }

    @Test fun russianShareQr() {
        I18n.set("ru")
        show("sage") { com.konjed.ray.ui.screens.ShareSheet("My provider", "URL", "https://sub.example.com/abc123", "Scan", "Copy URL", "https://sub.example.com/abc123") {} }
        rule.onNodeWithText("Показать QR-код").performClick()
        rule.mainClock.advanceTimeBy(2000); rule.waitForIdle()
        captureScreenRoboImage("build/shots/24_share_qr_ru.png")
        I18n.set("en")
    }
}
