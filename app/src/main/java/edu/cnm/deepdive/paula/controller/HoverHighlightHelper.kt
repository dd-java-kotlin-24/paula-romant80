package edu.cnm.deepdive.paula.controller

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOverlay
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import java.lang.ref.WeakReference

object HoverHighlightHelper {

    private var currentHovered: WeakReference<View>? = null
    private var currentOverlay: GradientDrawable? = null

    fun handleGenericMotionEvent(root: View, ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_HOVER_EXIT -> {
                clearOverlay()
            }
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                val target = findClickableTarget(root, ev.rawX, ev.rawY)
                if (target !== currentHovered?.get()) {
                    clearOverlay()
                    if (target != null && target.width > 0 && target.height > 0) {
                        val colorPrimary = resolveColorPrimary(root.context)
                        val drawable = GradientDrawable().apply {
                            cornerRadius = if (target is com.google.android.material.card.MaterialCardView) 16f * root.resources.displayMetrics.density else 10f * root.resources.displayMetrics.density
                            setColor(ColorUtils.setAlphaComponent(colorPrimary, if (target is com.google.android.material.card.MaterialCardView) 28 else 64))
                            setStroke((2f * root.resources.displayMetrics.density).toInt(), colorPrimary)
                            setBounds(0, 0, target.width, target.height)
                        }
                        val overlay: ViewOverlay = target.overlay
                        overlay.add(drawable)
                        target.invalidate()
                        currentHovered = WeakReference(target)
                        currentOverlay = drawable
                    }
                }
            }
        }
    }

    private fun clearOverlay() {
        currentHovered?.get()?.let { view ->
            currentOverlay?.let { drawable ->
                view.overlay.remove(drawable)
                view.invalidate()
            }
        }
        currentHovered = null
        currentOverlay = null
    }

    private fun findClickableTarget(view: View, rawX: Float, rawY: Float): View? {
        if (!view.isShown) return null
        val rect = android.graphics.Rect()
        if (!view.getGlobalVisibleRect(rect) || !rect.contains(rawX.toInt(), rawY.toInt())) return null

        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) {
                val result = findClickableTarget(view.getChildAt(i), rawX, rawY)
                if (result != null) return result
            }
        }

        return if (view.isClickable && (view !is ViewGroup || view is com.google.android.material.card.MaterialCardView || view.tag != null || view.javaClass.simpleName.contains("Button") || view.javaClass.simpleName.contains("ItemView") || view.javaClass.simpleName.contains("Tab") || view.javaClass.simpleName.contains("Chip"))) {
            view
        } else {
            null
        }
    }

    private fun resolveColorPrimary(context: android.content.Context): Int {
        val typedValue = TypedValue()
        val theme = context.theme
        return if (theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, typedValue, true)) {
            if (typedValue.resourceId != 0) ContextCompat.getColor(context, typedValue.resourceId) else typedValue.data
        } else {
            0xFF6750A4.toInt()
        }
    }
}