package edu.cnm.deepdive.paula.adapter

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import edu.cnm.deepdive.paula.R

/**
 * Shared urgency color-coding helper for task and routine cards.
 */
object PriorityStyleHelper {

    fun applyPriorityStyle(
        cardView: MaterialCardView,
        priorityBadge: TextView,
        priority: Int,
        isCompleted: Boolean
    ) {
        val context = cardView.context
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val (label, strokeColor, badgeTextColor) = when {
            priority >= 2 -> Triple(
                context.getString(R.string.priority_high),
                if (isNight) Color.parseColor("#EF5350") else Color.parseColor("#D32F2F"),
                if (isNight) Color.parseColor("#FFCDD2") else Color.parseColor("#B71C1C")
            )
            priority == 1 -> Triple(
                context.getString(R.string.priority_medium),
                if (isNight) Color.parseColor("#FFD54F") else Color.parseColor("#F9A825"),
                if (isNight) Color.parseColor("#FFE082") else Color.parseColor("#8D5B00")
            )
            else -> Triple(
                context.getString(R.string.priority_low),
                if (isNight) Color.parseColor("#66BB6A") else Color.parseColor("#2E7D32"),
                if (isNight) Color.parseColor("#C8E6C9") else Color.parseColor("#1B5E20")
            )
        }
        val cardAlpha = if (isCompleted) 14 else 30
        val badgeAlpha = if (isCompleted) 22 else 42
        val cardTint = Color.argb(cardAlpha, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
        val badgeBg = Color.argb(badgeAlpha, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))

        cardView.strokeColor = strokeColor
        cardView.setCardBackgroundColor(cardTint)
        priorityBadge.text = label
        priorityBadge.setTextColor(badgeTextColor)
        priorityBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12f * context.resources.displayMetrics.density
            setColor(badgeBg)
        }
        priorityBadge.visibility = View.VISIBLE
    }
}
