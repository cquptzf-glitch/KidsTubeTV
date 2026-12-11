package dev.kidstubetv.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Crisp, high-contrast TV-style cards shared by TV and Phone settings. */
internal object SettingsDecor {
    fun navShape(context: Context, selected: Boolean, focused: Boolean): GradientDrawable =
        GradientDrawable().apply {
            setColor(when {
                selected -> 0xFF1D3B5E.toInt()
                focused -> TvUi.surfaceRaised
                else -> TvUi.surface
            })
            cornerRadius = TvUi.dp(context, 14).toFloat()
            setStroke(
                TvUi.dp(context, if (focused) 3 else 1),
                when {
                    focused -> Color.WHITE
                    selected -> TvUi.accent
                    else -> TvUi.border
                }
            )
        }

    fun statusShape(context: Context) = GradientDrawable().apply {
        setColor(TvUi.surface)
        cornerRadius = TvUi.dp(context, 16).toFloat()
        setStroke(TvUi.dp(context, 1), 0xFF334E73.toInt())
    }

    fun action(
        context: Context, title: String, subtitle: String,
        emphasized: Boolean = false, click: () -> Unit
    ): SettingsActionTile = SettingsActionTile(context, title, subtitle, emphasized, click)
}

internal class SettingsActionTile(
    context: Context, title: String, subtitle: String,
    private val emphasized: Boolean, click: () -> Unit
) : LinearLayout(context) {
    private val titleText = TextView(context).apply {
        text = title
        textSize = if (UiDevice.isHandheld(context)) 15f else 16f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (emphasized) TvUi.inkDark else TvUi.text)
        gravity = Gravity.CENTER_VERTICAL
    }
    private val subtitleText = TextView(context).apply {
        text = subtitle
        textSize = if (UiDevice.isHandheld(context)) 12f else 13f
        setTextColor(if (emphasized) 0xFF1E293B.toInt() else TvUi.muted)
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 2
    }

    init {
        orientation = VERTICAL
        isFocusable = true
        isClickable = true
        minimumHeight = TvUi.dp(context, if (UiDevice.isHandheld(context)) 56 else 64)
        val pad = if (UiDevice.isHandheld(context)) 14 else 16
        setPadding(TvUi.dp(context, pad), TvUi.dp(context, 9),
            TvUi.dp(context, pad), TvUi.dp(context, 9))
        addView(titleText)
        addView(subtitleText)
        background = shape(false)
        setOnFocusChangeListener { v, focused ->
            background = shape(focused)
            UiMotion.animateFocus(v, focused, 1.022f, 8)
        }
        setOnClickListener { click() }
    }

    fun setTitle(value: String) { titleText.text = value }
    fun setSubtitle(value: String) { subtitleText.text = value }

    private fun shape(focused: Boolean) = GradientDrawable().apply {
        setColor(if (emphasized) {
            if (focused) TvUi.warmFocused else TvUi.warm
        } else {
            if (focused) TvUi.surfaceRaised else TvUi.surface
        })
        cornerRadius = TvUi.dp(context, 15).toFloat()
        setStroke(
            TvUi.dp(context, if (focused) 3 else 1),
            if (focused) (if (emphasized) Color.WHITE else TvUi.accent) else TvUi.border
        )
    }
}
