package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.GameOverReason
import com.example.game.model.HudSnapshot
import com.example.game.model.PersistentRecords
import com.example.game.model.SteeringMode
import com.example.ui.theme.DashboardBorder
import com.example.ui.theme.DashboardSlate
import com.example.ui.theme.HeadlightAmber
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.MoonSilver
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NightAsphalt
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.TaillightRed

@Composable
fun MainMenuOverlay(
    records: PersistentRecords,
    onStartTrip: () -> Unit,
    onToggleSteering: () -> Unit,
    onCycleRadio: () -> Unit,
    onToggleMute: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        MidnightVoid.copy(alpha = 0.84f),
                        MidnightVoid.copy(alpha = 0.30f),
                        MidnightVoid.copy(alpha = 0.52f),
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left column: Title + Start CTA + Settings Pills
            Column(
                modifier = Modifier.widthIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = HeadlightAmber,
                )
                Text(
                    text = stringResource(R.string.game_subtitle),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onStartTrip,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HeadlightAmber,
                        contentColor = MidnightVoid,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(52.dp)
                        .testTag("start_drive_button"),
                ) {
                    Text(
                        text = stringResource(R.string.play_drive),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                // Quick settings row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SettingsChip(
                        label = "${stringResource(R.string.controls_label)}: ${
                            if (records.steeringMode == SteeringMode.BUTTONS) stringResource(R.string.controls_touch)
                            else stringResource(R.string.controls_tilt)
                        }",
                        accent = NeonCyan,
                        onClick = onToggleSteering,
                        modifier = Modifier.testTag("menu_steering_toggle"),
                    )
                    SettingsChip(
                        label = records.radioStation.freq,
                        accent = HeadlightAmber,
                        onClick = onCycleRadio,
                        modifier = Modifier.testTag("menu_radio_toggle"),
                    )
                    SettingsChip(
                        label = if (records.isMuted) stringResource(R.string.audio_muted) else stringResource(R.string.audio_on),
                        accent = if (records.isMuted) TaillightRed else PhosphorGreen,
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("menu_mute_toggle"),
                    )
                }
            }

            // Right column: High-score card
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(NightAsphalt.copy(alpha = 0.84f))
                    .border(1.dp, DashboardBorder, RoundedCornerShape(12.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = stringResource(R.string.best_distance_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate,
                )
                Text(
                    text = "%.2f KM".format(records.bestDistanceKm),
                    style = MaterialTheme.typography.displayMedium,
                    color = MoonSilver,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.best_cash_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate,
                )
                Text(
                    text = "$${records.bestCashDollars}",
                    style = MaterialTheme.typography.displayMedium,
                    color = PhosphorGreen,
                )
            }
        }
    }
}

@Composable
fun PauseMenuOverlay(
    records: PersistentRecords,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleSteering: () -> Unit,
    onCycleRadio: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NightAsphalt)
                .border(1.5.dp, DashboardBorder, RoundedCornerShape(12.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.pause_title),
                style = MaterialTheme.typography.displayMedium,
                color = HeadlightAmber,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsChip(
                    label = if (records.steeringMode == SteeringMode.BUTTONS) "STEER: BUTTONS" else "STEER: TILT",
                    accent = NeonCyan,
                    onClick = onToggleSteering,
                )
                SettingsChip(
                    label = "FM ${records.radioStation.freq}",
                    accent = HeadlightAmber,
                    onClick = onCycleRadio,
                )
            }

            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = PhosphorGreen, contentColor = MidnightVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("resume_button"),
            ) {
                Text(stringResource(R.string.resume_drive), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            OutlinedButton(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_restart_button"),
            ) {
                Text(stringResource(R.string.restart_drive), color = MoonSilver)
            }

            OutlinedButton(
                onClick = onMainMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_menu_button"),
            ) {
                Text(stringResource(R.string.main_menu), color = MutedSlate)
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightVoid.copy(alpha = 0.82f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NightAsphalt)
                .border(1.5.dp, TaillightRed.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val titleRes = when (hud.gameOverReason) {
                GameOverReason.OUT_OF_FUEL -> R.string.trip_over_stranded
                GameOverReason.ENGINE_STALLED, null -> R.string.trip_over_wrecked
            }
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.displayMedium,
                color = TaillightRed,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("DISTANCE", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                    Text("%.2f KM".format(hud.distanceKm), style = MaterialTheme.typography.headlineMedium, color = MoonSilver)
                    if (hud.isNewBestDistance) {
                        Text(stringResource(R.string.new_record), style = MaterialTheme.typography.labelMedium, color = HeadlightAmber)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CASH", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                    Text("$${hud.moneyDollars}", style = MaterialTheme.typography.headlineMedium, color = PhosphorGreen)
                    if (hud.isNewBestCash) {
                        Text(stringResource(R.string.new_record), style = MaterialTheme.typography.labelMedium, color = HeadlightAmber)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("CLOCK", style = MaterialTheme.typography.labelMedium, color = MutedSlate)
                    Text(hud.nightClockText, style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onRestart,
                    colors = ButtonDefaults.buttonColors(containerColor = HeadlightAmber, contentColor = MidnightVoid),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gameover_restart_button"),
                ) {
                    Text(stringResource(R.string.restart_drive), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("gameover_menu_button"),
                ) {
                    Text(stringResource(R.string.main_menu), color = MoonSilver, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SettingsChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(DashboardSlate)
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )
    }
}
