package edu.cnm.deepdive.paula.controller

import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.model.entity.User
import edu.cnm.deepdive.paula.service.PinSecurityHelper
import edu.cnm.deepdive.paula.viewmodel.UserViewModel

class ProfileDialogHelper(
    private val activity: AppCompatActivity,
    private val userViewModel: UserViewModel,
    private val verifyPin: (User, () -> Unit) -> Unit,
    private val onResetAllCleared: () -> Unit
) {

    fun showManagePrimaryDialog(primary: User) {
        val candidates = userViewModel.users.value.filter {
            it.id != primary.id && !it.isChildMode && !it.oauthKey.contains('@')
        }
        val options = mutableListOf<Pair<String, () -> Unit>>()
        if (candidates.isNotEmpty()) {
            options += activity.getString(R.string.manage_primary_handover_stay) to {
                verifyPin(primary) { chooseNewPrimary(primary, candidates, false) }
            }
            options += activity.getString(R.string.manage_primary_handover_leave) to {
                verifyPin(primary) { chooseNewPrimary(primary, candidates, true) }
            }
        }
        options += activity.getString(R.string.manage_primary_delete_all) to {
            verifyPin(primary) { confirmResetAll() }
        }
        showOptionsDialog(R.string.dialog_manage_primary_title, options.map { it.first }) { which ->
            options[which].second()
        }
    }

    fun showOptionsDialog(titleRes: Int, labels: List<String>, onPick: (Int) -> Unit) {
        val density = activity.resources.displayMetrics.density
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * density).toInt()
            val paddingV = (8 * density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
        }
        val highlightBackground =
            AppCompatResources.getColorStateList(activity, R.color.option_button_background)
        val highlightText =
            AppCompatResources.getColorStateList(activity, R.color.option_button_text)
        lateinit var dialog: AlertDialog
        labels.forEachIndexed { index, label ->
            val button = MaterialButton(
                activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = label
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                backgroundTintList = highlightBackground
                setTextColor(highlightText)
                setOnClickListener {
                    dialog.dismiss()
                    onPick(index)
                }
            }
            container.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
            )
        }
        dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(titleRes)
            .setView(ScrollView(activity).apply { addView(container) })
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun chooseNewPrimary(primary: User, candidates: List<User>, deleteCurrent: Boolean) {
        showOptionsDialog(
            R.string.dialog_choose_new_primary_title,
            candidates.map { it.displayName }
        ) { which ->
            requireAcceptance(candidates[which]) { accepted ->
                confirmHandover(primary, accepted, deleteCurrent)
            }
        }
    }

    private fun requireAcceptance(user: User, onAccepted: (User) -> Unit) {
        if (user.pinHash.isNullOrBlank()) {
            promptSetPin(user, onAccepted)
        } else {
            verifyPin(user) { onAccepted(user) }
        }
    }

    fun promptSetPin(user: User, onSet: (User) -> Unit = {}, required: Boolean = false) {
        val input = TextInputEditText(activity).apply {
            hint = activity.getString(R.string.hint_enter_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            setSingleLine()
            transformationMethod = PasswordTransformationMethod.getInstance()
        }
        val container = FrameLayout(activity).apply {
            val paddingH = (24 * activity.resources.displayMetrics.density).toInt()
            val paddingV = (8 * activity.resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(input)
        }
        val builder = MaterialAlertDialogBuilder(activity)
            .setTitle(activity.getString(R.string.dialog_set_pin_title, user.displayName))
            .setView(container)
            .setCancelable(!required)
            .setNeutralButton("Show PIN", null)
            .setPositiveButton(R.string.action_save, null)
        if (!required) {
            builder.setNegativeButton(R.string.action_cancel, null)
        }
        val dialog = builder.show()
        var pinVisible = false
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { button ->
            pinVisible = !pinVisible
            input.transformationMethod =
                if (pinVisible) null else PasswordTransformationMethod.getInstance()
            input.setSelection(input.text?.length ?: 0)
            (button as? android.widget.Button)?.text = if (pinVisible) "Hide PIN" else "Show PIN"
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val pin = input.text?.toString()?.trim().orEmpty()
            if (pin.length == 4) {
                dialog.dismiss()
                userViewModel.saveUser(user.copy(pinHash = PinSecurityHelper.hashPin(pin))) { saved ->
                    onSet(saved)
                }
            } else {
                input.error = activity.getString(R.string.error_pin_length)
            }
        }
    }

    private fun confirmHandover(primary: User, newPrimary: User, deleteCurrent: Boolean) {
        val message = if (deleteCurrent) {
            activity.getString(R.string.dialog_confirm_handover_leave_message, newPrimary.displayName)
        } else {
            activity.getString(R.string.dialog_confirm_handover_stay_message, newPrimary.displayName)
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.dialog_confirm_handover_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_confirm) { _, _ ->
                userViewModel.transferPrimary(primary, newPrimary, deleteCurrent) {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.toast_primary_handed_over, newPrimary.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun confirmResetAll() {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.dialog_reset_all_title)
            .setMessage(R.string.dialog_reset_all_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete_everything) { _, _ ->
                userViewModel.resetAll {
                    onResetAllCleared()
                    Toast.makeText(activity, R.string.toast_all_deleted, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }
}
