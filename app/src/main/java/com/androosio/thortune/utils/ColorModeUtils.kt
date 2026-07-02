package com.androosio.thortune.utils

import android.content.Context

/**
 * Selects the display colour mode (gamut / rendering intent) of the AYN Thor's main screen,
 * routed over the manufacturer's PServer binder via [RootUtils] — the same privileged channel
 * JamesDSP and saturation use (there is no `su`).
 *
 * Two distinct mechanisms, because the reachable modes split across them:
 *
 *  - The runtime modes ([ColorMode.settingValue] non-null) go through Android's
 *    `ColorDisplayService`, which watches `Settings.System.display_color_mode` and calls
 *    SurfaceFlinger's `setActiveColorMode` live — so they apply instantly and the setting
 *    persists across boots on its own. On the Thor these map to: 0 → P3 colorimetric
 *    (accurate), 1 → P3 enhanced, 2 → NATIVE (full panel gamut, most saturated), 3 → automatic.
 *
 *  - True [ColorMode.SRGB] (SurfaceFlinger `ColorMode::SRGB`, index 7) is *not* in
 *    ColorDisplayService's vocabulary on this firmware; it can only be selected by SurfaceFlinger
 *    itself at boot from [PROP_SF_COLOR_MODE]. So picking sRGB writes the prop, clears the
 *    runtime override (otherwise ColorDisplayService reasserts a P3 mode over it), and needs a
 *    reboot to take effect. Switching *away* from sRGB restores the prop to P3 so no reboot is
 *    needed to leave it.
 *
 * Values verified live on Thor firmware Thor_V1.0.0.377; the panel exposes NATIVE/SRGB/DISPLAY_P3.
 */
object ColorModeUtils {

    /** SurfaceFlinger's own boot-time colour mode. Only [ColorMode.SRGB] (7) needs this. */
    const val PROP_SF_COLOR_MODE = "persist.sys.sf.color_mode"

    /** SurfaceFlinger's default colour mode on the Thor — DISPLAY_P3. Restored when leaving sRGB. */
    const val SF_COLOR_MODE_P3 = 9

    /** SurfaceFlinger's sRGB colour mode index. */
    const val SF_COLOR_MODE_SRGB = 7

    /** The system setting ColorDisplayService watches for the runtime modes. */
    const val SETTING_DISPLAY_COLOR_MODE = "display_color_mode"

    enum class ColorMode(
        val label: String,
        val description: String,
        /** `Settings.System.display_color_mode` value, or null when the mode is sRGB (prop-based). */
        val settingValue: Int?,
    ) {
        NATURAL("Natural", "Accurate colours — the most faithful of the wide-gamut modes.", 0),
        BOOSTED("Boosted", "Slightly punchier than Natural.", 1),
        VIVID("Vivid", "Full panel gamut — the most saturated, least accurate.", 2),
        AUTOMATIC("Automatic", "System default; adapts enhancement to content.", 3),
        SRGB("sRGB", "Strict sRGB gamut — most accurate for standard content. Needs a reboot.", null);

        companion object {
            fun fromName(name: String?): ColorMode =
                entries.firstOrNull { it.name == name } ?: AUTOMATIC
        }
    }

    /** True when the privileged PServer binder is available (colour mode can be changed). */
    fun isSupported(): Boolean = RootUtils.hasPServer()

    /**
     * Whether moving from [active] to [selected] needs a reboot. SurfaceFlinger only honours the
     * sRGB⇄managed(P3) boundary at boot — it can't switch live into sRGB, nor out of a booted sRGB
     * lock — so a restart is required exactly when one side is sRGB and the other isn't. Switches
     * among the managed modes (Natural/Boosted/Vivid/Automatic) apply live.
     */
    fun crossesRebootBoundary(active: ColorMode, selected: ColorMode): Boolean =
        (active == ColorMode.SRGB) != (selected == ColorMode.SRGB)

    /**
     * Apply [mode]. Runtime modes take effect immediately; [ColorMode.SRGB] is staged into the
     * SurfaceFlinger boot prop and only takes effect after a reboot (see [crossesRebootBoundary]).
     */
    fun apply(context: Context, mode: ColorMode) {
        val settingValue = mode.settingValue
        if (settingValue != null) {
            // Runtime mode: hand it to ColorDisplayService, and make sure the SurfaceFlinger boot
            // prop isn't left pinned to sRGB from a previous selection.
            RootUtils.runRootCommand(context, "settings put system $SETTING_DISPLAY_COLOR_MODE $settingValue")
            RootUtils.runRootCommand(context, "setprop $PROP_SF_COLOR_MODE $SF_COLOR_MODE_P3")
        } else {
            // sRGB: SurfaceFlinger picks this up at boot. Clear the runtime override so
            // ColorDisplayService doesn't reassert a P3 mode over it after boot.
            RootUtils.runRootCommand(context, "setprop $PROP_SF_COLOR_MODE $SF_COLOR_MODE_SRGB")
            RootUtils.runRootCommand(context, "settings delete system $SETTING_DISPLAY_COLOR_MODE")
        }
    }

    /** Reboot the device (root) so a pending [ColorMode.SRGB] selection takes effect. */
    fun reboot(context: Context) {
        RootUtils.runRootCommand(context, "reboot")
    }
}
