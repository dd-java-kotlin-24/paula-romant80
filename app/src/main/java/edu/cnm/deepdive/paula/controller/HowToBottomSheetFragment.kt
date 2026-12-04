package edu.cnm.deepdive.paula.controller

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import androidx.fragment.app.activityViewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.BottomSheetHowToBinding
import edu.cnm.deepdive.paula.service.HowToKnowledgeBase
import edu.cnm.deepdive.paula.service.HowToKnowledgeBase.HowToGuide
import edu.cnm.deepdive.paula.service.PinAttemptLimiter
import edu.cnm.deepdive.paula.service.PinSecurityHelper
import edu.cnm.deepdive.paula.viewmodel.UserViewModel

/**
 * BottomSheet displaying Paula's tutorial guidance for any chore with
 * 1-tap direct YouTube search queries, custom video linking, and child-safe mode.
 */
@AndroidEntryPoint
class HowToBottomSheetFragment : BottomSheetDialogFragment() {

    private val userViewModel: UserViewModel by activityViewModels()

    private var _binding: BottomSheetHowToBinding? = null
    private val binding get() = _binding!!

    private var currentGuide: HowToGuide? = null
    private var currentCustomUrl: String? = null

    var onTutorialUrlLinked: ((String) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetHowToBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val taskTitle = arguments?.getString(ARG_TASK_TITLE).orEmpty()
        val taskNotes = arguments?.getString(ARG_TASK_NOTES)
        currentCustomUrl = arguments?.getString(ARG_TUTORIAL_URL)

        val guide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, currentCustomUrl)
        currentGuide = guide

        binding.howToChoreTitle.text = taskTitle.trim().replaceFirstChar { it.uppercase() }
        binding.howToSummary.text = ""
        binding.howToSummary.visibility = View.GONE

        // Unified Pure Tutorial Vault branding
        binding.howToCategoryLabel.setText(R.string.how_to_tutorial_vault_badge)

        setupButtons(taskTitle, taskNotes)

        binding.btnGotIt.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    private fun setupButtons(taskTitle: String, taskNotes: String?) {
        val guide = currentGuide ?: return
        val isChild = userViewModel.currentUser.value?.isChildMode ?: false

        if (!currentCustomUrl.isNullOrBlank()) {
            binding.btnWatchYoutube.visibility = View.VISIBLE
            binding.btnWatchYoutube.setText(R.string.action_open_linked_video)
            binding.btnWatchYoutube.setOnClickListener {
                launchExternalYouTube(guide.searchKeywords, currentCustomUrl)
            }
            binding.btnLinkCustomVideo.setText(
                if (isChild) R.string.action_parent_change_video else R.string.action_change_custom_video
            )
            binding.btnLinkCustomVideo.visibility = View.VISIBLE
            binding.tvHowToHint.visibility = View.GONE
        } else if (isChild) {
            // Child Mode: Hide open YouTube search; allow parent (Primary PIN) to link a safe video
            binding.btnWatchYoutube.visibility = View.GONE
            binding.btnLinkCustomVideo.setText(R.string.action_parent_link_video)
            binding.btnLinkCustomVideo.visibility = View.VISIBLE
            binding.tvHowToHint.visibility = View.VISIBLE
            binding.tvHowToHint.setText(R.string.how_to_child_mode_notice)
        } else {
            binding.btnWatchYoutube.visibility = View.VISIBLE
            binding.btnWatchYoutube.setText(R.string.action_search_youtube)
            binding.btnWatchYoutube.setOnClickListener {
                launchExternalYouTube(taskTitle.ifBlank { guide.searchKeywords }, null)
            }
            binding.btnLinkCustomVideo.setText(R.string.action_link_custom_video)
            binding.btnLinkCustomVideo.visibility = View.VISIBLE
            binding.tvHowToHint.visibility = View.VISIBLE
            binding.tvHowToHint.setText(R.string.how_to_no_video_hint)
        }

        binding.btnLinkCustomVideo.setOnClickListener {
            if (isChild) {
                verifyParentPinThen { showLinkVideoDialog(taskTitle, taskNotes) }
            } else {
                showLinkVideoDialog(taskTitle, taskNotes)
            }
        }
    }

    private fun verifyParentPinThen(onAuthorized: () -> Unit) {
        val users = userViewModel.users.value
        val primary = users.firstOrNull { !it.isChildMode && it.oauthKey == "default" }
            ?: users.firstOrNull { !it.isChildMode && !it.pinHash.isNullOrBlank() }
        if (primary == null || primary.pinHash.isNullOrBlank()) {
            onAuthorized()
            return
        }
        val (inputLayout, input) = DialogInputHelper.createOutlinedInput(
            context = requireContext(),
            hintText = getString(R.string.hint_primary_pin),
            isPin = true
        )
        val container = FrameLayout(requireContext()).apply {
            val paddingH = (24 * resources.displayMetrics.density).toInt()
            val paddingV = (8 * resources.displayMetrics.density).toInt()
            setPadding(paddingH, paddingV, paddingH, paddingV)
            addView(inputLayout)
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_verify_primary_pin_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton("Enter", null)
            .show()
        val refreshCountdown = PinLockoutCountdownHelper.attachCountdown(dialog, inputLayout, primary.oauthKey)
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val lockoutRemaining = PinAttemptLimiter.getRemainingLockoutSeconds(requireContext(), primary.oauthKey)
            if (lockoutRemaining > 0) {
                refreshCountdown()
                input.text = null
                input.requestFocus()
                return@setOnClickListener
            }
            if (PinSecurityHelper.verifyPin(input.text?.toString().orEmpty(), primary.pinHash)) {
                PinAttemptLimiter.reset(requireContext(), primary.oauthKey)
                dialog.dismiss()
                onAuthorized()
            } else {
                val res = PinAttemptLimiter.recordFailure(requireContext(), primary.oauthKey)
                if (res.lockedOutSeconds > 0) {
                    refreshCountdown()
                } else {
                    inputLayout.error = getString(R.string.error_pin_attempts_remaining, res.attempts, res.maxAttempts)
                }
                input.text = null
                input.requestFocus()
            }
        }
    }

    private fun showLinkVideoDialog(taskTitle: String, taskNotes: String?) {
        val (inputLayout, input) = DialogInputHelper.createOutlinedInput(
            context = requireContext(),
            hintText = "https://youtu.be/...",
            initialText = currentCustomUrl
        )
        val container = FrameLayout(requireContext()).apply {
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, 8, padding, 0)
            addView(inputLayout)
        }

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_link_video_title)
            .setMessage(R.string.dialog_link_video_message)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val enteredUrl = input.text.toString().trim()
                if (enteredUrl.isBlank()) {
                    currentCustomUrl = null
                    onTutorialUrlLinked?.invoke("")
                    val newGuide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, null)
                    currentGuide = newGuide
                    binding.howToSummary.text = newGuide.summary
                    setupButtons(taskTitle, taskNotes)
                    Toast.makeText(requireContext(), R.string.toast_video_removed, Toast.LENGTH_SHORT).show()
                } else {
                    val parsedId = HowToKnowledgeBase.extractVideoId(enteredUrl)
                    if (parsedId == null) {
                        Toast.makeText(requireContext(), R.string.error_youtube_launch, Toast.LENGTH_SHORT).show()
                    } else {
                        currentCustomUrl = enteredUrl
                        onTutorialUrlLinked?.invoke(enteredUrl)
                        val newGuide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, currentCustomUrl)
                        currentGuide = newGuide
                        binding.howToSummary.text = newGuide.summary
                        setupButtons(taskTitle, taskNotes)
                        Toast.makeText(requireContext(), R.string.toast_video_linked, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)

        if (!currentCustomUrl.isNullOrBlank()) {
            builder.setNeutralButton(R.string.action_remove_link) { _, _ ->
                currentCustomUrl = null
                onTutorialUrlLinked?.invoke("")
                val newGuide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, null)
                currentGuide = newGuide
                binding.howToSummary.text = newGuide.summary
                setupButtons(taskTitle, taskNotes)
                Toast.makeText(requireContext(), R.string.toast_video_removed, Toast.LENGTH_SHORT).show()
            }
        }

        builder.show()
    }

    private fun launchExternalYouTube(keywords: String, customUrl: String?) {
        val targetUri = if (!customUrl.isNullOrBlank()) {
            Uri.parse(customUrl)
        } else {
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(keywords)}")
        }

        val appIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
            setPackage("com.google.android.youtube")
        }

        val webIntent = Intent(Intent.ACTION_VIEW, targetUri)

        try {
            startActivity(appIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(webIntent)
            } catch (_: Exception) {
                Toast.makeText(requireContext(), R.string.error_youtube_launch, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val bottomSheet = (dialog as? BottomSheetDialog)
            ?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
        if (bottomSheet != null) {
            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "HowToBottomSheet"
        private const val ARG_TASK_TITLE = "arg_task_title"
        private const val ARG_TASK_NOTES = "arg_task_notes"
        private const val ARG_TUTORIAL_URL = "arg_tutorial_url"

        fun newInstance(
            title: String,
            notes: String? = null,
            tutorialUrl: String? = null
        ): HowToBottomSheetFragment {
            return HowToBottomSheetFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_TASK_TITLE, title)
                    putString(ARG_TASK_NOTES, notes)
                    putString(ARG_TUTORIAL_URL, tutorialUrl)
                }
            }
        }
    }
}
