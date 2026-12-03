package edu.cnm.deepdive.paula.controller

import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.util.TypedValue
import android.widget.LinearLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

object DialogInputHelper {

  fun createOutlinedInput(
    context: Context,
    hintText: String,
    initialText: String? = null,
    isPin: Boolean = false,
    isPassword: Boolean = false,
    singleLine: Boolean = true
  ): Pair<TextInputLayout, TextInputEditText> {
    val layout = TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
      boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
      hint = hintText
      val margin = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        6f,
        context.resources.displayMetrics
      ).toInt()
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply {
        topMargin = margin
        bottomMargin = margin
      }
    }

    val edit = TextInputEditText(layout.context).apply {
      if (!initialText.isNullOrEmpty()) {
        setText(initialText)
      }
      setSingleLine(singleLine)

      if (isPin) {
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        transformationMethod = PasswordTransformationMethod.getInstance()
        filters = arrayOf(InputFilter.LengthFilter(4))
      } else if (isPassword) {
        transformationMethod = PasswordTransformationMethod.getInstance()
      }
    }

    layout.addView(edit)

    if (isPin || isPassword) {
      layout.endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
    }

    return layout to edit
  }
}