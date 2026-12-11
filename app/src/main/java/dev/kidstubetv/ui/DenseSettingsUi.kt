package dev.kidstubetv.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Unified TV-style high-density settings layout for TV and Phone.
 * Two functional panes on wide screens; cleanly stacked on narrow screens with identical visual tokens.
 */
internal object DenseSettingsUi {
    private fun dp(context: Context, value: Int): Int = TvUi.dp(context, value)

    private fun shape(context: Context, color: Int, radius: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, radius).toFloat()
            setStroke(dp(context, 1), TvUi.border)
        }

    fun intro(context: Context, parent: LinearLayout, headline: String, detail: String) {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12))
            background = shape(context, TvUi.bgElevated, 16)
        }
        box.addView(TvUi.label(context, headline, 17f, true).apply {
            setTypeface(typeface, Typeface.BOLD)
        })
        box.addView(TvUi.label(context, detail, 13f).apply {
            setTextColor(TvUi.muted)
        })
        parent.addView(box, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(context, 12)
        })
    }

    fun stats(context: Context, parent: LinearLayout, values: List<Pair<String, String>>): List<TextView> {
        val handheld = UiDevice.isHandheld(context)
        val outputs = mutableListOf<TextView>()
        val chunks = values.chunked(DenseSettingsLayoutPolicy.statsPerRow(handheld))
        chunks.forEach { chunk ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            chunk.forEachIndexed { i, (label, value) ->
                val item = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(context, 14), dp(context, 10), dp(context, 12), dp(context, 10))
                    background = shape(context, TvUi.surface, 14)
                }
                item.addView(TvUi.label(context, label, 12f).apply {
                    setTextColor(TvUi.muted)
                })
                val number = TvUi.label(context, value,
                    if (handheld) 16f else 19f, true).apply {
                    setTypeface(typeface, Typeface.BOLD)
                }
                outputs.add(number)
                item.addView(number)
                row.addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (i != chunk.lastIndex) rightMargin = dp(context, 10)
                })
            }
            parent.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(context, if (handheld) 8 else 12)
            })
        }
        return outputs
    }

    fun twoPanes(
        context: Context,
        parent: LinearLayout,
        leftTitle: String,
        leftHint: String,
        rightTitle: String,
        rightHint: String
    ): Pair<LinearLayout, LinearLayout> {
        val screenWidthDp = context.resources.configuration.screenWidthDp
        val horizontal = DenseSettingsLayoutPolicy.twoColumns(
            UiDevice.isHandheld(context), screenWidthDp
        )
        val container = LinearLayout(context).apply {
            orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        val left = pane(context, leftTitle, leftHint).apply { tag = "settings-pane-left" }
        val right = pane(context, rightTitle, rightHint).apply { tag = "settings-pane-right" }
        if (horizontal) {
            container.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply {
                rightMargin = dp(context, 12)
            })
            container.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        } else {
            container.addView(left, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(context, 12)
            })
            container.addView(right, LinearLayout.LayoutParams(-1, -2))
        }
        parent.addView(container, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(context, 14)
        })
        return left to right
    }

    private fun pane(context: Context, title: String, hint: String): LinearLayout {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 15), dp(context, 13), dp(context, 15), dp(context, 12))
            background = shape(context, TvUi.bgElevated, 16)
        }
        box.addView(TvUi.label(context, title, 17f, true).apply {
            setTypeface(typeface, Typeface.BOLD)
        })
        box.addView(TvUi.label(context, hint, 12f).apply { setTextColor(TvUi.muted) })
        TvUi.space(box, context, 6)
        return box
    }

    fun line(context: Context, parent: LinearLayout, label: String, detail: String) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 4), dp(context, 6), dp(context, 4), dp(context, 6))
        }
        row.addView(TvUi.label(context, label, 14f).apply {
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(-2, -2))
        row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(TvUi.label(context, detail, 13f).apply {
            setTextColor(TvUi.muted)
            gravity = Gravity.END
            maxLines = 2
        })
        parent.addView(row)
    }
}

/** Deterministic layout rules; covered by JVM tests without Android views. */
internal object DenseSettingsLayoutPolicy {
    fun statsPerRow(handheld: Boolean): Int = if (handheld) 2 else 4

    fun twoColumns(handheld: Boolean, screenWidthDp: Int): Boolean =
        !handheld && (screenWidthDp <= 0 || screenWidthDp >= 720)
}
