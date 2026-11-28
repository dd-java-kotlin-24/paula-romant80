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
import android.widget.Toast
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.BottomSheetHowToBinding
import edu.cnm.deepdive.paula.databinding.ItemHowToStepBinding
import edu.cnm.deepdive.paula.service.HowToKnowledgeBase

/**
 * Bottom sheet dialog presenting Paula's structured step-by-step life skill guides
 * and a distraction-free in-app video player with zero search bar and zero algorithmic rabbit holes.
 */
class HowToBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: BottomSheetHowToBinding? = null
    private val binding get() = _binding!!

    private var activeVideoId: String? = null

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

        setupVideoPlayer(guide, customUrl)

        binding.btnGotIt.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupVideoPlayer(guide: HowToKnowledgeBase.HowToGuide, customUrl: String?) {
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

        if (videoOptions.isEmpty()) {
            binding.btnWatchYoutube.isVisible = false
            binding.cardVideoPlayer.isVisible = false
            binding.btnOpenExternalYoutube.isVisible = true
        } else {
            binding.btnWatchYoutube.isVisible = true
            binding.cardVideoPlayer.isVisible = false

            // Populate alternative chips if more than 1 option exists
            binding.chipGroupVideoOptions.removeAllViews()
            if (videoOptions.size > 1) {
                binding.chipGroupVideoOptions.isVisible = true
                val chipInflater = LayoutInflater.from(requireContext())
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
        }

        // Secondary escape hatch to launch external YouTube app
        binding.btnOpenExternalYoutube.setOnClickListener {
            launchExternalYouTube(guide.searchKeywords, customUrl)
        }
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
