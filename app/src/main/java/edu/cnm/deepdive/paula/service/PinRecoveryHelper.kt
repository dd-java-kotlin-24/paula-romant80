package edu.cnm.deepdive.paula.service

import android.content.Context
import android.content.DialogInterface
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.controller.DialogInputHelper
import edu.cnm.deepdive.paula.model.entity.User

object PinRecoveryHelper {

    private const val PREF_NAME = "paula_pin_recovery"
    private const val LOCKOUT_DURATION_MS = 30_000L
    private const val MAX_ATTEMPTS = 5

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun saveRecovery(context: Context, oauthKey: String, question: String, answer: String) {
        val sp = prefs(context)
        val q = question.trim()
        val hashed = PinSecurityHelper.hashPin(answer.trim().lowercase())
        sp.edit()
            .putString("${oauthKey}_question", q)
            .putString("${oauthKey}_answer_hash", hashed)
            .remove("${oauthKey}_failed_attempts")
            .remove("${oauthKey}_lockout_until")
            .apply()
    }

    fun hasRecovery(context: Context, oauthKey: String): Boolean {
        val sp = prefs(context)
        return sp.contains("${oauthKey}_question") && sp.contains("${oauthKey}_answer_hash")
    }

    fun getQuestion(context: Context, oauthKey: String): String? {
        return prefs(context).getString("${oauthKey}_question", null)
    }

    fun verifyAnswer(context: Context, oauthKey: String, answer: String): Boolean {
        val sp = prefs(context)
        val storedHash = sp.getString("${oauthKey}_answer_hash", null) ?: return false
        val candidate = answer.trim().lowercase()
        return PinSecurityHelper.verifyPin(candidate, storedHash)
    }

    fun clearRecovery(context: Context, oauthKey: String) {
        prefs(context).edit()
            .remove("${oauthKey}_question")
            .remove("${oauthKey}_answer_hash")
            .remove("${oauthKey}_failed_attempts")
            .remove("${oauthKey}_lockout_until")
            .apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun showSetupRecoveryDialog(
        activity: AppCompatActivity,
        user: User,
        required: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 0)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val (questionLayout, questionInput) = DialogInputHelper.createOutlinedInput(
            context = activity,
            hintText = activity.getString(R.string.hint_recovery_question)
        )
        val (answerLayout, answerInput) = DialogInputHelper.createOutlinedInput(
            context = activity,
            hintText = activity.getString(R.string.hint_recovery_answer),
            isPassword = true
        )

        layout.addView(questionLayout)
        layout.addView(answerLayout)

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle("Set up PIN recovery")
            .setView(layout)
            .setCancelable(!required)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()

        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            saveBtn.isEnabled = false

            val watcher = object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = Unit
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val qOk = questionInput.text?.toString()?.isNotBlank() == true
                    val a = answerInput.text?.toString() ?: ""
                    val aOk = a.isNotBlank() && a.length >= 2
                    saveBtn.isEnabled = qOk && aOk
                }
            }

            questionInput.addTextChangedListener(watcher)
            answerInput.addTextChangedListener(watcher)

            saveBtn.setOnClickListener {
                val q = questionInput.text?.toString() ?: ""
                val a = answerInput.text?.toString() ?: ""
                saveRecovery(activity, user.oauthKey, q, a)
                dialog.dismiss()
                onDone()
            }
        }

        dialog.show()
    }

    fun showRecoverPinDialog(
        activity: AppCompatActivity,
        primary: User,
        onVerified: () -> Unit
    ) {
        val sp = prefs(activity)
        val oauthKey = primary.oauthKey
        val question = getQuestion(activity, oauthKey) ?: run {
            Toast.makeText(activity, "No recovery information set.", Toast.LENGTH_SHORT).show()
            return
        }

        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 0)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val questionView = TextView(activity).apply {
            text = question
            setPadding(0, 0, 0, 24)
            textSize = 16f
        }

        val (answerLayout, answerInput) = DialogInputHelper.createOutlinedInput(
            context = activity,
            hintText = activity.getString(R.string.hint_recovery_answer),
            isPassword = true
        )

        layout.addView(questionView)
        layout.addView(answerLayout)

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle("Recover PIN")
            .setView(layout)
            .setCancelable(false)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Error", null) // will be colored red later
            .setPositiveButton("Verify", null)
            .create()

        dialog.setOnShowListener {
            val verifyBtn = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            val cancelBtn = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            val errorBtn = dialog.getButton(DialogInterface.BUTTON_NEUTRAL)

            errorBtn.setTextColor(Color.RED)

            fun updateLockoutState() {
                val lockoutUntil = sp.getLong("${oauthKey}_lockout_until", 0L)
                val now = System.currentTimeMillis()
                if (now < lockoutUntil) {
                    verifyBtn.isEnabled = false
                    val remaining = ((lockoutUntil - now) / 1000).toInt().coerceAtLeast(1)
                    dialog.setMessage(activity.getString(R.string.error_pin_locked_out, remaining))
                } else {
                    verifyBtn.isEnabled = true
                    dialog.setMessage(null)
                }
            }

            updateLockoutState()

            verifyBtn.setOnClickListener {
                val lockoutUntil = sp.getLong("${oauthKey}_lockout_until", 0L)
                val now = System.currentTimeMillis()
                if (now < lockoutUntil) {
                    val remaining = ((lockoutUntil - now) / 1000).toInt().coerceAtLeast(1)
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.error_pin_locked_out, remaining),
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                val answer = answerInput.text?.toString() ?: ""
                if (verifyAnswer(activity, oauthKey, answer)) {
                    sp.edit()
                        .remove("${oauthKey}_failed_attempts")
                        .remove("${oauthKey}_lockout_until")
                        .apply()
                    dialog.dismiss()
                    onVerified()
                } else {
                    val attempts = sp.getInt("${oauthKey}_failed_attempts", 0) + 1
                    val editor = sp.edit().putInt("${oauthKey}_failed_attempts", attempts)
                    if (attempts >= MAX_ATTEMPTS) {
                        val lockout = now + LOCKOUT_DURATION_MS
                        editor.putLong("${oauthKey}_lockout_until", lockout)
                        Toast.makeText(
                            activity,
                            "Too many attempts. Locked for 30 seconds.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            activity,
                            "Incorrect answer. Attempts: $attempts",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    editor.apply()
                    updateLockoutState()
                }
            }

            // optional: clear error state when user starts typing again
            answerInput.addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = Unit
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (verifyBtn.isEnabled) return
                    val lockoutUntil = sp.getLong("${oauthKey}_lockout_until", 0L)
                    if (System.currentTimeMillis() >= lockoutUntil) {
                        verifyBtn.isEnabled = true
                        dialog.setMessage(null)
                    }
                }
            })
        }

        dialog.show()
    }
}