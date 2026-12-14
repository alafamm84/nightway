package com.example.game.model

enum class GamePhase {
    MAIN_MENU,
    DRIVING,
    PAUSED,
    GAME_OVER,
}

enum class Gear(val label: String) {
    REVERSE("R"),
    NEUTRAL("N"),
    DRIVE("D"),
    OVERDRIVE("OD"),
}

enum class SteeringMode {
    BUTTONS,
    TILT,
}

enum class RadioStation(val freq: String, val title: String) {
    LOFI("88.5", "MIDNIGHT LO-FI"),
    SYNTH("94.2", "OUTRUN SYNTH"),
    DRIFT("101.7", "NIGHT DRIFT"),
    OFF("OFF", "STATIC / OFF"),
}

enum class GameOverReason {
    OUT_OF_FUEL,
    ENGINE_STALLED,
}

data class ControlInputState(
    val steerLeft: Boolean = false,
    val steerRight: Boolean = false,
    val gasPressed: Boolean = false,
    val brakePressed: Boolean = false,
    val tiltSteer: Float = 0f,
    val gear: Gear = Gear.DRIVE,
    val rightBlinker: Boolean = false,
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.MAIN_MENU,
    val speedKmh: Int = 0,
    val fuelPercent: Float = 1f,
    val moneyDollars: Int = 25,
    val distanceKm: Float = 0f,
    val nightClockText: String = "11:00 PM",
    val gear: Gear = Gear.DRIVE,
    val integrity: Int = 3,
    val maxIntegrity: Int = 3,
    val exitDistanceMeters: Int? = null,
    val inGasBay: Boolean = false,
    val canRefuel: Boolean = false,
    val refuelCostDollars: Int = 0,
    val refuelNotice: String? = null,
    val rightBlinkerOn: Boolean = false,
    val blinkerPhaseOn: Boolean = false,
    val gameOverReason: GameOverReason? = null,
    val isNewBestDistance: Boolean = false,
    val isNewBestCash: Boolean = false,
)

data class PersistentRecords(
    val bestDistanceKm: Float = 0f,
    val bestCashDollars: Int = 0,
    val steeringMode: SteeringMode = SteeringMode.BUTTONS,
    val radioStation: RadioStation = RadioStation.LOFI,
    val isMuted: Boolean = false,
)
