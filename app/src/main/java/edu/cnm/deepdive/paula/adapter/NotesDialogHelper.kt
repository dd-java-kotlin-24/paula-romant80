package edu.cnm.deepdive.paula.adapter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.util.Linkify
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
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
            setLineSpacing(0f, 1.25f)
            setTextIsSelectable(true)
            autoLinkMask = Linkify.WEB_URLS
            linksClickable = true
            setPadding(padH, padV, padH, padV)
        }
        val scrollView = ScrollView(context).apply {
            addView(textView)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(scrollView)
            .setNeutralButton(R.string.action_copy) { _, _ ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(title, notes))
                Toast.makeText(context, R.string.toast_notes_copied, Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton(R.string.action_close, null)
            .show()
    }
}
