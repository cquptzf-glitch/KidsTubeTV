package dev.kidstubetv.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import dev.kidstubetv.data.KidVideo

/**
 * Full-bleed Midnight Cobalt Hero Card shared by TV and Phone.
 * Single clear focus target with warm amber CTA pill and animated sky-blue halo.
 */
object TvHeroCard {
    fun make(activity: Activity, video: KidVideo, section: String, play: () -> Unit): View {
        val compact = UiDevice.dimensions(activity).compactHero
        val radiusDp = if (compact) 18 else 24
        val radius = TvUi.dp(activity, radiusDp).toFloat()
        val root = FrameLayout(activity).apply {
            isFocusable = true
            isClickable = true
            tag = "menu-edge"
            transitionName = "hero:${video.id}"
            clipChildren = false
            clipToPadding = false
            background = TvUi.rounded(activity, TvUi.surface, radiusDp)
            foreground = focusRing(activity, radiusDp, focused = false)
            setOnClickListener { play() }
        }
        val picture = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = video.title
            background = TvUi.rounded(activity, TvUi.surfaceRaised, radiusDp)
            clipToOutline = true
        }
        root.addView(picture, FrameLayout.LayoutParams(-1, -1).apply {
            val inset = TvUi.dp(activity, 3)
            setMargins(inset, inset, inset, inset)
        })

        val scrim = View(activity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    0xF5090E1A.toInt(),
                    0xDE0F172A.toInt(),
                    0x7A152036.toInt(),
                    0x14090E1A.toInt(),
                )
            ).apply { cornerRadius = radius }
            isFocusable = false
        }
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))

        val copy = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                TvUi.dp(activity, if (compact) 20 else 44),
                TvUi.dp(activity, if (compact) 16 else 28),
                TvUi.dp(activity, if (compact) 18 else 16),
                TvUi.dp(activity, if (compact) 16 else 28)
            )
            isFocusable = false
        }
        val eyebrow = TextView(activity).apply {
            text = "✦  $section"
            textSize = if (compact) 12f else 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(TvUi.accent)
            background = TvUi.stroked(activity, 0x3338BDF8.toInt(), 0x6638BDF8.toInt(), 999, 1)
            setPadding(TvUi.dp(activity, 12), TvUi.dp(activity, 4), TvUi.dp(activity, 12), TvUi.dp(activity, 4))
        }
        copy.addView(eyebrow, LinearLayout.LayoutParams(-2, -2).apply {
            bottomMargin = TvUi.dp(activity, if (compact) 8 else 12)
        })
        val title = TvUi.label(activity, video.title, if (compact) 21f else 32f).apply {
            maxLines = if (compact) 2 else 3
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.08f)
        }
        copy.addView(title)
        val channel = TvUi.label(activity, video.channelTitle, if (compact) 13f else 16f).apply {
            setTextColor(TvUi.muted)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        copy.addView(channel)
        TvUi.space(copy, activity, if (compact) 10 else 18)
        val action = TextView(activity).apply {
            text = if (UiDevice.isHandheld(activity)) "▶  轻触立即播放" else "▶  按确定键播放"
            textSize = if (compact) 14f else 17f
            setTextColor(TvUi.inkDark)
            setTypeface(typeface, Typeface.BOLD)
            background = TvUi.rounded(activity, TvUi.warm, 14)
            setPadding(TvUi.dp(activity, 18), TvUi.dp(activity, 10), TvUi.dp(activity, 18), TvUi.dp(activity, 10))
        }
        copy.addView(action, LinearLayout.LayoutParams(-2, -2))
        root.addView(copy, FrameLayout.LayoutParams(
            if (UiDevice.isHandheld(activity)) -1 else TvUi.dp(activity, 560),
            -1, Gravity.START or Gravity.CENTER_VERTICAL
        ))

        root.setOnFocusChangeListener { v, focused ->
            root.foreground = focusRing(activity, radiusDp, focused)
            UiMotion.animateFocus(v, focused, 1.015f, 14)
            action.background = TvUi.rounded(activity, if (focused) TvUi.warmFocused else TvUi.warm, 14)
        }
        val candidate = if (video.id.matches(Regex("[A-Za-z0-9_-]{11}"))) {
            "https://i.ytimg.com/vi/${video.id}/hqdefault.jpg"
        } else video.thumbnailUrl
        if (candidate.startsWith("https://")) {
            Glide.with(activity)
                .load(candidate)
                .override(activity.resources.displayMetrics.widthPixels,
                    (activity.resources.displayMetrics.heightPixels * 0.55f).toInt())
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .error(android.R.drawable.ic_menu_report_image)
                .centerCrop()
                .into(picture)
        }
        return root
    }

    private fun focusRing(activity: Activity, radiusDp: Int, focused: Boolean) =
        GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = TvUi.dp(activity, radiusDp).toFloat()
            setStroke(
                TvUi.dp(activity, if (focused) 4 else 1),
                if (focused) TvUi.accent else TvUi.border
            )
        }
}
