package com.androosio.thortune.ui

import android.content.Intent
import android.net.Uri
import android.content.Context
import android.widget.Toast
import com.androosio.thortune.utils.JdspUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androosio.thortune.utils.ColorModeUtils.ColorMode
import kotlin.math.roundToInt

// Brand accent (matches the lower-screen panel's "charge" gradient), used sparingly for depth.
private val Accent = Color(0xFF8A5BFF)
private val AccentSoft = Color(0xFFB49DFF)

private enum class Destination(val label: String, val icon: ImageVector) {
    Display("Display", Icons.Filled.Contrast),
    Audio("Audio", Icons.Filled.GraphicEq),
    Settings("Settings", Icons.Filled.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(appState: AppState) {
    var selected by remember { mutableIntStateOf(0) }
    val destinations = Destination.entries

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("ThorTune", fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                destinations.forEachIndexed { index, dest ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (destinations[selected]) {
                Destination.Audio -> AudioSection(appState)
                Destination.Display -> DisplaySection(appState)
                Destination.Settings -> SettingsSection(appState)
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        // A hairline edge lifts the card off the near-black background instead of melting into it.
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconChip(icon)
                Spacer(Modifier.size(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

/** A section icon set in a softly-lit rounded tile — gives each card header depth and a focal point. */
@Composable
private fun IconChip(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Accent.copy(alpha = 0.30f), Accent.copy(alpha = 0.08f)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = AccentSoft,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AudioSection(appState: AppState) {
    val context = LocalContext.current

    SectionCard("JamesDSP", Icons.Filled.GraphicEq) {
        Text(
            "System-wide audio DSP. Follow the steps to set it up — the engine re-applies " +
                "automatically on every boot.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!appState.hasPServer) {
            Text(
                "No root method detected on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium,
            )
        }

        // Another JamesDSP already owns the system audio session and ThorTune can't take over from
        // it in-app: either a separate rootless build (two engines would fight over the same output)
        // or a differently-signed james.dsp the installer won't let us update over. ThorTune can't
        // uninstall it for them (no delete-packages permission), so in both cases we hide the whole
        // setup flow, point them at Android Settings, and offer the one thing still useful here —
        // exporting the recommended preset to import into their existing JamesDSP.
        if (appState.conflictingManagerInstalled) {
            AudioBlockedCard(
                "Another JamesDSP app is already installed and controls the system audio. " +
                    "ThorTune can only manage its own bundled build, so this setup is hidden. " +
                    "To let ThorTune manage JamesDSP instead, uninstall the other app from " +
                    "Android Settings first.",
                appState,
                context,
            )
            return@SectionCard
        }
        if (appState.managerSignatureMismatch) {
            AudioBlockedCard(
                "A different build of JamesDSP is already installed and ThorTune can't update " +
                    "over it, so this setup is hidden. To let ThorTune manage JamesDSP instead, " +
                    "uninstall the existing copy from Android Settings first.",
                appState,
                context,
            )
            return@SectionCard
        }

        // 1. Install (or reinstall) the Manager app — required before the engine is useful.
        Step(1, "Install the Manager", done = appState.managerInstalled) {
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { appState.installManager() },
            ) {
                Text(if (appState.managerInstalled) "Reinstall Manager" else "Install Manager")
            }
        }

        // 2. Enable the engine: a runtime toggle over the PServer binder, set in its own tile.
        // Without the Manager the engine can't really be on, so show it as off (rather than a
        // disabled-but-checked switch) until the Manager is installed.
        val engineOn = appState.jdspEnabled && appState.managerInstalled
        Step(2, "Turn on the engine", done = engineOn) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when {
                        !appState.managerInstalled -> "Install the Manager first"
                        engineOn -> "Engine on"
                        else -> "Engine off"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (appState.managerInstalled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(
                    checked = engineOn,
                    // Enabling the engine is pointless until the Manager app is installed.
                    enabled = appState.managerInstalled,
                    onCheckedChange = { appState.toggleJdsp(it) },
                )
            }
        }

        // 3. Hand the recommended preset straight to JamesDSP's importer.
        Step(3, "Add the recommended preset") {
            Text(
                "Joey's Retro Handhelds tuning for the Thor's speakers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                // The Manager only accepts the import while its engine/service is running.
                enabled = appState.jdspEnabled,
                onClick = {
                    Toast.makeText(context, "Opening JamesDSP…", Toast.LENGTH_SHORT).show()
                    appState.importPreset { ok ->
                        Toast.makeText(
                            context,
                            if (ok) "Choose \"Import and activate\" in JamesDSP"
                            // The file is still in Downloads for a manual import.
                            else "Couldn't open JamesDSP. Saved to Downloads as ${JdspUtils.RECOMMENDED_PRESET_FILENAME} for manual import.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            ) {
                Text("Add preset to JamesDSP")
            }
            Text(
                "Opens JamesDSP — choose \"Import and activate\" to apply it. A copy is also saved " +
                    "to your Downloads. A video guide to the preset is linked in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Optional, outside the numbered flow: jump into the Manager for further tuning.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Text(
            "That's the essential setup. Want to go further? Open JamesDSP to fine-tune the EQ, " +
                "presets and effects yourself.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = appState.managerInstalled,
            onClick = {
                if (!appState.openManager()) {
                    // The rootless Manager only exposes its UI while the engine is running.
                    Toast.makeText(context, "Turn the engine on first to open JamesDSP", Toast.LENGTH_SHORT).show()
                }
            },
        ) {
            Text("Open JamesDSP")
        }

        if (appState.managerInstalled) {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = { appState.uninstallManager() },
            ) {
                Text("Uninstall JamesDSP")
            }
        }
    }
}

/**
 * Shown in place of the whole JamesDSP setup flow when another JamesDSP owns the audio session and
 * ThorTune can't take over in-app (a conflicting rootless build, or a differently-signed
 * james.dsp). Explains [message] (which directs the user to Android Settings to remove it) and
 * offers the only useful action left: exporting the recommended preset to import into their
 * existing JamesDSP.
 */
@Composable
private fun AudioBlockedCard(message: String, appState: AppState, context: Context) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    Text(
        "Prefer to keep your current JamesDSP? Save ThorTune's recommended preset and import it " +
            "there with \"Import and activate\".",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FilledTonalButton(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val ok = appState.copyRecommendedPreset()
            Toast.makeText(
                context,
                if (ok) "Saved ${JdspUtils.RECOMMENDED_PRESET_FILENAME} to Downloads"
                else "Couldn't save the preset",
                Toast.LENGTH_LONG,
            ).show()
        },
    ) {
        Text("Save preset to Downloads")
    }
}

/** One numbered step in the JamesDSP setup flow: a badge + title above the step's control. */
@Composable
private fun Step(
    number: Int,
    title: String,
    done: Boolean = false,
    content: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (done) Brush.linearGradient(listOf(Accent, Color(0xFF5A33C8)))
                    else Brush.linearGradient(
                        listOf(Accent.copy(alpha = 0.22f), Accent.copy(alpha = 0.10f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (done) Color.White else AccentSoft,
            )
        }
        Spacer(Modifier.size(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun ColorModeSection(appState: AppState) {
    SectionCard("Colour mode", Icons.Filled.Palette) {
        if (!appState.colorModeSupported) {
            Text(
                "Privileged access isn't available, so the colour mode can't be changed on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            return@SectionCard
        }

        Text(
            "Sets how the main screen maps colour. Natural is the most accurate; Vivid is the " +
                "punchiest. sRGB is the strictest but only applies after a reboot.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ColorMode.entries.forEach { mode ->
            val selected = appState.colorMode == mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { appState.applyColorMode(mode) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = { appState.applyColorMode(mode) })
                Spacer(Modifier.size(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(mode.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Crossing the sRGB boundary only takes effect at boot; offer the restart when pending.
        if (appState.colorModeRebootPending) {
            Spacer(Modifier.size(4.dp))
            Text(
                "This colour mode takes effect after a restart.",
                style = MaterialTheme.typography.bodyMedium,
                color = Accent,
            )
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = { appState.rebootForColorMode() },
            ) {
                Text("Reboot now to apply")
            }
        }
    }
}

@Composable
private fun DisplaySection(appState: AppState) {
    ColorModeSection(appState)

    WhiteBalanceSection(appState)

    SectionCard("Display saturation", Icons.Filled.Contrast) {
        if (!appState.saturationSupported) {
            Text(
                "Privileged access isn't available, so saturation can't be changed on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            return@SectionCard
        }

        Text(
            "Tune the colour intensity of both AYN Thor screens. 100% is stock; 80% is " +
                "recommended. Changes apply instantly and persist across reboots.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            "${(appState.saturation * 100).roundToInt()}%",
            style = MaterialTheme.typography.displaySmall.copy(
                brush = Brush.linearGradient(listOf(AccentSoft, Accent)),
                fontWeight = FontWeight.Bold,
            ),
        )

        Slider(
            value = appState.saturation,
            onValueChange = { appState.previewSaturation(it) },
            onValueChangeFinished = { appState.applySaturation(appState.saturation) },
            valueRange = 0f..2f,
        )

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { appState.applySaturation(0.8f) },
        ) {
            Text("Use recommended (80%)")
        }
        TextButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { appState.resetSaturation() },
        ) {
            Text("Reset to stock (100%)")
        }
    }
}

@Composable
private fun WhiteBalanceSection(appState: AppState) {
    SectionCard("White balance", Icons.Filled.Thermostat) {
        if (!appState.whitePointSupported) {
            Text(
                "Privileged access isn't available, so the white point can't be changed on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            return@SectionCard
        }

        Text(
            "Corrects the white point of both AYN Thor screens. Open the white test screen and drag " +
                "until white looks neutral. It's a fine trim — changes apply to both screens and " +
                "persist across reboots.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            warmCoolLabel(appState.whitePoint),
            style = MaterialTheme.typography.displaySmall.copy(
                brush = Brush.linearGradient(listOf(AccentSoft, Accent)),
                fontWeight = FontWeight.Bold,
            ),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cool", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = appState.whitePoint,
                onValueChange = { appState.previewWhitePoint(it) },
                onValueChangeFinished = { appState.applyWhitePoint(appState.whitePoint) },
                valueRange = -1f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            Text("Warm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { appState.setCalibration(true) },
        ) {
            Text("Open white test screen")
        }
        TextButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { appState.resetWhitePoint() },
        ) {
            Text("Reset to neutral")
        }
    }
}

@Composable
private fun SettingsSection(appState: AppState) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }

    SectionCard("Lower screen", Icons.Filled.Contrast) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Quick-controls panel", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Show the engine toggle and saturation presets on the Thor's bottom screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(12.dp))
            Switch(
                checked = appState.secondaryPanelEnabled,
                onCheckedChange = { appState.setPanelEnabled(it) },
            )
        }
    }

    SectionCard("About", Icons.Filled.Settings) {
        StatusRow("Version", versionName, true)
        LinkRow(Icons.Filled.PlayCircle, "JamesDSP Preset video guide", "Joey's Retro Handhelds on YouTube", "https://www.youtube.com/watch?v=kk5Q4DtMrME")
        LinkRow(Icons.Filled.Code, "Source code", "github.com/androosio/thortune", "https://github.com/androosio/thortune")
        LinkRow(Icons.Filled.Coffee, "Buy me a coffee", "buymeacoffee.com/androosio", "https://buymeacoffee.com/androosio")
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, subtitle: String, url: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure {
                    Toast.makeText(context, "No app available to open the link", Toast.LENGTH_SHORT).show()
                }
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(14.dp))
            Column {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Medium,
        )
    }
    Spacer(Modifier.height(0.dp))
}
