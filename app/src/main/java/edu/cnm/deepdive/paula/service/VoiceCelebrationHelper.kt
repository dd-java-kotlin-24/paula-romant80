package edu.cnm.deepdive.paula.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.preference.PreferenceManager
import edu.cnm.deepdive.paula.R

/**
 * Helper delivering spoken audio celebrations from Paula when tasks and habit routines
 * are completed, respecting quiet hours and user settings.
 */
object VoiceCelebrationHelper {

    private val speechAttributes = AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .build()

    private var activePlayer: MediaPlayer? = null

    fun playTaskCompletion(context: Context) {
        playCelebration(
            context,
            candidates = listOf(
                R.raw.paula_awesome_job,
                R.raw.paula_nice_and_neat,
                R.raw.paula_clear_space,
                R.raw.paula_one_step_at_a_time
            )
        )
    }

    fun playRoutineStreak(context: Context, isNewStreak: Boolean = false) {
        val candidates = if (isNewStreak) {
            listOf(
                R.raw.paula_on_a_roll,
                R.raw.paula_proud_of_you,
                R.raw.paula_awesome_job
            )
        } else {
            listOf(
                R.raw.paula_awesome_job,
                R.raw.paula_on_a_roll,
                R.raw.paula_proud_of_you
            )
        }
        playCelebration(context, candidates)
    }

    fun playSingle(context: Context, audioResId: Int) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val voiceEnabled = prefs.getBoolean("voice_enabled", true)
        if (!voiceEnabled || QuietHoursHelper.isQuietHoursActive(context)) {
            return
        }

        stop()
        try {
            activePlayer = MediaPlayer.create(context.applicationContext, audioResId, speechAttributes, 0)?.apply {
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                start()
            }
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        try {
            activePlayer?.stop()
            activePlayer?.release()
        } catch (_: Exception) {
            // Ignore release errors
        }
        activePlayer = null
    }

    private fun playCelebration(context: Context, candidates: List<Int>) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val voiceEnabled = prefs.getBoolean("voice_enabled", true)
        if (!voiceEnabled || QuietHoursHelper.isQuietHoursActive(context)) {
            return
        }

        stop()
        val resId = candidates.random()
        try {
            activePlayer = MediaPlayer.create(context.applicationContext, resId, speechAttributes, 0)?.apply {
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                start()
            }
        } catch (_: Exception) {
            stop()
        }
    }
}
