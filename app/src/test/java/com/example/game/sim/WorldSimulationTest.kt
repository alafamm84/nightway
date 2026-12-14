package com.example.game.sim

import com.example.game.model.ControlInputState
import com.example.game.model.GameOverReason
import com.example.game.model.GamePhase
import com.example.game.model.Gear
import com.example.game.model.SteeringMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WorldSimulationTest {

    @Test
    fun drivingConsumesFuelAndEarnsMoney() {
        val sim = WorldSimulation()
        sim.resetWorld(GamePhase.DRIVING)
        val input = ControlInputState(gasPressed = true, gear = Gear.DRIVE)

        repeat(400) {
            // Clear traffic ahead for clean open-road fuel & cash test
            for (c in sim.trafficPool) c.active = false
            sim.update(0.03f, input, SteeringMode.BUTTONS, null)
        }

        assertTrue("Expected distance > 150m, got ${sim.distanceMeters}", sim.distanceMeters > 150f)
        assertTrue("Expected fuel < 1.0f, got ${sim.fuel}", sim.fuel < 1.0f)
        assertTrue("Expected money > 25, got ${sim.moneyDollars}", sim.moneyDollars > 25)
    }

    @Test
    fun gasStationSpawnsAndAllowsRefuelWhenStoppedInBay() {
        val sim = WorldSimulation()
        sim.resetWorld(GamePhase.DRIVING)
        val input = ControlInputState(gasPressed = true, gear = Gear.OVERDRIVE)

        var steps = 0
        while (steps < 900 && sim.findNearestActiveStation() == null) {
            for (c in sim.trafficPool) c.active = false
            sim.update(0.03f, input, SteeringMode.BUTTONS, null)
            steps++
        }

        val station = sim.findNearestActiveStation()
        assertNotNull("Expected gas station to spawn", station)

        sim.playerX = 11.5f
        sim.playerZ = station!!.zStationCenter
        sim.speed = 0.5f
        sim.fuel = 0.35f
        val cashBefore = sim.moneyDollars

        val refueled = sim.tryRefuel(null)
        assertTrue("Expected refuel to succeed inside gas bay", refueled)
        assertTrue("Expected fuel to be replenished", sim.fuel > 0.9f)
        assertTrue("Expected cash to decrease", sim.moneyDollars < cashBefore)
    }

    @Test
    fun trafficCollisionReducesIntegrityAndTriggersGameOverOnThreeHits() {
        val sim = WorldSimulation()
        sim.resetWorld(GamePhase.DRIVING)
        sim.speed = 25f
        var crashCount = 0
        val callbacks = object : SimulationAudioCallbacks {
            override fun onCrash() { crashCount++ }
            override fun onRefuel() {}
            override fun onBlinkerTick() {}
        }

        // Trigger 3 separated collisions respecting invulnerability window
        repeat(3) {
            val car = sim.trafficPool.first()
            car.active = true
            car.x = sim.playerX
            car.z = sim.playerZ - 1f
            car.isOncoming = false
            car.speed = 10f
            sim.update(0.03f, ControlInputState(gasPressed = true, gear = Gear.DRIVE), SteeringMode.BUTTONS, callbacks)
            // Advance past 1.6s invulnerability window
            repeat(60) {
                for (c in sim.trafficPool) c.active = false
                sim.update(0.03f, ControlInputState(gasPressed = true, gear = Gear.DRIVE), SteeringMode.BUTTONS, callbacks)
            }
        }

        assertTrue("Expected 3 crashes, got $crashCount", crashCount == 3)
        assertEquals(0, sim.integrity)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
        assertEquals(GameOverReason.ENGINE_STALLED, sim.gameOverReason)
        assertTrue("Expected cash reduced by collisions", abs(25 - sim.moneyDollars) > 0)
    }

    @Test
    fun runningOutOfFuelAndStoppingEndsTrip() {
        val sim = WorldSimulation()
        sim.resetWorld(GamePhase.DRIVING)
        sim.fuel = 0f
        sim.speed = 0.2f

        sim.update(0.03f, ControlInputState(gear = Gear.DRIVE), SteeringMode.BUTTONS, null)

        assertEquals(GamePhase.GAME_OVER, sim.phase)
        assertEquals(GameOverReason.OUT_OF_FUEL, sim.gameOverReason)
    }
}
