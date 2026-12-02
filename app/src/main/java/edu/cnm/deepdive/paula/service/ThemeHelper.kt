package edu.cnm.deepdive.paula.service

import android.app.Activity
import androidx.preference.PreferenceManager
import edu.cnm.deepdive.paula.R

object ThemeHelper {

    const val KEY_APP_THEME = "app_theme"
    const val DEFAULT_THEME = "midnight_black"

    fun getThemeResId(themeKey: String?): Int = when (themeKey) {
        "midnight_black" -> R.style.AppTheme
        "crisp_white" -> R.style.AppTheme_CrispWhite
        "twilight_plum" -> R.style.AppTheme_TwilightPlum
        "rose_quartz" -> R.style.AppTheme_RoseQuartz
        "velvet_noir" -> R.style.AppTheme_VelvetNoir
        else -> R.style.AppTheme
    }

    fun applyTheme(activity: Activity) {
        try {
            val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
            val themeKey = prefs.getString(KEY_APP_THEME, DEFAULT_THEME)
            activity.setTheme(getThemeResId(themeKey))
        } catch (e: Exception) {
            activity.setTheme(R.style.AppTheme)
        }
    }
}