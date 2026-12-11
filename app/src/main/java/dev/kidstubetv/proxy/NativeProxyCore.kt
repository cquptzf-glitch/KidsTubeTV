package dev.kidstubetv.proxy

/**
 * Boundary for the single libmihomo-android JNI backend.
 * The established TUN fd is transferred to the native core.
 */
internal interface NativeProxyCore {
    val tunAddress: String
    val tunAddressIpv6: String
    val tunDns: String
    val tunDnsIpv6: String
    val tunMtu: Int get() = 9000

    fun updateSystemDns(servers: List<String>)

    fun setup(
        nativeLibraryDirectory: String,
        configDirectory: String,
        sdk: Int,
        selected: Map<String, String>,
        done: (String?) -> Unit
    )

    /** Return false if the core rejects the TUN descriptor. */
    fun startTun(
        fd: Int,
        stack: String = "gvisor",
        enableIpv6: Boolean = true,
        callbacks: NativeTunCallbacks
    ): Boolean

    fun stopTun()
}

internal interface ProxyControlBackend {
    fun queryGroups(done: (Result<List<ProxyGroup>>) -> Unit)
    fun select(group: String, node: String, done: (Result<String>) -> Unit)
    fun testNode(node: String, done: (Result<String>) -> Unit)
    fun traffic(): String
}
