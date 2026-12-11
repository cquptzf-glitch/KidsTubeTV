package dev.kidstubetv.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * KidsTubeTV V3 Design System: Midnight Cobalt Cinema & Crisp Engineering Dark.
 * Shared across TV and Phone with smooth D-pad focus cursor animations.
 */
internal object TvUi {
    const val bg = 0xFF090E1A.toInt()
    const val bgElevated = 0xFF0F172A.toInt()
    const val surface = 0xFF152036.toInt()
    const val surfaceRaised = 0xFF1E2F4F.toInt()
    const val border = 0xFF273756.toInt()
    const val accent = 0xFF38BDF8.toInt()
    const val mint = accent
    const val warm = 0xFFFBBF24.toInt()
    const val warmFocused = 0xFFFDE68A.toInt()
    const val success = 0xFF34D399.toInt()
    const val danger = 0xFFFB7185.toInt()
    const val text = 0xFFF8FAFC.toInt()
    const val muted = 0xFF94A3B8.toInt()
    const val inkDark = 0xFF090E1A.toInt()

    fun dp(ctx: Context, n: Int) = (ctx.resources.displayMetrics.density * n + 0.5f).toInt()

    fun column(ctx: Context) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val padding = if (UiDevice.isHandheld(ctx)) 18 else 28
        setPadding(dp(ctx, padding), dp(ctx, if (UiDevice.isHandheld(ctx)) 14 else 20),
            dp(ctx, padding), dp(ctx, 22))
        setBackgroundColor(bg)
    }

    fun label(ctx: Context, value: String, sp: Float = 17f, accent: Boolean = false) =
        TextView(ctx).apply {
            text = value
            textSize = sp
            setTextColor(if (accent) TvUi.accent else TvUi.text)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 2), dp(ctx, 4), dp(ctx, 2), dp(ctx, 4))
        }

    fun button(ctx: Context, value: String, click: () -> Unit): Button =
        Button(ctx).apply {
            text = value
            isAllCaps = false
            textSize = 16f
            setTextColor(TvUi.text)
            setTypeface(typeface, Typeface.BOLD)
            background = buttonShape(ctx, false)
            setPadding(dp(ctx, 18), dp(ctx, 11), dp(ctx, 18), dp(ctx, 11))
            setOnClickListener { click() }
            setOnFocusChangeListener { v, focused ->
                background = buttonShape(ctx, focused)
                UiMotion.animateFocus(v, focused, 1.035f, 8)
            }
        }

    fun primaryButton(ctx: Context, value: String, click: () -> Unit): Button =
        button(ctx, value, click).apply {
            setTextColor(inkDark)
            setTypeface(typeface, Typeface.BOLD)
            background = primaryShape(ctx, false)
            setOnFocusChangeListener { v, focused ->
                background = primaryShape(ctx, focused)
                UiMotion.animateFocus(v, focused, 1.045f, 10)
            }
        }

    fun pill(ctx: Context, value: String, active: Boolean, click: () -> Unit): Button =
        Button(ctx).apply {
            text = value
            isAllCaps = false
            isSelected = active
            textSize = if (UiDevice.isHandheld(ctx)) 14f else 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (active) inkDark else TvUi.text)
            background = pillShape(ctx, active, false)
            setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8))
            minHeight = dp(ctx, 40)
            minimumHeight = dp(ctx, 40)
            setOnClickListener { click() }
            setOnFocusChangeListener { v, focused ->
                background = pillShape(ctx, v.isSelected, focused)
                UiMotion.animateFocus(v, focused, 1.05f, 6)
            }
        }

    fun stylePill(btn: Button, active: Boolean, focused: Boolean = btn.hasFocus()) {
        btn.isSelected = active
        btn.setTextColor(if (active) inkDark else TvUi.text)
        btn.background = pillShape(btn.context, active, focused)
    }

    fun input(ctx: Context, hintText: String, value: String, multiline: Boolean = false): EditText =
        EditText(ctx).apply {
            hint = hintText
            setText(value)
            setSingleLine(!multiline)
            if (multiline) minLines = 3
            textSize = 16f
            setTextColor(TvUi.text)
            setHintTextColor(muted)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            background = GradientDrawable().apply {
                setColor(bgElevated)
                cornerRadius = dp(ctx, 12).toFloat()
                setStroke(dp(ctx, 1), border)
            }
            inputType = if (multiline) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else InputType.TYPE_CLASS_TEXT
        }

    fun rounded(ctx: Context, color: Int, radius: Int = 18): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(ctx, radius).toFloat()
        }

    fun stroked(ctx: Context, fillColor: Int, strokeColor: Int, radius: Int = 16, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = dp(ctx, radius).toFloat()
            setStroke(dp(ctx, strokeDp), strokeColor)
        }

    private fun buttonShape(ctx: Context, focused: Boolean) = GradientDrawable().apply {
        setColor(if (focused) surfaceRaised else surface)
        cornerRadius = dp(ctx, 14).toFloat()
        setStroke(dp(ctx, if (focused) 3 else 1), if (focused) accent else border)
    }

    private fun primaryShape(ctx: Context, focused: Boolean) = GradientDrawable().apply {
        setColor(if (focused) warmFocused else warm)
        cornerRadius = dp(ctx, 14).toFloat()
        if (focused) setStroke(dp(ctx, 3), Color.WHITE)
    }

    private fun pillShape(ctx: Context, active: Boolean, focused: Boolean) = GradientDrawable().apply {
        setColor(when {
            active -> accent
            focused -> surfaceRaised
            else -> surface
        })
        cornerRadius = dp(ctx, 999).toFloat()
        setStroke(
            dp(ctx, if (focused) 3 else 1),
            when {
                focused -> Color.WHITE
                active -> accent
                else -> border
            }
        )
    }

    fun space(layout: LinearLayout, ctx: Context, n: Int = 10) =
        layout.addView(View(ctx), LinearLayout.LayoutParams(1, dp(ctx, n)))
}
