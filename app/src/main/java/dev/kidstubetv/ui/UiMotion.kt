package dev.kidstubetv.ui

import android.app.Activity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Unified motion choreography for TV D-pad cursor focus, drawer slides,
 * section crossfades, and activity transitions.
 */
internal object UiMotion {
    private val focusInterpolator = OvershootInterpolator(1.15f)
    private val smoothOut = DecelerateInterpolator(1.8f)

    fun animateFocus(
        view: View,
        focused: Boolean,
        scale: Float = 1.035f,
        elevationDp: Int = 10
    ) {
        view.animate().cancel()
        view.animate()
            .scaleX(if (focused) scale else 1f)
            .scaleY(if (focused) scale else 1f)
            .translationZ(if (focused) TvUi.dp(view.context, elevationDp).toFloat() else 0f)
            .setDuration(if (focused) 160L else 120L)
            .setInterpolator(if (focused) focusInterpolator else smoothOut)
            .start()
    }

    fun fadeInContent(view: View) {
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = TvUi.dp(view.context, 12).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(210L)
            .setInterpolator(smoothOut)
            .start()
    }

    fun slideDrawerIn(drawerHost: View, dimmer: View) {
        dimmer.animate().cancel()
        dimmer.alpha = 0f
        dimmer.visibility = View.VISIBLE
        dimmer.animate().alpha(1f).setDuration(180L).start()

        drawerHost.animate().cancel()
        val shift = -TvUi.dp(drawerHost.context, 48).toFloat()
        drawerHost.translationX = shift
        drawerHost.alpha = 0f
        drawerHost.visibility = View.VISIBLE
        drawerHost.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(200L)
            .setInterpolator(smoothOut)
            .start()
    }

    fun slideDrawerOut(drawerHost: View, dimmer: View, onEnd: () -> Unit = {}) {
        dimmer.animate().cancel()
        dimmer.animate().alpha(0f).setDuration(150L).withEndAction {
            dimmer.visibility = View.GONE
        }.start()

        drawerHost.animate().cancel()
        drawerHost.animate()
            .translationX(-TvUi.dp(drawerHost.context, 40).toFloat())
            .alpha(0f)
            .setDuration(150L)
            .setInterpolator(smoothOut)
            .withEndAction {
                drawerHost.visibility = View.GONE
                drawerHost.translationX = 0f
                drawerHost.alpha = 1f
                onEnd()
            }
            .start()
    }

    @Suppress("DEPRECATION")
    fun applyTransition(activity: Activity) {
        runCatching {
            activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }
}
