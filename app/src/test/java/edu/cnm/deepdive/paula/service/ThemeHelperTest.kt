package edu.cnm.deepdive.paula.service

import edu.cnm.deepdive.paula.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ThemeHelperTest {

    @Test
    fun `midnight_black returns default theme`() {
        assertEquals(R.style.AppTheme, ThemeHelper.getThemeResId("midnight_black"))
    }

    @Test
    fun `crisp_white returns crisp white theme`() {
        assertEquals(R.style.AppTheme_CrispWhite, ThemeHelper.getThemeResId("crisp_white"))
    }

    @Test
    fun `twilight_plum returns twilight plum theme`() {
        assertEquals(R.style.AppTheme_TwilightPlum, ThemeHelper.getThemeResId("twilight_plum"))
    }

    @Test
    fun `rose_quartz returns rose quartz theme`() {
        assertEquals(R.style.AppTheme_RoseQuartz, ThemeHelper.getThemeResId("rose_quartz"))
    }

    @Test
    fun `velvet_noir returns velvet noir theme`() {
        assertEquals(R.style.AppTheme_VelvetNoir, ThemeHelper.getThemeResId("velvet_noir"))
    }

    @Test
    fun `null returns default theme`() {
        assertEquals(R.style.AppTheme, ThemeHelper.getThemeResId(null))
    }

    @Test
    fun `unknown key returns default theme`() {
        assertEquals(R.style.AppTheme, ThemeHelper.getThemeResId("unknown_key"))
    }
}