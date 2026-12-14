package com.example.game.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.ControlInputState
import com.example.game.model.GamePhase
import com.example.game.model.SteeringMode
import com.example.game.sim.SimulationAudioCallbacks
import com.example.game.sim.WorldSimulation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.sin

class NightwayRenderer(
    private val simulation: WorldSimulation,
    private val inputProvider: () -> ControlInputState,
    private val steeringModeProvider: () -> SteeringMode,
    private val audioCallbacks: SimulationAudioCallbacks,
    private val onFrameSynced: () -> Unit,
) : GLSurfaceView.Renderer {

    companion object {
        const val LOW_RES_WIDTH = 320
        const val LOW_RES_HEIGHT = 180
    }

    private var screenWidth = 1280
    private var screenHeight = 720

    private var sceneProgram = 0
    private var postProgram = 0
    private var meshes: MeshLibrary? = null

    private var fboId = 0
    private var fboTextureId = 0
    private var depthRboId = 0
    private var quadVao = 0
    private var quadVbo = 0

    // Uniform locations - Scene
    private var uModel = 0
    private var uViewProj = 0
    private var uCamPos = 0
    private var uCurvatureX = 0
    private var uCurvatureY = 0
    private var uApplyCurve = 0
    private var uSnapVertices = 0
    private var uColorTint = 0
    private var uEmissive = 0
    private var uHeadlightPosL = 0
    private var uHeadlightPosR = 0
    private var uHeadlightDir = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uAmbientLevel = 0
    private var uPointLightPos = 0
    private var uPointLightColor = 0
    private var uPointLightIntensity = 0
    private var uHeadlightPower = 0

    // Uniform locations - Post
    private var uSceneTex = 0
    private var uTime = 0
    private var uFlashColor = 0
    private var uFlashAmount = 0
    private var uLowFuelPulse = 0

    // Pre-allocated matrices to avoid GC pressure at 60 FPS
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val cockpitViewMatrix = FloatArray(16)
    private val cockpitViewProjMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        sceneProgram = ShaderPrograms.buildProgram(
            ShaderPrograms.SCENE_VERTEX_SHADER,
            ShaderPrograms.SCENE_FRAGMENT_SHADER,
        )
        postProgram = ShaderPrograms.buildProgram(
            ShaderPrograms.POST_VERTEX_SHADER,
            ShaderPrograms.POST_FRAGMENT_SHADER,
        )

        cacheUniformLocations()
        meshes = MeshLibrary()
        setupLowResFramebuffer()
        setupFullscreenQuad()

        Matrix.perspectiveM(projMatrix, 0, 62f, LOW_RES_WIDTH.toFloat() / LOW_RES_HEIGHT.toFloat(), 0.08f, 360f)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        val input = inputProvider()
        val steeringMode = steeringModeProvider()
        simulation.update(dt, input, steeringMode, audioCallbacks)
        onFrameSynced()

        renderWorldToLowResFbo()
        renderPostProcessToScreen()
    }

    private fun renderWorldToLowResFbo() {
        val lib = meshes ?: return

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, LOW_RES_WIDTH, LOW_RES_HEIGHT)
        GLES30.glClearColor(simulation.skyR, simulation.skyG, simulation.skyB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        GLES30.glUseProgram(sceneProgram)

        // Subtle engine idle + speed camera vibration
        val speedNorm = (abs(simulation.speed) / 42f).coerceIn(0f, 1f)
        val idleVib = sin(simulation.worldTime * 46f) * 0.0022f
        val speedBounce = sin(simulation.worldTime * (12f + speedNorm * 16f)) * 0.012f * speedNorm
        val shakeX = sin(simulation.worldTime * 87f) * 0.045f * simulation.cameraShake
        val shakeY = sin(simulation.worldTime * 113f) * 0.040f * simulation.cameraShake

        val camX = simulation.playerX - 0.24f + shakeX
        val camY = 1.24f + idleVib + speedBounce + shakeY
        val camZ = simulation.playerZ

        val lookX = camX + simulation.curvatureX * 0.45f
        val lookY = 1.12f + speedBounce * 0.4f + simulation.curvatureY * 0.22f
        val lookZ = camZ - 38f

        val rollSin = sin(simulation.cameraRoll)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, rollSin, 1f, 0f)
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        GLES30.glUniform3f(uCamPos, camX, camY, camZ)
        GLES30.glUniform1f(uCurvatureX, simulation.curvatureX)
        GLES30.glUniform1f(uCurvatureY, simulation.curvatureY)
        GLES30.glUniform3f(uFogColor, simulation.fogR, simulation.fogG, simulation.fogB)
        GLES30.glUniform1f(uFogDensity, 0.0068f)
        GLES30.glUniform1f(uAmbientLevel, simulation.ambientLevel)

        // Headlights mounted ahead of player car
        val hlZ = simulation.playerZ - 1.9f
        GLES30.glUniform3f(uHeadlightPosL, simulation.playerX - 0.68f, 0.76f, hlZ)
        GLES30.glUniform3f(uHeadlightPosR, simulation.playerX + 0.68f, 0.76f, hlZ)
        val dirX = -sin(simulation.steeringWheelAngle) * 0.22f + simulation.curvatureX * 0.08f
        GLES30.glUniform3f(uHeadlightDir, dirX, -0.065f, -1f)
        val hlPower = if (simulation.phase == GamePhase.GAME_OVER && simulation.fuel <= 0f) 0.35f else 1.0f
        GLES30.glUniform1f(uHeadlightPower, hlPower)

        // Find nearest active point light (gas station canopy or streetlight)
        setupNearestPointLight()

        // 1. Sky backdrop: stars, full moon, distant city skyline (no depth write, no curve)
        GLES30.glDepthMask(false)
        GLES30.glUniform1i(uApplyCurve, 0)
        GLES30.glUniform1i(uSnapVertices, 0)

        // Stars
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, 0f, camZ)
        drawMesh(lib.starField, 1f, 1f, 1f, 1.0f)

        // Full Moon
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX + 46f + simulation.curvatureX * 14f, 48f, camZ - 245f)
        drawMesh(lib.moonMesh, 1f, 0.98f, 0.90f, 1.0f)

        // Distant City Skyline silhouette + glowing windows
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX + simulation.curvatureX * 22f, 0f, camZ)
        drawMesh(lib.cityBody, 1f, 1f, 1f, 0.15f)
        drawMesh(lib.cityWindows, 1f, 1f, 1f, 1.0f)

        GLES30.glDepthMask(true)

        // 2. Curved, vertex-snapped 3D Highway World
        GLES30.glUniform1i(uApplyCurve, 1)
        GLES30.glUniform1i(uSnapVertices, 1)

        // Pooled road segments
        for (seg in simulation.roadPool) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, seg.zStart)
            val mesh = when {
                seg.isExitApron -> lib.exitRoadSegment
                seg.hasTrees -> lib.roadSegmentTrees
                else -> lib.roadSegment
            }
            drawMesh(mesh, 1f, 1f, 1f, 0f)
        }

        // Pooled gas stations & advance EXIT gantries
        for (station in simulation.stationPool) {
            if (!station.active) continue
            // Advance EXIT sign
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, station.zSign)
            drawMesh(lib.exitSignBody, 1f, 1f, 1f, 0f)
            drawMesh(lib.exitSignGlow, 1f, 1f, 1f, 0.92f)

            // Station canopy, pumps, store, GAS sign
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, station.zBayStart)
            drawMesh(lib.gasStationBody, 1f, 1f, 1f, 0f)
            drawMesh(lib.gasStationGlow, 1f, 1f, 1f, 1.0f)
        }

        // Pooled streetlights
        for (light in simulation.lightPool) {
            if (!light.active) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, light.x, 0f, light.z)
            if (light.sideSign < 0f) {
                Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            }
            drawMesh(lib.streetLightPole, 1f, 1f, 1f, 0f)
            val bulbGlow = if (light.flickers && sin((simulation.worldTime + light.flickerPhase) * 23f) > 0.35f) 0.12f else 1.0f
            drawMesh(lib.streetLightBulb, bulbGlow, bulbGlow, bulbGlow, bulbGlow)
        }

        // Rare atmospheric roadside figures
        for (event in simulation.eeriePool) {
            if (!event.active) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, event.x, 0f, event.z)
            if (event.x > 0f) Matrix.rotateM(modelMatrix, 0, -25f, 0f, 1f, 0f)
            else Matrix.rotateM(modelMatrix, 0, 25f, 0f, 1f, 0f)
            drawMesh(lib.eerieFigure, 1f, 1f, 1f, 0f)
            drawMesh(lib.eerieEyes, 1f, 1f, 1f, 0.9f)
        }

        // Pooled traffic cars
        for (car in simulation.trafficPool) {
            if (!car.active) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, car.x, 0f, car.z)
            if (car.isOncoming) {
                Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            }
            drawMesh(lib.trafficCarBody, car.colorR, car.colorG, car.colorB, 0f)
            drawMesh(lib.trafficCarHeadlights, 1f, 1f, 1f, 1.0f)
            drawMesh(lib.trafficCarTaillights, 1f, 1f, 1f, 1.0f)
        }

        // 3. First-person car interior cockpit (clear depth so cockpit never clips road)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUniform1i(uApplyCurve, 0)
        GLES30.glUniform1i(uSnapVertices, 0)
        GLES30.glUniform1f(uFogDensity, 0.0f)
        GLES30.glUniform1f(uAmbientLevel, 0.42f)

        Matrix.setLookAtM(cockpitViewMatrix, 0, 0f, 0f, 0f, 0f, -0.04f, -1f, 0f, 1f, 0f)
        Matrix.multiplyMM(cockpitViewProjMatrix, 0, projMatrix, 0, cockpitViewMatrix, 0)
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, cockpitViewProjMatrix, 0)
        GLES30.glUniform3f(uCamPos, 0f, 0f, 0f)

        val vibY = idleVib + speedBounce * 0.16f
        val vibX = shakeX * 0.18f

        // Car interior frame & dashboard
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, vibX, vibY, 0f)
        drawMesh(lib.carInteriorFrame, 1f, 1f, 1f, 0.08f)
        drawMesh(lib.carDashboardGlow, 1f, 1f, 1f, 0.92f)

        // Speedometer needle (left dial at -0.34, -0.18, -0.442)
        val speedAngleDeg = 125f - (abs(simulation.speed) / 46f).coerceIn(0f, 1f) * 250f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.34f + vibX, -0.18f + vibY, -0.442f)
        Matrix.rotateM(modelMatrix, 0, speedAngleDeg, 0f, 0f, 1f)
        drawMesh(lib.gaugeNeedle, 1f, 1f, 1f, 1.0f)

        // Fuel gauge needle (right dial at -0.16, -0.18, -0.442)
        val fuelAngleDeg = 60f - (1f - simulation.fuel.coerceIn(0f, 1f)) * 120f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.16f + vibX, -0.18f + vibY, -0.442f)
        Matrix.rotateM(modelMatrix, 0, fuelAngleDeg, 0f, 0f, 1f)
        drawMesh(lib.gaugeNeedle, 1f, 1f, 1f, 1.0f)

        // Steering wheel + pixelated hands
        val wheelDeg = Math.toDegrees(simulation.steeringWheelAngle.toDouble()).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.24f + vibX, -0.23f + vibY, -0.35f)
        Matrix.rotateM(modelMatrix, 0, wheelDeg, 0f, 0f, 1f)
        drawMesh(lib.steeringWheelWithHands, 1f, 1f, 1f, 0.14f)

        // Hanging air freshener trinket under rearview mirror
        val trinketDeg = Math.toDegrees(simulation.trinketAngle.toDouble()).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.22f + vibX, 0.28f + vibY, -0.45f)
        Matrix.rotateM(modelMatrix, 0, trinketDeg, 0f, 0f, 1f)
        drawMesh(lib.hangingTrinket, 1f, 1f, 1f, 0.22f)

        // Dashboard cassette trinket
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.04f + simulation.dashBobbleOffset + vibX, -0.21f + vibY, -0.58f)
        drawMesh(lib.dashBobbleTrinket, 1f, 1f, 1f, 0.16f)

        // Rearview mirror faint headlights of car behind
        if (simulation.carBehindClose) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.22f + vibX, 0.328f + vibY, -0.435f)
            drawMesh(lib.mirrorTrafficDot, 1f, 1f, 1f, 1.0f)
        }
    }

    private fun setupNearestPointLight() {
        var bestDist = 42f
        var lx = 0f; var ly = 5f; var lz = 0f
        var lr = 1f; var lg = 0.72f; var lb = 0.32f
        var intensity = 0f

        for (station in simulation.stationPool) {
            if (!station.active) continue
            val d = abs(station.zStationCenter - simulation.playerZ)
            if (d < bestDist) {
                bestDist = d
                lx = 16.2f; ly = 4.2f; lz = station.zStationCenter
                lr = 1.0f; lg = 0.94f; lb = 0.80f
                intensity = 3.2f
            }
        }

        for (light in simulation.lightPool) {
            if (!light.active) continue
            val d = abs(light.z - simulation.playerZ)
            if (d < bestDist) {
                val flickerOff = light.flickers && sin((simulation.worldTime + light.flickerPhase) * 23f) > 0.35f
                if (!flickerOff) {
                    bestDist = d
                    lx = light.x - light.sideSign * 1.6f; ly = 6.5f; lz = light.z
                    lr = 1.0f; lg = 0.68f; lb = 0.26f
                    intensity = 2.0f
                }
            }
        }

        GLES30.glUniform3f(uPointLightPos, lx, ly, lz)
        GLES30.glUniform3f(uPointLightColor, lr, lg, lb)
        GLES30.glUniform1f(uPointLightIntensity, intensity)
    }

    private fun drawMesh(mesh: GpuMesh, r: Float, g: Float, b: Float, emissive: Float) {
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(uColorTint, r, g, b)
        GLES30.glUniform1f(uEmissive, emissive)
        mesh.draw()
    }

    private fun renderPostProcessToScreen() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, screenWidth, screenHeight)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)

        GLES30.glUseProgram(postProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboTextureId)
        GLES30.glUniform1i(uSceneTex, 0)
        GLES30.glUniform1f(uTime, simulation.worldTime)

        if (simulation.crashFlash > 0.01f) {
            GLES30.glUniform3f(uFlashColor, 1.0f, 0.22f, 0.16f)
            GLES30.glUniform1f(uFlashAmount, simulation.crashFlash * 0.65f)
        } else if (simulation.refuelFlash > 0.01f) {
            GLES30.glUniform3f(uFlashColor, 0.32f, 0.95f, 0.58f)
            GLES30.glUniform1f(uFlashAmount, simulation.refuelFlash * 0.35f)
        } else {
            GLES30.glUniform3f(uFlashColor, 0f, 0f, 0f)
            GLES30.glUniform1f(uFlashAmount, 0f)
        }

        val lowFuelPulse = if (simulation.phase == GamePhase.DRIVING && simulation.fuel < 0.22f) {
            (0.5f + 0.5f * sin(simulation.worldTime * 7f))
        } else 0f
        GLES30.glUniform1f(uLowFuelPulse, lowFuelPulse)

        GLES30.glBindVertexArray(quadVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    private fun setupLowResFramebuffer() {
        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        fboTextureId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboTextureId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGB,
            LOW_RES_WIDTH,
            LOW_RES_HEIGHT,
            0,
            GLES30.GL_RGB,
            GLES30.GL_UNSIGNED_BYTE,
            null,
        )
        // Point filtering (GL_NEAREST) for authentic crisp 320x180 pixelation!
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val rboIds = IntArray(1)
        GLES30.glGenRenderbuffers(1, rboIds, 0)
        depthRboId = rboIds[0]
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRboId)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, LOW_RES_WIDTH, LOW_RES_HEIGHT)

        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        fboId = fboIds[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, fboTextureId, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, depthRboId)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun setupFullscreenQuad() {
        val quadVerts = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f,
        )
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        quadVao = vao[0]
        quadVbo = vbo[0]

        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        val buf = ByteBuffer.allocateDirect(quadVerts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(quadVerts)
        buf.position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quadVerts.size * 4, buf, GLES30.GL_STATIC_DRAW)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 4 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 4 * 4, 2 * 4)
        GLES30.glBindVertexArray(0)
    }

    private fun cacheUniformLocations() {
        uModel = GLES30.glGetUniformLocation(sceneProgram, "uModel")
        uViewProj = GLES30.glGetUniformLocation(sceneProgram, "uViewProj")
        uCamPos = GLES30.glGetUniformLocation(sceneProgram, "uCamPos")
        uCurvatureX = GLES30.glGetUniformLocation(sceneProgram, "uCurvatureX")
        uCurvatureY = GLES30.glGetUniformLocation(sceneProgram, "uCurvatureY")
        uApplyCurve = GLES30.glGetUniformLocation(sceneProgram, "uApplyCurve")
        uSnapVertices = GLES30.glGetUniformLocation(sceneProgram, "uSnapVertices")
        uColorTint = GLES30.glGetUniformLocation(sceneProgram, "uColorTint")
        uEmissive = GLES30.glGetUniformLocation(sceneProgram, "uEmissive")
        uHeadlightPosL = GLES30.glGetUniformLocation(sceneProgram, "uHeadlightPosL")
        uHeadlightPosR = GLES30.glGetUniformLocation(sceneProgram, "uHeadlightPosR")
        uHeadlightDir = GLES30.glGetUniformLocation(sceneProgram, "uHeadlightDir")
        uFogColor = GLES30.glGetUniformLocation(sceneProgram, "uFogColor")
        uFogDensity = GLES30.glGetUniformLocation(sceneProgram, "uFogDensity")
        uAmbientLevel = GLES30.glGetUniformLocation(sceneProgram, "uAmbientLevel")
        uPointLightPos = GLES30.glGetUniformLocation(sceneProgram, "uPointLightPos")
        uPointLightColor = GLES30.glGetUniformLocation(sceneProgram, "uPointLightColor")
        uPointLightIntensity = GLES30.glGetUniformLocation(sceneProgram, "uPointLightIntensity")
        uHeadlightPower = GLES30.glGetUniformLocation(sceneProgram, "uHeadlightPower")

        uSceneTex = GLES30.glGetUniformLocation(postProgram, "uSceneTex")
        uTime = GLES30.glGetUniformLocation(postProgram, "uTime")
        uFlashColor = GLES30.glGetUniformLocation(postProgram, "uFlashColor")
        uFlashAmount = GLES30.glGetUniformLocation(postProgram, "uFlashAmount")
        uLowFuelPulse = GLES30.glGetUniformLocation(postProgram, "uLowFuelPulse")
    }
}
