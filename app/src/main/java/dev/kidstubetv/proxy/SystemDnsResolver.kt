package dev.kidstubetv.proxy

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Resolves host DNS servers from Android ConnectivityManager so libmihomo can
 * resolve proxy server domains (Android has no /etc/resolv.conf for Go stdlib).
 */
internal object SystemDnsResolver {
    val FALLBACK_DNS = listOf("223.5.5.5", "119.29.29.29", "8.8.8.8")

    fun resolve(context: Context): List<String> {
        val props = runCatching {
            val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            val active = cm?.activeNetwork
            if (active != null) cm.getLinkProperties(active) else null
        }.getOrNull()
        return resolveFromLinkProperties(props)
    }

    fun resolveFromLinkProperties(props: LinkProperties?): List<String> {
        val raw = props?.dnsServers.orEmpty().mapNotNull { addr ->
            formatAddress(addr)
        }
        return normalizeDnsList(raw)
    }

    private fun formatAddress(addr: InetAddress): String? {
        if (addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress) return null
        val host = addr.hostAddress?.substringBefore('%')?.trim().orEmpty()
        if (host.isBlank()) return null
        // Prefer IPv4 resolvers first; IPv6 literal servers can fail on IPv4-only links.
        return if (addr is Inet4Address) host else null
    }

    /** Pure, JVM-testable DNS list sanitizer with reliable IP fallbacks. */
    internal fun normalizeDnsList(candidates: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (item in candidates) {
            val cleaned = item.trim()
            if (isValidIpv4(cleaned) && !cleaned.startsWith("127.") && cleaned != "0.0.0.0" &&
                !cleaned.startsWith("172.19.0.")) {
                out.add(cleaned)
            }
        }
        for (fallback in FALLBACK_DNS) {
            if (out.size >= 4) break
            out.add(fallback)
        }
        return out.toList()
    }

    private fun isValidIpv4(value: String): Boolean {
        val parts = value.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull()
            n != null && n in 0..255
        }
    }
}
