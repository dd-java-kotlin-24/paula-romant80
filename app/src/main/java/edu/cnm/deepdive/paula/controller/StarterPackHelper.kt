package edu.cnm.deepdive.paula.controller

import android.content.Context
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.model.entity.Routine
import edu.cnm.deepdive.paula.model.entity.Task
import edu.cnm.deepdive.paula.service.PinAttemptLimiter
import edu.cnm.deepdive.paula.service.PinSecurityHelper
import edu.cnm.deepdive.paula.viewmodel.RoutineViewModel
import edu.cnm.deepdive.paula.viewmodel.TaskViewModel
import edu.cnm.deepdive.paula.viewmodel.UserViewModel

object StarterPackHelper {

    fun addStarterTasks(userId: Long, taskViewModel: TaskViewModel) {
        taskViewModel.save(Task(userId = userId, title = "Make your bed", notes = "Start the day with a quick win"))
        taskViewModel.save(Task(userId = userId, title = "Drink a glass of water", notes = "Hydrate and refresh"))
        taskViewModel.save(Task(userId = userId, title = "5-minute tidy up", notes = "Put things back in their spot"))
    }

    fun addStarterRoutines(userId: Long, routineViewModel: RoutineViewModel) {
        routineViewModel.save(Routine(userId = userId, name = "Brush teeth", description = "Morning and bedtime", frequency = "DAILY"))
        routineViewModel.save(Routine(userId = userId, name = "Pack backpack & shoes", description = "Ready for tomorrow", frequency = "DAILY"))
        routineViewModel.save(Routine(userId = userId, name = "Evening wind-down", description = "Screen-free prep for bed", frequency = "DAILY"))
    }

    fun verifyParentPinIfNeeded(
        context: Context,
        userViewModel: UserViewModel,
        onAuthorized: () -> Unit
    ) {
        val currentUser = userViewModel.currentUser.value ?: return
        if (!currentUser.isChildMode) {
            onAuthorized()
            return
        }
        val users = userViewModel.users.value
        val primary = users.firstOrNull { !it.isChildMode && it.oauthKey == "default" }
            ?: users.firstOrNull { !it.isChildMode && !it.pinHash.isNullOrBlank() }
        if (primary == null || primary.pinHash.isNullOrBlank()) {
            onAuthorized()
            return
        }
        val (inputLayout, input) = DialogInputHelper.createOutlinedInput(
            context = context,
            hintText = context.getString(R.string.hint_primary_pin),
            isPin = true
        )
        val container = FrameLayout(context).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(inputLayout)
        }
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.dialog_verify_primary_pin_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Enter", null)
            .show()
        val refreshCountdown = PinLockoutCountdownHelper.attachCountdown(dialog, inputLayout, primary.oauthKey)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val lockoutRemaining = PinAttemptLimiter.getRemainingLockoutSeconds(context, primary.oauthKey)
            if (lockoutRemaining > 0) {
                refreshCountdown()
                input.text = null
                input.requestFocus()
                return@setOnClickListener
            }
            if (PinSecurityHelper.verifyPin(input.text?.toString().orEmpty(), primary.pinHash)) {
                PinAttemptLimiter.reset(context, primary.oauthKey)
                dialog.dismiss()
                onAuthorized()
            } else {
                val res = PinAttemptLimiter.recordFailure(context, primary.oauthKey)
                if (res.lockedOutSeconds > 0) {
                    refreshCountdown()
                } else {
                    inputLayout.error = context.getString(R.string.error_pin_attempts_remaining, res.attempts, res.maxAttempts)
                }
                input.text = null
                input.requestFocus()
            }
        }
    }
}
