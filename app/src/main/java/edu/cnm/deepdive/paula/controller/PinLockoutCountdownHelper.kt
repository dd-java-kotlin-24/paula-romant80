package edu.cnm.deepdive.paula.controller

import android.os.CountDownTimer
import androidx.appcompat.app.AlertDialog
import com.google.android.material.textfield.TextInputLayout
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.service.PinAttemptLimiter

object PinLockoutCountdownHelper {

    fun attachCountdown(
        dialog: AlertDialog,
        inputLayout: TextInputLayout,
        oauthKey: String
    ): () -> Unit {
        var timer: CountDownTimer? = null

        fun startOrRefresh() {
            timer?.cancel()
            val remainingSec = PinAttemptLimiter.getRemainingLockoutSeconds(dialog.context, oauthKey)
            val enterBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            if (remainingSec <= 0) {
                inputLayout.error = null
                enterBtn?.isEnabled = true
                return
            }
            enterBtn?.isEnabled = false
            inputLayout.error = dialog.context.getString(R.string.error_pin_locked_out, remainingSec)
            timer = object : CountDownTimer(remainingSec * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val sec = ((millisUntilFinished + 999L) / 1000L).toInt().coerceAtLeast(1)
                    inputLayout.error = dialog.context.getString(R.string.error_pin_locked_out, sec)
                }

                override fun onFinish() {
                    inputLayout.error = null
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = true
                }
            }.start()
        }

        dialog.setOnDismissListener {
            timer?.cancel()
            timer = null
        }

        startOrRefresh()
        return ::startOrRefresh
    }
}