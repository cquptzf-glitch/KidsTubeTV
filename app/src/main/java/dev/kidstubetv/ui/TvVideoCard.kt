package dev.kidstubetv.ui

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import dev.kidstubetv.data.KidVideo

/**
 * Unified 16:9 TV-style video card shared across TV and Phone with animated focus lift.
 */
object TvVideoCard {
    fun make(activity: Activity, video: KidVideo, onClick: () -> Unit): View =
        make(activity, video, TvUi.dp(activity, 292), onClick)

    fun make(activity: Activity, video: KidVideo, widthPixels: Int, onClick: () -> Unit): View {
        val height = (widthPixels * 9f / 16f).toInt()
        val handheld = UiDevice.isHandheld(activity)
        val item = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = true
            isClickable = true
            clipChildren = false
            clipToPadding = false
            transitionName = "video:${video.id}"
            background = cardContainerShape(activity, false)
            setPadding(TvUi.dp(activity, 6), TvUi.dp(activity, 6),
                TvUi.dp(activity, 6), TvUi.dp(activity, 10))
            setOnClickListener { onClick() }
        }
        val image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = video.title
            background = TvUi.rounded(activity, TvUi.surfaceRaised, 14)
            clipToOutline = true
        }
        val imageHolder = FrameLayout(activity).apply {
            background = TvUi.rounded(activity, TvUi.bgElevated, 14)
            clipToOutline = true
            addView(image, FrameLayout.LayoutParams(-1, -1))
        }
        item.addView(imageHolder, LinearLayout.LayoutParams(-1, height))
        val title = TvUi.label(activity, video.title, if (handheld) 14f else 17f).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTypeface(typeface, Typeface.BOLD)
            setPadding(TvUi.dp(activity, 6), TvUi.dp(activity, 8), TvUi.dp(activity, 6), TvUi.dp(activity, 2))
        }
        item.addView(title)
        item.addView(TvUi.label(activity, video.channelTitle, if (handheld) 12f else 13f).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(TvUi.muted)
            setPadding(TvUi.dp(activity, 6), 0, TvUi.dp(activity, 6), 0)
        })
        item.setOnFocusChangeListener { v, focused ->
            item.background = cardContainerShape(activity, focused)
            title.setTextColor(if (focused) TvUi.accent else TvUi.text)
            UiMotion.animateFocus(v, focused, 1.045f, 12)
        }
        val fallbackUrl = if (video.id.matches(Regex("[A-Za-z0-9_-]{11}")))
            "https://i.ytimg.com/vi/${video.id}/hqdefault.jpg" else ""
        if (video.thumbnailUrl.startsWith("https://") || fallbackUrl.isNotBlank()) {
            val request = Glide.with(activity)
                .load(video.thumbnailUrl.takeIf { it.startsWith("https://") } ?: fallbackUrl)
                .override(widthPixels, height)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .placeholder(android.R.drawable.ic_media_play)
            if (fallbackUrl.isNotBlank() && fallbackUrl != video.thumbnailUrl) {
                request.error(Glide.with(activity).load(fallbackUrl)
                    .override(widthPixels, height)
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC))
            } else request.error(android.R.drawable.ic_menu_report_image)
            request.centerCrop().into(image)
        }
        item.layoutParams = LinearLayout.LayoutParams(widthPixels, -2)
        return item
    }

    private fun cardContainerShape(activity: Activity, focused: Boolean): GradientDrawable =
        GradientDrawable().apply {
            setColor(if (focused) TvUi.surfaceRaised else TvUi.surface)
            cornerRadius = TvUi.dp(activity, 18).toFloat()
            setStroke(
                TvUi.dp(activity, if (focused) 3 else 1),
                if (focused) TvUi.accent else TvUi.border
            )
        }
}
