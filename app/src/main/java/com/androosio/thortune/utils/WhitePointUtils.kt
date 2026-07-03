package com.androosio.thortune.utils

import android.content.Context
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Adjusts the AYN Thor's display white point (white balance) through AYN's
 * `CustomerColorDisplayTintController` inside Android's `ColorDisplayService`, routed over the
 * manufacturer's PServer binder via [RootUtils] — the same privileged channel JamesDSP, saturation
 * and colour mode use (there is no `su`).
 *
 * The firmware exposes exactly one knob: `IColorDisplayManager.setCustomerDisplayColorTemperature`
 * (binder service [COLOR_DISPLAY_SERVICE], transaction [SET_CUSTOMER_TEMPERATURE_TRANSACTION]). Its
 * argument is a packed `0xRRGGBB` whose three bytes each become a per-channel gain on the display
 * output colour matrix. The gain curve only spans ~0.86–1.0, so this is a *fine white-balance trim*,
 * not a strong tint. Argument `0` leaves the matrix at identity (no correction).
 *
 * The per-channel byte→gain curve, measured live on Thor_V1.0.0.377, is **linear from byte 255
 * (gain 1.0) down to byte [RESPONSIVE_FLOOR_BYTE] (gain ~0.86), then flat** — every byte below the
 * floor also yields ~0.86. So the whole useful range is bytes [[RESPONSIVE_FLOOR_BYTE], 255]; mapping
 * the slider any lower just wastes travel. [packFor] maps the slider's full swing onto exactly that
 * responsive band. (Byte `0x00` is separately special-cased by the firmware back to full gain.)
 *
 * Properties verified live on Thor_V1.0.0.377:
 *  - **Single global** value: one call adjusts *both* Thor screens at once — there is no
 *    per-display parameter, exactly like [SaturationUtils].
 *  - Applying it also **persists** it (the setter writes the `customer_display_color_temperature`
 *    secure setting) and ColorDisplayService **re-applies the matrix itself on every boot**, so no
 *    boot re-issue is strictly required (BootReceiver re-applies anyway as a belt-and-braces guard).
 *  - Writing that secure setting *directly* does nothing — only this binder call recomputes the
 *    matrix.
 *  - Independent of the colour mode ([ColorModeUtils]): works the same in sRGB and DISPLAY_P3.
 *
 * The UI models the knob as a single warm↔cool [position] in [[MIN_POSITION], [MAX_POSITION]]
 * (0 = [NEUTRAL]): warm attenuates blue; cool attenuates red and green. [packFor] does the mapping.
 */
object WhitePointUtils {

    /** `service list` name of the `IColorDisplayManager` binder. */
    const val COLOR_DISPLAY_SERVICE = "color_display"

    /** `IColorDisplayManager` transaction for `setCustomerDisplayColorTemperature(int)` on AYN firmware. */
    const val SET_CUSTOMER_TEMPERATURE_TRANSACTION = "17"

    /** Neutral: no white-point correction (identity matrix). */
    const val NEUTRAL = 0.0f

    /** Coolest the slider can go (blue kept, red+green pulled to the gain floor). */
    const val MIN_POSITION = -1.0f

    /** Warmest the slider can go (red+green kept, blue pulled to the gain floor). */
    const val MAX_POSITION = 1.0f

    /**
     * Channel byte where the firmware's gain curve bottoms out (~0.86); below it the gain is flat,
     * so this is the coolest/warmest byte worth sending. Measured live (byte 255→1.0 falls linearly
     * to ~0.86 at ~byte 118, then plateaus).
     */
    internal const val RESPONSIVE_FLOOR_BYTE = 118

    /** Channel byte for an untouched channel (gain 1.0). */
    internal const val FULL_CHANNEL_BYTE = 255

    /** True when the privileged PServer binder is available (the white point can be changed). */
    fun isSupported(): Boolean = RootUtils.hasPServer()

    /**
     * Apply a warm↔cool [position] (−1 cool … 0 neutral … +1 warm). Persists automatically and
     * re-applies at boot on its own (see class docs); affects both screens.
     */
    fun apply(context: Context, position: Float) {
        val packed = packFor(position)
        RootUtils.runRootCommand(
            context,
            "service call $COLOR_DISPLAY_SERVICE $SET_CUSTOMER_TEMPERATURE_TRANSACTION i32 $packed",
        )
    }

    /**
     * Map a warm↔cool [position] to the packed `0xRRGGBB` argument. 0 → 0 (the firmware treats 0 as
     * "off"/identity). Warm (>0) pulls blue down; cool (<0) pulls red and green down. The magnitude
     * scales the attenuated channel(s) linearly from full (255) to the gain floor (1). `internal`
     * for unit testing.
     */
    internal fun packFor(position: Float): Int {
        val p = quantize(position).coerceIn(MIN_POSITION, MAX_POSITION)
        if (p == NEUTRAL) return 0
        // Map the slider's swing onto the responsive byte band [RESPONSIVE_FLOOR_BYTE, 255] so the
        // whole travel is useful (below the floor the gain no longer changes).
        val att = (FULL_CHANNEL_BYTE - abs(p) * (FULL_CHANNEL_BYTE - RESPONSIVE_FLOOR_BYTE))
            .roundToInt()
            .coerceIn(RESPONSIVE_FLOOR_BYTE, FULL_CHANNEL_BYTE)
        return if (p > NEUTRAL) {
            // Warm: red & green full, blue attenuated.
            (FULL_CHANNEL_BYTE shl 16) or (FULL_CHANNEL_BYTE shl 8) or att
        } else {
            // Cool: blue full, red & green attenuated.
            (att shl 16) or (att shl 8) or FULL_CHANNEL_BYTE
        }
    }

    /**
     * Snap the slider position to whole-percent steps so the "Warm/Cool %" label and the stored
     * value stay in step (the slider is continuous). `internal` for unit testing.
     */
    internal fun quantize(position: Float): Float = (position * 100).roundToInt() / 100f
}
