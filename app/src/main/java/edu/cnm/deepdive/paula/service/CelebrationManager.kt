package edu.cnm.deepdive.paula.service

import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import edu.cnm.deepdive.paula.R
import edu.cnm.deepdive.paula.controller.CelebrationDialogFragment
import edu.cnm.deepdive.paula.model.entity.Routine
import edu.cnm.deepdive.paula.model.entity.Task

/**
 * Intelligent celebration orchestrator that analyzes task and routine context,
 * matches appropriate Paula voice affirmations, and renders video celebration dialogs
 * or background audio celebrations based on user preferences.
 */
object CelebrationManager {

    data class CelebrationSpec(
        val trigger: String,
        val audioResId: Int,
        val videoResId: Int,
        val stillResId: Int,
        val transcript: String
    )

    val SPEC_PROUD_OF_YOU = CelebrationSpec(
        trigger = "PROUD_OF_YOU",
        audioResId = R.raw.paula_proud_of_you,
        videoResId = R.raw.paula_video_proud_of_you,
        stillResId = R.drawable.paula_still_proud_of_you,
        transcript = "Look at that. Everything is done. So proud of you."
    )

    val SPEC_AWESOME_JOB = CelebrationSpec(
        trigger = "AWESOME_JOB",
        audioResId = R.raw.paula_awesome_job,
        videoResId = R.raw.paula_video_awesome_job,
        stillResId = R.drawable.paula_still_awesome_job,
        transcript = "Awesome job checking that off."
    )

    val SPEC_ONE_STEP = CelebrationSpec(
        trigger = "ONE_STEP",
        audioResId = R.raw.paula_one_step_at_a_time,
        videoResId = R.raw.paula_video_one_step_at_a_time,
        stillResId = R.drawable.paula_still_one_step_at_a_time,
        transcript = "One step at a time. You're doing great."
    )

    val SPEC_CLEAR_SPACE = CelebrationSpec(
        trigger = "CLEAR_SPACE",
        audioResId = R.raw.paula_clear_space,
        videoResId = R.raw.paula_video_clear_space,
        stillResId = R.drawable.paula_still_clear_space,
        transcript = "A clear space gives you a clear mind."
    )

    val SPEC_NICE_AND_NEAT = CelebrationSpec(
        trigger = "NICE_AND_NEAT",
        audioResId = R.raw.paula_nice_and_neat,
        videoResId = R.raw.paula_video_nice_and_neat,
        stillResId = R.drawable.paula_still_nice_and_neat,
        transcript = "Let's keep our living space nice and neat."
    )

    val SPEC_STREAK_ROLL = CelebrationSpec(
        trigger = "STREAK_ROLL",
        audioResId = R.raw.paula_on_a_roll,
        videoResId = R.raw.paula_video_streak_on_a_roll,
        stillResId = R.drawable.paula_still_streak_on_a_roll,
        transcript = "You're on a roll. Keep that streak going."
    )

    private val CLEANING_KEYWORDS = setOf(
        "clean", "cleaning", "yard", "lawn", "garden", "garage", "rake", "raking",
        "mow", "mowing", "weed", "weeding", "patio", "porch", "deck", "tidy", "tidying",
        "dish", "dishes", "laundry", "wash", "washing", "fold", "folding", "trash",
        "garbage", "space", "room", "sweep", "sweeping", "mop", "mopping", "vacuum",
        "vacuuming", "organize", "organizing", "declutter", "decluttering", "closet",
        "sink", "counter", "counters", "bed", "neat"
    )

    private fun isCleaningContext(text: String): Boolean {
        val words = text.lowercase().split(Regex("[\\s,._\\-/]+"))
        return words.any { it in CLEANING_KEYWORDS }
    }

    fun resolveTaskCelebration(
        task: Task,
        allTasks: List<Task> = emptyList()
    ): CelebrationSpec {
        val fullText = "${task.title} ${task.notes.orEmpty()}"
        val isCleaning = isCleaningContext(fullText)

        // 1. Cleaning / Organizing / Home / Yard tasks get context-specific praise
        if (isCleaning) {
            val candidates = mutableListOf(SPEC_CLEAR_SPACE, SPEC_NICE_AND_NEAT, SPEC_AWESOME_JOB)
            val pendingCount = allTasks.count { it.id != task.id && !it.isCompleted }
            if (allTasks.size > 1 && pendingCount == 0) {
                candidates.add(SPEC_PROUD_OF_YOU)
            }
            return candidates.random()
        }

        // 2. True Milestone: User had multiple tasks and knocked out the final one
        val pendingCount = allTasks.count { it.id != task.id && !it.isCompleted }
        if (allTasks.size > 1 && pendingCount == 0) {
            val candidates = listOf(SPEC_PROUD_OF_YOU, SPEC_AWESOME_JOB)
            return candidates.random()
        }

        // 3. General tasks (Walk the dog, study, homework, medication, etc.)
        val candidates = listOf(SPEC_AWESOME_JOB, SPEC_ONE_STEP)
        return candidates.random()
    }

    fun resolveRoutineCelebration(
        routine: Routine,
        allRoutines: List<Routine> = emptyList()
    ): CelebrationSpec {
        val fullText = "${routine.name} ${routine.description.orEmpty()}"
        val isCleaning = isCleaningContext(fullText)

        // 1. Cleaning / Organizing / Yard / Home habits
        if (isCleaning) {
            val candidates = mutableListOf(SPEC_NICE_AND_NEAT, SPEC_CLEAR_SPACE, SPEC_AWESOME_JOB)
            val today = java.time.LocalDate.now()
            val pendingCount = allRoutines.count { it.id != routine.id && it.lastCompletedDate != today }
            if (allRoutines.size > 1 && pendingCount == 0) {
                candidates.add(SPEC_PROUD_OF_YOU)
            }
            return candidates.random()
        }

        // 2. True Milestone: User has multiple habits and all are completed today
        val today = java.time.LocalDate.now()
        val pendingCount = allRoutines.count { it.id != routine.id && it.lastCompletedDate != today }
        if (allRoutines.size > 1 && pendingCount == 0) {
            val candidates = listOf(SPEC_PROUD_OF_YOU, SPEC_STREAK_ROLL, SPEC_AWESOME_JOB)
            return candidates.random()
        }

        // 3. General habits / habit streaks
        val candidates = listOf(SPEC_STREAK_ROLL, SPEC_AWESOME_JOB, SPEC_ONE_STEP)
        return candidates.random()
    }

    fun celebrateTaskCompletion(
        fragment: Fragment,
        task: Task,
        allTasks: List<Task> = emptyList()
    ) {
        val context = fragment.context ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val voiceEnabled = prefs.getBoolean("voice_enabled", true)
        if (!voiceEnabled || QuietHoursHelper.isQuietHoursActive(context)) {
            return
        }

        val celebration = resolveTaskCelebration(task, allTasks)
        val videoEnabled = prefs.getBoolean("video_celebration_enabled", true)

        if (videoEnabled && fragment.isAdded && !fragment.parentFragmentManager.isStateSaved) {
            VoiceCelebrationHelper.stop()
            val existing = fragment.parentFragmentManager.findFragmentByTag("CelebrationDialog")
            if (existing is androidx.fragment.app.DialogFragment) {
                existing.dismissAllowingStateLoss()
            }
            val dialog = CelebrationDialogFragment.newInstance(
                itemName = task.title,
                isRoutine = false,
                videoResId = celebration.videoResId,
                stillResId = celebration.stillResId,
                transcript = celebration.transcript,
                audioResId = celebration.audioResId
            )
            dialog.show(fragment.parentFragmentManager, "CelebrationDialog")
        } else {
            VoiceCelebrationHelper.playSingle(context, celebration.audioResId)
        }
    }

    fun celebrateRoutineStreak(
        fragment: Fragment,
        routine: Routine,
        allRoutines: List<Routine> = emptyList()
    ) {
        val context = fragment.context ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val voiceEnabled = prefs.getBoolean("voice_enabled", true)
        if (!voiceEnabled || QuietHoursHelper.isQuietHoursActive(context)) {
            return
        }

        val celebration = resolveRoutineCelebration(routine, allRoutines)
        val videoEnabled = prefs.getBoolean("video_celebration_enabled", true)

        if (videoEnabled && fragment.isAdded && !fragment.parentFragmentManager.isStateSaved) {
            VoiceCelebrationHelper.stop()
            val existing = fragment.parentFragmentManager.findFragmentByTag("CelebrationDialog")
            if (existing is androidx.fragment.app.DialogFragment) {
                existing.dismissAllowingStateLoss()
            }
            val dialog = CelebrationDialogFragment.newInstance(
                itemName = routine.name,
                isRoutine = true,
                videoResId = celebration.videoResId,
                stillResId = celebration.stillResId,
                transcript = celebration.transcript,
                audioResId = celebration.audioResId
            )
            dialog.show(fragment.parentFragmentManager, "CelebrationDialog")
        } else {
            VoiceCelebrationHelper.playSingle(context, celebration.audioResId)
        }
    }
}
