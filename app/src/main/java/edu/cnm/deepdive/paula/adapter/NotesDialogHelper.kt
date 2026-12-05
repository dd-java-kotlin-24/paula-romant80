package edu.cnm.deepdive.paula.adapter

import android.content.Context
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R

/**
 * Shared popup dialog displaying full scrollable notes for a task or routine.
 */
object NotesDialogHelper {

    fun show(context: Context, title: String, notes: String) {
        val density = context.resources.displayMetrics.density
        val padH = (24 * density).toInt()
        val padV = (12 * density).toInt()
        val textView = TextView(context).apply {
            text = notes
            textSize = 15f
            setTextIsSelectable(true)
            setPadding(padH, padV, padH, padV)
        }
        val scrollView = ScrollView(context).apply {
            addView(textView)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(scrollView)
            .setPositiveButton(R.string.action_close, null)
            .show()
    }
}
