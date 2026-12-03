package edu.cnm.deepdive.paula.controller

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.MotionEvent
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
import edu.cnm.deepdive.paula.service.PinRecoveryHelper
import edu.cnm.deepdive.paula.service.PinSecurityHelper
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
    private val profileDialogHelper: ProfileDialogHelper by lazy {
        ProfileDialogHelper(this, userViewModel, ::verifyPin) {
            PreferenceManager.getDefaultSharedPreferences(this).edit()
                .remove(PREF_ACTIVE_OAUTH_KEY)
                .remove(PREF_ACTIVE_DISPLAY_NAME)
                .putBoolean(PREF_SIGNED_OUT, false)
                .apply()
            PinRecoveryHelper.clearAll(this)
            lifecycleScope.launch { googleAuthManager.signOut() }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        edu.cnm.deepdive.paula.service.ThemeHelper.applyTheme(this)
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

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        HoverHighlightHelper.handleGenericMotionEvent(window.decorView, ev)
        return super.dispatchGenericMotionEvent(ev)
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

    private fun isWelcomeFamilyMode(): Boolean =
        binding.welcomeModeToggle.checkedButtonId == R.id.welcome_mode_family

    private fun setupWelcomeOverlay() {
        binding.welcomePin.transformationMethod = PasswordTransformationMethod.getInstance()
        binding.welcomePinLayout.hint = getString(R.string.hint_welcome_family_pin)
        binding.welcomePinLayout.isVisible = isWelcomeFamilyMode()
        binding.welcomeModeToggle.addOnButtonCheckedListener { _, _, isChecked ->
            if (isChecked) {
                binding.welcomePinLayout.isVisible = isWelcomeFamilyMode()
                binding.welcomePinLayout.error = null
            }
        }
        binding.welcomeGoogleSignIn.setOnClickListener { handleGoogleSignIn() }
        binding.welcomeContinue.setOnClickListener {
            val name = binding.welcomeName.text?.toString()?.trim().orEmpty()
            val familyMode = isWelcomeFamilyMode()
            val pin = if (familyMode) binding.welcomePin.text?.toString()?.trim().orEmpty() else ""
            binding.welcomeNameLayout.error = null
            binding.welcomePinLayout.error = null
            when {
                name.isBlank() ->
                    binding.welcomeNameLayout.error = getString(R.string.error_name_required)
                familyMode && pin.length != 4 ->
                    binding.welcomePinLayout.error = getString(R.string.error_pin_length)
                else -> userViewModel.loadOrCreate(
                    DEFAULT_OAUTH_KEY,
                    name,
                    pinHash = if (pin.isNotEmpty()) PinSecurityHelper.hashPin(pin) else null
                ) { user ->
                    Toast.makeText(
                        this,
                        getString(R.string.toast_profile_switched, user.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                    if (familyMode && !PinRecoveryHelper.hasRecovery(this, user.oauthKey)) {
                        PinRecoveryHelper.showSetupRecoveryDialog(this, user, required = true) {
                            promptAddFirstFamilyMember()
                        }
                    } else if (familyMode) {
                        promptAddFirstFamilyMember()
                    }
                }
            }
        }
    }

    private fun promptAddFirstFamilyMember() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_add_first_family_title)
            .setMessage(R.string.dialog_add_first_family_message)
            .setNegativeButton(R.string.action_later, null)
            .setPositiveButton(R.string.action_add_now) { _, _ ->
                showAddProfileDialog()
            }
            .show()
    }

    private fun ensurePrimaryPinThenAddProfile() {
        val users = userViewModel.users.value
        val primary = users.firstOrNull { isPrimaryProfile(it, users) }
        when {
            primary != null && primary.pinHash.isNullOrBlank() -> {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.dialog_require_primary_pin_title)
                    .setMessage(R.string.dialog_require_primary_pin_message)
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_continue) { _, _ ->
                        profileDialogHelper.promptSetPin(
                            primary,
                            onSet = { updated ->
                                if (!PinRecoveryHelper.hasRecovery(this, updated.oauthKey)) {
                                    PinRecoveryHelper.showSetupRecoveryDialog(this, updated, required = true) {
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

    private fun setupSignInOverlay() {
        binding.signInAddProfile.setOnClickListener {
            ensurePrimaryPinThenAddProfile()
        }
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
            isPrimaryProfile(currentUser, users) &&
            users.any { it.id != currentUser.id }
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
                    requireParentPinIfChildLocked { handleSignOut(currentUser) }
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
                                this,
                                getString(R.string.toast_profile_switched, selectedUser.displayName),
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

    private fun isPrimaryProfile(user: User, users: List<User>): Boolean =
        !user.isChildMode && (
            user.oauthKey == DEFAULT_OAUTH_KEY ||
                (users.none { it.oauthKey == DEFAULT_OAUTH_KEY } && user.id == users.minOfOrNull { it.id })
            )

    private fun showDeleteProfileChooser(admin: User, users: List<User>) {
        val others = users.filter { it.id != admin.id }
        profileDialogHelper.showOptionsDialog(R.string.dialog_delete_which_profile_title, others.map { it.displayName }) { which ->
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
        verifyPin(user, null, null, onVerified)
    }

    private fun createOutlinedInput(
        hintText: String,
        initialText: String? = null,
        isPin: Boolean = false
    ): Pair<com.google.android.material.textfield.TextInputLayout, TextInputEditText> {
        val layout = com.google.android.material.textfield.TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            boxBackgroundMode = com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE
            hint = hintText
            val marginV = (6 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = marginV
                bottomMargin = marginV
            }
            if (isPin) {
                endIconMode = com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
            }
        }
        val edit = TextInputEditText(layout.context).apply {
            if (!initialText.isNullOrEmpty()) setText(initialText)
            setSingleLine()
            if (isPin) {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                transformationMethod = PasswordTransformationMethod.getInstance()
                filters = arrayOf(InputFilter.LengthFilter(4))
            }
        }
        layout.addView(edit)
        return layout to edit
    }

    private fun verifyPin(
        user: User,
        title: String?,
        hintText: String?,
        onVerified: () -> Unit
    ) {
        if (user.pinHash.isNullOrBlank()) {
            onVerified()
            return
        }
        val (inputLayout, input) = createOutlinedInput(
            hintText = hintText ?: getString(R.string.hint_enter_pin),
            isPin = true
        )
        val canRecoverInVerify = PinRecoveryHelper.hasRecovery(this, user.oauthKey)
        val forgotInVerify = if (canRecoverInVerify) {
            com.google.android.material.button.MaterialButton(
                this, null, androidx.appcompat.R.attr.borderlessButtonStyle
            ).apply {
                text = "Forgot PIN?"
                isAllCaps = false
            }
        } else null
        val container = FrameLayout(this).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            val stack = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(inputLayout)
                forgotInVerify?.let { addView(it) }
            }
            addView(stack)
        }
        val verifyDialog = MaterialAlertDialogBuilder(this)
            .setTitle(title ?: getString(R.string.dialog_enter_own_pin_title, user.displayName))
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Enter", null)
            .show()
        verifyDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (PinSecurityHelper.verifyPin(input.text?.toString().orEmpty(), user.pinHash)) {
                verifyDialog.dismiss()
                onVerified()
            } else {
                inputLayout.error = getString(R.string.error_incorrect_pin)
                input.text = null
                input.requestFocus()
            }
        }
        forgotInVerify?.setOnClickListener {
            verifyDialog.dismiss()
            PinRecoveryHelper.showRecoverPinDialog(this, user) {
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

    private fun handleSignOut(user: User) {
        lifecycleScope.launch {
            googleAuthManager.signOut()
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
                        val isFirstSoloUser = userViewModel.users.value.isEmpty() &&
                            binding.welcomeOverlay.isVisible &&
                            !isWelcomeFamilyMode()
                        val isFirstFamilyUser = userViewModel.users.value.isEmpty() &&
                            binding.welcomeOverlay.isVisible &&
                            isWelcomeFamilyMode()
                        val displayName = result.displayName ?: getString(R.string.profile_google_default_name)
                        userViewModel.loadOrCreate(result.id, displayName) { saved ->
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.toast_signed_in_as, saved.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                            if (!isFirstSoloUser && saved.pinHash.isNullOrBlank()) {
                                profileDialogHelper.promptSetPin(
                                    saved,
                                    onSet = { updated ->
                                        if (!PinRecoveryHelper.hasRecovery(this@MainActivity, updated.oauthKey)) {
                                            PinRecoveryHelper.showSetupRecoveryDialog(this@MainActivity, updated, required = true) {
                                                if (isFirstFamilyUser) {
                                                    promptAddFirstFamilyMember()
                                                }
                                            }
                                        } else if (isFirstFamilyUser) {
                                            promptAddFirstFamilyMember()
                                        }
                                    },
                                    required = true
                                )
                            }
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
        val (nameLayout, nameInput) = createOutlinedInput(
            hintText = getString(R.string.hint_profile_name),
            initialText = targetUser.displayName
        )
        val activeUser = userViewModel.currentUser.value
        val isPrimary = isPrimaryProfile(targetUser, userViewModel.users.value)
        val activeIsPrimary = activeUser != null && isPrimaryProfile(activeUser, userViewModel.users.value)
        val canChangeChildMode = !isPrimary && activeIsPrimary
        val childCheckBox = MaterialCheckBox(this).apply {
            setText(R.string.checkbox_child_profile)
            isChecked = if (isPrimary) false else targetUser.isChildMode
            isEnabled = canChangeChildMode
            visibility = if (canChangeChildMode) android.view.View.VISIBLE else android.view.View.GONE
        }
        val (pinLayout, pinInput) = createOutlinedInput(
            hintText = if (targetUser.pinHash.isNullOrBlank()) {
                getString(R.string.hint_profile_pin)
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
            android.widget.TextView(this).apply {
                text = if (isEditingOtherAsPrimary) {
                    "Change PIN (requires Primary PIN):"
                } else {
                    "Change PIN (requires current PIN, or tap Forgot PIN?):"
                }
                textSize = 12f
                alpha = 0.75f
                setPadding(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
        } else null
        val forgotInEditButton = if (canEditPin && hasPin && !isEditingOtherAsPrimary &&
            PinRecoveryHelper.hasRecovery(this, targetUser.oauthKey)
        ) {
            com.google.android.material.button.MaterialButton(
                this, null, androidx.appcompat.R.attr.borderlessButtonStyle
            ).apply {
                text = "Forgot PIN?"
                isAllCaps = false
            }
        } else null
        val resetRecoveryButton = if (isEditingOtherAsPrimary &&
            PinRecoveryHelper.hasRecovery(this, targetUser.oauthKey)
        ) {
            com.google.android.material.button.MaterialButton(
                this, null, androidx.appcompat.R.attr.borderlessButtonStyle
            ).apply {
                text = "Reset security question"
                isAllCaps = false
            }
        } else null
        val otherUsers = userViewModel.users.value.filter { it.id != targetUser.id }
        val saveButton = com.google.android.material.button.MaterialButton(this).apply {
            setText(R.string.action_save)
            isAllCaps = false
        }
        val editOtherButton = if (isPrimary && otherUsers.isNotEmpty()) {
            com.google.android.material.button.MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = "Edit another profile"
                isAllCaps = false
            }
        } else null

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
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

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_edit_profile_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)

        if (!isPrimary) {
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
                            this,
                            getString(R.string.toast_profile_updated, updatedUser.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                        if (!newPinHash.isNullOrBlank() && !PinRecoveryHelper.hasRecovery(this, updatedUser.oauthKey)) {
                            PinRecoveryHelper.showSetupRecoveryDialog(
                                this,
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
                            title = getString(R.string.dialog_verify_primary_pin_title),
                            hintText = getString(R.string.hint_primary_pin)
                        ) {
                            PinRecoveryHelper.clearRecovery(this, targetUser.oauthKey)
                            commitSave()
                        }
                    } else {
                        verifyPin(
                            user = targetUser,
                            title = getString(R.string.dialog_verify_current_pin_title),
                            hintText = getString(R.string.hint_current_pin)
                        ) { commitSave() }
                    }
                } else {
                    commitSave()
                }
            }
        }
        forgotInEditButton?.setOnClickListener {
            dialog.dismiss()
            PinRecoveryHelper.showRecoverPinDialog(this, targetUser) {
                profileDialogHelper.promptSetPin(targetUser, required = true)
            }
        }
        resetRecoveryButton?.setOnClickListener {
            val primaryUser = activeUser ?: return@setOnClickListener
            dialog.dismiss()
            verifyPin(
                user = primaryUser,
                title = getString(R.string.dialog_verify_primary_pin_title),
                hintText = getString(R.string.hint_primary_pin)
            ) {
                PinRecoveryHelper.clearRecovery(this, targetUser.oauthKey)
                PinRecoveryHelper.showSetupRecoveryDialog(this, targetUser, required = false)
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

    private fun promptForPin(targetUser: User) {
        val input = TextInputEditText(this).apply {
            hint = getString(R.string.hint_enter_pin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            setSingleLine()
            transformationMethod = PasswordTransformationMethod.getInstance()
        }
        val canRecoverWithSecret = isPrimaryProfile(targetUser, userViewModel.users.value) &&
            PinRecoveryHelper.hasRecovery(this, targetUser.oauthKey)
        val forgotButton = if (canRecoverWithSecret) {
            com.google.android.material.button.MaterialButton(
                this, null, androidx.appcompat.R.attr.borderlessButtonStyle
            ).apply {
                text = "Forgot PIN?"
                isAllCaps = false
            }
        } else null
        val container = FrameLayout(this).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            val stack = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(input)
                forgotButton?.let { addView(it) }
            }
            addView(stack)
        }
        val primaryUser = if (targetUser.isChildMode) {
            userViewModel.users.value.firstOrNull {
                isPrimaryProfile(it, userViewModel.users.value) && !it.pinHash.isNullOrBlank()
            }
        } else null
        val title = if (primaryUser != null) {
            "Enter PIN (${targetUser.displayName}) or Primary PIN"
        } else {
            getString(R.string.dialog_enter_pin_title) + " (${targetUser.displayName})"
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(container)
            .setNeutralButton(" ", null)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Enter", null)
            .show()
        val errorButton = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL).apply {
            isEnabled = false
            setTextColor(android.graphics.Color.RED)
        }
        forgotButton?.setOnClickListener {
            dialog.dismiss()
            PinRecoveryHelper.showRecoverPinDialog(this, targetUser) {
                profileDialogHelper.promptSetPin(
                    targetUser,
                    onSet = { updated ->
                        userViewModel.setCurrentUser(updated)
                        Toast.makeText(
                            this,
                            getString(R.string.toast_profile_switched, updated.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    required = true
                )
            }
        }
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val entered = input.text?.toString().orEmpty()
            val matchesTarget = PinSecurityHelper.verifyPin(entered, targetUser.pinHash)
            val matchesPrimary = primaryUser != null && PinSecurityHelper.verifyPin(entered, primaryUser.pinHash)
            if (matchesTarget || matchesPrimary) {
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
                    this,
                    getString(R.string.toast_profile_switched, targetUser.displayName),
                    Toast.LENGTH_SHORT
                ).show()
                if (isPrimaryProfile(activeUser, userViewModel.users.value) &&
                    !PinRecoveryHelper.hasRecovery(this, activeUser.oauthKey)
                ) {
                    PinRecoveryHelper.showSetupRecoveryDialog(this, activeUser, required = true)
                }
            } else {
                errorButton.text = getString(R.string.error_incorrect_pin)
                input.text?.clear()
            }
        }
    }

    private fun showAddProfileDialog() {
        val (nameLayout, nameInput) = createOutlinedInput(getString(R.string.hint_profile_name))
        val (pinLayout, pinInput) = createOutlinedInput(getString(R.string.hint_profile_pin), isPin = true)

        val adultRadio = android.widget.RadioButton(this).apply {
            id = android.view.View.generateViewId()
            text = getString(R.string.role_adult)
        }
        val teenRadio = android.widget.RadioButton(this).apply {
            id = android.view.View.generateViewId()
            text = getString(R.string.role_teen)
        }
        val kidRadio = android.widget.RadioButton(this).apply {
            id = android.view.View.generateViewId()
            text = getString(R.string.role_kid)
        }
        val roleGroup = android.widget.RadioGroup(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(adultRadio)
            addView(teenRadio)
            addView(kidRadio)
            check(adultRadio.id)
        }
        val supervisedCheckBox = MaterialCheckBox(this).apply {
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

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(nameLayout)
            addView(roleGroup)
            addView(supervisedCheckBox)
            addView(pinLayout)
        }

        MaterialAlertDialogBuilder(this)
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
}
