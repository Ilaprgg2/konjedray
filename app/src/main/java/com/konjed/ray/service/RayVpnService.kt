package com.konjed.ray.service

import com.konjed.ray.ui.t

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.service.quicksettings.TileService
import android.content.ComponentName
import com.konjed.ray.MainActivity
import com.konjed.ray.R
import com.konjed.ray.core.Status
import com.konjed.ray.core.TProxy
import com.konjed.ray.core.VpnState
import com.konjed.ray.core.formatSpeed
import com.konjed.ray.data.Repository
import com.konjed.ray.data.Usage
import com.konjed.ray.core.Core
import com.konjed.ray.parser.ConfigBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * VPN service. Same layout as v2rayNG:
 *   apps -> TUN -> hev-socks5-tunnel -> Xray SOCKS inbound (127.0.0.1:10808) -> proxy outbound
 * This app itself is excluded from the VPN so Xray's own connections go out directly.
 */
class RayVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.konjed.ray.START"
        const val ACTION_STOP = "com.konjed.ray.STOP"
        const val ACTION_RELOAD = "com.konjed.ray.RELOAD"
        const val ACTION_RESTART = "com.konjed.ray.RESTART"
        private const val CHANNEL = "vpn"
        private const val NOTIF_ID = 7

        fun start(ctx: Context) = send(ctx, ACTION_START)
        fun stop(ctx: Context) = send(ctx, ACTION_STOP)
        fun reload(ctx: Context) = send(ctx, ACTION_RELOAD)
        /** Rebuilds the whole VPN (needed when the app list or DNS server changes). */
        fun restart(ctx: Context) = send(ctx, ACTION_RESTART)

        private fun send(ctx: Context, action: String) {
            val i = Intent(ctx, RayVpnService::class.java).setAction(action)
            if (action == ACTION_START) ctx.startForegroundService(i) else ctx.startService(i)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null
    private var statsJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> scope.launch { shutdown() }
            ACTION_RELOAD -> scope.launch { reload() }
            ACTION_RESTART -> scope.launch { restart() }
            else -> {
                startForegroundCompat(buildNotification(t("Connecting…")))
                scope.launch { startVpn() }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
        } else startForeground(NOTIF_ID, n)
    }

    private suspend fun startVpn() {
        if (VpnState.status.value == Status.Connected || VpnState.status.value == Status.Blocked) return
        VpnState.status.value = Status.Connecting
        VpnState.error.value = null
        VpnState.blockedReason.value = null
        val profile = Repository.selected
        if (profile == null) {
            fail(t("Add a server first")); return
        }
        // 1. Bring up the tunnel first, so the kill switch can hold traffic if Xray fails.
        try {
            Core.init(this)
            val settings = Repository.settings
            val builder = Builder()
                .setSession("Konjed Ray")
                .setMtu(1500)
                .addAddress("172.19.0.1", 30)
                .addRoute("0.0.0.0", 0)
                .addAddress("fdfe:dcba:9876::1", 126)
                .addRoute("::", 0)
                .addDnsServer(ConfigBuilder.dnsIp(settings))
                .setConfigureIntent(
                    PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                )
            if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false)
            applyAppRules(builder, settings)
            tun = builder.establish() ?: throw IllegalStateException(t("VPN permission was not granted"))
            File(filesDir, "tunnel.yml").writeText(
                """
                tunnel:
                  mtu: 1500
                  ipv4: 172.19.0.1
                  ipv6: 'fdfe:dcba:9876::1'
                socks5:
                  port: 10808
                  address: 127.0.0.1
                  udp: 'udp'
                misc:
                  tcp-read-write-timeout: 300000
                  udp-read-write-timeout: 60000
                  log-level: warn
                """.trimIndent()
            )
        } catch (e: Exception) {
            fail(friendly(e.message ?: e.toString())); return
        }
        // 2. Start Xray and the forwarder. If Xray refuses the server, block instead of leaking.
        runServer(profile)
    }

    /** Starts Xray for [profile] and connects the tunnel to it; on failure turns the kill switch on. */
    private fun runServer(profile: com.konjed.ray.data.Profile) {
        try {
            val settings = Repository.settings
            Repository.logFile.writeText("")
            Core.onUnexpectedExit = { reason -> scope.launch { if (VpnState.status.value == Status.Connected) block(friendly(reason)) } }
            Core.start(Repository.runtimeConfig(profile, settings, lan = settings.shareLan), settings.legacyCore)
            if (!runCatching { TProxy.TProxyIsRunning() }.getOrDefault(false)) {
                if (!TProxy.TProxyStartService(File(filesDir, "tunnel.yml").absolutePath, tun!!.fd)) {
                    throw IllegalStateException(t("Tunnel failed to start"))
                }
            }
            VpnState.blockedReason.value = null
            VpnState.activeProfileId.value = profile.id
            VpnState.connectedSince.value = System.currentTimeMillis()
            VpnState.status.value = Status.Connected
            updateNotification(profile.name)
            startStats(profile.name)
        } catch (e: Exception) {
            block(friendly(e.message ?: e.toString()))
        }
        requestTileUpdate()
    }

    /** Kill switch: stop forwarding but keep the VPN up, so no traffic leaks around it. */
    private fun block(reason: String) {
        if (Repository.settings.logLevel != "none") {
            runCatching { Repository.logFile.appendText("[Konjed Ray] $reason\n") }
        }
        stopStats()
        runCatching { TProxy.TProxyStopService() }
        runCatching { Core.stop() }
        VpnState.resetTraffic()
        VpnState.activeProfileId.value = null
        VpnState.blockedReason.value = reason
        VpnState.error.value = reason
        VpnState.status.value = Status.Blocked
        updateNotification(t("Kill switch on — internet blocked"), reason)
    }

    private suspend fun reload() {
        val st = VpnState.status.value
        if (st != Status.Connected && st != Status.Blocked) return
        val profile = Repository.selected ?: return
        if (tun == null) return
        runServer(profile)
    }

    /** Rebuilds the VPN from scratch, e.g. after the app list or DNS setting changed. */
    private suspend fun restart() {
        val st = VpnState.status.value
        if (st != Status.Connected && st != Status.Blocked) return
        teardown()
        VpnState.status.value = Status.Disconnected
        startVpn()
    }

    /** Which apps use the VPN. This app is always left out, so Xray's own connections go direct. */
    private fun applyAppRules(builder: Builder, s: com.konjed.ray.data.Settings) {
        val apps = s.apps.filter { it != packageName && runCatching { packageManager.getApplicationInfo(it, 0) }.isSuccess }
        if (s.appMode == "only" && apps.isNotEmpty()) {
            apps.forEach { runCatching { builder.addAllowedApplication(it) } }
        } else {
            builder.addDisallowedApplication(packageName)
            if (s.appMode == "bypass") apps.forEach { runCatching { builder.addDisallowedApplication(it) } }
        }
    }

    private fun friendly(msg: String): String = when {
        "prohibited unless" in msg && "vless" in msg ->
            t("Xray refuses VLESS without TLS/REALITY to a public server (a security rule in recent Xray versions).")
        "prohibited unless" in msg && "trojan" in msg ->
            t("Xray refuses Trojan without TLS to a public server.")
        "couldn't read the certificate" in msg ->
            t("Couldn't connect to the server to read its certificate. Is it online?")
        else -> Core.errorText(msg)
    }

    // the tunnel's counters at the last reading (-1 = nothing read yet)
    private var lastUp = -1L
    private var lastDown = -1L
    private var lastAt = 0L

    private fun startStats(name: String) {
        statsJob?.cancel()
        Usage.startSession()
        statsJob = scope.launch {
            var notifiedAt = 0L
            while (isActive) {
                val step = VpnState.stepMs.value
                val every = if (VpnState.uiVisible) step else 1000
                sample(every / step)?.let { (up, down) ->
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - notifiedAt >= 1900) {
                        // Xray opens this file in append mode. Bound verbose sessions
                        // without replacing the inode held by the writer.
                        val file = Repository.logFile
                        if (file.length() > 2_000_000L) runCatching { file.writeText(Repository.logTail()) }
                        notifiedAt = now
                        updateNotification(name, "↑ ${formatSpeed(up)}   ↓ ${formatSpeed(down)}")
                    }
                }
                delay(every.toLong())
            }
        }
    }

    /** Reads the tunnel's counters, adds the difference to the totals and returns the speeds in bytes per second. */
    @Synchronized private fun sample(points: Int): Pair<Long, Long>? {
        val s = runCatching { TProxy.TProxyGetStats() }.getOrNull()?.takeIf { it.size >= 4 } ?: return null
        val up = s[1]; val down = s[3]
        val now = android.os.SystemClock.elapsedRealtime()
        val first = lastUp < 0
        // if the tunnel restarted, its counters began again from zero
        val du = if (first) 0 else if (up >= lastUp) up - lastUp else up
        val dd = if (first) 0 else if (down >= lastDown) down - lastDown else down
        val ms = now - lastAt
        lastUp = up; lastDown = down; lastAt = now
        if (first || ms <= 0) return null
        Usage.add(du, dd)
        val us = du * 1000 / ms; val ds = dd * 1000 / ms
        VpnState.pushTraffic(us, ds, up, down, points)
        return us to ds
    }

    /** Stops counting: takes one last reading and writes the totals to disk. */
    private fun stopStats() {
        val running = statsJob != null
        statsJob?.cancel(); statsJob = null
        if (running) { sample(1); Usage.save() }
        lastUp = -1; lastDown = -1
    }

    private fun fail(message: String) {
        VpnState.blockedReason.value = null
        VpnState.error.value = message
        teardown()
        VpnState.status.value = Status.Disconnected
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        requestTileUpdate()
    }

    private fun teardown() {
        stopStats()
        runCatching { TProxy.TProxyStopService() }
        Core.onUnexpectedExit = null
        runCatching { Core.stop() }
        runCatching { tun?.close() }
        tun = null
        VpnState.activeProfileId.value = null
        VpnState.blockedReason.value = null
        VpnState.resetTraffic()
    }

    private fun shutdown() {
        VpnState.status.value = Status.Disconnecting
        teardown()
        VpnState.status.value = Status.Disconnected
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        requestTileUpdate()
    }

    override fun onRevoke() {
        scope.launch { shutdown() }
    }

    override fun onDestroy() {
        if (VpnState.status.value != Status.Disconnected) {
            teardown(); VpnState.status.value = Status.Disconnected
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun requestTileUpdate() {
        runCatching { TileService.requestListeningState(this, ComponentName(this, ToggleTileService::class.java)) }
    }

    // ------------------------------------------------------------ notification

    private fun buildNotification(title: String, text: String = ""): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "VPN status", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            })
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, RayVpnService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, t("Disconnect"), stop).build())
            .build()
    }

    private fun updateNotification(name: String, text: String = t("Connected")) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(name, text))
    }
}
