package dev.kidstubetv.data

import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

/**
 * Turn an untrusted Clash/FlClash export into a safe app-only Mihomo profile.
 *
 * Desktop exports often expose mixed-port, allow-lan and an external controller,
 * while minimal/Base64 subscriptions often omit the `dns:` section required by
 * sing-tun DNS hijacking on Android. Normalize both safely.
 */
object ClashProfilePolicy {
    private fun read(content: String): Map<*, *> {
        val bytes = content.toByteArray(Charsets.UTF_8).size
        require(bytes in 12..SubscriptionFormat.MAX_PROFILE_BYTES) {
            "配置文件必须为 12 字节至 4 MiB"
        }
        val opts = LoaderOptions().apply {
            isAllowDuplicateKeys = false
            maxAliasesForCollections = 20
            nestingDepthLimit = 40
            codePointLimit = SubscriptionFormat.MAX_PROFILE_BYTES
        }
        val root = try {
            Yaml(SafeConstructor(opts)).load<Any?>(content)
        } catch (_: Exception) {
            throw IllegalArgumentException("YAML 语法、重复字段或复杂度不符合要求")
        }
        return root as? Map<*, *>
            ?: throw IllegalArgumentException("Clash 配置根节点必须是 YAML 对象")
    }

    fun normalize(input: String): String {
        val original = input.removePrefix("\uFEFF")
        val root = read(original)
        val nodes = root["proxies"] as? List<*>
        val providers = root["proxy-providers"] as? Map<*, *>
        require(!nodes.isNullOrEmpty() || !providers.isNullOrEmpty()) {
            "配置中没有 proxies 或 proxy-providers"
        }

        val copy = linkedMapOf<String, Any?>()
        for ((key, value) in root) {
            if (key !is String) throw IllegalArgumentException("配置根字段必须是字符串")
            copy[key] = value
        }

        // Disable desktop inbound/control listeners on TV; Android owns the app-only TUN.
        copy["allow-lan"] = false
        copy["bind-address"] = "127.0.0.1"
        copy["ipv6"] = false
        for (key in listOf("port", "socks-port", "mixed-port", "redir-port", "tproxy-port")) {
            copy[key] = 0
        }
        for (key in listOf(
            "external-controller", "external-controller-tls", "external-ui",
            "external-ui-url", "external-controller-cors", "secret",
            "listeners", "tun", "ss-config", "vmess"
        )) {
            copy.remove(key)
        }

        // Ensure Mihomo internal DNS is always enabled for sing-tun DNS hijacking.
        copy["dns"] = normalizeDnsSection(copy["dns"] as? Map<*, *>)

        // Bare share lists exported as YAML do not route traffic automatically.
        val groups = copy["proxy-groups"] as? List<*>
        if (groups.isNullOrEmpty() && !nodes.isNullOrEmpty()) {
            val names = nodes.mapNotNull { (it as? Map<*, *>)?.get("name")?.toString() }
                .filter(String::isNotBlank)
            require(names.isNotEmpty()) { "proxies 缺少节点名称" }
            copy["proxy-groups"] = listOf(
                mapOf("name" to "KidsTubeTV 自动选择", "type" to "url-test",
                    "proxies" to names, "url" to "https://www.gstatic.com/generate_204",
                    "interval" to 300),
                mapOf("name" to "KidsTubeTV 手动选择", "type" to "select",
                    "proxies" to (listOf("KidsTubeTV 自动选择") + names))
            )
            if ((copy["rules"] as? List<*>)?.isEmpty() != false) {
                copy["rules"] = listOf("MATCH,KidsTubeTV 手动选择")
            }
        }

        val dump = DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            isPrettyFlow = true
            indent = 2
            width = 120
            lineBreak = DumperOptions.LineBreak.UNIX
        }
        val output = Yaml(dump).dump(copy)
        require(output.toByteArray(Charsets.UTF_8).size <= SubscriptionFormat.MAX_PROFILE_BYTES) {
            "安全处理后的 YAML 超过 4 MiB"
        }
        return output
    }

    private fun normalizeDnsSection(existing: Map<*, *>?): Map<String, Any?> {
        val dns = linkedMapOf<String, Any?>()
        if (existing != null) {
            for ((k, v) in existing) {
                if (k is String) dns[k] = v
            }
        }
        // Always enable Mihomo DNS so sing-tun hijacked port 53 queries resolve cleanly.
        dns["enable"] = true
        dns["ipv6"] = false
        dns.remove("listen")
        if (dns["enhanced-mode"] !is String || (dns["enhanced-mode"] as String).isBlank()) {
            dns["enhanced-mode"] = "fake-ip"
        }
        if (dns["enhanced-mode"] == "fake-ip" && dns["fake-ip-range"] == null) {
            dns["fake-ip-range"] = "198.18.0.1/16"
        }
        val defaultNs = (dns["default-nameserver"] as? List<*>)?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotBlank() && !it.equals("system", ignoreCase = true) }
            .orEmpty()
        if (defaultNs.isEmpty()) {
            dns["default-nameserver"] = listOf("223.5.5.5", "119.29.29.29", "8.8.8.8")
        }
        val nameservers = (dns["nameserver"] as? List<*>)?.filterNotNull().orEmpty()
        if (nameservers.isEmpty()) {
            dns["nameserver"] = listOf(
                "https://dns.alidns.com/dns-query",
                "https://doh.pub/dns-query",
                "223.5.5.5"
            )
            dns["fallback"] = listOf(
                "https://dns.google/dns-query",
                "https://1.1.1.1/dns-query"
            )
            dns["fallback-filter"] = mapOf(
                "geoip" to false,
                "ipcidr" to listOf("240.0.0.0/4")
            )
        }
        return dns
    }

    fun validate(content: String) { normalize(content) }
}
