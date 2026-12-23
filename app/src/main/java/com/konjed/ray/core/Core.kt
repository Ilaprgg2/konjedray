package com.konjed.ray.core

import android.content.Context
import com.konjed.ray.go.libkray.Libkray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit

/**
 * One place for everything that talks to Xray, whichever version is chosen:
 *  - newest: built into the app (libkray, in-process)
 *  - 26.2.6: a separate Xray program shipped inside the app (libxraylegacy.so), run as its own process;
 *    it's tested and checked through its SOCKS port.
 */
object Core {
    const val LEGACY_VERSION = "26.2.6"
    private const val SOCKS = "127.0.0.1:10808"

    private lateinit var app: Context
    private var proc: Process? = null
    /** Which core is running right now (null = none). */
    @Volatile var runningLegacy: Boolean? = null; private set
    /** Called if the 26.2.6 process stops by itself while connected. */
    @Volatile var onUnexpectedExit: ((String) -> Unit)? = null

    fun init(context: Context) {
        app = context.applicationContext
        runCatching { Libkray.initEnv(app.filesDir.absolutePath) }
    }

    val latestVersion: String by lazy { runCatching { Libkray.coreVersion() }.getOrDefault("?") }

    /** Screenshot tests only: there's no real core there. */
    internal var previewVersion: String? = null
    fun version(legacy: Boolean) = if (legacy) LEGACY_VERSION else previewVersion ?: latestVersion

    private fun bin() = File(app.applicationInfo.nativeLibraryDir, "libxraylegacy.so")

    fun legacyAvailable(): Boolean = runCatching { bin().exists() }.getOrDefault(false)

    // ------------------------------------------------------------------ run

    @Synchronized
    fun start(config: String, legacy: Boolean) {
        stop()
        if (!legacy) {
            Libkray.start(config); runningLegacy = false; return
        }
        val p = launch(config)
        try {
            waitReady(p, 10808)
        } catch (e: Exception) {
            p.destroy(); throw e
        }
        proc = p
        runningLegacy = true
        Thread {
            val code = runCatching { p.waitFor() }.getOrDefault(-1)
            if (proc === p) {
                proc = null; runningLegacy = null
                onUnexpectedExit?.invoke("Xray $LEGACY_VERSION stopped (code $code): ${lastLines(p)}")
            }
        }.apply { isDaemon = true }.start()
    }

    @Synchronized
    fun stop() {
        runCatching { Libkray.stop() }
        proc?.let { p ->
            proc = null
            p.destroy()
            if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly()
        }
        runningLegacy = null
    }

    private val outputs = java.util.Collections.synchronizedMap(java.util.WeakHashMap<Process, ArrayDeque<String>>())

    private fun legacyProblem(config: String): String? {
        val root = runCatching { Json.parseToJsonElement(config) as? JsonObject }.getOrNull()
        val outbounds = root?.get("outbounds") as? kotlinx.serialization.json.JsonArray ?: return null
        for (entry in outbounds) {
            val stream = (entry as? JsonObject)?.get("streamSettings") as? JsonObject
            val network = (stream?.get("network") as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (network == "masque" || network == "xdrive")
                return "Select the Newest Xray core for MASQUE or XDrive."
        }
        return null
    }

    private fun launch(config: String): Process {
        legacyProblem(config)?.let { error(it) }
        val f = File.createTempFile("xray", ".json", app.cacheDir)
        f.writeText(config)
        val pb = ProcessBuilder(bin().absolutePath, "run", "-c", f.absolutePath).redirectErrorStream(true)
        pb.environment()["XRAY_LOCATION_ASSET"] = app.filesDir.absolutePath
        val p = pb.start()
        val buf = ArrayDeque<String>()
        outputs[p] = buf
        Thread {
            runCatching {
                p.inputStream.bufferedReader().forEachLine { line ->
                    synchronized(buf) { buf.addLast(line); while (buf.size > 40) buf.removeFirst() }
                }
            }
        }.apply { isDaemon = true }.start()
        // Xray has read its config once it's listening; remove the file soon after
        Thread { Thread.sleep(8000); f.delete() }.apply { isDaemon = true }.start()
        return p
    }

    private fun lastLines(p: Process): String {
        val buf = outputs[p] ?: return ""
        val lines = synchronized(buf) { buf.toList() }
        val err = lines.lastOrNull { "Failed" in it || "failed" in it || "error" in it.lowercase() } ?: lines.lastOrNull().orEmpty()
        return err.substringAfter("] ").take(400)
    }

    /** Waits until the process listens on [port], or throws with its error output. */
    private fun waitReady(p: Process, port: Int) {
        val deadline = System.currentTimeMillis() + 8000
        while (System.currentTimeMillis() < deadline) {
            if (!p.isAlive) {
                Thread.sleep(100)
                throw IllegalStateException(lastLines(p).ifBlank { "Xray $LEGACY_VERSION exited (code ${p.exitValue()})" })
            }
            val ok = runCatching { Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 200) } }.isSuccess
            if (ok) return
            Thread.sleep(80)
        }
        throw IllegalStateException("Xray $LEGACY_VERSION didn't start in time")
    }

    // ------------------------------------------------------------------ check & measure

    /** Turns "allowInsecure" into a pin of the certificate the server shows now (connects to it). */
    fun pinInsecure(config: String): String = Libkray.pinInsecure(config)

    /** Checks a config with the chosen core. Returns "" when it's valid. */
    fun validate(config: String, legacy: Boolean): String {
        if (!legacy) return runCatching { Libkray.validate(config) }.getOrElse { it.message ?: "invalid" }
        legacyProblem(config)?.let { return it }
        val f = File.createTempFile("check", ".json", app.cacheDir)
        return try {
            f.writeText(stripLog(Libkray.stripInsecure(config)))
            val p = ProcessBuilder(bin().absolutePath, "run", "-test", "-c", f.absolutePath).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            if (!p.waitFor(20, TimeUnit.SECONDS)) { p.destroyForcibly(); return "Checking took too long" }
            if (p.exitValue() == 0) "" else out.lines().filter { it.isNotBlank() && !it.startsWith("Xray ") && "A unified platform" !in it }
                .joinToString(" ").substringAfter("] ").ifBlank { "Xray $LEGACY_VERSION rejected the config" }
        } finally { f.delete() }
    }

    /** Response time of a server, using a temporary core (works while disconnected). */
    fun measureDelay(config: String, url: String, legacy: Boolean): Long {
        if (!legacy) return Libkray.measureDelay(config, url)
        val port = ServerSocket(0).use { it.localPort }
        val p = launch(withTestInbound(config, port))
        try {
            waitReady(p, port)
            return Libkray.measureSocks("127.0.0.1:$port", url)
        } finally {
            p.destroy()
            if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly()
        }
    }

    /** Response time through the running tunnel. */
    fun measureRunning(url: String): Long =
        if (runningLegacy == true) Libkray.measureSocks(SOCKS, url) else Libkray.measureRunning(url)

    /** Fetches a small page through the running tunnel. */
    fun fetchRunning(url: String): String =
        if (runningLegacy == true) Libkray.fetchSocks(SOCKS, url) else Libkray.fetchRunning(url)

    fun errorText(e: String): String = runCatching { Libkray.errorText(e) }.getOrDefault(e)

    // ------------------------------------------------------------------ json helpers

    private fun stripLog(config: String): String {
        val o = runCatching { Json.parseToJsonElement(config) as JsonObject }.getOrNull() ?: return config
        return Json.encodeToString(JsonObject.serializer(), JsonObject(o + ("log" to buildJsonObject { put("loglevel", "none") })))
    }

    /** The same config, but listening on a private SOCKS port and without the log file. */
    private fun withTestInbound(config: String, port: Int): String {
        val o = Json.parseToJsonElement(config) as JsonObject
        val inbound = buildJsonObject {
            put("tag", "socks"); put("listen", "127.0.0.1"); put("port", port); put("protocol", "socks")
            put("settings", buildJsonObject { put("auth", "noauth"); put("udp", true) })
        }
        val m = o.toMutableMap()
        m["inbounds"] = buildJsonArray { add(inbound) }
        m["log"] = buildJsonObject { put("loglevel", "none") }
        return Json.encodeToString(JsonObject.serializer(), JsonObject(m))
    }
}
