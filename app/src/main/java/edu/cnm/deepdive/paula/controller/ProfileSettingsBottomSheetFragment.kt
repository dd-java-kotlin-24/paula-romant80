package edu.cnm.deepdive.paula.controller

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import dagger.hilt.android.AndroidEntryPoint
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.BottomSheetProfileSettingsBinding
import edu.cnm.deepdive.paula.service.PinRecoveryHelper
import edu.cnm.deepdive.paula.viewmodel.UserViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ProfileSettingsBottomSheetFragment : BottomSheetDialogFragment() {

    private val userViewModel: UserViewModel by activityViewModels()

    private var _binding: BottomSheetProfileSettingsBinding? = null
    private val binding get() = _binding!!

    companion object {
        const val TAG = "ProfileSettingsBottomSheet"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetProfileSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(userViewModel.currentUser, userViewModel.users) { a, b -> a to b }
                    .collect { (current, users) ->
                        if (current == null) return@collect

                        val isPrimary = (activity as? MainActivity)?.isPrimary(current, users) == true
                        binding.sheetTitle.text = current.displayName
                        binding.activeRoleBadge.text = when {
                            isPrimary -> "Primary"
                            current.isChildMode -> "Kid Profile"
                            else -> "Standard"
                        }
                        binding.btnEditActiveProfile.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.openEditProfile(current)
                        }

                        binding.familyProfilesContainer.removeAllViews()
                        val gap = (6 * resources.displayMetrics.density).toInt()
                        users.forEach { user ->
                            val button = MaterialButton(
                                requireContext(),
                                null,
                                com.google.android.material.R.attr.materialButtonOutlinedStyle
                            ).apply {
                                text = when {
                                    user.id == current.id -> "${user.displayName} (Active)"
                                    user.isChildMode -> getString(R.string.profile_badge_child, user.displayName)
                                    !user.pinHash.isNullOrBlank() -> getString(R.string.profile_badge_locked, user.displayName)
                                    else -> getString(R.string.profile_badge_standard, user.displayName)
                                }
                                isEnabled = user.id != current.id
                                setOnClickListener {
                                    dismiss()
                                    (activity as? MainActivity)?.switchToProfile(user)
                                }
                            }
                            binding.familyProfilesContainer.addView(
                                button,
                                LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = gap }
                            )
                        }

                        val isParentOrPrimary = !current.isChildMode
                        binding.btnAddFamilyMember.isVisible = isPrimary
                        binding.btnAddFamilyMember.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.openAddFamilyMember()
                        }

                        binding.securitySection.isVisible = isParentOrPrimary
                        binding.securitySectionTitle.text = if (isPrimary) {
                            "Parent Security"
                        } else {
                            "Profile Security"
                        }
                        binding.btnPinSettings.text = when {
                            !current.pinHash.isNullOrBlank() -> "Change PIN"
                            isPrimary -> "Set Parent PIN"
                            else -> "Set Profile PIN"
                        }
                        binding.btnPinSettings.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.openSetPin(current)
                        }
                        binding.btnRecoverySettings.setOnClickListener {
                            val host = activity as? androidx.appcompat.app.AppCompatActivity ?: return@setOnClickListener
                            dismiss()
                            PinRecoveryHelper.showSetupRecoveryDialog(host, current)
                        }

                        binding.btnSignOut.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.lockAndShowProfilePicker()
                        }
                        binding.btnTransferPrimary.isVisible = isPrimary
                        binding.btnResetApp.isVisible = isPrimary
                        binding.btnTransferPrimary.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.openManagePrimary(current)
                        }
                        binding.btnResetApp.setOnClickListener {
                            dismiss()
                            (activity as? MainActivity)?.openManagePrimary(current)
                        }
                    }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
