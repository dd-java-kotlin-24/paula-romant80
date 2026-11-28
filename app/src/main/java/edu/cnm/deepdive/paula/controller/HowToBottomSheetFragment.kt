package edu.cnm.deepdive.paula.controller

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.BottomSheetHowToBinding
import edu.cnm.deepdive.paula.databinding.ItemHowToStepBinding
import edu.cnm.deepdive.paula.service.HowToKnowledgeBase

/**
 * Bottom sheet dialog presenting Paula's structured step-by-step life skill guides
 * and a direct YouTube deep-link intent for visual follow-along learning.
 */
class HowToBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetHowToBinding? = null
    private val binding get() = _binding!!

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
        val customUrl = arguments?.getString(ARG_TUTORIAL_URL)

        val guide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, customUrl)

        binding.howToChoreTitle.text = guide.choreTitle
        binding.howToSummary.text = guide.summary

        // Populate steps dynamically
        binding.howToStepsContainer.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        guide.steps.forEachIndexed { index, stepText ->
            val stepBinding = ItemHowToStepBinding.inflate(inflater, binding.howToStepsContainer, false)
            stepBinding.stepNumber.text = (index + 1).toString()
            stepBinding.stepText.text = stepText
            binding.howToStepsContainer.addView(stepBinding.root)
        }

        // Setup YouTube Action
        binding.btnWatchYoutube.setOnClickListener {
            launchYouTubeTutorial(guide.searchKeywords, customUrl)
        }

        binding.btnGotIt.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    private fun launchYouTubeTutorial(keywords: String, customUrl: String?) {
        val targetUri = if (!customUrl.isNullOrBlank()) {
            Uri.parse(customUrl)
        } else {
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(keywords)}")
        }

        val appIntent = if (customUrl.isNullOrBlank()) {
            Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:results?search_query=${Uri.encode(keywords)}"))
        } else {
            Intent(Intent.ACTION_VIEW, targetUri).apply {
                setPackage("com.google.android.youtube")
            }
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
