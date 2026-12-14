package com.example.game.sim

import com.example.game.model.ControlInputState
import com.example.game.model.GameOverReason
import com.example.game.model.GamePhase
import com.example.game.model.Gear
import com.example.game.model.HudSnapshot
import com.example.game.model.SteeringMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class RoadSegmentSlot {
    var zStart: Float = 0f
    var hasTrees: Boolean = false
    var isExitApron: Boolean = false
}

class TrafficCarSlot {
    var active: Boolean = false
    var x: Float = 0f
    var z: Float = 0f
    var speed: Float = 0f
    var isOncoming: Boolean = false
    var colorR: Float = 0.6f
    var colorG: Float = 0.6f
    var colorB: Float = 0.7f
}

class StreetLightSlot {
    var active: Boolean = false
    var x: Float = 9.8f
    var z: Float = 0f
    var sideSign: Float = 1f
    var flickers: Boolean = false
    var flickerPhase: Float = 0f
}

class EerieEventSlot {
    var active: Boolean = false
    var x: Float = 0f
    var z: Float = 0f
}

class GasStationSlot {
    var active: Boolean = false
    var zSign: Float = 0f
    var zBayStart: Float = 0f
    var zStationCenter: Float = 0f
    var zBayEnd: Float = 0f
    var refueledThisStop: Boolean = false
}

interface SimulationAudioCallbacks {
    fun onCrash()
    fun onRefuel()
    fun onBlinkerTick()
}

class WorldSimulation {

    companion object {
        const val SEGMENT_LENGTH = 12f
        const val ROAD_POOL_SIZE = 24
        const val TRAFFIC_POOL_SIZE = 14
        const val LIGHT_POOL_SIZE = 10
        const val EERIE_POOL_SIZE = 3
        const val STATION_POOL_SIZE = 2

        private val ONCOMING_LANES = floatArrayOf(-5.9f, -2.1f)
        private val SAME_DIR_LANES = floatArrayOf(2.1f, 5.9f)
        private val CAR_PALETTE = arrayOf(
            floatArrayOf(0.75f, 0.25f, 0.25f),
            floatArrayOf(0.28f, 0.44f, 0.68f),
            floatArrayOf(0.68f, 0.65f, 0.56f),
            floatArrayOf(0.24f, 0.48f, 0.38f),
            floatArrayOf(0.55f, 0.58f, 0.65f),
            floatArrayOf(0.76f, 0.58f, 0.24f),
        )
    }

    // Object Pools
    val roadPool = Array(ROAD_POOL_SIZE) { RoadSegmentSlot() }
    val trafficPool = Array(TRAFFIC_POOL_SIZE) { TrafficCarSlot() }
    val lightPool = Array(LIGHT_POOL_SIZE) { StreetLightSlot() }
    val eeriePool = Array(EERIE_POOL_SIZE) { EerieEventSlot() }
    val stationPool = Array(STATION_POOL_SIZE) { GasStationSlot() }

    private val rng = Random(9411)

    // Player physics & state
    var phase: GamePhase = GamePhase.MAIN_MENU
    var playerX: Float = 2.1f
    var playerZ: Float = 0f
    var speed: Float = 0f // positive = moving forward (-Z)
    var lateralVelocity: Float = 0f
    var steeringWheelAngle: Float = 0f // radians, positive = left
    var cameraRoll: Float = 0f
    var cameraShake: Float = 0f
    var crashFlash: Float = 0f
    var refuelFlash: Float = 0f
    var trinketAngle: Float = 0f
    var trinketAngularVel: Float = 0f
    var dashBobbleOffset: Float = 0f

    var curvatureX: Float = 0f
    var curvatureY: Float = 0f
    var worldTime: Float = 0f

    var fuel: Float = 1f
    var moneyDollars: Int = 25
    var distanceMeters: Float = 0f
    private var nextDollarMilestoneMeters: Float = 110f
    private var invulnTimer: Float = 0f
    var integrity: Int = 3
    val maxIntegrity: Int = 3
    var nightMinutesFromStart: Float = 0f // 0 = 11:00 PM, 240 = 3:00 AM

    var gameOverReason: GameOverReason? = null
    private var refuelNoticeText: String? = null
    private var refuelNoticeTimer: Float = 0f

    private var nextStationAtMeters: Float = 720f
    private var activeTrafficTimer: Float = 0f
    private var nextLightZ: Float = -48f
    private var nextEerieMeters: Float = 380f
    private var blinkerTimer: Float = 0f
    var blinkerPhaseOn: Boolean = false

    // Nearest car behind player for rearview mirror glow
    var carBehindClose: Boolean = false

    // Atmosphere colors updated smoothly by night clock
    var skyR = 0.03f; var skyG = 0.05f; var skyB = 0.12f
    var fogR = 0.05f; var fogG = 0.08f; var fogB = 0.16f
    var ambientLevel = 0.25f

    private var frontSegmentZ: Float = 0f

    init {
        resetWorld(GamePhase.MAIN_MENU)
    }

    fun resetWorld(targetPhase: GamePhase) {
        phase = targetPhase
        playerX = 2.1f
        playerZ = 0f
        speed = if (targetPhase == GamePhase.MAIN_MENU) 18f else 0f
        lateralVelocity = 0f
        steeringWheelAngle = 0f
        cameraRoll = 0f
        cameraShake = 0f
        crashFlash = 0f
        refuelFlash = 0f
        trinketAngle = 0f
        trinketAngularVel = 0f
        dashBobbleOffset = 0f
        curvatureX = 0f
        curvatureY = 0f

        fuel = 1f
        moneyDollars = 25
        distanceMeters = 0f
        nextDollarMilestoneMeters = 110f
        invulnTimer = 0f
        integrity = maxIntegrity
        nightMinutesFromStart = 0f
        gameOverReason = null
        refuelNoticeText = null
        refuelNoticeTimer = 0f
        nextStationAtMeters = 680f
        activeTrafficTimer = 0.6f
        nextLightZ = -48f
        nextEerieMeters = 360f
        blinkerTimer = 0f
        blinkerPhaseOn = false

        // Initialize pooled road segments from z = +24 down to -264
        for (i in 0 until ROAD_POOL_SIZE) {
            val seg = roadPool[i]
            seg.zStart = 24f - i * SEGMENT_LENGTH
            seg.hasTrees = (i % 2 == 0)
            seg.isExitApron = false
        }
        frontSegmentZ = 24f - (ROAD_POOL_SIZE - 1) * SEGMENT_LENGTH

        for (c in trafficPool) c.active = false
        for (l in lightPool) l.active = false
        for (e in eeriePool) e.active = false
        for (s in stationPool) s.active = false

        // Seed 3 initial streetlights & 2 distant cars for atmospheric first view
        for (i in 0 until 4) {
            spawnStreetLight(-54f - i * 64f)
        }
        spawnTrafficCar(isOncoming = true, initialZ = -135f)
        spawnTrafficCar(isOncoming = false, initialZ = -105f)
    }

    fun update(
        dt: Float,
        input: ControlInputState,
        steeringMode: SteeringMode,
        audioCallbacks: SimulationAudioCallbacks?,
    ) {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        worldTime += clampedDt

        if (phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER) {
            crashFlash = (crashFlash - clampedDt * 2.2f).coerceAtLeast(0f)
            refuelFlash = (refuelFlash - clampedDt * 2.0f).coerceAtLeast(0f)
            return
        }

        // Main menu runs a peaceful autopilot cruise on the highway
        if (phase == GamePhase.MAIN_MENU) {
            speed += (21f - speed) * clampedDt * 2.0f
            playerX += (2.1f - playerX) * clampedDt * 2.0f
            val moveDz = speed * clampedDt
            playerZ -= moveDz
            curvatureX = sin(worldTime * 0.18f) * 0.65f
            curvatureY = cos(worldTime * 0.13f) * 0.35f
            trinketAngle = sin(worldTime * 1.9f) * 0.06f
            recycleRoadAndProps(moveDz)
            updateTraffic(clampedDt, allowCollisions = false, audioCallbacks = null)
            updateAtmosphere()
            return
        }

        // Active DRIVING phase
        crashFlash = (crashFlash - clampedDt * 2.6f).coerceAtLeast(0f)
        refuelFlash = (refuelFlash - clampedDt * 2.2f).coerceAtLeast(0f)
        cameraShake = (cameraShake - clampedDt * 3.0f).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer -= clampedDt
        if (refuelNoticeTimer > 0f) {
            refuelNoticeTimer -= clampedDt
            if (refuelNoticeTimer <= 0f) refuelNoticeText = null
        }

        // Blinker tick
        if (input.rightBlinker) {
            blinkerTimer += clampedDt
            if (blinkerTimer >= 0.42f) {
                blinkerTimer = 0f
                blinkerPhaseOn = !blinkerPhaseOn
                audioCallbacks?.onBlinkerTick()
            }
        } else {
            blinkerTimer = 0f
            blinkerPhaseOn = false
        }

        // Steering input
        val rawSteer = when (steeringMode) {
            SteeringMode.BUTTONS -> {
                var s = 0f
                if (input.steerLeft) s += 1f
                if (input.steerRight) s -= 1f
                s
            }
            SteeringMode.TILT -> input.tiltSteer.coerceIn(-1f, 1f)
        }

        val targetWheelAngle = rawSteer * 0.95f
        steeringWheelAngle += (targetWheelAngle - steeringWheelAngle) * (clampedDt * 9f).coerceAtMost(1f)

        // Longitudinal acceleration based on gear & fuel
        val hasFuel = fuel > 0.0005f
        val (maxForward, accelRate, fuelFactor) = when (input.gear) {
            Gear.REVERSE -> Triple(0f, 10f, 0.9f)
            Gear.NEUTRAL -> Triple(0f, 0f, 0.18f)
            Gear.DRIVE -> Triple(34f, 13.5f, 1.0f)
            Gear.OVERDRIVE -> Triple(46f, 11.5f, 1.28f)
        }

        if (input.brakePressed) {
            if (speed > 0.2f) {
                speed = (speed - 28f * clampedDt).coerceAtLeast(0f)
            } else if (speed < -0.2f) {
                speed = (speed + 24f * clampedDt).coerceAtMost(0f)
            } else {
                speed = 0f
            }
        } else if (input.gasPressed && hasFuel) {
            when (input.gear) {
                Gear.REVERSE -> {
                    speed = (speed - 11f * clampedDt).coerceAtLeast(-14f)
                }
                Gear.NEUTRAL -> {
                    // Revs engine slightly in neutral while coasting
                    speed *= (1f - 0.18f * clampedDt).coerceAtLeast(0f)
                }
                Gear.DRIVE, Gear.OVERDRIVE -> {
                    if (speed < maxForward) {
                        speed = (speed + accelRate * clampedDt).coerceAtMost(maxForward)
                    } else {
                        speed = (speed - 5f * clampedDt).coerceAtLeast(maxForward)
                    }
                }
            }
        } else {
            // Engine braking / rolling drag
            val drag = if (input.gear == Gear.NEUTRAL) 0.14f else 0.38f
            speed -= speed * drag * clampedDt
            if (abs(speed) < 0.15f && !input.gasPressed) speed = 0f
        }

        // Fuel consumption
        if (hasFuel) {
            val throttleBurn = if (input.gasPressed && input.gear != Gear.NEUTRAL) 0.0085f else 0.0014f
            val speedBurn = abs(speed) * 0.00018f
            fuel = (fuel - (throttleBurn + speedBurn) * fuelFactor * clampedDt).coerceAtLeast(0f)
        }

        // Lateral steering responsiveness scales with speed
        val steerAuthority = (abs(speed) / 14f).coerceIn(0f, 1.25f)
        val directionSign = if (speed >= -0.1f) 1f else -1f
        val targetLatVel = -steeringWheelAngle * 8.2f * steerAuthority * directionSign
        lateralVelocity += (targetLatVel - lateralVelocity) * (clampedDt * 8f).coerceAtMost(1f)
        playerX += lateralVelocity * clampedDt

        // Road boundaries (wider when alongside an active gas station exit bay)
        val inExitZone = isPlayerInExitRoadZone()
        val minX = -7.25f
        val maxX = if (inExitZone) 14.3f else 7.25f
        if (playerX < minX) {
            playerX = minX
            lateralVelocity = 0f
            if (abs(speed) > 8f) cameraShake = maxOf(cameraShake, 0.25f)
        } else if (playerX > maxX) {
            playerX = maxX
            lateralVelocity = 0f
            if (abs(speed) > 8f) cameraShake = maxOf(cameraShake, 0.25f)
        }

        // Advance world along -Z
        val moveDz = speed * clampedDt
        playerZ -= moveDz
        if (moveDz > 0f) {
            distanceMeters += moveDz
            while (distanceMeters >= nextDollarMilestoneMeters) {
                moneyDollars += 1
                nextDollarMilestoneMeters += 110f
            }
        }

        // Night clock advances ~1 in-game minute per second (11:00 PM -> 3:00 AM over ~4 mins)
        nightMinutesFromStart += clampedDt * 1.05f
        updateAtmosphere()

        // Smooth procedural road curves & gentle hills
        val curvePhase = distanceMeters * 0.0022f
        val targetCurveX = sin(curvePhase) * 0.95f + sin(curvePhase * 0.43f) * 0.45f
        val targetCurveY = cos(distanceMeters * 0.0017f) * 0.55f
        curvatureX += (targetCurveX - curvatureX) * clampedDt * 1.5f
        curvatureY += (targetCurveY - curvatureY) * clampedDt * 1.5f

        // Camera roll & hanging trinket spring physics
        val targetRoll = -lateralVelocity * 0.011f
        cameraRoll += (targetRoll - cameraRoll) * (clampedDt * 7f).coerceAtMost(1f)

        val accelLateral = -lateralVelocity * 0.24f
        val springForce = -18f * trinketAngle - 3.2f * trinketAngularVel + accelLateral
        trinketAngularVel += springForce * clampedDt
        trinketAngle = (trinketAngle + trinketAngularVel * clampedDt).coerceIn(-0.48f, 0.48f)
        dashBobbleOffset += ((-lateralVelocity * 0.0035f) - dashBobbleOffset) * (clampedDt * 10f).coerceAtMost(1f)

        // Recycle road, spawn exits/stations, streetlights, eerie events, traffic
        if (moveDz > 0f) {
            recycleRoadAndProps(moveDz)
            maybeSpawnGasStation()
            maybeSpawnEerieEvent()
        }
        updateTraffic(clampedDt, allowCollisions = true, audioCallbacks = audioCallbacks)

        // Check stranded out-of-fuel condition
        val station = findNearestActiveStation()
        val atPump = station != null && playerX > 8.6f && playerZ <= station.zBayStart && playerZ >= station.zBayEnd
        val canAffordAnyFuel = moneyDollars >= 1
        if (!hasFuel && abs(speed) < 0.7f && !(atPump && canAffordAnyFuel)) {
            phase = GamePhase.GAME_OVER
            gameOverReason = GameOverReason.OUT_OF_FUEL
        }
    }

    private fun isPlayerInExitRoadZone(): Boolean {
        for (s in stationPool) {
            if (s.active && playerZ <= s.zBayStart + 6f && playerZ >= s.zBayEnd - 6f) {
                return true
            }
        }
        return false
    }

    private fun recycleRoadAndProps(moveDz: Float) {
        // Recycle any segment behind camera (zStart > playerZ + 24)
        for (i in 0 until ROAD_POOL_SIZE) {
            val seg = roadPool[i]
            if (seg.zStart - SEGMENT_LENGTH > playerZ + 22f) {
                frontSegmentZ -= SEGMENT_LENGTH
                seg.zStart = frontSegmentZ
                seg.hasTrees = rng.nextFloat() < 0.55f
                seg.isExitApron = isInAnyStationBay(seg.zStart)
            }
        }

        // Recycle streetlights
        for (l in lightPool) {
            if (l.active && l.z > playerZ + 22f) {
                l.active = false
            }
        }
        if (nextLightZ > playerZ - 230f) {
            spawnStreetLight(nextLightZ)
            nextLightZ -= 56f + rng.nextFloat() * 24f
        }

        // Recycle stations
        for (s in stationPool) {
            if (s.active && s.zBayEnd > playerZ + 32f) {
                s.active = false
            }
        }

        // Recycle eerie events
        for (e in eeriePool) {
            if (e.active && e.z > playerZ + 20f) {
                e.active = false
            }
        }
    }

    private fun isInAnyStationBay(zStart: Float): Boolean {
        for (s in stationPool) {
            if (s.active && zStart <= s.zBayStart && zStart >= s.zBayEnd) {
                return true
            }
        }
        return false
    }

    private fun maybeSpawnGasStation() {
        val urgencyMeters = if (fuel < 0.28f) 260f else nextStationAtMeters
        if (distanceMeters < urgencyMeters) return

        // Avoid overlapping an already-active station
        for (s in stationPool) {
            if (s.active) return
        }

        val slot = stationPool.firstOrNull { !it.active } ?: return
        val signZ = playerZ - 230f
        val bayStart = signZ - 54f
        val bayEnd = bayStart - 60f

        slot.active = true
        slot.zSign = signZ
        slot.zBayStart = bayStart
        slot.zBayEnd = bayEnd
        slot.zStationCenter = bayStart - 20f
        slot.refueledThisStop = false

        // Mark any already-placed road segments overlapping the bay
        for (seg in roadPool) {
            if (seg.zStart <= bayStart && seg.zStart >= bayEnd) {
                seg.isExitApron = true
            }
        }

        nextStationAtMeters = distanceMeters + 820f
    }

    private fun spawnStreetLight(zPos: Float) {
        val slot = lightPool.firstOrNull { !it.active } ?: return
        // Skip spawning right on top of a gas station bay
        for (s in stationPool) {
            if (s.active && zPos <= s.zBayStart + 10f && zPos >= s.zBayEnd - 10f) return
        }
        slot.active = true
        slot.z = zPos
        slot.sideSign = if (rng.nextBoolean()) 1f else -1f
        slot.x = slot.sideSign * 9.8f
        slot.flickers = rng.nextFloat() < 0.22f
        slot.flickerPhase = rng.nextFloat() * 20f
    }

    private fun maybeSpawnEerieEvent() {
        if (distanceMeters < nextEerieMeters) return
        val slot = eeriePool.firstOrNull { !it.active } ?: return
        val zPos = playerZ - 190f
        for (s in stationPool) {
            if (s.active && zPos <= s.zBayStart + 14f && zPos >= s.zBayEnd - 14f) return
        }
        slot.active = true
        slot.z = zPos
        slot.x = if (rng.nextBoolean()) 9.9f else -9.9f
        nextEerieMeters = distanceMeters + 420f + rng.nextFloat() * 420f
    }

    private fun updateTraffic(
        dt: Float,
        allowCollisions: Boolean,
        audioCallbacks: SimulationAudioCallbacks?,
    ) {
        activeTrafficTimer -= dt
        if (activeTrafficTimer <= 0f) {
            activeTrafficTimer = if (phase == GamePhase.MAIN_MENU) 1.35f else (0.95f + rng.nextFloat() * 1.15f)
            val oncoming = rng.nextFloat() < 0.52f
            spawnTrafficCar(isOncoming = oncoming, initialZ = playerZ - 245f)
        }

        var closeBehind = false
        for (c in trafficPool) {
            if (!c.active) continue
            // Oncoming cars move toward +Z (+speed), same-direction cars move toward -Z (-speed)
            if (c.isOncoming) {
                c.z += c.speed * dt
            } else {
                c.z -= c.speed * dt
            }

            if (c.z > playerZ + 1.5f && c.z < playerZ + 38f) {
                closeBehind = true
            }

            // Despawn if far behind or far ahead
            if (c.z > playerZ + 44f || c.z < playerZ - 290f) {
                c.active = false
                continue
            }

            // AABB collision check with player car
            if (allowCollisions && invulnTimer <= 0f) {
                val dx = abs(c.x - playerX)
                val dz = abs(c.z - playerZ)
                if (dx < 1.65f && dz < 3.4f) {
                    invulnTimer = 1.6f
                    crashFlash = 1.0f
                    cameraShake = 1.0f
                    speed *= 0.35f
                    moneyDollars = (moneyDollars - 8).coerceAtLeast(0)
                    integrity = (integrity - 1).coerceAtLeast(0)
                    // Nudge colliding car aside so player isn't trapped
                    c.z += if (c.isOncoming) 14f else -14f
                    audioCallbacks?.onCrash()
                    if (integrity <= 0) {
                        phase = GamePhase.GAME_OVER
                        gameOverReason = GameOverReason.ENGINE_STALLED
                    }
                }
            }
        }
        carBehindClose = closeBehind
    }

    private fun spawnTrafficCar(isOncoming: Boolean, initialZ: Float) {
        val slot = trafficPool.firstOrNull { !it.active } ?: return
        val laneX = if (isOncoming) {
            ONCOMING_LANES[rng.nextInt(ONCOMING_LANES.size)]
        } else {
            SAME_DIR_LANES[rng.nextInt(SAME_DIR_LANES.size)]
        }

        // Check spacing with existing cars in the same lane
        for (other in trafficPool) {
            if (other.active && abs(other.x - laneX) < 1.5f && abs(other.z - initialZ) < 36f) {
                return
            }
        }

        val color = CAR_PALETTE[rng.nextInt(CAR_PALETTE.size)]
        slot.active = true
        slot.isOncoming = isOncoming
        slot.x = laneX
        slot.z = initialZ
        slot.speed = if (isOncoming) (18f + rng.nextFloat() * 10f) else (13f + rng.nextFloat() * 9f)
        slot.colorR = color[0]
        slot.colorG = color[1]
        slot.colorB = color[2]
    }

    private fun updateAtmosphere() {
        // 0..240 minutes: 11 PM -> 3 AM
        val progress = ((nightMinutesFromStart % 240f) / 240f).coerceIn(0f, 1f)
        // Slightly deeper & colder between 1 AM and 3 AM
        val midnightDip = sin(progress * Math.PI.toFloat())
        skyR = 0.025f - midnightDip * 0.008f
        skyG = 0.042f + midnightDip * 0.008f
        skyB = 0.115f + midnightDip * 0.025f

        fogR = 0.045f + midnightDip * 0.006f
        fogG = 0.072f + midnightDip * 0.012f
        fogB = 0.155f + midnightDip * 0.024f

        ambientLevel = 0.27f - midnightDip * 0.06f
    }

    fun findNearestActiveStation(): GasStationSlot? {
        var best: GasStationSlot? = null
        var bestDist = Float.MAX_VALUE
        for (s in stationPool) {
            if (!s.active) continue
            val d = abs(s.zStationCenter - playerZ)
            if (d < bestDist) {
                bestDist = d
                best = s
            }
        }
        return best
    }

    fun tryRefuel(audioCallbacks: SimulationAudioCallbacks?): Boolean {
        val station = findNearestActiveStation() ?: return false
        val inBay = playerX > 8.6f && playerZ <= station.zBayStart && playerZ >= station.zBayEnd
        if (!inBay || abs(speed) > 6.5f) return false

        val missingFuel = (1f - fuel).coerceAtLeast(0f)
        if (missingFuel < 0.04f) {
            refuelNoticeText = "TANK ALREADY FULL"
            refuelNoticeTimer = 2.0f
            return false
        }

        val fullCost = ((missingFuel * 14f).toInt()).coerceAtLeast(1)
        if (moneyDollars <= 0) {
            refuelNoticeText = "NO CASH"
            refuelNoticeTimer = 2.0f
            return false
        }

        val spent = minOf(moneyDollars, fullCost)
        val fuelAdded = if (spent == fullCost) missingFuel else (spent / 14f)
        moneyDollars -= spent
        fuel = (fuel + fuelAdded).coerceAtMost(1f)
        station.refueledThisStop = true
        refuelFlash = 0.7f
        refuelNoticeText = if (fuel >= 0.99f) "FILLED TANK (-$$spent)" else "PARTIAL FILL (-$$spent)"
        refuelNoticeTimer = 2.5f
        audioCallbacks?.onRefuel()
        return true
    }

    fun buildHudSnapshot(
        input: ControlInputState,
        bestDistanceKm: Float,
        bestCashDollars: Int,
    ): HudSnapshot {
        val station = findNearestActiveStation()
        var exitMeters: Int? = null
        var inGasBay = false
        var canRefuel = false
        var refuelCost = 0

        if (station != null) {
            val distToBay = (playerZ - station.zBayStart).toInt()
            if (distToBay in 5..240) {
                exitMeters = distToBay
            }
            inGasBay = playerX > 8.6f && playerZ <= station.zBayStart + 4f && playerZ >= station.zBayEnd - 2f
            if (inGasBay && abs(speed) <= 6.5f && fuel < 0.96f && moneyDollars > 0) {
                canRefuel = true
                val fullCost = ((1f - fuel) * 14f).toInt().coerceAtLeast(1)
                refuelCost = minOf(moneyDollars, fullCost)
            }
        }

        val totalMinutes = (23 * 60 + nightMinutesFromStart.toInt()) % (24 * 60)
        val hour24 = totalMinutes / 60
        val minute = totalMinutes % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val clockStr = "%d:%02d %s".format(hour12, minute, amPm)
        val distKm = distanceMeters / 1000f

        return HudSnapshot(
            phase = phase,
            speedKmh = abs((speed * 3.6f)).toInt(),
            fuelPercent = fuel,
            moneyDollars = moneyDollars,
            distanceKm = distKm,
            nightClockText = clockStr,
            gear = input.gear,
            integrity = integrity,
            maxIntegrity = maxIntegrity,
            exitDistanceMeters = exitMeters,
            inGasBay = inGasBay,
            canRefuel = canRefuel,
            refuelCostDollars = refuelCost,
            refuelNotice = refuelNoticeText,
            rightBlinkerOn = input.rightBlinker,
            blinkerPhaseOn = blinkerPhaseOn,
            gameOverReason = gameOverReason,
            isNewBestDistance = phase == GamePhase.GAME_OVER && distKm > bestDistanceKm && distKm > 0.05f,
            isNewBestCash = phase == GamePhase.GAME_OVER && moneyDollars > bestCashDollars,
        )
    }
}
