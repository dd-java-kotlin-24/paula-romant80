package edu.cnm.deepdive.paula.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit test suite verifying Paula's life-skills knowledge base guidance.
 */
class HowToKnowledgeBaseTest {

    @Test
    fun resolveGuide_setTheTable_returnsTableSettingSteps() {
        val guide = HowToKnowledgeBase.resolveGuide("Set the table for dinner")
        assertEquals("Setting the Table", guide.choreTitle)
        assertTrue(guide.steps.size >= 4)
        assertTrue(guide.steps.any { it.contains("fork", ignoreCase = true) })
        assertTrue(guide.steps.any { it.contains("knife", ignoreCase = true) })
        assertTrue(guide.searchKeywords.contains("set a table", ignoreCase = true))
    }

    @Test
    fun resolveGuide_foldLaundry_returnsFoldingSteps() {
        val guide = HowToKnowledgeBase.resolveGuide("Fold clean laundry")
        assertEquals("Folding Laundry Neatly", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("fold", ignoreCase = true) })
    }

    @Test
    fun resolveGuide_customTask_returnsFallbackGuidance() {
        val guide = HowToKnowledgeBase.resolveGuide("Fix bicycle pedal")
        assertEquals("Fix bicycle pedal", guide.choreTitle)
        assertFalse(guide.steps.isEmpty())
        assertTrue(guide.searchKeywords.contains("Fix bicycle pedal", ignoreCase = true))
    }
}
