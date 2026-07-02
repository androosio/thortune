package com.androosio.thortune.utils

import com.androosio.thortune.utils.ColorModeUtils.ColorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host-side unit tests for the pure colour-mode helpers — the reboot-boundary rule that decides
 * whether a selection applies live or needs a restart, and the tolerant name lookup used to read
 * the persisted selection.
 */
class ColorModeUtilsTest {

    @Test
    fun crossesBoundary_onlyWhenExactlyOneSideIsSrgb() {
        // Entering or leaving sRGB needs a reboot (SurfaceFlinger only crosses it at boot).
        assertTrue(ColorModeUtils.crossesRebootBoundary(ColorMode.NATURAL, ColorMode.SRGB))
        assertTrue(ColorModeUtils.crossesRebootBoundary(ColorMode.SRGB, ColorMode.AUTOMATIC))
    }

    @Test
    fun crossesBoundary_isFalseAmongManagedModes() {
        // Switches among the runtime-managed modes apply live.
        val managed = listOf(ColorMode.NATURAL, ColorMode.BOOSTED, ColorMode.VIVID, ColorMode.AUTOMATIC)
        for (a in managed) {
            for (b in managed) {
                assertFalse("$a->$b should not need a reboot", ColorModeUtils.crossesRebootBoundary(a, b))
            }
        }
    }

    @Test
    fun crossesBoundary_isFalseWhenBothSrgb() {
        assertFalse(ColorModeUtils.crossesRebootBoundary(ColorMode.SRGB, ColorMode.SRGB))
    }

    @Test
    fun fromName_roundTripsEveryMode() {
        ColorMode.entries.forEach { mode ->
            assertEquals(mode, ColorMode.fromName(mode.name))
        }
    }

    @Test
    fun fromName_fallsBackToAutomaticForUnknownOrNull() {
        assertEquals(ColorMode.AUTOMATIC, ColorMode.fromName(null))
        assertEquals(ColorMode.AUTOMATIC, ColorMode.fromName("nonsense"))
    }

    @Test
    fun onlySrgbLacksARuntimeSettingValue() {
        // The runtime modes are driven by display_color_mode; sRGB is prop-driven (null setting).
        ColorMode.entries.forEach { mode ->
            if (mode == ColorMode.SRGB) {
                assertEquals(null, mode.settingValue)
            } else {
                assertTrue("$mode should have a runtime setting value", mode.settingValue != null)
            }
        }
    }
}
