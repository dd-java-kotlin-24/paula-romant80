package edu.cnm.deepdive.paula.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit test suite verifying Paula's life-skills knowledge base guidance and video resolution.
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
        assertTrue(guide.videoOptions.isNotEmpty())
        assertEquals("U8ZCaB7XyJQ", guide.videoOptions.first().videoId)
    }

    @Test
    fun resolveGuide_takeBusToSchool_returnsPublicTransitStepsAndVideo() {
        val guide = HowToKnowledgeBase.resolveGuide("Take the bus to school")
        assertEquals("Taking Public Transit & School Bus", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("bus", ignoreCase = true) })
        assertTrue(guide.steps.any { it.contains("pass", ignoreCase = true) })
        assertFalse(guide.videoOptions.isEmpty())
        assertEquals("JpMvH2UerNg", guide.videoOptions.first().videoId)
    }

    @Test
    fun resolveGuide_walkTheDog_returnsDedicatedDogWalkingStepsAndVideo() {
        val guide = HowToKnowledgeBase.resolveGuide("Walking the dog")
        assertEquals("Walking the Dog", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("leash", ignoreCase = true) })
        assertTrue(guide.steps.any { it.contains("waste bags", ignoreCase = true) })
        assertFalse(guide.videoOptions.isEmpty())
        assertEquals("pgw7vhXWik0", guide.videoOptions.first().videoId)
    }

    @Test
    fun resolveGuide_walkTheDogTypo_returnsDedicatedDogWalking() {
        val guide = HowToKnowledgeBase.resolveGuide("Waling the Dog")
        assertEquals("Walking the Dog", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("leash", ignoreCase = true) })
    }

    @Test
    fun resolveGuide_petCareFeeding_returnsFeedingSteps() {
        val guide = HowToKnowledgeBase.resolveGuide("Feed the cat and scoop litter")
        assertEquals("Pet Care & Feeding", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("litter", ignoreCase = true) })
    }

    @Test
    fun resolveGuide_foldLaundry_returnsFoldingSteps() {
        val guide = HowToKnowledgeBase.resolveGuide("Fold clean laundry")
        assertEquals("Folding Laundry Neatly", guide.choreTitle)
        assertTrue(guide.steps.any { it.contains("fold", ignoreCase = true) })
        assertTrue(guide.videoOptions.isNotEmpty())
    }

    @Test
    fun resolveGuide_customTask_returnsTutorialVaultModeWithZeroFakeSteps() {
        val guide = HowToKnowledgeBase.resolveGuide("Fix bicycle pedal")
        assertEquals("Fix bicycle pedal", guide.choreTitle)
        assertTrue(guide.steps.isEmpty(), "Custom tasks must have 0 fake steps in Option 2 Pure Tutorial Vault")
        assertTrue(guide.searchKeywords.contains("Fix bicycle pedal", ignoreCase = true))
    }

    @Test
    fun extractVideoId_parsesStandardAndShortUrls() {
        assertEquals("U8ZCaB7XyJQ", HowToKnowledgeBase.extractVideoId("https://www.youtube.com/watch?v=U8ZCaB7XyJQ"))
        assertEquals("U8ZCaB7XyJQ", HowToKnowledgeBase.extractVideoId("https://youtu.be/U8ZCaB7XyJQ"))
        assertEquals("U8ZCaB7XyJQ", HowToKnowledgeBase.extractVideoId("https://www.youtube.com/embed/U8ZCaB7XyJQ"))
        assertEquals("U8ZCaB7XyJQ", HowToKnowledgeBase.extractVideoId("U8ZCaB7XyJQ"))
        assertNull(HowToKnowledgeBase.extractVideoId(null))
        assertNull(HowToKnowledgeBase.extractVideoId("invalid-url-string"))
    }

    @Test
    fun resolveGuide_withCustomUrl_prependsCustomOption() {
        val customLink = "https://youtu.be/dQw4w9WgXcQ"
        val guide = HowToKnowledgeBase.resolveGuide("Custom chore", customUrl = customLink)
        assertFalse(guide.videoOptions.isEmpty())
        assertEquals("dQw4w9WgXcQ", guide.videoOptions.first().videoId)
        assertEquals("Your Linked Video", guide.videoOptions.first().label)
    }
}
