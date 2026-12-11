package dev.kidstubetv.proxy

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bounded, sanitized in-memory ring buffer for VPN & Mihomo diagnostic logs.
 * Never retains subscription tokens, passwords, UUIDs, or API keys.
 */
object CoreLogBuffer {
    private const val MAX_ENTRIES = 80
    private val entries = ArrayDeque<String>(MAX_ENTRIES)
    private val secretPatterns = listOf(
        Regex("""(?i)(token|password|passwd|secret|uuid|key|auth)=[^&\s"']+"""),
        Regex("""(?i)Bearer\s+[A-Za-z0-9._-]+"""),
        Regex("""https?://[^\s"']+\?[^\s"']+""")
    )

    @Synchronized
    fun record(tag: String, message: String) {
        val safe = sanitize(message).take(220)
        if (safe.isBlank()) return
        val ts = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        if (entries.size >= MAX_ENTRIES) entries.removeFirst()
        entries.addLast("[$ts] $tag: $safe")
    }

    @Synchronized
    fun snapshot(limit: Int = 25): List<String> = entries.takeLast(limit.coerceAtLeast(1))

    @Synchronized
    fun clear() {
        entries.clear()
    }

    internal fun sanitize(raw: String): String {
        var result = raw.replace('\r', ' ').replace('\n', ' ').trim()
        for (pattern in secretPatterns) {
            result = pattern.replace(result, "[REDACTED]")
        }
        return result
    }
}
