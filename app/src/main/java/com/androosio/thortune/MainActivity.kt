package com.androosio.thortune

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.androosio.thortune.secondary.CompanionPresentation
import com.androosio.thortune.ui.AppState
import com.androosio.thortune.ui.MainScreen
import com.androosio.thortune.ui.WhiteCalibrationScreen
import com.androosio.thortune.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var appState: AppState
    private lateinit var displayManager: DisplayManager
    private var presentation: CompanionPresentation? = null

    // The Thor's lower screen can appear/disappear (e.g. it sleeps); keep the panel in sync.
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshCompanionPanel()
        override fun onDisplayRemoved(displayId: Int) = refreshCompanionPanel()
        override fun onDisplayChanged(displayId: Int) = refreshCompanionPanel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appState = AppState(this)
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        setContent {
            AppTheme {
                // The white-balance calibration surface replaces the whole main UI with a pure-white
                // field (the companion panel goes white too) so the user can judge the white point.
                if (appState.calibrationActive) WhiteCalibrationScreen(appState)
                else MainScreen(appState)
            }
        }

        // Re-evaluate the panel whenever the user flips the Settings toggle, or enters/leaves white
        // calibration (which shows a white companion panel even if the panel toggle is off).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                snapshotFlow { appState.secondaryPanelEnabled to appState.calibrationActive }
                    .collect { refreshCompanionPanel() }
            }
        }

        // Keep our engine toggle in step with JamesDSP's own switch / Quick Settings tile.
        // JamesDSP emits no cross-process change event, so we poll its persisted state while a
        // ThorTune surface is on-screen. The companion panel is now tied to the activity lifecycle
        // (dismissed in onStop), so "on-screen" is exactly STARTED — repeatOnLifecycle suspends the
        // poll while stopped and resumes it on return.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    appState.syncJdspPowerFromManager()
                    delay(JDSP_SYNC_INTERVAL_MS)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appState.refreshInstallState()
        displayManager.registerDisplayListener(displayListener, null)
        refreshCompanionPanel()
    }

    override fun onPause() {
        super.onPause()
        displayManager.unregisterDisplayListener(displayListener)
    }

    // Tie the lower-screen panel to the app being foreground: pressing Home (or switching apps)
    // stops the activity, so tear the panel down here instead of letting it linger on the lower
    // screen until the process is force-stopped. It's re-shown from onResume on return.
    override fun onStop() {
        super.onStop()
        dismissCompanionPanel()
    }

    override fun onDestroy() {
        super.onDestroy()
        dismissCompanionPanel()
    }

    /** Show the quick-controls panel on the presentation display, or tear it down if unavailable. */
    private fun refreshCompanionPanel() {
        val display = displayManager
            .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull()

        // Show the companion surface for the quick-controls panel, or to mirror the white
        // calibration field onto the lower screen while calibrating.
        if ((appState.secondaryPanelEnabled || appState.calibrationActive) && display != null) {
            val existing = presentation
            if (existing == null || existing.display?.displayId != display.displayId || !existing.isShowing) {
                dismissCompanionPanel()
                presentation = CompanionPresentation(this, display, appState).also { panel ->
                    runCatching { panel.show() }
                }
            }
        } else {
            dismissCompanionPanel()
        }
    }

    private fun dismissCompanionPanel() {
        presentation?.let { runCatching { it.dismiss() } }
        presentation = null
    }

    private companion object {
        /** How often to poll JamesDSP's power state while a ThorTune surface is visible. */
        const val JDSP_SYNC_INTERVAL_MS = 2000L
    }
}
