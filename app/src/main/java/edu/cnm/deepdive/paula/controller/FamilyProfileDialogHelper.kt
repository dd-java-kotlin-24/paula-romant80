package edu.cnm.deepdive.paula.controller

import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.model.entity.User
import edu.cnm.deepdive.paula.service.PinAttemptLimiter
import edu.cnm.deepdive.paula.service.PinRecoveryHelper
import edu.cnm.deepdive.paula.service.PinSecurityHelper
import edu.cnm.deepdive.paula.viewmodel.UserViewModel
import java.util.UUID

class FamilyProfileDialogHelper(
    private val activity: AppCompatActivity,
    private val userViewModel: UserViewModel,
    private val profileDialogHelper: ProfileDialogHelper,
    private val defaultOauthKey: String,
    private val onGoogleSignIn: () -> Unit,
    private val onSignOut: (User) -> Unit
) {

        fun ensurePrimaryPinThenAddProfile() {
            val users = userViewModel.users.value
            val primary = users.firstOrNull { isPrimaryProfile(it, users) }
            when {
                primary != null && primary.pinHash.isNullOrBlank() -> {
                    MaterialAlertDialogBuilder(activity)
                        .setTitle(R.string.dialog_require_primary_pin_title)
                        .setMessage(R.string.dialog_require_primary_pin_message)
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_continue) { _, _ ->
                            profileDialogHelper.promptSetPin(
                                primary,
                                onSet = { updated ->
                                    if (!PinRecoveryHelper.hasRecovery(activity, updated.oauthKey)) {
                                        PinRecoveryHelper.showSetupRecoveryDialog(activity, updated, required = true) {
                                            showAddProfileDialog()
                                        }
                                    } else {
                                        showAddProfileDialog()
                                    }
                                },
                                required = true
                            )
                        }
                        .show()
                }
                primary != null -> verifyPin(primary) { showAddProfileDialog() }
                else -> showAddProfileDialog()
            }
        }

        fun showProfileSwitcherDialog() {
            val users = userViewModel.users.value
            val currentUser = userViewModel.currentUser.value
            val canDeleteOthers = currentUser != null &&
                isPrimaryProfile(currentUser, users) &&
                users.any { it.id != currentUser.id }
            val rows = users.map { user ->
                when {
                    user.isChildMode -> activity.getString(R.string.profile_badge_child, user.displayName)
                    !user.pinHash.isNullOrBlank() -> activity.getString(R.string.profile_badge_locked, user.displayName)
                    else -> activity.getString(R.string.profile_badge_standard, user.displayName)
                }
            } + activity.getString(R.string.profile_sign_in_google) +
                (if (canDeleteOthers) listOf(activity.getString(R.string.profile_delete_row)) else emptyList()) +
                (if (currentUser != null) listOf(activity.getString(R.string.profile_sign_out_row)) else emptyList())
            val signOutIndex = if (currentUser != null) rows.lastIndex else -1
            val names = rows.toTypedArray()
            val currentIndex = users.indexOfFirst { it.id == currentUser?.id }

            val builder = MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_switch_profile_title)
                .setSingleChoiceItems(names, currentIndex) { dialog, which ->
                    if (which == users.size) {
                        dialog.dismiss()
                        onGoogleSignIn()
                        return@setSingleChoiceItems
                    }
                    if (which == signOutIndex && currentUser != null) {
                        dialog.dismiss()
                        requireParentPinIfChildLocked { onSignOut(currentUser) }
                        return@setSingleChoiceItems
                    }
                    if (canDeleteOthers && which == users.size + 1 && currentUser != null) {
                        dialog.dismiss()
                        showDeleteProfileChooser(currentUser, users)
                        return@setSingleChoiceItems
                    }
                    val selectedUser = users.getOrNull(which)
                    if (selectedUser != null && selectedUser.id != currentUser?.id) {
                        if (!selectedUser.pinHash.isNullOrBlank()) {
                            promptForPin(selectedUser)
                        } else {
                            requireParentPinIfChildLocked {
                                userViewModel.setCurrentUser(selectedUser)
                                Toast.makeText(
                                    activity,
                                    activity.getString(R.string.toast_profile_switched, selectedUser.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.action_cancel, null)

            if (currentUser != null && isPrimaryProfile(currentUser, users)) {
                builder.setNeutralButton(R.string.action_add_profile) { _, _ ->
                    ensurePrimaryPinThenAddProfile()
                }
            }

            if (currentUser != null) {
                builder.setPositiveButton(R.string.action_edit_profile) { _, _ ->
                    showEditProfileDialog(currentUser)
                }
            }
            builder.show()
        }

        fun isPrimaryProfile(user: User, users: List<User>): Boolean =
            !user.isChildMode && (
                user.oauthKey == defaultOauthKey ||
                    (users.none { it.oauthKey == defaultOauthKey } && user.id == users.minOfOrNull { it.id })
                )

        private fun showDeleteProfileChooser(admin: User, users: List<User>) {
            val others = users.filter { it.id != admin.id }
            profileDialogHelper.showOptionsDialog(R.string.dialog_delete_which_profile_title, others.map { it.displayName }) { which ->
                val target = others[which]
                verifyPin(admin) { confirmDeleteProfile(target, admin) }
            }
        }

        private fun confirmDeleteProfile(target: User, admin: User) {
            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_delete_profile_title)
                .setMessage(activity.getString(R.string.dialog_delete_profile_message, target.displayName))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete) { _, _ ->
                    userViewModel.deleteUser(target, admin) {
                        Toast.makeText(
                            activity,
                            activity.getString(R.string.toast_profile_deleted, target.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                .show()
        }

        fun verifyPin(user: User, onVerified: () -> Unit) {
            verifyPin(user, null, null, onVerified)
        }

        fun verifyPin(
            user: User,
            title: String?,
            hintText: String?,
            onVerified: () -> Unit
        ) {
            if (user.pinHash.isNullOrBlank()) {
                onVerified()
                return
            }
            val (inputLayout, input) = DialogInputHelper.createOutlinedInput(activity, 
                hintText = hintText ?: activity.getString(R.string.hint_enter_pin),
                isPin = true
            )
            val canRecoverInVerify = PinRecoveryHelper.hasRecovery(activity, user.oauthKey)
            val forgotInVerify = if (canRecoverInVerify) {
                com.google.android.material.button.MaterialButton(
                    activity, null, androidx.appcompat.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Forgot PIN?"
                    isAllCaps = false
                }
            } else null
            val container = FrameLayout(activity).apply {
                val paddingH = (24 * activity.resources.displayMetrics.density).toInt()
                val paddingV = (8 * activity.resources.displayMetrics.density).toInt()
                setPadding(paddingH, paddingV, paddingH, paddingV)
                val stack = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(inputLayout)
                    forgotInVerify?.let { addView(it) }
                }
                addView(stack)
            }
            val initialLockout = PinAttemptLimiter.getRemainingLockoutSeconds(activity, user.oauthKey)
            if (initialLockout > 0) {
                inputLayout.error = activity.getString(R.string.error_pin_locked_out, initialLockout)
            }
            val verifyDialog = MaterialAlertDialogBuilder(activity)
                .setTitle(title ?: activity.getString(R.string.dialog_enter_own_pin_title, user.displayName))
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton("Enter", null)
                .show()
            verifyDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val lockoutRemaining = PinAttemptLimiter.getRemainingLockoutSeconds(activity, user.oauthKey)
                if (lockoutRemaining > 0) {
                    inputLayout.error = activity.getString(R.string.error_pin_locked_out, lockoutRemaining)
                    input.text = null
                    input.requestFocus()
                    return@setOnClickListener
                }
                if (PinSecurityHelper.verifyPin(input.text?.toString().orEmpty(), user.pinHash)) {
                    PinAttemptLimiter.reset(activity, user.oauthKey)
                    verifyDialog.dismiss()
                    onVerified()
                } else {
                    val res = PinAttemptLimiter.recordFailure(activity, user.oauthKey)
                    inputLayout.error = if (res.lockedOutSeconds > 0) {
                        activity.getString(R.string.error_pin_locked_out, res.lockedOutSeconds)
                    } else {
                        activity.getString(R.string.error_pin_attempts_remaining, res.attempts, res.maxAttempts)
                    }
                    input.text = null
                    input.requestFocus()
                }
            }
            forgotInVerify?.setOnClickListener {
                verifyDialog.dismiss()
                PinRecoveryHelper.showRecoverPinDialog(activity, user) {
                    profileDialogHelper.promptSetPin(user, required = true)
                }
            }
        }

        private fun requireParentPinIfChildLocked(onAuthorized: () -> Unit) {
            val current = userViewModel.currentUser.value
            if (current?.isChildMode == true) {
                val parent = userViewModel.users.value.firstOrNull {
                    isPrimaryProfile(it, userViewModel.users.value) && !it.pinHash.isNullOrBlank()
                }
                if (parent != null) {
                    verifyPin(parent) { onAuthorized() }
                    return
                }
            }
            onAuthorized()
        }

        fun showEditProfileDialog(targetUser: User) {
            val (nameLayout, nameInput) = DialogInputHelper.createOutlinedInput(activity, 
                hintText = activity.getString(R.string.hint_profile_name),
                initialText = targetUser.displayName
            )
            val activeUser = userViewModel.currentUser.value
            val isPrimary = isPrimaryProfile(targetUser, userViewModel.users.value)
            val activeIsPrimary = activeUser != null && isPrimaryProfile(activeUser, userViewModel.users.value)
            val canChangeChildMode = !isPrimary && activeIsPrimary
            val childCheckBox = MaterialCheckBox(activity).apply {
                setText(R.string.checkbox_child_profile)
                isChecked = if (isPrimary) false else targetUser.isChildMode
                isEnabled = canChangeChildMode
                visibility = if (canChangeChildMode) android.view.View.VISIBLE else android.view.View.GONE
            }
            val (pinLayout, pinInput) = DialogInputHelper.createOutlinedInput(activity, 
                hintText = if (targetUser.pinHash.isNullOrBlank()) {
                    activity.getString(R.string.hint_profile_pin)
                } else {
                    "New 4-digit PIN"
                },
                isPin = true
            )

            val hasPin = !targetUser.pinHash.isNullOrBlank()
            val isEditingOtherAsPrimary = activeIsPrimary && !isPrimary && activeUser != null
            val canEditPin = isPrimary || activeIsPrimary || !targetUser.isChildMode
            pinLayout.visibility = if (canEditPin) android.view.View.VISIBLE else android.view.View.GONE

            val pinHelpLabel = if (canEditPin && hasPin) {
                android.widget.TextView(activity).apply {
                    text = if (isEditingOtherAsPrimary) {
                        "Change PIN (requires Primary PIN):"
                    } else {
                        "Change PIN (requires current PIN, or tap Forgot PIN?):"
                    }
                    textSize = 12f
                    alpha = 0.75f
                    setPadding(0, (8 * activity.resources.displayMetrics.density).toInt(), 0, 0)
                }
            } else null
            val forgotInEditButton = if (canEditPin && hasPin && !isEditingOtherAsPrimary &&
                PinRecoveryHelper.hasRecovery(activity, targetUser.oauthKey)
            ) {
                com.google.android.material.button.MaterialButton(
                    activity, null, androidx.appcompat.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Forgot PIN?"
                    isAllCaps = false
                }
            } else null
            val resetRecoveryButton = if (isEditingOtherAsPrimary &&
                PinRecoveryHelper.hasRecovery(activity, targetUser.oauthKey)
            ) {
                com.google.android.material.button.MaterialButton(
                    activity, null, androidx.appcompat.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Reset security question"
                    isAllCaps = false
                }
            } else null
            val otherUsers = userViewModel.users.value.filter { it.id != targetUser.id }
            val saveButton = com.google.android.material.button.MaterialButton(activity).apply {
                setText(R.string.action_save)
                isAllCaps = false
            }
            val editOtherButton = if (isPrimary && otherUsers.isNotEmpty()) {
                com.google.android.material.button.MaterialButton(
                    activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
                ).apply {
                    text = "Edit another profile"
                    isAllCaps = false
                }
            } else null

            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                val paddingH = (24 * activity.resources.displayMetrics.density).toInt()
                val paddingV = (8 * activity.resources.displayMetrics.density).toInt()
                setPadding(paddingH, paddingV, paddingH, paddingV)
                addView(nameLayout)
                addView(childCheckBox)
                pinHelpLabel?.let { addView(it) }
                addView(pinLayout)
                forgotInEditButton?.let { addView(it) }
                resetRecoveryButton?.let { addView(it) }
                addView(saveButton)
                editOtherButton?.let { addView(it) }
            }

            val builder = MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_edit_profile_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)

            if (!isPrimary) {
                builder.setNeutralButton(R.string.action_delete) { _, _ ->
                    val users = userViewModel.users.value
                    val fallback = users.firstOrNull { it.oauthKey == defaultOauthKey }
                        ?: users.firstOrNull { it.id != targetUser.id }
                    MaterialAlertDialogBuilder(activity)
                        .setTitle(R.string.dialog_delete_profile_title)
                        .setMessage(activity.getString(R.string.dialog_delete_profile_message, targetUser.displayName))
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_delete) { _, _ ->
                            userViewModel.deleteUser(targetUser, fallback) {
                                if (fallback != null) {
                                    Toast.makeText(
                                        activity,
                                        activity.getString(R.string.toast_profile_switched, fallback.displayName),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                        .show()
                }
            } else if (!targetUser.isChildMode) {
                builder.setNeutralButton(R.string.action_manage_primary) { _, _ ->
                    profileDialogHelper.showManagePrimaryDialog(targetUser)
                }
            }
            val dialog = builder.show()
            saveButton.setOnClickListener {
                val newName = nameInput.text?.toString()?.trim().orEmpty()
                val isChild = childCheckBox.isChecked
                val pin = pinInput.text?.toString()?.trim().orEmpty()
                val newPinHash = if (!canEditPin) {
                    targetUser.pinHash
                } else if (pin.isNotBlank()) {
                    PinSecurityHelper.hashPin(pin)
                } else {
                    targetUser.pinHash
                }

                if (newName.isNotBlank()) {
                    val updatedUser = targetUser.copy(
                        displayName = newName,
                        isChildMode = isChild,
                        pinHash = newPinHash
                    )
                    val commitSave = {
                        userViewModel.saveUser(updatedUser) {
                            Toast.makeText(
                                activity,
                                activity.getString(R.string.toast_profile_updated, updatedUser.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                            if (!newPinHash.isNullOrBlank() && !PinRecoveryHelper.hasRecovery(activity, updatedUser.oauthKey)) {
                                PinRecoveryHelper.showSetupRecoveryDialog(
                                    activity,
                                    updatedUser,
                                    required = !isEditingOtherAsPrimary
                                )
                            }
                        }
                    }
                    dialog.dismiss()
                    if (canEditPin && pin.isNotBlank() && hasPin) {
                        if (isEditingOtherAsPrimary && activeUser != null) {
                            verifyPin(
                                user = activeUser,
                                title = activity.getString(R.string.dialog_verify_primary_pin_title),
                                hintText = activity.getString(R.string.hint_primary_pin)
                            ) {
                                PinRecoveryHelper.clearRecovery(activity, targetUser.oauthKey)
                                commitSave()
                            }
                        } else {
                            verifyPin(
                                user = targetUser,
                                title = activity.getString(R.string.dialog_verify_current_pin_title),
                                hintText = activity.getString(R.string.hint_current_pin)
                            ) { commitSave() }
                        }
                    } else {
                        commitSave()
                    }
                }
            }
            forgotInEditButton?.setOnClickListener {
                dialog.dismiss()
                PinRecoveryHelper.showRecoverPinDialog(activity, targetUser) {
                    profileDialogHelper.promptSetPin(targetUser, required = true)
                }
            }
            resetRecoveryButton?.setOnClickListener {
                val primaryUser = activeUser ?: return@setOnClickListener
                dialog.dismiss()
                verifyPin(
                    user = primaryUser,
                    title = activity.getString(R.string.dialog_verify_primary_pin_title),
                    hintText = activity.getString(R.string.hint_primary_pin)
                ) {
                    PinRecoveryHelper.clearRecovery(activity, targetUser.oauthKey)
                    PinRecoveryHelper.showSetupRecoveryDialog(activity, targetUser, required = false)
                }
            }
            editOtherButton?.setOnClickListener {
                dialog.dismiss()
                profileDialogHelper.showOptionsDialog(
                    R.string.dialog_edit_profile_title,
                    otherUsers.map { it.displayName }
                ) { which ->
                    showEditProfileDialog(otherUsers[which])
                }
            }
        }

        fun promptForPin(targetUser: User) {
            val (inputLayout, input) = DialogInputHelper.createOutlinedInput(activity, 
                hintText = activity.getString(R.string.hint_enter_pin),
                isPin = true
            )
            val users = userViewModel.users.value
            val isTargetPrimary = isPrimaryProfile(targetUser, users)
            val primaryUser = if (!isTargetPrimary) {
                users.firstOrNull {
                    isPrimaryProfile(it, users) && !it.pinHash.isNullOrBlank()
                }
            } else null
            val primaryHintLabel = if (primaryUser != null) {
                android.widget.TextView(activity).apply {
                    text = activity.getString(R.string.pin_unlock_primary_hint)
                    textSize = 12f
                    alpha = 0.75f
                    setPadding(0, (4 * activity.resources.displayMetrics.density).toInt(), 0, 0)
                }
            } else null
            val canRecoverWithSecret = PinRecoveryHelper.hasRecovery(activity, targetUser.oauthKey)
            val forgotButton = if (canRecoverWithSecret) {
                com.google.android.material.button.MaterialButton(
                    activity, null, androidx.appcompat.R.attr.borderlessButtonStyle
                ).apply {
                    text = "Forgot PIN?"
                    isAllCaps = false
                }
            } else null
            val container = FrameLayout(activity).apply {
                val paddingH = (24 * activity.resources.displayMetrics.density).toInt()
                val paddingV = (8 * activity.resources.displayMetrics.density).toInt()
                setPadding(paddingH, paddingV, paddingH, paddingV)
                val stack = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(inputLayout)
                    primaryHintLabel?.let { addView(it) }
                    forgotButton?.let { addView(it) }
                }
                addView(stack)
            }
            val title = activity.getString(R.string.dialog_enter_pin_title) + " (${targetUser.displayName})"
            val initialLockout = PinAttemptLimiter.getRemainingLockoutSeconds(activity, targetUser.oauthKey)
            if (initialLockout > 0) {
                inputLayout.error = activity.getString(R.string.error_pin_locked_out, initialLockout)
            }
            val dialog = MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton("Enter", null)
                .show()
            forgotButton?.setOnClickListener {
                dialog.dismiss()
                PinRecoveryHelper.showRecoverPinDialog(activity, targetUser) {
                    profileDialogHelper.promptSetPin(
                        targetUser,
                        onSet = { updated ->
                            userViewModel.setCurrentUser(updated)
                            Toast.makeText(
                                activity,
                                activity.getString(R.string.toast_profile_switched, updated.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        required = true
                    )
                }
            }
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val lockoutRemaining = PinAttemptLimiter.getRemainingLockoutSeconds(activity, targetUser.oauthKey)
                if (lockoutRemaining > 0) {
                    inputLayout.error = activity.getString(R.string.error_pin_locked_out, lockoutRemaining)
                    input.text?.clear()
                    input.requestFocus()
                    return@setOnClickListener
                }
                val entered = input.text?.toString().orEmpty()
                val matchesTarget = PinSecurityHelper.verifyPin(entered, targetUser.pinHash)
                val matchesPrimary = primaryUser != null && PinSecurityHelper.verifyPin(entered, primaryUser.pinHash)
                if (matchesTarget || matchesPrimary) {
                    PinAttemptLimiter.reset(activity, targetUser.oauthKey)
                    dialog.dismiss()
                    val activeUser = if (matchesTarget && PinSecurityHelper.needsUpgrade(targetUser.pinHash)) {
                        val upgraded = targetUser.copy(pinHash = PinSecurityHelper.hashPin(entered))
                        userViewModel.saveUser(upgraded)
                        upgraded
                    } else {
                        targetUser
                    }
                    userViewModel.setCurrentUser(activeUser)
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.toast_profile_switched, targetUser.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                    if (matchesTarget && !PinRecoveryHelper.hasRecovery(activity, activeUser.oauthKey)) {
                        PinRecoveryHelper.showSetupRecoveryDialog(activity, activeUser, required = true)
                    }
                } else {
                    val res = PinAttemptLimiter.recordFailure(activity, targetUser.oauthKey)
                    inputLayout.error = if (res.lockedOutSeconds > 0) {
                        activity.getString(R.string.error_pin_locked_out, res.lockedOutSeconds)
                    } else {
                        activity.getString(R.string.error_pin_attempts_remaining, res.attempts, res.maxAttempts)
                    }
                    input.text?.clear()
                    input.requestFocus()
                }
            }
        }

        fun showAddProfileDialog() {
            val (nameLayout, nameInput) = DialogInputHelper.createOutlinedInput(activity, activity.getString(R.string.hint_profile_name))
            val (pinLayout, pinInput) = DialogInputHelper.createOutlinedInput(activity, activity.getString(R.string.hint_profile_pin), isPin = true)

            val adultRadio = android.widget.RadioButton(activity).apply {
                id = android.view.View.generateViewId()
                text = activity.getString(R.string.role_adult)
            }
            val teenRadio = android.widget.RadioButton(activity).apply {
                id = android.view.View.generateViewId()
                text = activity.getString(R.string.role_teen)
            }
            val kidRadio = android.widget.RadioButton(activity).apply {
                id = android.view.View.generateViewId()
                text = activity.getString(R.string.role_kid)
            }
            val roleGroup = android.widget.RadioGroup(activity).apply {
                orientation = LinearLayout.VERTICAL
                addView(adultRadio)
                addView(teenRadio)
                addView(kidRadio)
                check(adultRadio.id)
            }
            val supervisedCheckBox = MaterialCheckBox(activity).apply {
                setText(R.string.checkbox_child_profile)
                visibility = android.view.View.GONE
            }
            roleGroup.setOnCheckedChangeListener { _, checkedId ->
                when (checkedId) {
                    teenRadio.id -> {
                        supervisedCheckBox.visibility = android.view.View.VISIBLE
                        supervisedCheckBox.isChecked = false
                    }
                    else -> {
                        supervisedCheckBox.visibility = android.view.View.GONE
                        supervisedCheckBox.isChecked = (checkedId == kidRadio.id)
                    }
                }
            }

            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                val paddingH = (24 * activity.resources.displayMetrics.density).toInt()
                val paddingV = (8 * activity.resources.displayMetrics.density).toInt()
                setPadding(paddingH, paddingV, paddingH, paddingV)
                addView(nameLayout)
                addView(roleGroup)
                addView(supervisedCheckBox)
                addView(pinLayout)
            }

            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.dialog_add_profile_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save) { _, _ ->
                    val name = nameInput.text?.toString()?.trim().orEmpty()
                    val isChild = when (roleGroup.checkedRadioButtonId) {
                        kidRadio.id -> true
                        teenRadio.id -> supervisedCheckBox.isChecked
                        else -> false
                    }
                    val pin = pinInput.text?.toString()?.trim().orEmpty()
                    val pinHash = if (pin.isNotBlank()) PinSecurityHelper.hashPin(pin) else null

                    if (name.isNotBlank()) {
                        val existing = userViewModel.users.value.firstOrNull {
                            it.displayName.equals(name, ignoreCase = true)
                        }
                        if (existing != null) {
                            userViewModel.setCurrentUser(existing)
                            Toast.makeText(
                                activity,
                                activity.getString(R.string.toast_profile_exists, existing.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val oauthKey = UUID.randomUUID().toString()
                            userViewModel.loadOrCreate(oauthKey, name, isChildMode = isChild, pinHash = pinHash) { newUser ->
                                Toast.makeText(
                                    activity,
                                    activity.getString(R.string.toast_profile_switched, newUser.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
                .show()
        }
}
