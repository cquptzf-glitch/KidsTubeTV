package dev.kidstubetv

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import dev.kidstubetv.data.ParentSession
import dev.kidstubetv.proxy.CoreLogBuffer
import dev.kidstubetv.proxy.KidsVpnService

/**
 * Enforces the app-only VPN lifecycle:
 * start when entering KidsTubeTV, stop promptly when leaving so the TV system
 * and all other apps keep their normal network access.
 */
class KidsApp : Application(), Application.ActivityLifecycleCallbacks {
    private val handler = Handler(Looper.getMainLooper())
    private var activeScreens = 0
    private val disconnect = object : Runnable {
        override fun run() {
            if (activeScreens != 0) return
            if (ParentSession.externalUiAuthorized()) {
                // Keep VPN only while parent briefly uses system file picker / OAuth.
                handler.postDelayed(this, 3000)
            } else {
                CoreLogBuffer.record("LIFECYCLE", "All screens backgrounded -> stopping app-only VPN")
                KidsVpnService.stop(this@KidsApp)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        if (activeScreens == 0) ParentSession.onForeground()
        activeScreens++
        handler.removeCallbacks(disconnect)
    }

    override fun onActivityStopped(activity: Activity) {
        activeScreens = (activeScreens - 1).coerceAtLeast(0)
        if (activeScreens == 0) {
            ParentSession.onBackground()
            // Promptly tear down app-only VPN 3s after leaving KidsTubeTV.
            handler.postDelayed(disconnect, 3000)
        }
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}
