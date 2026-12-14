package com.example.game.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.RetroAudioEngine
import com.example.game.data.NightwayPreferencesRepository
import com.example.game.model.ControlInputState
import com.example.game.model.GamePhase
import com.example.game.model.Gear
import com.example.game.model.HudSnapshot
import com.example.game.model.PersistentRecords
import com.example.game.model.RadioStation
import com.example.game.model.SteeringMode
import com.example.game.sim.SimulationAudioCallbacks
import com.example.game.sim.WorldSimulation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NightwayViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = NightwayPreferencesRepository(application.applicationContext)
    val simulation = WorldSimulation()
    val audioEngine = RetroAudioEngine()

    val records: StateFlow<PersistentRecords> = prefsRepo.recordsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PersistentRecords(),
    )

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    @Volatile
    var currentInput = ControlInputState()
        private set

    private var savedThisRun = false
    private var lastFramePhase = GamePhase.MAIN_MENU
    private var hudTickCounter = 0

    val audioCallbacks = object : SimulationAudioCallbacks {
        override fun onCrash() {
            audioEngine.playCrash()
        }

        override fun onRefuel() {
            audioEngine.playRefuel()
        }

        override fun onBlinkerTick() {
            audioEngine.playBlinkerTick()
        }
    }

    fun onStartAudio() {
        audioEngine.start()
    }

    fun onStopAudio() {
        audioEngine.stop()
    }

    fun startNewTrip() {
        savedThisRun = false
        currentInput = ControlInputState(gear = Gear.DRIVE)
        simulation.resetWorld(GamePhase.DRIVING)
        publishHudSnapshot(force = true)
    }

    fun pauseTrip() {
        if (simulation.phase == GamePhase.DRIVING) {
            simulation.phase = GamePhase.PAUSED
            clearMomentaryInputs()
            publishHudSnapshot(force = true)
        }
    }

    fun resumeTrip() {
        if (simulation.phase == GamePhase.PAUSED) {
            simulation.phase = GamePhase.DRIVING
            publishHudSnapshot(force = true)
        }
    }

    fun returnToMainMenu() {
        saveRecordsIfNeeded()
        clearMomentaryInputs()
        simulation.resetWorld(GamePhase.MAIN_MENU)
        publishHudSnapshot(force = true)
    }

    fun onSteerLeftChanged(pressed: Boolean) {
        currentInput = currentInput.copy(steerLeft = pressed)
    }

    fun onSteerRightChanged(pressed: Boolean) {
        currentInput = currentInput.copy(steerRight = pressed)
    }

    fun onGasChanged(pressed: Boolean) {
        currentInput = currentInput.copy(gasPressed = pressed)
    }

    fun onBrakeChanged(pressed: Boolean) {
        currentInput = currentInput.copy(brakePressed = pressed)
    }

    fun onTiltUpdate(tiltSteer: Float) {
        currentInput = currentInput.copy(tiltSteer = tiltSteer.coerceIn(-1f, 1f))
    }

    fun onGearSelected(gear: Gear) {
        if (currentInput.gear != gear) {
            currentInput = currentInput.copy(gear = gear)
            audioEngine.playGearShift()
            publishHudSnapshot(force = true)
        }
    }

    fun toggleRightBlinker() {
        currentInput = currentInput.copy(rightBlinker = !currentInput.rightBlinker)
        audioEngine.playBlinkerTick()
        publishHudSnapshot(force = true)
    }

    fun refuelAtStation() {
        if (simulation.tryRefuel(audioCallbacks)) {
            publishHudSnapshot(force = true)
        }
    }

    fun cycleRadioStation() {
        val all = RadioStation.entries
        val current = records.value.radioStation
        val next = all[(current.ordinal + 1) % all.size]
        viewModelScope.launch {
            prefsRepo.setRadioStation(next)
        }
    }

    fun toggleMute() {
        val next = !records.value.isMuted
        viewModelScope.launch {
            prefsRepo.setMuted(next)
        }
    }

    fun toggleSteeringMode() {
        val next = if (records.value.steeringMode == SteeringMode.BUTTONS) {
            SteeringMode.TILT
        } else {
            SteeringMode.BUTTONS
        }
        viewModelScope.launch {
            prefsRepo.setSteeringMode(next)
        }
    }

    fun onRenderFrameSynced() {
        val rec = records.value
        audioEngine.updateTelemetry(
            gamePhase = simulation.phase,
            speed = simulation.speed,
            gas = currentInput.gasPressed,
            currentGear = currentInput.gear,
            radioStation = rec.radioStation,
            muted = rec.isMuted,
        )

        if (simulation.phase == GamePhase.GAME_OVER && lastFramePhase != GamePhase.GAME_OVER) {
            publishHudSnapshot(force = true)
            saveRecordsIfNeeded()
        } else {
            hudTickCounter++
            if (hudTickCounter >= 3) {
                hudTickCounter = 0
                publishHudSnapshot(force = false)
            }
        }
        lastFramePhase = simulation.phase
    }

    private fun saveRecordsIfNeeded() {
        if (savedThisRun) return
        val distKm = simulation.distanceMeters / 1000f
        if (distKm > 0.01f || simulation.moneyDollars > 25) {
            savedThisRun = true
            val cash = simulation.moneyDollars
            viewModelScope.launch {
                prefsRepo.saveRunRecords(distKm, cash)
            }
        }
    }

    private fun publishHudSnapshot(force: Boolean) {
        val rec = records.value
        val snapshot = simulation.buildHudSnapshot(
            input = currentInput,
            bestDistanceKm = rec.bestDistanceKm,
            bestCashDollars = rec.bestCashDollars,
        )
        if (force || _hudState.value != snapshot) {
            _hudState.value = snapshot
        }
    }

    private fun clearMomentaryInputs() {
        currentInput = currentInput.copy(
            steerLeft = false,
            steerRight = false,
            gasPressed = false,
            brakePressed = false,
            tiltSteer = 0f,
        )
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }
}
