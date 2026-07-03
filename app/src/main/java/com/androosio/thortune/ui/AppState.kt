package com.androosio.thortune.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.androosio.thortune.AppSettings
import com.androosio.thortune.utils.ColorModeUtils
import com.androosio.thortune.utils.ColorModeUtils.ColorMode
import com.androosio.thortune.utils.JdspUtils
import com.androosio.thortune.utils.RootUtils
import com.androosio.thortune.utils.SaturationUtils
import com.androosio.thortune.utils.WhitePointUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Single source of truth for the UI. Created once by [com.androosio.thortune.MainActivity].
 * Holds Compose snapshot state so any change recomposes the screen automatically.
 */
class AppState(private val context: Context) {

    private val prefs = AppSettings.getSharedPrefs(context)

    // Privileged work (root scripts over the PServer binder) is blocking, so run it off the main
    // thread to keep the UI responsive. Lives for the activity's lifetime alongside this state.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Manufacturer PServer binder present — the privileged channel both features rely on. */
    val hasPServer: Boolean = RootUtils.hasPServer()

    val saturationSupported: Boolean = SaturationUtils.isSupported()

    val whitePointSupported: Boolean = WhitePointUtils.isSupported()

    val colorModeSupported: Boolean = ColorModeUtils.isSupported()

    /** The colour mode currently live on the display; lags the selection while a reboot is pending. */
    private var activeColorMode = ColorMode.fromName(AppSettings.getColorModeActive(prefs))

    var jdspEnabled by mutableStateOf(AppSettings.getJdspEnabled(prefs))
        private set
    var saturation by mutableFloatStateOf(AppSettings.getSaturation(prefs))
        private set
    /** Warm↔cool white-point position in [-1, 1] (0 = neutral). Applies to both screens. */
    var whitePoint by mutableFloatStateOf(AppSettings.getWhitePoint(prefs))
        private set
    var colorMode by mutableStateOf(ColorMode.fromName(AppSettings.getColorMode(prefs)))
        private set

    /**
     * True while the full-screen white calibration surface is shown. Both the main screen and the
     * lower-screen companion panel render pure white in this mode so the user can judge the white
     * point on both AYN Thor panels while dragging the warm↔cool slider.
     */
    var calibrationActive by mutableStateOf(false)
        private set

    fun setCalibration(active: Boolean) {
        calibrationActive = active
    }

    /** True while the selection differs from the live mode across the sRGB boundary — UI offers a reboot. */
    var colorModeRebootPending by mutableStateOf(
        ColorModeUtils.crossesRebootBoundary(activeColorMode, ColorMode.fromName(AppSettings.getColorMode(prefs)))
    )
        private set
    var managerInstalled by mutableStateOf(JdspUtils.isManagerInstalled(context))
        private set

    /**
     * The mainstream rootless JamesDSP is installed alongside ours. ThorTune drives only its own
     * bundled `james.dsp` build, so this is a heads-up that two engines could fight over the global
     * audio session — surfaced as a warning, not an error.
     */
    var conflictingManagerInstalled by mutableStateOf(JdspUtils.isConflictingManagerInstalled(context))
        private set

    /**
     * The installed `james.dsp` is signed with a different certificate than our bundled APK, so the
     * system installer will reject our (re)install until the existing copy is uninstalled.
     */
    var managerSignatureMismatch by mutableStateOf(JdspUtils.isManagerSignatureMismatch(context))
        private set

    /** Whether the live quick-controls panel is mirrored onto the Thor's lower screen. */
    var secondaryPanelEnabled by mutableStateOf(AppSettings.getSecondaryPanelEnabled(prefs))
        private set

    fun setPanelEnabled(enabled: Boolean) {
        secondaryPanelEnabled = enabled
        AppSettings.setSecondaryPanelEnabled(prefs, enabled)
    }

    /** Re-check install state — call when the app returns to the foreground. */
    fun refreshInstallState() {
        managerInstalled = JdspUtils.isManagerInstalled(context)
        conflictingManagerInstalled = JdspUtils.isConflictingManagerInstalled(context)
        managerSignatureMismatch = JdspUtils.isManagerSignatureMismatch(context)
    }

    // When the user toggles here, suppress the JamesDSP-state poller briefly: the engine takes a
    // moment to apply and persist the new `powered_on`, and a poll landing in that window would
    // read the stale value and visibly flip the switch back.
    private var lastLocalToggleAt = 0L

    fun toggleJdsp(enabled: Boolean) {
        // Flip the switch and persist immediately so the UI feels instant; the actual engine
        // enable/disable (a blocking root operation) runs on a background thread.
        jdspEnabled = enabled
        AppSettings.setJdspEnabled(prefs, enabled)
        lastLocalToggleAt = SystemClock.elapsedRealtime()
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                if (enabled) JdspUtils.enableJdsp(context) else JdspUtils.disableJdsp(context)
            }
            // If the root operation didn't go through, snap the switch back to its real state.
            if (!ok) {
                jdspEnabled = !enabled
                AppSettings.setJdspEnabled(prefs, !enabled)
            }
        }
    }

    /**
     * Reconcile our toggle with JamesDSP's actual power state, so changes made through JamesDSP's
     * own switch or its Quick Settings tile show up here too. Driven by a poll while a ThorTune
     * surface is on-screen (there is no change event to subscribe to). No-op without root or the
     * Manager; skipped right after a local toggle so we don't read a not-yet-persisted value.
     */
    suspend fun syncJdspPowerFromManager() {
        if (!hasPServer || !managerInstalled) return
        if (SystemClock.elapsedRealtime() - lastLocalToggleAt < LOCAL_TOGGLE_GRACE_MS) return
        val actual = withContext(Dispatchers.IO) { JdspUtils.readManagerPowerState(context) } ?: return
        if (actual != jdspEnabled) {
            // Mirror the external change without re-driving the engine (that would echo back).
            jdspEnabled = actual
            AppSettings.setJdspEnabled(prefs, actual)
        }
    }

    fun installManager() {
        JdspUtils.installJdspManager(context)
        JdspUtils.copyBackupFile(context)
    }

    fun openManager(): Boolean = JdspUtils.openJdspManager(context)

    fun uninstallManager() = JdspUtils.uninstallJdspManager(context)

    /** Copy the recommended preset into Downloads; returns true on success. */
    fun copyRecommendedPreset(): Boolean = JdspUtils.copyRecommendedPreset(context)

    /**
     * Hand the recommended preset to JamesDSP's importer. Runs off the main thread (it primes the
     * Manager's first run and waits for it), reporting success on the main thread via [onResult].
     */
    fun importPreset(onResult: (Boolean) -> Unit) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { JdspUtils.importPresetIntoManager(context) }
            onResult(ok)
        }
    }

    /** Update the displayed value while dragging, without touching SurfaceFlinger. */
    fun previewSaturation(value: Float) {
        saturation = SaturationUtils.quantize(value)
    }

    /** Commit a saturation value: persist it and apply it to SurfaceFlinger now. */
    fun applySaturation(value: Float) {
        val v = SaturationUtils.quantize(value)
        saturation = v
        AppSettings.setSaturation(prefs, v)
        scope.launch(Dispatchers.IO) { SaturationUtils.apply(context, v) }
    }

    fun resetSaturation() = applySaturation(AppSettings.DEFAULT_SATURATION)

    /** Update the displayed white-point while dragging, without touching the display. */
    fun previewWhitePoint(value: Float) {
        whitePoint = WhitePointUtils.quantize(value)
    }

    /** Commit a white-point value: persist it and apply it to both screens now. */
    fun applyWhitePoint(value: Float) {
        val v = WhitePointUtils.quantize(value)
        whitePoint = v
        AppSettings.setWhitePoint(prefs, v)
        scope.launch(Dispatchers.IO) { WhitePointUtils.apply(context, v) }
    }

    fun resetWhitePoint() = applyWhitePoint(AppSettings.DEFAULT_WHITE_POINT)

    /**
     * Select a display colour mode: persist it and apply over the PServer channel. Runtime modes
     * take effect immediately; sRGB is staged for the next boot, so [colorModeRebootPending] is
     * raised to prompt a restart (and cleared when any other mode is chosen).
     */
    fun applyColorMode(mode: ColorMode) {
        colorMode = mode
        AppSettings.setColorMode(prefs, mode.name)
        // A runtime switch that doesn't cross the sRGB boundary applies live, so it becomes the
        // active mode immediately; crossing the boundary only takes effect at boot, so the active
        // mode lags behind and we surface a reboot prompt (BootReceiver advances it after restart).
        val pending = ColorModeUtils.crossesRebootBoundary(activeColorMode, mode)
        colorModeRebootPending = pending
        if (!pending) {
            activeColorMode = mode
            AppSettings.setColorModeActive(prefs, mode.name)
        }
        scope.launch(Dispatchers.IO) { ColorModeUtils.apply(context, mode) }
    }

    /** Reboot to apply a pending sRGB selection. */
    fun rebootForColorMode() {
        scope.launch(Dispatchers.IO) { ColorModeUtils.reboot(context) }
    }

    private companion object {
        /** Ignore polled JamesDSP state for this long after a local toggle (see [toggleJdsp]). */
        const val LOCAL_TOGGLE_GRACE_MS = 2500L
    }
}
