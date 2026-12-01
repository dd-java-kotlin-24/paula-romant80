package edu.cnm.deepdive.paula.controller

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import androidx.preference.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.ActivityMainBinding
import edu.cnm.deepdive.paula.model.entity.User
import edu.cnm.deepdive.paula.service.GoogleAuthManager
import edu.cnm.deepdive.paula.service.GoogleAuthManager.GoogleAuthResult
import edu.cnm.deepdive.paula.viewmodel.UserViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.UUID

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var googleAuthManager: GoogleAuthManager

    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    private val userViewModel: UserViewModel by viewModels()
    private lateinit var navController: NavController

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (userViewModel.currentUser.value == null) {
            val prefs = PreferenceManager.getDefaultSharedPreferences(this)
            if (prefs.getBoolean(PREF_SIGNED_OUT, false)) {
                userViewModel.signOut()
            } else {
                val savedOauthKey = prefs.getString(PREF_ACTIVE_OAUTH_KEY, DEFAULT_OAUTH_KEY) ?: DEFAULT_OAUTH_KEY
                userViewModel.loadActive(savedOauthKey, DEFAULT_OAUTH_KEY)
            }
        }
        requestNotificationPermission()
        setupLayout()
        setupNavigation()
        setupSignInOverlay()
        setupWelcomeOverlay()
        observeCurrentUser()
        if (savedInstanceState == null) {
            triggerDailyWelcomeGreeting()
        }
    }

    private fun triggerDailyWelcomeGreeting() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val welcomeEnabled = prefs.getBoolean("daily_welcome_enabled", true)
        val voiceEnabled = prefs.getBoolean("voice_enabled", true)
        if (!welcomeEnabled || !voiceEnabled || edu.cnm.deepdive.paula.service.QuietHoursHelper.isQuietHoursActive(this)) {
            return
        }

        val now = java.time.LocalTime.now()
        val today = java.time.LocalDate.now().toString()

        val isMorning = !now.isBefore(java.time.LocalTime.of(5, 0)) && now.isBefore(java.time.LocalTime.of(12, 0))
        val isNight = !now.isBefore(java.time.LocalTime.of(20, 0)) || now.isBefore(java.time.LocalTime.of(5, 0))

        if (isMorning) {
            val lastMorningDate = prefs.getString("last_morning_welcome_date", null)
            if (lastMorningDate != today) {
                prefs.edit().putString("last_morning_welcome_date", today).apply()
                edu.cnm.deepdive.paula.service.VoiceCelebrationHelper.playSingle(this, R.raw.paula_companion_greeting)
            }
        } else if (isNight) {
            val lastNightDate = prefs.getString("last_night_welcome_date", null)
            if (lastNightDate != today) {
                prefs.edit().putString("last_night_welcome_date", today).apply()
                edu.cnm.deepdive.paula.service.VoiceCelebrationHelper.playSingle(this, R.raw.paula_goodnight)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        edu.cnm.deepdive.paula.service.VoiceCelebrationHelper.stop()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupLayout() {
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.setPadding(0, systemBars.top, 0, 0)
            binding.bottomNavigation.setPadding(0, 0, 0, systemBars.bottom)
            insets
        }
    }

    private fun setupNavigation() {
        val navHostFragment = binding.navHostFragment.getFragment<NavHostFragment>()
        navController = navHostFragment.navController
        binding.bottomNavigation.setupWithNavController(navController)
        val appBarConfiguration = AppBarConfiguration(
            setOf(R.id.nav_routines, R.id.nav_tasks, R.id.nav_voice_prompts)
        )
        binding.toolbar.setupWithNavController(navController, appBarConfiguration)
        navController.addOnDestinationChangedListener { _, _, _ ->
            binding.toolbar.title = null
            binding.toolbar.subtitle = null
            updateToolbarTitle(userViewModel.currentUser.value)
        }
        binding.toolbarTitle.setOnClickListener {
            userViewModel.currentUser.value?.let { user ->
                showEditProfileDialog(user)
            }
        }
        binding.toolbar.inflateMenu(R.menu.main_options)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_switch_profile -> {
                    showProfileSwitcherDialog()
                    true
                }
                else -> NavigationUI.onNavDestinationSelected(item, navController)
            }
        }
    }

    private fun observeCurrentUser() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                userViewModel.currentUser.collect { user ->
                    binding.toolbar.title = null
                    binding.toolbar.subtitle = null
                    updateToolbarTitle(user)
                    binding.toolbar.menu.findItem(R.id.action_switch_profile)?.tooltipText = user?.displayName
                    if (user != null) {
                        prefs.edit()
                            .putString(PREF_ACTIVE_OAUTH_KEY, user.oauthKey)
                            .putString(PREF_ACTIVE_DISPLAY_NAME, user.displayName)
                            .apply()
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                userViewModel.needsSetup.collect { needsSetup ->
                    binding.welcomeOverlay.isVisible = needsSetup
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(userViewModel.signedOut, userViewModel.users) { signedOut, users ->
                    signedOut to users
                }.collect { (signedOut, users) ->
                    prefs.edit().putBoolean(PREF_SIGNED_OUT, signedOut).apply()
                    binding.signInOverlay.isVisible = signedOut
                    if (signedOut) {
                        renderSignInProfiles(users)
                    }
                }
            }
        }
    }

    private fun setupWelcomeOverlay() {
        binding.welcomeContinue.setOnClickListener {
            val name = binding.welcomeName.text?.toString()?.trim().orEmpty()
            val pin = binding.welcomePin.text?.toString()?.trim().orEmpty()
            binding.welcomeNameLayout.error = null
            binding.welcomePinLayout.error = null
            when {
                name.isBlank() ->
                    binding.welcomeNameLayout.error = getString(R.string.error_name_required)
                pin.isNotEmpty() && pin.length != 4 ->
                    binding.welcomePinLayout.error = getString(R.string.error_pin_length)
                else -> userViewModel.loadOrCreate(
                    DEFAULT_OAUTH_KEY,
                    name,
                    pinHash = if (pin.isNotEmpty()) hashPin(pin) else null
                ) { user ->
                    Toast.makeText(
                        this,
                        getString(R.string.toast_profile_switched, user.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun setupSignInOverlay() {
        binding.signInAddProfile.setOnClickListener { showAddProfileDialog() }
        binding.signInGoogle.setOnClickListener { handleGoogleSignIn() }
    }

    private fun renderSignInProfiles(users: List<User>) {
        binding.signInProfiles.removeAllViews()
        val gap = (8 * resources.displayMetrics.density).toInt()
        users.forEach { user ->
            val button = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = when {
                    user.isChildMode -> getString(R.string.profile_badge_child, user.displayName)
                    !user.pinHash.isNullOrBlank() -> getString(R.string.profile_badge_locked, user.displayName)
                    else -> getString(R.string.profile_badge_standard, user.displayName)
                }
                setOnClickListener { selectProfile(user) }
            }
            binding.signInProfiles.addView(
                button,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = gap }
            )
        }
    }

    private fun selectProfile(user: User) {
        if (!user.pinHash.isNullOrBlank()) {
            promptForPin(user)
        } else {
            userViewModel.setCurrentUser(user)
            Toast.makeText(
                this,
                getString(R.string.toast_profile_switched, user.displayName),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateToolbarTitle(user: User?) {
        val name = user?.displayName
        binding.toolbarTitle.text = if (!name.isNullOrBlank()) {
            name
        } else {
            DEFAULT_DISPLAY_NAME
        }
    }

    companion object {
        private const val PREF_ACTIVE_OAUTH_KEY = "active_user_oauth_key"
        private const val PREF_ACTIVE_DISPLAY_NAME = "active_user_display_name"
        private const val PREF_SIGNED_OUT = "signed_out"
        private const val DEFAULT_OAUTH_KEY = "default"
        private const val DEFAULT_DISPLAY_NAME = "Paula User"
    }

    private fun showProfileSwitcherDialog() {
        val users = userViewModel.users.value
        val currentUser = userViewModel.currentUser.value
        val canDeleteOthers = currentUser != null &&
            currentUser.oauthKey == DEFAULT_OAUTH_KEY &&
            !currentUser.isChildMode &&
            users.any { it.oauthKey != DEFAULT_OAUTH_KEY }
        val rows = users.map { user ->
            when {
                user.isChildMode -> getString(R.string.profile_badge_child, user.displayName)
                !user.pinHash.isNullOrBlank() -> getString(R.string.profile_badge_locked, user.displayName)
                else -> getString(R.string.profile_badge_standard, user.displayName)
            }
        } + getString(R.string.profile_sign_in_google) +
            (if (canDeleteOthers) listOf(getString(R.string.profile_delete_row)) else emptyList()) +
            (if (currentUser != null) listOf(getString(R.string.profile_sign_out_row)) else emptyList())
        val signOutIndex = if (currentUser != null) rows.lastIndex else -1
        val names = rows.toTypedArray()
        val currentIndex = users.indexOfFirst { it.id == currentUser?.id }

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_switch_profile_title)
            .setSingleChoiceItems(names, currentIndex) { dialog, which ->
                if (which == users.size) {
                    dialog.dismiss()
                    handleGoogleSignIn()
                    return@setSingleChoiceItems
                }
                if (which == signOutIndex && currentUser != null) {
                    dialog.dismiss()
                    handleSignOut(currentUser)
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
                        userViewModel.setCurrentUser(selectedUser)
                        Toast.makeText(
                            this,
                            getString(R.string.toast_profile_switched, selectedUser.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                dialog.dismiss()
            }
            .setNeutralButton(R.string.action_add_profile) { _, _ ->
                showAddProfileDialog()
            }
            .setNegativeButton(R.string.action_cancel, null)

        if (currentUser != null) {
            builder.setPositiveButton(R.string.action_edit_profile) { _, _ ->
                showEditProfileDialog(currentUser)
            }
        }
        builder.show()
    }

    private fun showDeleteProfileChooser(admin: User, users: List<User>) {
        val others = users.filter { it.oauthKey != DEFAULT_OAUTH_KEY }
        showOptionsDialog(R.string.dialog_delete_which_profile_title, others.map { it.displayName }) { which ->
            val target = others[which]
            verifyPin(admin) { confirmDeleteProfile(target, admin) }
        }
    }

    private fun confirmDeleteProfile(target: User, admin: User) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_delete_profile_title)
            .setMessage(getString(R.string.dialog_delete_profile_message, target.displayName))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                userViewModel.deleteUser(target, admin) {
                    Toast.makeText(
                        this,
                        getString(R.string.toast_profile_deleted, target.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun verifyPin(user: User, onVerified: () -> Unit) {
        if (user.pinHash.isNullOrBlank()) {
            onVerified()
            return
        }
        val input = TextInputEditText(this).apply {
            hint = getString(R.string.hint_enter_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine()
        }
        val container = FrameLayout(this).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_enter_own_pin_title, user.displayName))
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                if (hashPin(input.text?.toString().orEmpty()) == user.pinHash) {
                    onVerified()
                } else {
                    Toast.makeText(this, R.string.error_incorrect_pin, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun handleSignOut(user: User) {
        lifecycleScope.launch {
            if (user.oauthKey.contains('@')) {
                googleAuthManager.signOut()
            }
            userViewModel.signOut()
            Toast.makeText(this@MainActivity, R.string.toast_signed_out, Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleGoogleSignIn() {
        lifecycleScope.launch {
            when (val result = googleAuthManager.signIn(this@MainActivity)) {
                is GoogleAuthResult.Success -> {
                    val existing = userViewModel.users.value.firstOrNull { it.oauthKey == result.id }
                    if (existing != null) {
                        if (!existing.pinHash.isNullOrBlank()) {
                            promptForPin(existing)
                        } else {
                            userViewModel.setCurrentUser(existing)
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.toast_profile_switched, existing.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        val newUser = User(
                            oauthKey = result.id,
                            displayName = result.displayName ?: getString(R.string.profile_google_default_name)
                        )
                        userViewModel.saveUser(newUser) { saved ->
                            userViewModel.setCurrentUser(saved)
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.toast_signed_in_as, saved.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                is GoogleAuthResult.Error -> {
                    Toast.makeText(this@MainActivity, result.message, Toast.LENGTH_LONG).show()
                }
                GoogleAuthResult.Cancelled -> Unit
            }
        }
    }

    private fun showEditProfileDialog(targetUser: User) {
        val nameInput = TextInputEditText(this).apply {
            hint = getString(R.string.hint_profile_name)
            setText(targetUser.displayName)
            setSingleLine()
        }
        val childCheckBox = MaterialCheckBox(this).apply {
            setText(R.string.checkbox_child_profile)
            isChecked = targetUser.isChildMode
        }
        val pinInput = TextInputEditText(this).apply {
            hint = getString(R.string.hint_profile_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine()
        }

        pinInput.visibility = if (targetUser.isChildMode) android.view.View.GONE else android.view.View.VISIBLE

        childCheckBox.setOnCheckedChangeListener { _, isChecked ->
            pinInput.visibility = if (isChecked) android.view.View.GONE else android.view.View.VISIBLE
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(nameInput)
            addView(childCheckBox)
            addView(pinInput)
        }

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_edit_profile_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val newName = nameInput.text?.toString()?.trim().orEmpty()
                val isChild = childCheckBox.isChecked
                val pin = pinInput.text?.toString()?.trim().orEmpty()
                val newPinHash = if (isChild) null else if (pin.isNotBlank()) hashPin(pin) else targetUser.pinHash

                if (newName.isNotBlank()) {
                    val updatedUser = targetUser.copy(
                        displayName = newName,
                        isChildMode = isChild,
                        pinHash = newPinHash
                    )
                    userViewModel.saveUser(updatedUser) {
                        Toast.makeText(
                            this,
                            getString(R.string.toast_profile_updated, updatedUser.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

        if (targetUser.oauthKey != DEFAULT_OAUTH_KEY) {
            builder.setNeutralButton(R.string.action_delete) { _, _ ->
                val users = userViewModel.users.value
                val fallback = users.firstOrNull { it.oauthKey == DEFAULT_OAUTH_KEY }
                    ?: users.firstOrNull { it.id != targetUser.id }
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.dialog_delete_profile_title)
                    .setMessage(getString(R.string.dialog_delete_profile_message, targetUser.displayName))
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_delete) { _, _ ->
                        userViewModel.deleteUser(targetUser, fallback) {
                            if (fallback != null) {
                                Toast.makeText(
                                    this,
                                    getString(R.string.toast_profile_switched, fallback.displayName),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    .show()
            }
        } else if (!targetUser.isChildMode) {
            builder.setNeutralButton(R.string.action_manage_primary) { _, _ ->
                showManagePrimaryDialog(targetUser)
            }
        }
        builder.show()
    }

    private fun showManagePrimaryDialog(primary: User) {
        val candidates = userViewModel.users.value.filter {
            it.id != primary.id && !it.isChildMode && !it.oauthKey.contains('@')
        }
        val options = mutableListOf<Pair<String, () -> Unit>>()
        if (candidates.isNotEmpty()) {
            options += getString(R.string.manage_primary_handover_stay) to {
                verifyPin(primary) { chooseNewPrimary(primary, candidates, false) }
            }
            options += getString(R.string.manage_primary_handover_leave) to {
                verifyPin(primary) { chooseNewPrimary(primary, candidates, true) }
            }
        }
        options += getString(R.string.manage_primary_delete_all) to {
            verifyPin(primary) { confirmResetAll() }
        }
        showOptionsDialog(R.string.dialog_manage_primary_title, options.map { it.first }) { which ->
            options[which].second()
        }
    }

    private fun showOptionsDialog(titleRes: Int, labels: List<String>, onPick: (Int) -> Unit) {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * density).toInt()
            val paddingV = (8 * density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
        }
        val highlightBackground = AppCompatResources.getColorStateList(this, R.color.option_button_background)
        val highlightText = AppCompatResources.getColorStateList(this, R.color.option_button_text)
        lateinit var dialog: androidx.appcompat.app.AlertDialog
        labels.forEachIndexed { index, label ->
            val button = MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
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
        dialog = MaterialAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setView(ScrollView(this).apply { addView(container) })
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun chooseNewPrimary(primary: User, candidates: List<User>, deleteCurrent: Boolean) {
        showOptionsDialog(R.string.dialog_choose_new_primary_title, candidates.map { it.displayName }) { which ->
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

    private fun promptSetPin(user: User, onSet: (User) -> Unit) {
        val input = TextInputEditText(this).apply {
            hint = getString(R.string.hint_enter_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            setSingleLine()
        }
        val container = FrameLayout(this).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_set_pin_title, user.displayName))
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val pin = input.text?.toString()?.trim().orEmpty()
                if (pin.length == 4) {
                    userViewModel.saveUser(user.copy(pinHash = hashPin(pin))) { saved -> onSet(saved) }
                } else {
                    Toast.makeText(this, R.string.error_pin_length, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun confirmHandover(primary: User, newPrimary: User, deleteCurrent: Boolean) {
        val message = if (deleteCurrent) {
            getString(R.string.dialog_confirm_handover_leave_message, newPrimary.displayName)
        } else {
            getString(R.string.dialog_confirm_handover_stay_message, newPrimary.displayName)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_confirm_handover_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_confirm) { _, _ ->
                userViewModel.transferPrimary(primary, newPrimary, deleteCurrent) {
                    Toast.makeText(
                        this,
                        getString(R.string.toast_primary_handed_over, newPrimary.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun confirmResetAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_reset_all_title)
            .setMessage(R.string.dialog_reset_all_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete_everything) { _, _ ->
                userViewModel.resetAll {
                    PreferenceManager.getDefaultSharedPreferences(this).edit()
                        .remove(PREF_ACTIVE_OAUTH_KEY)
                        .remove(PREF_ACTIVE_DISPLAY_NAME)
                        .putBoolean(PREF_SIGNED_OUT, false)
                        .apply()
                    lifecycleScope.launch { googleAuthManager.signOut() }
                    Toast.makeText(this, R.string.toast_all_deleted, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun promptForPin(targetUser: User) {
        val input = TextInputEditText(this).apply {
            hint = getString(R.string.hint_enter_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine()
        }
        val container = FrameLayout(this).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_enter_pin_title) + " (${targetUser.displayName})")
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val entered = input.text?.toString().orEmpty()
                if (hashPin(entered) == targetUser.pinHash) {
                    userViewModel.setCurrentUser(targetUser)
                    Toast.makeText(
                        this,
                        getString(R.string.toast_profile_switched, targetUser.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        R.string.error_incorrect_pin,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun showAddProfileDialog() {
        val nameInput = TextInputEditText(this).apply {
            hint = getString(R.string.hint_profile_name)
            setSingleLine()
        }
        val childCheckBox = MaterialCheckBox(this).apply {
            setText(R.string.checkbox_child_profile)
        }
        val pinInput = TextInputEditText(this).apply {
            hint = getString(R.string.hint_profile_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine()
        }

        childCheckBox.setOnCheckedChangeListener { _, isChecked ->
            pinInput.visibility = if (isChecked) android.view.View.GONE else android.view.View.VISIBLE
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(nameInput)
            addView(childCheckBox)
            addView(pinInput)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_add_profile_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val name = nameInput.text?.toString()?.trim().orEmpty()
                val isChild = childCheckBox.isChecked
                val pin = pinInput.text?.toString()?.trim().orEmpty()
                val pinHash = if (!isChild && pin.isNotBlank()) hashPin(pin) else null

                if (name.isNotBlank()) {
                    val existing = userViewModel.users.value.firstOrNull {
                        it.displayName.equals(name, ignoreCase = true)
                    }
                    if (existing != null) {
                        userViewModel.setCurrentUser(existing)
                        Toast.makeText(
                            this,
                            getString(R.string.toast_profile_exists, existing.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        val oauthKey = UUID.randomUUID().toString()
                        userViewModel.loadOrCreate(oauthKey, name, isChildMode = isChild, pinHash = pinHash) { newUser ->
                            Toast.makeText(
                                this,
                                getString(R.string.toast_profile_switched, newUser.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            .show()
    }

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
