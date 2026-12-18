package com.konjed.ray.core

/** JNI bridge to hev-socks5-tunnel (TUN -> local SOCKS). Registered natively in JNI_OnLoad. */
object TProxy {
    init { System.loadLibrary("hev-socks5-tunnel") }

    @JvmStatic external fun TProxyStartService(configPath: String, fd: Int): Boolean
    @JvmStatic external fun TProxyStopService()
    @JvmStatic external fun TProxyIsRunning(): Boolean
    /** [txPackets, txBytes, rxPackets, rxBytes] */
    @JvmStatic external fun TProxyGetStats(): LongArray?
}
