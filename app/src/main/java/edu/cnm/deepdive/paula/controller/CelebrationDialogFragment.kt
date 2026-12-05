package edu.cnm.deepdive.paula.controller

import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.databinding.DialogCelebrationBinding
import edu.cnm.deepdive.paula.service.VoiceCelebrationHelper

/**
 * Celebratory dialog that plays Paula's video celebration clip and displays
 * her spoken affirmation when completing a task or habit routine.
 */
class CelebrationDialogFragment : DialogFragment() {

    private var _binding: DialogCelebrationBinding? = null
    private val binding get() = _binding!!

    private var voicePlayed = false
    private val fallbackHandler = Handler(Looper.getMainLooper())
    private var voiceFallbackRunnable: Runnable? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogCelebrationBinding.inflate(inflater, container, false)
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            val width = (resources.displayMetrics.widthPixels * 0.92).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        voicePlayed = savedInstanceState?.getBoolean(STATE_VOICE_PLAYED, false) ?: false

        val itemName = arguments?.getString(ARG_ITEM_NAME).orEmpty()
        val isRoutine = arguments?.getBoolean(ARG_IS_ROUTINE, false) ?: false
        val videoResId = arguments?.getInt(ARG_VIDEO_RES_ID, R.raw.paula_video_awesome_job)
            ?: R.raw.paula_video_awesome_job
        val audioResId = arguments?.getInt(ARG_AUDIO_RES_ID, 0) ?: 0
        val stillResId = arguments?.getInt(ARG_STILL_RES_ID, R.drawable.paula_still_awesome_job)
            ?: R.drawable.paula_still_awesome_job
        val transcript = arguments?.getString(ARG_TRANSCRIPT).orEmpty()

        binding.celebrationItemName.text = itemName
        if (isRoutine) {
            binding.celebrationHeader.setText(R.string.celebration_routine_title)
            binding.celebrationIcon.setImageResource(R.drawable.ic_local_fire)
        } else {
            binding.celebrationHeader.setText(R.string.celebration_task_title)
            binding.celebrationIcon.setImageResource(R.drawable.ic_task_alt)
        }

        binding.celebrationTranscript.text = "\"$transcript\""
        binding.celebrationPoster.setImageResource(stillResId)

        val uri = Uri.parse("android.resource://${requireContext().packageName}/$videoResId")
        binding.celebrationVideo.setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
        binding.celebrationVideo.setVideoURI(uri)
        binding.celebrationVideo.setOnPreparedListener { mp ->
            try {
                mp.setVolume(0f, 0f)
            } catch (_: Exception) {}
            triggerVoiceOnce(audioResId)
        }
        binding.celebrationVideo.setOnCompletionListener {
            dismissAllowingStateLoss()
        }
        binding.celebrationVideo.setOnErrorListener { _, _, _ ->
            binding.celebrationVideo.isVisible = false
            binding.celebrationPoster.isVisible = true
            triggerVoiceOnce(audioResId)
            true
        }
        if (audioResId != 0 && !voicePlayed) {
            val fallback = Runnable {
                if (isAdded && _binding != null) {
                    triggerVoiceOnce(audioResId)
                }
            }
            voiceFallbackRunnable = fallback
            fallbackHandler.postDelayed(fallback, VOICE_PREPARE_TIMEOUT_MS)
        }
        binding.celebrationVideo.start()

        binding.btnAwesome.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.btnCloseCelebration.setOnClickListener {
            dismissAllowingStateLoss()
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            if (_binding != null && binding.celebrationVideo.isPlaying) {
                binding.celebrationVideo.pause()
            }
        } catch (_: Exception) {}
    }

    override fun onStop() {
        super.onStop()
        try {
            if (_binding != null && binding.celebrationVideo.isPlaying) {
                binding.celebrationVideo.stopPlayback()
            }
        } catch (_: Exception) {}
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_VOICE_PLAYED, voicePlayed)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (activity?.isChangingConfigurations != true) {
            VoiceCelebrationHelper.stop()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        voiceFallbackRunnable?.let { fallbackHandler.removeCallbacks(it) }
        voiceFallbackRunnable = null
        try {
            if (_binding != null && binding.celebrationVideo.isPlaying) {
                binding.celebrationVideo.stopPlayback()
            }
        } catch (_: Exception) {}
        _binding = null
    }

    private fun triggerVoiceOnce(audioResId: Int) {
        voiceFallbackRunnable?.let { fallbackHandler.removeCallbacks(it) }
        voiceFallbackRunnable = null
        if (voicePlayed || audioResId == 0 || !isAdded) return
        voicePlayed = true
        VoiceCelebrationHelper.playSingle(requireContext(), audioResId)
    }

    companion object {
        private const val ARG_ITEM_NAME = "item_name"
        private const val ARG_IS_ROUTINE = "is_routine"
        private const val ARG_VIDEO_RES_ID = "video_res_id"
        private const val ARG_AUDIO_RES_ID = "audio_res_id"
        private const val ARG_STILL_RES_ID = "still_res_id"
        private const val ARG_TRANSCRIPT = "transcript"
        private const val STATE_VOICE_PLAYED = "state_voice_played"
        private const val VOICE_PREPARE_TIMEOUT_MS = 600L

        fun newInstance(
            itemName: String,
            isRoutine: Boolean,
            videoResId: Int,
            stillResId: Int,
            transcript: String,
            audioResId: Int = 0
        ): CelebrationDialogFragment {
            return CelebrationDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_ITEM_NAME, itemName)
                    putBoolean(ARG_IS_ROUTINE, isRoutine)
                    putInt(ARG_VIDEO_RES_ID, videoResId)
                    putInt(ARG_AUDIO_RES_ID, audioResId)
                    putInt(ARG_STILL_RES_ID, stillResId)
                    putString(ARG_TRANSCRIPT, transcript)
                }
            }
        }
    }
}
