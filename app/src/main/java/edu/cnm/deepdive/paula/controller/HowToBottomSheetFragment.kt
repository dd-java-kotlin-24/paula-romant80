package edu.cnm.deepdive.paula.controller

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.BottomSheetHowToBinding
import edu.cnm.deepdive.paula.databinding.ItemHowToStepBinding
import edu.cnm.deepdive.paula.service.HowToKnowledgeBase

/**
 * Bottom sheet dialog presenting Paula's structured step-by-step life skill guides
 * and an intuitive distraction-free video tutorial experience.
 */
class HowToBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetHowToBinding? = null
    private val binding get() = _binding!!

    private var activeVideoId: String? = null
    private var currentCustomUrl: String? = null
    private var currentGuide: HowToKnowledgeBase.HowToGuide? = null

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

        binding.howToChoreTitle.text = guide.choreTitle
        binding.howToSummary.text = guide.summary

        // Configure Step-by-Step Instructions or Pure Tutorial Vault
        if (guide.steps.isEmpty()) {
            binding.howToCategoryLabel.setText(R.string.how_to_tutorial_vault_badge)
            binding.howToStepsHeader.isVisible = false
            binding.howToStepsContainer.isVisible = false
        } else {
            binding.howToCategoryLabel.setText(R.string.how_to_guide_badge)
            binding.howToStepsHeader.isVisible = true
            binding.howToStepsContainer.isVisible = true
            binding.howToStepsContainer.removeAllViews()
            val inflater = LayoutInflater.from(requireContext())
            guide.steps.forEachIndexed { index, stepText ->
                val stepBinding = ItemHowToStepBinding.inflate(inflater, binding.howToStepsContainer, false)
                stepBinding.stepNumber.text = (index + 1).toString()
                stepBinding.stepText.text = stepText
                binding.howToStepsContainer.addView(stepBinding.root)
            }
        }

        setupVideoPlayer(taskTitle, taskNotes)

        binding.btnGotIt.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupVideoPlayer(taskTitle: String, taskNotes: String?) {
        val guide = currentGuide ?: return
        val videoOptions = guide.videoOptions

        // Configure sandboxed WebView
        binding.webViewVideoPlayer.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false

            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    // Allow internal embed loading; block external clicks to prevent leaving the clean player
                    return !url.contains("youtube-nocookie.com/embed")
                }
            }
        }

        binding.btnLinkCustomVideo.isVisible = true
        if (!currentCustomUrl.isNullOrBlank()) {
            binding.btnLinkCustomVideo.setText(R.string.action_change_custom_video)
        } else {
            binding.btnLinkCustomVideo.setText(R.string.action_link_custom_video)
        }
        binding.btnLinkCustomVideo.setOnClickListener {
            showLinkVideoDialog(taskTitle, taskNotes)
        }

        if (videoOptions.isNotEmpty()) {
            binding.howToVideoStatus.isVisible = false
            binding.btnOpenExternalYoutube.isVisible = true

            // For custom tasks with a linked video, launch the distraction-free player immediately
            if (guide.steps.isEmpty()) {
                binding.btnWatchYoutube.isVisible = false
                binding.cardVideoPlayer.isVisible = true
                playVideo(videoOptions.first().videoId)
            } else {
                binding.btnWatchYoutube.isVisible = true
                binding.btnWatchYoutube.setText(R.string.action_watch_video)
                binding.cardVideoPlayer.isVisible = false
            }

            // Populate alternative chips if more than 1 option exists
            binding.chipGroupVideoOptions.removeAllViews()
            if (videoOptions.size > 1) {
                binding.chipGroupVideoOptions.isVisible = true
                videoOptions.forEachIndexed { index, option ->
                    val chip = Chip(requireContext()).apply {
                        text = option.label
                        isCheckable = true
                        isChecked = (index == 0)
                        setOnClickListener {
                            playVideo(option.videoId)
                        }
                    }
                    binding.chipGroupVideoOptions.addView(chip)
                }
            } else {
                binding.chipGroupVideoOptions.isVisible = false
            }

            // Watch Tutorial Click Listener
            binding.btnWatchYoutube.setOnClickListener {
                binding.cardVideoPlayer.isVisible = true
                binding.btnWatchYoutube.isVisible = false
                val initialId = videoOptions.first().videoId
                playVideo(initialId)
                binding.root.post {
                    binding.root.smoothScrollTo(0, binding.cardVideoPlayer.top)
                }
            }

            // Close Player Click Listener
            binding.btnCloseVideo.setOnClickListener {
                stopVideoPlayback()
                binding.cardVideoPlayer.isVisible = false
                binding.btnWatchYoutube.isVisible = true
            }

            // Launch active video in native YouTube app
            binding.btnPlayerOpenApp.setOnClickListener {
                activeVideoId?.let { id ->
                    launchExternalSpecificVideo(id)
                }
            }

            // Secondary escape hatch to launch external YouTube app
            binding.btnOpenExternalYoutube.setOnClickListener {
                launchExternalYouTube(guide.searchKeywords, currentCustomUrl)
            }
        } else {
            // No video linked or available yet
            binding.btnWatchYoutube.isVisible = true
            binding.btnWatchYoutube.setText(R.string.action_search_youtube)
            binding.howToVideoStatus.isVisible = true
            binding.btnOpenExternalYoutube.isVisible = false
            binding.cardVideoPlayer.isVisible = false

            binding.btnWatchYoutube.setOnClickListener {
                launchExternalYouTube(guide.searchKeywords, currentCustomUrl)
            }
        }
    }

    private fun showLinkVideoDialog(taskTitle: String, taskNotes: String?) {
        val input = EditText(requireContext()).apply {
            hint = "https://youtu.be/..."
            setText(currentCustomUrl.orEmpty())
            setSingleLine()
        }
        val container = FrameLayout(requireContext()).apply {
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, 8, padding, 0)
            addView(input)
        }

        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_link_video_title)
            .setMessage(R.string.dialog_link_video_message)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val enteredUrl = input.text.toString().trim()
                if (enteredUrl.isBlank()) {
                    // User cleared the URL
                    currentCustomUrl = null
                    onTutorialUrlLinked?.invoke("")
                    stopVideoPlayback()
                    binding.cardVideoPlayer.isVisible = false
                    val newGuide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, null)
                    currentGuide = newGuide
                    binding.howToSummary.text = newGuide.summary
                    setupVideoPlayer(taskTitle, taskNotes)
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
                        setupVideoPlayer(taskTitle, taskNotes)
                        binding.cardVideoPlayer.isVisible = true
                        binding.btnWatchYoutube.isVisible = false
                        playVideo(parsedId)
                        Toast.makeText(requireContext(), R.string.toast_video_linked, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.action_cancel, null)

        if (!currentCustomUrl.isNullOrBlank()) {
            builder.setNeutralButton(R.string.action_remove_link) { _, _ ->
                currentCustomUrl = null
                onTutorialUrlLinked?.invoke("")
                stopVideoPlayback()
                binding.cardVideoPlayer.isVisible = false
                val newGuide = HowToKnowledgeBase.resolveGuide(taskTitle, taskNotes, null)
                currentGuide = newGuide
                binding.howToSummary.text = newGuide.summary
                setupVideoPlayer(taskTitle, taskNotes)
                Toast.makeText(requireContext(), R.string.toast_video_removed, Toast.LENGTH_SHORT).show()
            }
        }

        builder.show()
    }

    private fun playVideo(videoId: String) {
        if (activeVideoId == videoId && binding.cardVideoPlayer.isVisible) return
        activeVideoId = videoId

        val embedHtml = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <style>
                    * { box-sizing: border-box; }
                    body, html {
                        margin: 0;
                        padding: 0;
                        width: 100%;
                        height: 100%;
                        background-color: #000000;
                        overflow: hidden;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                    }
                    iframe {
                        width: 100%;
                        height: 100%;
                        border: 0;
                    }
                </style>
            </head>
            <body>
                <iframe 
                    src="https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&modestbranding=1&controls=1&playsinline=1&iv_load_policy=3"
                    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                    allowfullscreen>
                </iframe>
            </body>
            </html>
        """.trimIndent()

        binding.webViewVideoPlayer.loadDataWithBaseURL(
            "https://www.youtube-nocookie.com",
            embedHtml,
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun stopVideoPlayback() {
        activeVideoId = null
        if (_binding != null) {
            binding.webViewVideoPlayer.onPause()
            binding.webViewVideoPlayer.loadUrl("about:blank")
        }
    }

    private fun launchExternalYouTube(keywords: String, customUrl: String?) {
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

    private fun launchExternalSpecificVideo(videoId: String) {
        val appUri = Uri.parse("vnd.youtube:$videoId")
        val webUri = Uri.parse("https://www.youtube.com/watch?v=$videoId")
        val appIntent = Intent(Intent.ACTION_VIEW, appUri).apply {
            setPackage("com.google.android.youtube")
        }
        val webIntent = Intent(Intent.ACTION_VIEW, webUri)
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

    override fun onPause() {
        super.onPause()
        stopVideoPlayback()
    }

    override fun onDestroyView() {
        stopVideoPlayback()
        _binding?.webViewVideoPlayer?.apply {
            stopLoading()
            destroy()
        }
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
