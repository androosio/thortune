package com.androosio.thortune.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

// Brand accent, matched to the rest of the app.
private val Accent = Color(0xFF8A5BFF)
private val AccentSoft = Color(0xFFB49DFF)

// The control card floats over the white field as a translucent dark slab so it stays legible
// while the rest of the screen is pure white for judging the panel's white point.
private val CardScrim = Color(0xE6141019)

/**
 * Full-screen pure-white calibration surface for the main screen. The lower-screen companion panel
 * renders white at the same time (see [CompanionPanel]), so the user can compare both AYN Thor
 * panels while dragging the warm↔cool slider. The white point is a *single global* adjustment, so
 * one slider corrects both screens (there is no per-display knob — see
 * [com.androosio.thortune.utils.WhitePointUtils]).
 */
@Composable
fun WhiteCalibrationScreen(appState: AppState) {
    // Back should leave calibration, not the app.
    BackHandler { appState.setCalibration(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardScrim)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "White balance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                "Drag until white looks neutral. Warm removes a cool cast; cool removes a warm cast. " +
                    "Adjusts both Thor screens together.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )

            Text(
                warmCoolLabel(appState.whitePoint),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AccentSoft,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                EndLabel("Cool")
                Slider(
                    value = appState.whitePoint,
                    onValueChange = { appState.previewWhitePoint(it) },
                    onValueChangeFinished = { appState.applyWhitePoint(appState.whitePoint) },
                    valueRange = -1f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                )
                EndLabel("Warm")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { appState.resetWhitePoint() },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = { appState.setCalibration(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun EndLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.7f),
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.size(width = 40.dp, height = 20.dp),
    )
}

/** "Neutral", "Warm 40%", or "Cool 40%" for a warm↔cool [position] in [-1, 1]. */
internal fun warmCoolLabel(position: Float): String {
    val pct = (abs(position) * 100).roundToInt()
    return when {
        pct == 0 -> "Neutral"
        position > 0f -> "Warm $pct%"
        else -> "Cool $pct%"
    }
}
