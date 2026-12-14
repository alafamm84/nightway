package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.GamePhase
import com.example.game.model.SteeringMode
import com.example.game.render.NightwayGLSurfaceView
import com.example.game.render.NightwayRenderer
import com.example.game.viewmodel.NightwayViewModel

@Composable
fun NightwayGameScreen(viewModel: NightwayViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()

    val renderer = remember(viewModel) {
        NightwayRenderer(
            simulation = viewModel.simulation,
            inputProvider = { viewModel.currentInput },
            steeringModeProvider = { viewModel.records.value.steeringMode },
            audioCallbacks = viewModel.audioCallbacks,
            onFrameSynced = { viewModel.onRenderFrameSynced() },
        )
    }

    val glView = remember(context, renderer) {
        NightwayGLSurfaceView(context, renderer)
    }

    // Lifecycle management for GLSurfaceView & RetroAudioEngine
    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glView.onResume()
                    viewModel.onStartAudio()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseTrip()
                    glView.onPause()
                    viewModel.onStopAudio()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onStopAudio()
        }
    }

    // Tilt steering via Accelerometer when SteeringMode.TILT is active
    DisposableEffect(records.steeringMode, hud.phase) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

        if (records.steeringMode == SteeringMode.TILT && hud.phase == GamePhase.DRIVING && accel != null) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    @Suppress("DEPRECATION")
                    val rotation = windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_90
                    val rawTilt = when (rotation) {
                        Surface.ROTATION_270 -> -event.values[1]
                        else -> event.values[1]
                    }
                    // Deadzone + smooth mapping: tilting phone left/right steers naturally
                    val normalized = ((-rawTilt) / 4.8f).let { v ->
                        if (kotlin.math.abs(v) < 0.08f) 0f else v.coerceIn(-1f, 1f)
                    }
                    viewModel.onTiltUpdate(normalized)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            onDispose {
                sensorManager.unregisterListener(listener)
                viewModel.onTiltUpdate(0f)
            }
        } else {
            onDispose { }
        }
    }

    // System Back gesture / button handling
    BackHandler(enabled = hud.phase != GamePhase.MAIN_MENU) {
        when (hud.phase) {
            GamePhase.DRIVING -> viewModel.pauseTrip()
            GamePhase.PAUSED -> viewModel.resumeTrip()
            GamePhase.GAME_OVER -> viewModel.returnToMainMenu()
            GamePhase.MAIN_MENU -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize(),
        )

        when (hud.phase) {
            GamePhase.MAIN_MENU -> {
                MainMenuOverlay(
                    records = records,
                    onStartTrip = { viewModel.startNewTrip() },
                    onToggleSteering = { viewModel.toggleSteeringMode() },
                    onCycleRadio = { viewModel.cycleRadioStation() },
                    onToggleMute = { viewModel.toggleMute() },
                )
            }
            GamePhase.DRIVING -> {
                HudOverlay(
                    hud = hud,
                    records = records,
                    tiltAmount = viewModel.currentInput.tiltSteer,
                    onSteerLeftChanged = viewModel::onSteerLeftChanged,
                    onSteerRightChanged = viewModel::onSteerRightChanged,
                    onGasChanged = viewModel::onGasChanged,
                    onBrakeChanged = viewModel::onBrakeChanged,
                    onGearSelected = viewModel::onGearSelected,
                    onToggleBlinker = viewModel::toggleRightBlinker,
                    onCycleRadio = viewModel::cycleRadioStation,
                    onToggleMute = viewModel::toggleMute,
                    onToggleSteeringMode = viewModel::toggleSteeringMode,
                    onRefuel = viewModel::refuelAtStation,
                    onPause = viewModel::pauseTrip,
                )
            }
            GamePhase.PAUSED -> {
                PauseMenuOverlay(
                    records = records,
                    onResume = viewModel::resumeTrip,
                    onRestart = viewModel::startNewTrip,
                    onToggleSteering = viewModel::toggleSteeringMode,
                    onCycleRadio = viewModel::cycleRadioStation,
                    onMainMenu = viewModel::returnToMainMenu,
                )
            }
            GamePhase.GAME_OVER -> {
                GameOverOverlay(
                    hud = hud,
                    onRestart = viewModel::startNewTrip,
                    onMainMenu = viewModel::returnToMainMenu,
                )
            }
        }
    }
}
