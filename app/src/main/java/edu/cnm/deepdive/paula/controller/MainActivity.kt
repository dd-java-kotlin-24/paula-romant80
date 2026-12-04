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
        ProfileDialogHelper(this, userViewModel, { user, onVerified ->
            familyProfileDialogHelper.verifyPin(user, onVerified = onVerified)
        }) {
            PreferenceManager.getDefaultSharedPreferences(this).edit()
                .remove(PREF_ACTIVE_OAUTH_KEY)
                .remove(PREF_ACTIVE_DISPLAY_NAME)
                .putBoolean(PREF_SIGNED_OUT, false)
                .apply()
            PinRecoveryHelper.clearAll(this)
            lifecycleScope.launch { googleAuthManager.signOut() }
        }
    }

    private val familyProfileDialogHelper: FamilyProfileDialogHelper by lazy {
        FamilyProfileDialogHelper(
            activity = this,
            userViewModel = userViewModel,
            profileDialogHelper = profileDialogHelper,
            defaultOauthKey = DEFAULT_OAUTH_KEY,
            onGoogleSignIn = ::handleGoogleSignIn,
            onSignOut = ::handleSignOut
        )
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
                familyProfileDialogHelper.showEditProfileDialog(user)
            }
        }
        binding.toolbar.inflateMenu(R.menu.main_options)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_switch_profile -> {
                    ProfileSettingsBottomSheetFragment()
                        .show(supportFragmentManager, ProfileSettingsBottomSheetFragment.TAG)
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
                familyProfileDialogHelper.showAddProfileDialog()
            }
            .show()
    }


    private fun setupSignInOverlay() {
        binding.signInAddProfile.setOnClickListener {
            familyProfileDialogHelper.ensurePrimaryPinThenAddProfile()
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
            familyProfileDialogHelper.promptForPin(user)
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

    internal fun isPrimary(user: User, users: List<User>): Boolean =
        familyProfileDialogHelper.isPrimaryProfile(user, users)

    internal fun openEditProfile(user: User) = familyProfileDialogHelper.showEditProfileDialog(user)

    internal fun openAddFamilyMember() = familyProfileDialogHelper.ensurePrimaryPinThenAddProfile()

    internal fun switchToProfile(user: User) = selectProfile(user)

    internal fun openSetPin(user: User) = profileDialogHelper.promptSetPin(user)

    internal fun openManagePrimary(user: User) = profileDialogHelper.showManagePrimaryDialog(user)

    internal fun lockAndShowProfilePicker() {
        userViewModel.currentUser.value?.let { handleSignOut(it) } ?: userViewModel.signOut()
    }

    companion object {
        private const val PREF_ACTIVE_OAUTH_KEY = "active_user_oauth_key"
        private const val PREF_ACTIVE_DISPLAY_NAME = "active_user_display_name"
        private const val PREF_SIGNED_OUT = "signed_out"
        private const val DEFAULT_OAUTH_KEY = "default"
        private const val DEFAULT_DISPLAY_NAME = "Paula User"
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
                            familyProfileDialogHelper.promptForPin(existing)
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

}
