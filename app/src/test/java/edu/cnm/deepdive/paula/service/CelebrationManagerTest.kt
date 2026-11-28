package edu.cnm.deepdive.paula.service

import edu.cnm.deepdive.paula.model.entity.Routine
import edu.cnm.deepdive.paula.model.entity.Task
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Unit test suite verifying context-aware Paula celebration matching logic.
 */
class CelebrationManagerTest {

    @Test
    fun resolveTaskCelebration_cleaningTask_selectsCleaningAffirmation() {
        val task = Task(id = 1L, userId = 1L, title = "Clean the front yard")
        val allowedTriggers = setOf("CLEAR_SPACE", "NICE_AND_NEAT", "AWESOME_JOB")

        for (i in 0 until 50) {
            val spec = CelebrationManager.resolveTaskCelebration(task)
            assertTrue(
                spec.trigger in allowedTriggers,
                "Cleaning task should select cleaning-focused affirmation, got: ${spec.trigger}"
            )
            assertFalse(
                spec.trigger == "ONE_STEP",
                "Cleaning task must not select ONE_STEP"
            )
        }
    }

    @Test
    fun resolveTaskCelebration_generalTask_selectsGeneralAffirmation() {
        val task = Task(id = 1L, userId = 1L, title = "Walk the dog")
        val allowedTriggers = setOf("AWESOME_JOB", "ONE_STEP")

        for (i in 0 until 50) {
            val spec = CelebrationManager.resolveTaskCelebration(task)
            assertTrue(
                spec.trigger in allowedTriggers,
                "General task should select AWESOME_JOB or ONE_STEP, got: ${spec.trigger}"
            )
            assertFalse(
                spec.trigger == "CLEAR_SPACE" || spec.trigger == "NICE_AND_NEAT",
                "General task must not receive room/cleaning affirmations"
            )
        }
    }

    @Test
    fun resolveTaskCelebration_singleTaskCompletion_neverHijackedByProudOfYou() {
        val singleTask = Task(id = 1L, userId = 1L, title = "Study for exam", isCompleted = false)
        val allTasks = listOf(singleTask)

        for (i in 0 until 50) {
            val spec = CelebrationManager.resolveTaskCelebration(singleTask, allTasks)
            assertFalse(
                spec.trigger == "PROUD_OF_YOU",
                "Single task should never trigger all-done PROUD_OF_YOU milestone"
            )
        }
    }

    @Test
    fun resolveTaskCelebration_milestoneAllTasks_allowsProudOfYou() {
        val task1 = Task(id = 1L, userId = 1L, title = "Pay electric bill", isCompleted = true)
        val task2 = Task(id = 2L, userId = 1L, title = "Take out recycling", isCompleted = false)
        val allTasks = listOf(task1, task2)

        val triggers = mutableSetOf<String>()
        for (i in 0 until 100) {
            val spec = CelebrationManager.resolveTaskCelebration(task2, allTasks)
            triggers.add(spec.trigger)
        }

        assertTrue(
            triggers.contains("PROUD_OF_YOU"),
            "Completing the last of multiple tasks must allow PROUD_OF_YOU celebration"
        )
    }

    @Test
    fun resolveRoutineCelebration_cleaningHabit_selectsCleaningAffirmation() {
        val routine = Routine(id = 1L, userId = 1L, name = "Tidy the garage")
        val allowedTriggers = setOf("NICE_AND_NEAT", "CLEAR_SPACE", "AWESOME_JOB")

        for (i in 0 until 50) {
            val spec = CelebrationManager.resolveRoutineCelebration(routine)
            assertTrue(
                spec.trigger in allowedTriggers,
                "Cleaning habit should select neat/clear space affirmations, got: ${spec.trigger}"
            )
        }
    }

    @Test
    fun resolveRoutineCelebration_singleRoutine_neverHijackedByProudOfYou() {
        val routine = Routine(id = 1L, userId = 1L, name = "Morning meditation", lastCompletedDate = null)
        val allRoutines = listOf(routine)

        for (i in 0 until 50) {
            val spec = CelebrationManager.resolveRoutineCelebration(routine, allRoutines)
            assertFalse(
                spec.trigger == "PROUD_OF_YOU",
                "Single habit check-in should never trigger PROUD_OF_YOU milestone"
            )
        }
    }

    @Test
    fun resolveRoutineCelebration_allRoutinesCompletedToday_allowsProudOfYou() {
        val today = LocalDate.now()
        val routine1 = Routine(id = 1L, userId = 1L, name = "Morning meditation", lastCompletedDate = today)
        val routine2 = Routine(id = 2L, userId = 1L, name = "Evening reading", lastCompletedDate = null)
        val allRoutines = listOf(routine1, routine2)

        val triggers = mutableSetOf<String>()
        for (i in 0 until 100) {
            val spec = CelebrationManager.resolveRoutineCelebration(routine2, allRoutines)
            triggers.add(spec.trigger)
        }

        assertTrue(
            triggers.contains("PROUD_OF_YOU"),
            "Completing the final habit of the day must allow PROUD_OF_YOU milestone"
        )
    }
}
