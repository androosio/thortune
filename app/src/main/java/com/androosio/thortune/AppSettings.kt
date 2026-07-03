package com.androosio.thortune

import android.content.Context
import android.content.SharedPreferences

object AppSettings {
    const val PREFS_NAME = "ThorTunePrefs"
    const val JDSP_ENABLED_KEY = "jdspEnabled"
    const val SATURATION_KEY = "saturation"
    const val WHITE_POINT_KEY = "whitePoint"
    const val SECONDARY_PANEL_KEY = "secondaryPanelEnabled"
    const val COLOR_MODE_KEY = "colorMode"

    /** The colour mode currently *live* on the display — differs from the selection while a */
    /** reboot is pending (sRGB is applied only at boot). Maintained by AppState and BootReceiver. */
    const val COLOR_MODE_ACTIVE_KEY = "colorModeActive"

    /** Neutral display saturation — leaves the panel as the manufacturer calibrated it. */
    const val DEFAULT_SATURATION = 1.0f

    /** Neutral white point (warm↔cool position) — no white-balance correction. */
    const val DEFAULT_WHITE_POINT = 0.0f

    /** Manufacturer default colour mode (AUTOMATIC) — stored as the enum name. */
    const val DEFAULT_COLOR_MODE = "AUTOMATIC"

    fun getSharedPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getJdspEnabled(sharedPrefs: SharedPreferences): Boolean {
        return sharedPrefs.getBoolean(JDSP_ENABLED_KEY, false)
    }

    fun setJdspEnabled(sharedPrefs: SharedPreferences, value: Boolean) {
        sharedPrefs.edit().putBoolean(JDSP_ENABLED_KEY, value).apply()
    }

    fun getSaturation(sharedPrefs: SharedPreferences): Float {
        return sharedPrefs.getFloat(SATURATION_KEY, DEFAULT_SATURATION)
    }

    fun setSaturation(sharedPrefs: SharedPreferences, value: Float) {
        sharedPrefs.edit().putFloat(SATURATION_KEY, value).apply()
    }

    /** White-point warm↔cool position in [-1, 1] (0 = neutral); see [WhitePointUtils]. */
    fun getWhitePoint(sharedPrefs: SharedPreferences): Float {
        return sharedPrefs.getFloat(WHITE_POINT_KEY, DEFAULT_WHITE_POINT)
    }

    fun setWhitePoint(sharedPrefs: SharedPreferences, value: Float) {
        sharedPrefs.edit().putFloat(WHITE_POINT_KEY, value).apply()
    }

    /** Selected display colour mode, stored as the [ColorModeUtils.ColorMode] enum name. */
    fun getColorMode(sharedPrefs: SharedPreferences): String {
        return sharedPrefs.getString(COLOR_MODE_KEY, DEFAULT_COLOR_MODE) ?: DEFAULT_COLOR_MODE
    }

    fun setColorMode(sharedPrefs: SharedPreferences, value: String) {
        sharedPrefs.edit().putString(COLOR_MODE_KEY, value).apply()
    }

    /** The colour mode currently live on the display (see [COLOR_MODE_ACTIVE_KEY]). */
    fun getColorModeActive(sharedPrefs: SharedPreferences): String {
        return sharedPrefs.getString(COLOR_MODE_ACTIVE_KEY, DEFAULT_COLOR_MODE) ?: DEFAULT_COLOR_MODE
    }

    fun setColorModeActive(sharedPrefs: SharedPreferences, value: String) {
        sharedPrefs.edit().putString(COLOR_MODE_ACTIVE_KEY, value).apply()
    }

    /** Whether the live quick-controls panel is shown on the Thor's lower screen. On by default. */
    fun getSecondaryPanelEnabled(sharedPrefs: SharedPreferences): Boolean {
        return sharedPrefs.getBoolean(SECONDARY_PANEL_KEY, true)
    }

    fun setSecondaryPanelEnabled(sharedPrefs: SharedPreferences, value: Boolean) {
        sharedPrefs.edit().putBoolean(SECONDARY_PANEL_KEY, value).apply()
    }
}
