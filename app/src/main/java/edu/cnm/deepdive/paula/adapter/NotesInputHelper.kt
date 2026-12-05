package edu.cnm.deepdive.paula.adapter

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import edu.cnm.deepdive.paula.R

/**
 * Enhances multiline note inputs with smooth nested scrolling and 1-tap clear with Undo.
 */
object NotesInputHelper {

    @SuppressLint("ClickableViewAccessibility")
    fun bind(layout: TextInputLayout, input: TextInputEditText, snackbarAnchor: View) {
        input.setOnTouchListener { view, event ->
            if (input.canScrollVertically(1) || input.canScrollVertically(-1)) {
                view.parent?.requestDisallowInterceptTouchEvent(true)
                if (event.actionMasked == MotionEvent.ACTION_UP ||
                    event.actionMasked == MotionEvent.ACTION_CANCEL
                ) {
                    view.parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            false
        }

        layout.setEndIconOnClickListener {
            val previous = input.text?.toString().orEmpty()
            if (previous.isEmpty()) return@setEndIconOnClickListener
            input.text?.clear()
            Snackbar.make(snackbarAnchor, R.string.snackbar_notes_cleared, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_undo) {
                    input.setText(previous)
                    input.setSelection(previous.length.coerceAtMost(input.text?.length ?: 0))
                }
                .show()
        }
    }
}
