package dev.kidstubetv.proxy

import android.content.Context
import android.content.Intent
import dev.kidstubetv.AppContainer
import java.net.HttpURLConnection
import java.net.URL

/**
 * Best-effort connectivity check for the current app-only Android VPN.
 * Uses AppContainer.ioExecutor instead of spawning raw Threads.
 */
object ProxyNetworkHealth {
    const val ACTION_CHANGED = "dev.kidstubetv.proxy.HEALTH_CHANGED"

    enum class State { UNKNOWN, ONLINE, UNREACHABLE }
    @Volatile var state = State.UNKNOWN
        private set
    @Volatile var diagnostic: String = ""
        private set
    private val sessions = ProbeSessionGate()
    private var failures = 0

    @Synchronized
    private fun update(context: Context, next: State, message: String) {
        if (ProxyStatus.phase != ProxyStatus.Phase.READY && next != State.UNKNOWN) return
        if (state == next && diagnostic == message) return
        state = next
        diagnostic = message
        context.sendBroadcast(Intent(ACTION_CHANGED).setPackage(context.packageName))
    }

    fun reset(context: Context) {
        sessions.invalidate()
        synchronized(this) { failures = 0 }
        update(context.applicationContext, State.UNKNOWN, "")
    }

    fun check(context: Context) {
        val app = context.applicationContext
        if (ProxyStatus.phase != ProxyStatus.Phase.READY) return
        val sessionId = sessions.begin() ?: return
        AppContainer.ioExecutor.execute {
            var reachable = false
            var latencyMs = -1L
            try {
                val started = System.currentTimeMillis()
                val conn = URL("https://www.gstatic.com/generate_204")
                    .openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5500
                conn.readTimeout = 5500
                conn.useCaches = false
                try {
                    reachable = conn.responseCode == 204
                    latencyMs = System.currentTimeMillis() - started
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                CoreLogBuffer.record("HEALTH", "Probe exception: ${e.javaClass.simpleName}")
                reachable = false
            } finally {
                if (sessions.complete(sessionId) &&
                    ProxyStatus.phase == ProxyStatus.Phase.READY) {
                    if (reachable) {
                        synchronized(this) { failures = 0 }
                        CoreLogBuffer.record("HEALTH", "generate_204 OK (${latencyMs}ms)")
                        update(app, State.ONLINE, "")
                    } else {
                        val count = synchronized(this) { ++failures }
                        if (count >= 2) {
                            update(app, State.UNREACHABLE, "隧道已建立，但连接 Google 检查失败")
                        }
                    }
                }
            }
        }
    }
}
