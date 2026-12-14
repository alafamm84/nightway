package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.Gear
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
fun HudOverlay(
    hud: HudSnapshot,
    records: PersistentRecords,
    tiltAmount: Float,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onGasChanged: (Boolean) -> Unit,
    onBrakeChanged: (Boolean) -> Unit,
    onGearSelected: (Gear) -> Unit,
    onToggleBlinker: () -> Unit,
    onCycleRadio: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSteeringMode: () -> Unit,
    onRefuel: () -> Unit,
    onPause: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // TOP BAR: Left Telemetry + Center Alerts + Right Radio/Pause
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Top-Left: Money counter, distance, clock, fuel & integrity
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MidnightVoid.copy(alpha = 0.72f))
                    .border(1.dp, DashboardBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "$${hud.moneyDollars}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PhosphorGreen,
                        modifier = Modifier.testTag("money_counter_text"),
                    )
                    Text(
                        text = "%.2f km".format(hud.distanceKm),
                        style = MaterialTheme.typography.titleMedium,
                        color = MoonSilver,
                    )
                    Text(
                        text = hud.nightClockText,
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val fuelColor = when {
                        hud.fuelPercent < 0.22f -> TaillightRed
                        hud.fuelPercent < 0.45f -> HeadlightAmber
                        else -> PhosphorGreen
                    }
                    Text(
                        text = "FUEL ${(hud.fuelPercent * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = fuelColor,
                    )
                    Text(
                        text = "${hud.speedKmh} KM/H",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSlate,
                    )
                    // Integrity pips
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (i in 0 until hud.maxIntegrity) {
                            Box(
                                modifier = Modifier
                                    .size(width = 10.dp, height = 6.dp)
                                    .background(
                                        if (i < hud.integrity) HeadlightAmber else DashboardBorder,
                                        RoundedCornerShape(2.dp),
                                    ),
                            )
                        }
                    }
                }
            }

            // Top-Right: Radio, Mute, Blinker, Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Radio station selector
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightVoid.copy(alpha = 0.72f))
                        .border(1.dp, DashboardBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleRadio)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("radio_station_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = stringResource(R.string.radio_button_cd),
                        tint = HeadlightAmber,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "${records.radioStation.freq} ${records.radioStation.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MoonSilver,
                    )
                }

                // Mute button
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightVoid.copy(alpha = 0.72f))
                        .border(1.dp, DashboardBorder, RoundedCornerShape(8.dp))
                        .testTag("mute_button"),
                ) {
                    Icon(
                        imageVector = if (records.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.mute_button_cd),
                        tint = if (records.isMuted) TaillightRed else MoonSilver,
                    )
                }

                // Right blinker toggle
                val blinkerTint = when {
                    hud.rightBlinkerOn && hud.blinkerPhaseOn -> HeadlightAmber
                    hud.rightBlinkerOn -> HeadlightAmber.copy(alpha = 0.45f)
                    else -> MutedSlate
                }
                IconButton(
                    onClick = onToggleBlinker,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightVoid.copy(alpha = 0.72f))
                        .border(
                            1.dp,
                            if (hud.rightBlinkerOn) HeadlightAmber else DashboardBorder,
                            RoundedCornerShape(8.dp),
                        )
                        .testTag("blinker_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.blinker_button_cd),
                        tint = blinkerTint,
                    )
                }

                // Pause button
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightVoid.copy(alpha = 0.72f))
                        .border(1.dp, DashboardBorder, RoundedCornerShape(8.dp))
                        .testTag("pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.pause_button_cd),
                        tint = MoonSilver,
                    )
                }
            }
        }

        // CENTER-TOP NOTICES (Gas Exit ahead / Refuel action)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 62.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedVisibility(
                visible = hud.exitDistanceMeters != null && !hud.inGasBay,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0E4A2E).copy(alpha = 0.88f))
                        .border(1.dp, PhosphorGreen, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.exit_ahead_notice)} ${hud.exitDistanceMeters ?: 0}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.inGasBay && !hud.canRefuel && hud.fuelPercent < 0.96f,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MidnightVoid.copy(alpha = 0.85f))
                        .border(1.dp, HeadlightAmber, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.pull_in_notice),
                        style = MaterialTheme.typography.labelMedium,
                        color = HeadlightAmber,
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.canRefuel,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Button(
                    onClick = onRefuel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PhosphorGreen,
                        contentColor = MidnightVoid,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refuel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalGasStation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.refuel_button)} (-$${hud.refuelCostDollars})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            hud.refuelNotice?.let { notice ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MidnightVoid.copy(alpha = 0.85f))
                        .border(1.dp, PhosphorGreen, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelMedium,
                        color = PhosphorGreen,
                    )
                }
            }
        }

        // BOTTOM-LEFT: Steering Buttons or Tilt Indicator
        Box(
            modifier = Modifier.align(Alignment.BottomStart),
        ) {
            if (records.steeringMode == SteeringMode.BUTTONS) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HoldControlPad(
                        modifier = Modifier
                            .size(width = 76.dp, height = 72.dp)
                            .testTag("steer_left_button"),
                        accentColor = NeonCyan,
                        onPressChanged = onSteerLeftChanged,
                    ) { pressed ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.steer_left_cd),
                            tint = if (pressed) MidnightVoid else MoonSilver,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    HoldControlPad(
                        modifier = Modifier
                            .size(width = 76.dp, height = 72.dp)
                            .testTag("steer_right_button"),
                        accentColor = NeonCyan,
                        onPressChanged = onSteerRightChanged,
                    ) { pressed ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.steer_right_cd),
                            tint = if (pressed) MidnightVoid else MoonSilver,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightVoid.copy(alpha = 0.72f))
                        .border(1.dp, DashboardBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleSteeringMode)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "TILT STEER",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // Tilt balance bar
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(NightAsphalt),
                    ) {
                        val norm = ((1f - tiltAmount) * 0.5f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction = 0.18f)
                                .align(Alignment.CenterStart)
                                .padding(start = (norm * 80f).dp.coerceAtMost(84.dp))
                                .background(HeadlightAmber, RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }

        // BOTTOM-RIGHT: Gear Lever + Brake Pedal + Gas Pedal
        Row(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Retro gated gear lever (OD / D / N / R)
            GearShifterGate(
                selectedGear = hud.gear,
                onSelectGear = onGearSelected,
            )

            // Brake pedal
            HoldControlPad(
                modifier = Modifier
                    .size(width = 72.dp, height = 66.dp)
                    .testTag("brake_pedal_button"),
                accentColor = TaillightRed,
                onPressChanged = onBrakeChanged,
            ) { pressed ->
                Text(
                    text = "BRAKE",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (pressed) MidnightVoid else TaillightRed,
                )
            }

            // Gas pedal (taller)
            HoldControlPad(
                modifier = Modifier
                    .size(width = 74.dp, height = 96.dp)
                    .testTag("gas_pedal_button"),
                accentColor = HeadlightAmber,
                onPressChanged = onGasChanged,
            ) { pressed ->
                Text(
                    text = "GAS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (pressed) MidnightVoid else HeadlightAmber,
                )
            }
        }
    }
}

@Composable
private fun HoldControlPad(
    modifier: Modifier = Modifier,
    accentColor: Color,
    onPressChanged: (Boolean) -> Unit,
    content: @Composable (pressed: Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (pressed) accentColor.copy(alpha = 0.90f)
                else MidnightVoid.copy(alpha = 0.76f),
            )
            .border(
                width = 1.5.dp,
                color = if (pressed) accentColor else DashboardBorder,
                shape = RoundedCornerShape(10.dp),
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content(pressed)
    }
}

@Composable
private fun GearShifterGate(
    selectedGear: Gear,
    onSelectGear: (Gear) -> Unit,
) {
    val orderedGears = remember { listOf(Gear.OVERDRIVE, Gear.DRIVE, Gear.NEUTRAL, Gear.REVERSE) }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MidnightVoid.copy(alpha = 0.78f))
            .border(1.dp, DashboardBorder, RoundedCornerShape(10.dp))
            .padding(4.dp)
            .testTag("gear_shifter"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        orderedGears.forEach { gear ->
            val selected = gear == selectedGear
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) HeadlightAmber else DashboardSlate)
                    .clickable { onSelectGear(gear) }
                    .testTag("gear_${gear.label}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = gear.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MidnightVoid else MutedSlate,
                )
            }
        }
    }
}
