package dev.kidstubetv.proxy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import dev.kidstubetv.AppContainer
import dev.kidstubetv.ui.MainActivity
import java.util.concurrent.atomic.AtomicInteger

/**
 * Android user-consented VPN. Only this package is routed into TUN; the rest of the
 * TV keeps its normal connection. No root, private API, or global VPN changes.
 */
class KidsVpnService : VpnService() {
    private val sessions = VpnSessionGate()
    private val consecutiveProtectFailures = AtomicInteger(0)

    private fun tunCallbacks(sessionId: Long) = object : NativeTunCallbacks {
        override fun protectSocket(fd: Int): Boolean {
            val success = this@KidsVpnService.protect(fd)
            if (success) {
                consecutiveProtectFailures.set(0)
            } else {
                // Go may close transient sockets while Control() runs; only fail the
                // tunnel after repeated consecutive protect(fd) rejections.
                val failures = consecutiveProtectFailures.incrementAndGet()
                CoreLogBuffer.record("VPN", "protect(fd) returned false (#$failures)")
                if (failures >= MAX_CONSECUTIVE_PROTECT_FAILURES) {
                    main.post { fail("VPN_PROTECT_FAILED：内核套接字保护连续失败", sessionId) }
                }
            }
            return success
        }
        override fun resolverProcess(protocol: Int, source: String, target: String, uid: Int) = ""
    }

    private val core: NativeProxyCore = NativeCoreFactory.create()
    private val main = Handler(Looper.getMainLooper())
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val subscriptionPoll = object : Runnable {
        override fun run() {
            if (SubscriptionRefreshSchedule.shouldPoll(
                    ProxyStatus.phase == ProxyStatus.Phase.READY, sessions.isActive()
                )) {
                SubscriptionUpdater.updateIfDue(applicationContext)
                main.postDelayed(this, SubscriptionRefreshSchedule.POLL_INTERVAL_MS)
            }
        }
    }
    private var tunStarted = false
    private var tunAttempted = false
    private var failed = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopNow()
            ACTION_START -> {
                val sessionId = sessions.start()
                if (sessionId != null) {
                    failed = false
                    consecutiveProtectFailures.set(0)
                    ProxyNetworkHealth.reset(this)
                    try {
                        ensureForeground()
                        CoreLogBuffer.record("VPN", "Starting app-only Mihomo VPN session #$sessionId")
                        ProxyStatus.update(this, ProxyStatus.Phase.STARTING, "VPN_CORE_STARTING：正在加载代理配置")
                        startCoreAsync(sessionId)
                    } catch (_: Throwable) {
                        fail("VPN_FOREGROUND_FAILED：无法启动 VPN 前台服务", sessionId)
                    }
                }
            }
        }
        return Service.START_NOT_STICKY
    }

    private fun startCoreAsync(sessionId: Long) {
        AppContainer.ioExecutor.execute {
            try {
                val store = AppContainer.settings(applicationContext)
                val profile = store.profileFile
                require(profile.isFile) { "Missing Mihomo profile. Import in Parent Settings." }
                if (!isCurrent(sessionId)) return@execute
                val hostDns = SystemDnsResolver.resolve(applicationContext)
                val tunStack = store.tunStack
                val ipv6Guard = store.ipv6GuardEnabled
                core.setup(
                    applicationInfo.nativeLibraryDir,
                    profile.parentFile!!.absolutePath,
                    Build.VERSION.SDK_INT,
                    store.selectedProxyNodes
                ) { error ->
                    main.post {
                        if (!isCurrent(sessionId)) return@post
                        if (!error.isNullOrEmpty()) {
                            CoreLogBuffer.record("SETUP", "quickSetup failed: $error")
                            fail(VpnFailurePolicy.fromSetup(error), sessionId)
                        } else {
                            // Sync host DNS immediately after Clash.load/quickSetup so proxy
                            // server hostnames resolve on Android (which lacks /etc/resolv.conf).
                            core.updateSystemDns(hostDns)
                            establishTun(sessionId, tunStack, ipv6Guard)
                        }
                    }
                }
            } catch (error: Throwable) {
                CoreLogBuffer.record("SETUP", "Exception: ${error.javaClass.simpleName}")
                main.post { fail(VpnFailurePolicy.fromException(error, "SETUP"), sessionId) }
            }
        }
    }

    private fun isCurrent(sessionId: Long): Boolean = sessions.current(sessionId)

    /** Only our app enters the VPN; an empty allowlist would route all apps. */
    private fun appOnlyBuilder(enableIpv6: Boolean): Builder = Builder().apply {
        setSession("KidsTubeTV")
        setMtu(core.tunMtu)
        addAddress(core.tunAddress, 30)
        addRoute("0.0.0.0", 0)
        addDnsServer(core.tunDns)
        if (enableIpv6) {
            addAddress(core.tunAddressIpv6, 126)
            addRoute("::", 0)
            addDnsServer(core.tunDnsIpv6)
        }
        addAllowedApplication(AppOnlyVpnScope.allowedPackage(packageName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setMetered(false)
        }
    }

    private fun establishTun(sessionId: Long, tunStack: String, enableIpv6: Boolean) {
        if (!isCurrent(sessionId)) return
        var detachedFd = -1
        try {
            val builder = appOnlyBuilder(enableIpv6)
            val pfd = builder.establish() ?: error("System refused to establish VPN")
            detachedFd = pfd.detachFd()
            tunAttempted = true
            check(core.startTun(detachedFd, tunStack, enableIpv6, tunCallbacks(sessionId))) {
                "Native proxy core refused the TUN descriptor"
            }
            detachedFd = -1 // Ownership transferred to native Mihomo core.
            tunStarted = true
            registerNetworkObserver()
            CoreLogBuffer.record("VPN", "TUN ready (stack=$tunStack, ipv6Guard=$enableIpv6)")
            ProxyStatus.update(this, ProxyStatus.Phase.READY, "VPN_TUN_ESTABLISHED：隧道已连接（$tunStack）")
            ProxyNetworkHealth.check(applicationContext)
            main.removeCallbacks(subscriptionPoll)
            main.post(subscriptionPoll)
        } catch (error: Throwable) {
            if (detachedFd >= 0) {
                runCatching { ParcelFileDescriptor.adoptFd(detachedFd).close() }
            }
            CoreLogBuffer.record("TUN", "establishTun failed: ${error.javaClass.simpleName}")
            fail(VpnFailurePolicy.fromException(error, "TUN"), sessionId)
        }
    }

    private fun registerNetworkObserver() {
        unregisterNetworkObserver()
        runCatching {
            val cm = getSystemService(ConnectivityManager::class.java) ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    runCatching { setUnderlyingNetworks(arrayOf(network)) }
                    val props = runCatching { cm.getLinkProperties(network) }.getOrNull()
                    core.updateSystemDns(SystemDnsResolver.resolveFromLinkProperties(props))
                }
                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    core.updateSystemDns(SystemDnsResolver.resolveFromLinkProperties(linkProperties))
                }
            }
            cm.registerNetworkCallback(request, cb)
            networkCallback = cb
        }
    }

    private fun unregisterNetworkObserver() {
        val cb = networkCallback ?: return
        networkCallback = null
        runCatching {
            getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb)
        }
    }

    private fun ensureForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "KidsTubeTV proxy", NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("KidsTubeTV 应用专属代理")
            .setContentText("仅 KidsTubeTV 使用内置 Mihomo 隧道")
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun fail(message: String, sessionId: Long) {
        if (!isCurrent(sessionId)) return
        failed = true
        CoreLogBuffer.record("ERROR", message)
        ProxyStatus.update(this, ProxyStatus.Phase.ERROR, message)
        stopNow()
    }

    private fun stopNow() {
        main.removeCallbacks(subscriptionPoll)
        unregisterNetworkObserver()
        if (!sessions.stop()) {
            stopSelf()
            return
        }
        val cleanup = runCatching {
            if (tunAttempted) core.stopTun()
        }
        tunStarted = false
        tunAttempted = false
        if (cleanup.isFailure) {
            failed = true
            ProxyStatus.update(this, ProxyStatus.Phase.ERROR,
                "VPN_CLEANUP_FAILED：原生网络资源清理失败")
        } else if (!failed) {
            CoreLogBuffer.record("VPN", "Disconnected cleanly")
            ProxyStatus.update(this, ProxyStatus.Phase.OFF, "已断开")
        }
        ProxyNetworkHealth.reset(this)
        stopForeground(true)
        stopSelf()
    }

    override fun onRevoke() {
        stopNow()
        super.onRevoke()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopNow()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "dev.kidstubetv.action.START_PROXY"
        const val ACTION_STOP = "dev.kidstubetv.action.STOP_PROXY"
        private const val CHANNEL_ID = "kidstubetv_proxy"
        private const val NOTIFICATION_ID = 17
        private const val MAX_CONSECUTIVE_PROTECT_FAILURES = 5

        fun start(context: android.content.Context) {
            val intent = Intent(context, KidsVpnService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: android.content.Context) {
            context.stopService(Intent(context, KidsVpnService::class.java))
        }
    }
}
