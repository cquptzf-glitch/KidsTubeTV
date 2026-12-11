package dev.kidstubetv.proxy

import io.github.oviron.libmihomo.Clash
import io.github.oviron.libmihomo.InvokeInterface
import io.github.oviron.libmihomo.TunInterface
import org.json.JSONObject

internal object NativeCoreFactory {
    fun create(): NativeProxyCore = LibMihomoCore()
}

internal class LibMihomoCore : NativeProxyCore {
    // Standard Android sing-tun subnet: .1 is local TUN interface, .2 is hijacked DNS endpoint.
    override val tunAddress = "172.19.0.1"
    override val tunAddressIpv6 = "fdfe:dcba:9876::1"
    override val tunDns = "172.19.0.2"
    override val tunDnsIpv6 = "fdfe:dcba:9876::2"
    override val tunMtu = 9000

    override fun updateSystemDns(servers: List<String>) {
        if (!Clash.isLoaded() || servers.isEmpty()) return
        val joined = servers.joinToString(",")
        runCatching {
            Clash.updateDNS(joined)
            CoreLogBuffer.record("DNS", "Clash.updateDNS($joined)")
        }.onFailure { err ->
            CoreLogBuffer.record("DNS", "updateDNS failed: ${err.javaClass.simpleName}")
        }
    }

    override fun setup(
        nativeLibraryDirectory: String,
        configDirectory: String,
        sdk: Int,
        selected: Map<String, String>,
        done: (String?) -> Unit
    ) {
        Clash.load(nativeLibraryDirectory)
        Clash.assertReady()
        Clash.setEventListener { raw ->
            if (!raw.isNullOrBlank()) {
                val msg = runCatching {
                    val obj = JSONObject(raw)
                    val method = obj.optString("method")
                    val data = obj.opt("data")?.toString().orEmpty()
                    if (method.isNotBlank()) "$method $data" else data
                }.getOrDefault(raw)
                CoreLogBuffer.record("MIHOMO", msg)
            }
        }
        val init = JSONObject().put("home-dir", configDirectory).put("version", sdk).toString()
        val options = JSONObject().put("selected-map", JSONObject(selected)).toString()
        Clash.quickSetup(init, options, done)
    }

    override fun startTun(
        fd: Int,
        stack: String,
        enableIpv6: Boolean,
        callbacks: NativeTunCallbacks
    ): Boolean {
        val bridge = object : TunInterface {
            override fun protect(fd: Int) {
                callbacks.protectSocket(fd)
            }
            override fun resolverProcess(
                protocol: Int, source: String, target: String, uid: Int
            ): String = callbacks.resolverProcess(protocol, source, target, uid)
        }
        val normalizedStack = when (stack.lowercase()) {
            "gvisor", "mixed", "system" -> stack.lowercase()
            else -> "gvisor"
        }
        val addresses = if (enableIpv6) {
            "$tunAddress/30,$tunAddressIpv6/126"
        } else {
            "$tunAddress/30"
        }
        val dnsList = if (enableIpv6) "$tunDns,$tunDnsIpv6" else tunDns
        CoreLogBuffer.record("TUN", "startTUN stack=$normalizedStack addr=$addresses dns=$dnsList mtu=$tunMtu")
        Clash.startTUN(fd, bridge, "kidstubetv", normalizedStack, addresses, dnsList, tunMtu)
        return true
    }

    override fun stopTun() {
        if (!Clash.isLoaded()) return
        Clash.stopTun()
        Clash.setEventListener(null as InvokeInterface?)
    }
}
