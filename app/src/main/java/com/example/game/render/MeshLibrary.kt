package com.example.game.render

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class GpuMesh(
    val vaoId: Int,
    val vboId: Int,
    val vertexCount: Int,
) {
    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
    }
}

private class MeshBuilder {
    private val data = ArrayList<Float>(4096)

    fun addBox(
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        topShade: Float = 1.0f,
        sideShade: Float = 0.85f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f

        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r * sideShade, g * sideShade, b * sideShade)
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * sideShade, g * sideShade, b * sideShade)
        // Right (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * sideShade * 0.92f, g * sideShade * 0.92f, b * sideShade * 0.92f)
        // Left (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * sideShade * 0.92f, g * sideShade * 0.92f, b * sideShade * 0.92f)
        // Top (+Y)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r * topShade, g * topShade, b * topShade)
        // Bottom (-Y)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.55f, g * 0.55f, b * 0.55f)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
    ) {
        addTriangle(x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b)
        addTriangle(x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b)
    }

    fun addTriangle(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        r: Float, g: Float, b: Float,
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len

        pushVertex(x0, y0, z0, nx, ny, nz, r, g, b)
        pushVertex(x1, y1, z1, nx, ny, nz, r, g, b)
        pushVertex(x2, y2, z2, nx, ny, nz, r, g, b)
    }

    fun addDisk(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        segments: Int,
        r: Float,
        g: Float,
        b: Float,
    ) {
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cx + cos(a0) * radius
            val y0 = cy + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val y1 = cy + sin(a1) * radius
            addTriangle(cx, cy, cz, x0, y0, cz, x1, y1, cz, r, g, b)
        }
    }

    fun addConeTree(cx: Float, baseY: Float, cz: Float, scale: Float, r: Float, g: Float, b: Float) {
        // Trunk
        addBox(cx, baseY + 0.8f * scale, cz, 0.38f * scale, 1.6f * scale, 0.38f * scale, 0.14f, 0.10f, 0.08f)
        // Two blocky pyramid tiers
        addPyramid(cx, baseY + 1.4f * scale, cz, 2.2f * scale, 2.6f * scale, r, g, b)
        addPyramid(cx, baseY + 3.0f * scale, cz, 1.6f * scale, 2.3f * scale, r * 1.1f, g * 1.1f, b * 1.1f)
    }

    private fun addPyramid(cx: Float, baseY: Float, cz: Float, width: Float, height: Float, r: Float, g: Float, b: Float) {
        val hw = width * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val z0 = cz - hw; val z1 = cz + hw
        val ty = baseY + height
        addTriangle(x0, baseY, z1, x1, baseY, z1, cx, ty, cz, r, g, b)
        addTriangle(x1, baseY, z1, x1, baseY, z0, cx, ty, cz, r * 0.9f, g * 0.9f, b * 0.9f)
        addTriangle(x1, baseY, z0, x0, baseY, z0, cx, ty, cz, r * 0.85f, g * 0.85f, b * 0.85f)
        addTriangle(x0, baseY, z0, x0, baseY, z1, cx, ty, cz, r * 0.9f, g * 0.9f, b * 0.9f)
    }

    private fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
    ) {
        data.add(x); data.add(y); data.add(z)
        data.add(nx); data.add(ny); data.add(nz)
        data.add(r); data.add(g); data.add(b)
    }

    fun upload(): GpuMesh {
        val floatArray = FloatArray(data.size)
        for (i in data.indices) floatArray[i] = data[i]

        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)

        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])

        val buffer = ByteBuffer.allocateDirect(floatArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(floatArray)
        buffer.position(0)

        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floatArray.size * 4, buffer, GLES30.GL_STATIC_DRAW)

        val stride = 9 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
        return GpuMesh(vao[0], vbo[0], floatArray.size / 9)
    }
}

class MeshLibrary {
    val roadSegment: GpuMesh
    val roadSegmentTrees: GpuMesh
    val exitRoadSegment: GpuMesh
    val exitSignBody: GpuMesh
    val exitSignGlow: GpuMesh
    val gasStationBody: GpuMesh
    val gasStationGlow: GpuMesh
    val trafficCarBody: GpuMesh
    val trafficCarHeadlights: GpuMesh
    val trafficCarTaillights: GpuMesh
    val streetLightPole: GpuMesh
    val streetLightBulb: GpuMesh
    val eerieFigure: GpuMesh
    val eerieEyes: GpuMesh
    val moonMesh: GpuMesh
    val starField: GpuMesh
    val cityBody: GpuMesh
    val cityWindows: GpuMesh
    val carInteriorFrame: GpuMesh
    val carDashboardGlow: GpuMesh
    val steeringWheelWithHands: GpuMesh
    val gaugeNeedle: GpuMesh
    val hangingTrinket: GpuMesh
    val dashBobbleTrinket: GpuMesh
    val mirrorTrafficDot: GpuMesh

    init {
        roadSegment = buildRoadSegment(withTrees = false, withExitApron = false)
        roadSegmentTrees = buildRoadSegment(withTrees = true, withExitApron = false)
        exitRoadSegment = buildRoadSegment(withTrees = false, withExitApron = true)
        exitSignBody = buildExitSignBody()
        exitSignGlow = buildExitSignGlow()
        gasStationBody = buildGasStationBody()
        gasStationGlow = buildGasStationGlow()
        trafficCarBody = buildTrafficCarBody()
        trafficCarHeadlights = buildTrafficCarHeadlights()
        trafficCarTaillights = buildTrafficCarTaillights()
        streetLightPole = buildStreetLightPole()
        streetLightBulb = buildStreetLightBulb()
        eerieFigure = buildEerieFigure()
        eerieEyes = buildEerieEyes()
        moonMesh = buildMoon()
        starField = buildStars()
        cityBody = buildCityBody()
        cityWindows = buildCityWindows()
        carInteriorFrame = buildCarInteriorFrame()
        carDashboardGlow = buildCarDashboardGlow()
        steeringWheelWithHands = buildSteeringWheelWithHands()
        gaugeNeedle = buildGaugeNeedle()
        hangingTrinket = buildHangingTrinket()
        dashBobbleTrinket = buildDashBobbleTrinket()
        mirrorTrafficDot = buildMirrorTrafficDot()
    }

    private fun buildRoadSegment(withTrees: Boolean, withExitApron: Boolean): GpuMesh {
        val b = MeshBuilder()
        // Segment goes from z = 0 to z = -12 (center z = -6)
        // Outer dark soil shoulders
        b.addQuad(-52f, -0.06f, 0f, -8.5f, -0.06f, 0f, -8.5f, -0.06f, -12f, -52f, -0.06f, -12f, 0.05f, 0.06f, 0.10f)
        val rightStart = if (withExitApron) 20.5f else 8.5f
        b.addQuad(rightStart, -0.06f, 0f, 52f, -0.06f, 0f, 52f, -0.06f, -12f, rightStart, -0.06f, -12f, 0.05f, 0.06f, 0.10f)

        // Highway asphalt (-8.5 to +8.5)
        b.addQuad(-8.5f, 0f, 0f, 8.5f, 0f, 0f, 8.5f, 0f, -12f, -8.5f, 0f, -12f, 0.14f, 0.16f, 0.21f)

        if (withExitApron) {
            // Pull-off asphalt bay (+8.5 to +20.5)
            b.addQuad(8.5f, 0.005f, 0f, 20.5f, 0.005f, 0f, 20.5f, 0.005f, -12f, 8.5f, 0.005f, -12f, 0.16f, 0.18f, 0.23f)
            // Dashed exit separation stripes
            b.addQuad(8.35f, 0.02f, -1.5f, 8.65f, 0.02f, -1.5f, 8.65f, 0.02f, -4.5f, 8.35f, 0.02f, -4.5f, 0.85f, 0.88f, 0.92f)
            b.addQuad(8.35f, 0.02f, -7.5f, 8.65f, 0.02f, -7.5f, 8.65f, 0.02f, -10.5f, 8.35f, 0.02f, -10.5f, 0.85f, 0.88f, 0.92f)
            // Outer exit curb/rail at +20.6
            b.addBox(20.8f, 0.42f, -6f, 0.25f, 0.26f, 12f, 0.35f, 0.38f, 0.44f)
            b.addBox(20.9f, 0.25f, -3f, 0.22f, 0.55f, 0.22f, 0.22f, 0.24f, 0.30f)
            b.addBox(20.9f, 0.25f, -9f, 0.22f, 0.55f, 0.22f, 0.22f, 0.24f, 0.30f)
        } else {
            // Right edge line
            b.addQuad(8.05f, 0.02f, 0f, 8.28f, 0.02f, 0f, 8.28f, 0.02f, -12f, 8.05f, 0.02f, -12f, 0.82f, 0.85f, 0.90f)
            // Right guard rail & posts
            b.addBox(9.1f, 0.44f, -6f, 0.22f, 0.24f, 12f, 0.36f, 0.40f, 0.46f)
            b.addBox(9.2f, 0.25f, -3f, 0.20f, 0.56f, 0.20f, 0.22f, 0.25f, 0.30f)
            b.addBox(9.2f, 0.25f, -9f, 0.20f, 0.56f, 0.20f, 0.22f, 0.25f, 0.30f)
            // Tiny orange reflector on right guardrail
            b.addBox(8.97f, 0.45f, -6f, 0.05f, 0.10f, 0.22f, 0.95f, 0.52f, 0.14f)
        }

        // Left edge line & guard rail
        b.addQuad(-8.28f, 0.02f, 0f, -8.05f, 0.02f, 0f, -8.05f, 0.02f, -12f, -8.28f, 0.02f, -12f, 0.82f, 0.85f, 0.90f)
        b.addBox(-9.1f, 0.44f, -6f, 0.22f, 0.24f, 12f, 0.36f, 0.40f, 0.46f)
        b.addBox(-9.2f, 0.25f, -3f, 0.20f, 0.56f, 0.20f, 0.22f, 0.25f, 0.30f)
        b.addBox(-9.2f, 0.25f, -9f, 0.20f, 0.56f, 0.20f, 0.22f, 0.25f, 0.30f)
        b.addBox(-8.97f, 0.45f, -6f, 0.05f, 0.10f, 0.22f, 0.95f, 0.52f, 0.14f)

        // Double yellow center lines
        b.addQuad(-0.24f, 0.02f, 0f, -0.07f, 0.02f, 0f, -0.07f, 0.02f, -12f, -0.24f, 0.02f, -12f, 0.95f, 0.72f, 0.18f)
        b.addQuad(0.07f, 0.02f, 0f, 0.24f, 0.02f, 0f, 0.24f, 0.02f, -12f, 0.07f, 0.02f, -12f, 0.95f, 0.72f, 0.18f)

        // Dashed white lane dividers (left lane split at -4.15, right lane split at +4.15)
        b.addQuad(-4.24f, 0.02f, -1.5f, -4.06f, 0.02f, -1.5f, -4.06f, 0.02f, -5.5f, -4.24f, 0.02f, -5.5f, 0.85f, 0.88f, 0.94f)
        b.addQuad(-4.24f, 0.02f, -7.5f, -4.06f, 0.02f, -7.5f, -4.06f, 0.02f, -11.5f, -4.24f, 0.02f, -11.5f, 0.85f, 0.88f, 0.94f)
        b.addQuad(4.06f, 0.02f, -1.5f, 4.24f, 0.02f, -1.5f, 4.24f, 0.02f, -5.5f, 4.06f, 0.02f, -5.5f, 0.85f, 0.88f, 0.94f)
        b.addQuad(4.06f, 0.02f, -7.5f, 4.24f, 0.02f, -7.5f, 4.24f, 0.02f, -11.5f, 4.06f, 0.02f, -11.5f, 0.85f, 0.88f, 0.94f)

        if (withTrees) {
            b.addConeTree(-13.5f, 0f, -3.5f, 1.15f, 0.07f, 0.14f, 0.13f)
            b.addConeTree(-18.5f, 0f, -9.5f, 1.45f, 0.06f, 0.11f, 0.12f)
            b.addConeTree(14.0f, 0f, -6.5f, 1.25f, 0.07f, 0.13f, 0.13f)
            b.addConeTree(19.5f, 0f, -2.0f, 1.50f, 0.05f, 0.10f, 0.11f)
        }
        return b.upload()
    }

    private fun buildExitSignBody(): GpuMesh {
        val b = MeshBuilder()
        // Steel roadside post at x = 10.2
        b.addBox(10.4f, 2.3f, 0f, 0.24f, 4.6f, 0.24f, 0.42f, 0.46f, 0.52f)
        // Green highway sign board
        b.addBox(9.2f, 4.1f, 0f, 3.6f, 1.85f, 0.16f, 0.08f, 0.36f, 0.22f)
        return b.upload()
    }

    private fun buildExitSignGlow(): GpuMesh {
        val b = MeshBuilder()
        // White reflective border + blocky pixel "EXIT" + right arrow on front (+Z) face
        val z = 0.095f
        // Border strips
        b.addQuad(7.5f, 4.92f, z, 10.9f, 4.92f, z, 10.9f, 4.98f, z, 7.5f, 4.98f, z, 0.95f, 0.97f, 0.95f)
        b.addQuad(7.5f, 3.22f, z, 10.9f, 3.22f, z, 10.9f, 3.28f, z, 7.5f, 3.28f, z, 0.95f, 0.97f, 0.95f)
        // Pixel E
        b.addBox(7.9f, 4.25f, z, 0.14f, 0.72f, 0.02f, 1f, 1f, 1f)
        b.addBox(8.08f, 4.55f, z, 0.32f, 0.12f, 0.02f, 1f, 1f, 1f)
        b.addBox(8.05f, 4.25f, z, 0.26f, 0.12f, 0.02f, 1f, 1f, 1f)
        b.addBox(8.08f, 3.95f, z, 0.32f, 0.12f, 0.02f, 1f, 1f, 1f)
        // Pixel X
        b.addBox(8.62f, 4.25f, z, 0.16f, 0.72f, 0.02f, 1f, 1f, 1f)
        b.addBox(8.62f, 4.25f, z, 0.42f, 0.16f, 0.02f, 1f, 1f, 1f)
        // Pixel I
        b.addBox(9.12f, 4.25f, z, 0.14f, 0.72f, 0.02f, 1f, 1f, 1f)
        // Pixel T
        b.addBox(9.62f, 4.25f, z, 0.14f, 0.72f, 0.02f, 1f, 1f, 1f)
        b.addBox(9.62f, 4.55f, z, 0.46f, 0.12f, 0.02f, 1f, 1f, 1f)
        // Amber right-turn arrow
        b.addBox(9.2f, 3.55f, z, 1.5f, 0.16f, 0.02f, 1.0f, 0.76f, 0.22f)
        b.addTriangle(9.85f, 3.82f, z + 0.01f, 9.85f, 3.28f, z + 0.01f, 10.35f, 3.55f, z + 0.01f, 1.0f, 0.76f, 0.22f)
        return b.upload()
    }

    private fun buildGasStationBody(): GpuMesh {
        val b = MeshBuilder()
        // Station sits around x = +16.5..+25, z = 0..-20 (centered around local z = -10)
        // Raised concrete island at x = 16.5, z = -10
        b.addBox(16.6f, 0.14f, -10f, 2.2f, 0.28f, 10.5f, 0.34f, 0.36f, 0.40f)
        // Canopy pillars
        b.addBox(16.6f, 2.4f, -6.5f, 0.38f, 4.4f, 0.38f, 0.65f, 0.68f, 0.72f)
        b.addBox(16.6f, 2.4f, -13.5f, 0.38f, 4.4f, 0.38f, 0.65f, 0.68f, 0.72f)
        // Canopy roof
        b.addBox(16.2f, 4.65f, -10f, 7.6f, 0.65f, 11.5f, 0.80f, 0.82f, 0.85f)
        // Red retro stripe around canopy
        b.addBox(16.2f, 4.72f, -10f, 7.72f, 0.22f, 11.62f, 0.85f, 0.22f, 0.20f)
        // Fuel pumps
        b.addBox(16.6f, 0.95f, -8.2f, 0.75f, 1.45f, 0.75f, 0.82f, 0.24f, 0.22f)
        b.addBox(16.6f, 0.95f, -11.8f, 0.75f, 1.45f, 0.75f, 0.82f, 0.24f, 0.22f)
        // Small convenience store building behind island
        b.addBox(23.4f, 1.85f, -10f, 5.0f, 3.7f, 12.0f, 0.28f, 0.31f, 0.38f)
        // Tall GAS sign pole near entrance
        b.addBox(11.4f, 3.6f, -2.5f, 0.28f, 7.2f, 0.28f, 0.45f, 0.48f, 0.55f)
        b.addBox(11.4f, 6.8f, -2.5f, 2.6f, 1.5f, 0.35f, 0.16f, 0.18f, 0.24f)
        return b.upload()
    }

    private fun buildGasStationGlow(): GpuMesh {
        val b = MeshBuilder()
        // Under-canopy fluorescent light strips
        b.addBox(16.2f, 4.28f, -8.2f, 3.5f, 0.08f, 0.6f, 0.96f, 0.96f, 0.88f)
        b.addBox(16.2f, 4.28f, -11.8f, 3.5f, 0.08f, 0.6f, 0.96f, 0.96f, 0.88f)
        // Glowing pump screens
        b.addBox(16.20f, 1.25f, -8.2f, 0.06f, 0.36f, 0.46f, 0.38f, 0.95f, 0.62f)
        b.addBox(16.20f, 1.25f, -11.8f, 0.06f, 0.36f, 0.46f, 0.38f, 0.95f, 0.62f)
        // Storefront glowing warm windows
        b.addBox(20.85f, 1.95f, -8.0f, 0.08f, 1.6f, 3.4f, 1.0f, 0.84f, 0.52f)
        b.addBox(20.85f, 1.95f, -12.4f, 0.08f, 1.6f, 2.8f, 0.85f, 0.90f, 0.95f)
        // Neon "GAS" sign face
        b.addBox(11.4f, 6.8f, -2.30f, 2.2f, 1.15f, 0.04f, 1.0f, 0.48f, 0.18f)
        return b.upload()
    }

    private fun buildTrafficCarBody(): GpuMesh {
        val b = MeshBuilder()
        // Lower chassis (local forward = -Z, rear = +Z)
        b.addBox(0f, 0.56f, 0f, 1.88f, 0.68f, 4.2f, 0.85f, 0.85f, 0.88f)
        // Upper cabin
        b.addBox(0f, 1.15f, 0.2f, 1.58f, 0.56f, 2.15f, 0.78f, 0.78f, 0.82f)
        // Dark windows
        b.addBox(0f, 1.15f, 0.2f, 1.61f, 0.40f, 1.85f, 0.08f, 0.11f, 0.18f)
        // 4 dark wheels
        b.addBox(-0.88f, 0.32f, -1.25f, 0.24f, 0.64f, 0.64f, 0.08f, 0.08f, 0.10f)
        b.addBox(0.88f, 0.32f, -1.25f, 0.24f, 0.64f, 0.64f, 0.08f, 0.08f, 0.10f)
        b.addBox(-0.88f, 0.32f, 1.25f, 0.24f, 0.64f, 0.64f, 0.08f, 0.08f, 0.10f)
        b.addBox(0.88f, 0.32f, 1.25f, 0.24f, 0.64f, 0.64f, 0.08f, 0.08f, 0.10f)
        // Bumpers
        b.addBox(0f, 0.34f, -2.14f, 1.92f, 0.20f, 0.14f, 0.20f, 0.22f, 0.26f)
        b.addBox(0f, 0.34f, 2.14f, 1.92f, 0.20f, 0.14f, 0.20f, 0.22f, 0.26f)
        return b.upload()
    }

    private fun buildTrafficCarHeadlights(): GpuMesh {
        val b = MeshBuilder()
        // Front headlights at z = -2.12
        b.addBox(-0.62f, 0.60f, -2.12f, 0.36f, 0.20f, 0.08f, 1.0f, 0.94f, 0.72f)
        b.addBox(0.62f, 0.60f, -2.12f, 0.36f, 0.20f, 0.08f, 1.0f, 0.94f, 0.72f)
        return b.upload()
    }

    private fun buildTrafficCarTaillights(): GpuMesh {
        val b = MeshBuilder()
        // Rear taillights at z = +2.12
        b.addBox(-0.64f, 0.62f, 2.12f, 0.38f, 0.18f, 0.08f, 1.0f, 0.16f, 0.18f)
        b.addBox(0.64f, 0.62f, 2.12f, 0.38f, 0.18f, 0.08f, 1.0f, 0.16f, 0.18f)
        return b.upload()
    }

    private fun buildStreetLightPole(): GpuMesh {
        val b = MeshBuilder()
        b.addBox(0f, 3.5f, 0f, 0.22f, 7.0f, 0.22f, 0.25f, 0.28f, 0.34f)
        b.addBox(-0.9f, 6.95f, 0f, 2.0f, 0.18f, 0.22f, 0.25f, 0.28f, 0.34f)
        return b.upload()
    }

    private fun buildStreetLightBulb(): GpuMesh {
        val b = MeshBuilder()
        b.addBox(-1.6f, 6.80f, 0f, 0.65f, 0.16f, 0.36f, 1.0f, 0.74f, 0.35f)
        return b.upload()
    }

    private fun buildEerieFigure(): GpuMesh {
        val b = MeshBuilder()
        // Tall lanky silhouette by roadside
        b.addBox(0f, 0.95f, 0f, 0.44f, 1.25f, 0.28f, 0.03f, 0.03f, 0.05f)
        b.addBox(0f, 1.78f, 0f, 0.26f, 0.34f, 0.26f, 0.04f, 0.04f, 0.06f)
        b.addBox(0f, 1.98f, 0f, 0.44f, 0.07f, 0.44f, 0.03f, 0.03f, 0.05f)
        return b.upload()
    }

    private fun buildEerieEyes(): GpuMesh {
        val b = MeshBuilder()
        b.addBox(-0.06f, 1.80f, 0.14f, 0.04f, 0.04f, 0.02f, 0.92f, 0.95f, 1.0f)
        b.addBox(0.06f, 1.80f, 0.14f, 0.04f, 0.04f, 0.02f, 0.92f, 0.95f, 1.0f)
        return b.upload()
    }

    private fun buildMoon(): GpuMesh {
        val b = MeshBuilder()
        // Placed far ahead in the sky
        b.addDisk(0f, 0f, 0f, 14f, 14, 0.92f, 0.95f, 1.0f)
        return b.upload()
    }

    private fun buildStars(): GpuMesh {
        val b = MeshBuilder()
        val rng = Random(4207)
        for (i in 0 until 95) {
            val sx = (rng.nextFloat() - 0.5f) * 340f
            val sy = 18f + rng.nextFloat() * 88f
            val sz = -220f - rng.nextFloat() * 60f
            val s = 0.28f + rng.nextFloat() * 0.35f
            val br = 0.55f + rng.nextFloat() * 0.45f
            b.addQuad(sx - s, sy - s, sz, sx + s, sy - s, sz, sx + s, sy + s, sz, sx - s, sy + s, sz, br * 0.85f, br * 0.92f, br)
        }
        return b.upload()
    }

    private fun buildCityBody(): GpuMesh {
        val b = MeshBuilder()
        val rng = Random(1988)
        for (i in 0 until 34) {
            val bx = -135f + i * 8.1f + (rng.nextFloat() - 0.5f) * 2.5f
            val width = 5.5f + rng.nextFloat() * 6.5f
            val height = 14f + rng.nextFloat() * 34f
            val bz = -200f - rng.nextFloat() * 45f
            b.addBox(bx, height * 0.5f - 2f, bz, width, height, 8f, 0.05f, 0.07f, 0.13f, topShade = 0.9f, sideShade = 1.0f)
        }
        return b.upload()
    }

    private fun buildCityWindows(): GpuMesh {
        val b = MeshBuilder()
        val rng = Random(1988)
        for (i in 0 until 34) {
            val bx = -135f + i * 8.1f + (rng.nextFloat() - 0.5f) * 2.5f
            val width = 5.5f + rng.nextFloat() * 6.5f
            val height = 14f + rng.nextFloat() * 34f
            val bz = -200f - rng.nextFloat() * 45f
            val frontZ = bz + 4.1f

            val rows = (height / 2.2f).toInt()
            val cols = (width / 1.4f).toInt().coerceAtLeast(2)
            for (r in 2 until rows) {
                for (c in 0 until cols) {
                    if (rng.nextFloat() < 0.28f) {
                        val wx = bx - width * 0.35f + c * 1.15f
                        val wy = r * 2.0f
                        val warm = rng.nextFloat() < 0.72f
                        val cr = if (warm) 1.0f else 0.45f
                        val cg = if (warm) 0.78f else 0.88f
                        val cb = if (warm) 0.38f else 1.0f
                        b.addQuad(wx - 0.24f, wy - 0.24f, frontZ, wx + 0.24f, wy - 0.24f, frontZ, wx + 0.24f, wy + 0.24f, frontZ, wx - 0.24f, wy + 0.24f, frontZ, cr, cg, cb)
                    }
                }
            }
        }
        return b.upload()
    }

    private fun buildCarInteriorFrame(): GpuMesh {
        val b = MeshBuilder()
        // Camera is at (0, 0, 0) in car-local space looking toward -Z
        // Hood visible beyond windshield
        b.addBox(0f, -0.52f, -1.25f, 1.55f, 0.14f, 1.15f, 0.14f, 0.17f, 0.24f)
        // Hood center crease
        b.addBox(0f, -0.44f, -1.25f, 0.08f, 0.03f, 1.10f, 0.19f, 0.23f, 0.31f)
        // Dashboard main shelf
        b.addBox(0.08f, -0.34f, -0.62f, 1.48f, 0.26f, 0.42f, 0.08f, 0.09f, 0.13f)
        // Instrument cluster hood
        b.addBox(-0.24f, -0.17f, -0.56f, 0.56f, 0.16f, 0.22f, 0.06f, 0.07f, 0.10f)
        // Center radio console housing
        b.addBox(0.28f, -0.25f, -0.52f, 0.34f, 0.18f, 0.16f, 0.05f, 0.06f, 0.09f)
        // Left A-pillar
        b.addBox(-0.68f, 0.14f, -0.55f, 0.09f, 0.85f, 0.09f, 0.05f, 0.06f, 0.09f)
        // Right A-pillar
        b.addBox(0.76f, 0.14f, -0.55f, 0.09f, 0.85f, 0.09f, 0.05f, 0.06f, 0.09f)
        // Roof header bar
        b.addBox(0.04f, 0.52f, -0.52f, 1.55f, 0.12f, 0.16f, 0.04f, 0.05f, 0.08f)
        // Rearview mirror stem & housing
        b.addBox(0.22f, 0.42f, -0.48f, 0.03f, 0.14f, 0.03f, 0.07f, 0.08f, 0.11f)
        b.addBox(0.22f, 0.33f, -0.46f, 0.32f, 0.10f, 0.04f, 0.06f, 0.07f, 0.10f)
        // Mirror glass dark tint
        b.addQuad(0.08f, 0.295f, -0.438f, 0.36f, 0.295f, -0.438f, 0.36f, 0.365f, -0.438f, 0.08f, 0.365f, -0.438f, 0.05f, 0.08f, 0.14f)
        return b.upload()
    }

    private fun buildCarDashboardGlow(): GpuMesh {
        val b = MeshBuilder()
        // Speedometer dial ring & ticks (left dial at x = -0.34, y = -0.18, z = -0.448)
        b.addDisk(-0.34f, -0.18f, -0.448f, 0.068f, 12, 0.04f, 0.10f, 0.12f)
        for (i in 0..6) {
            val a = (2.35f - i * 0.52f)
            val tx = -0.34f + cos(a) * 0.052f
            val ty = -0.18f + sin(a) * 0.052f
            b.addBox(tx, ty, -0.445f, 0.010f, 0.010f, 0.005f, 0.35f, 0.95f, 0.65f)
        }
        // Fuel gauge dial (right dial at x = -0.16, y = -0.18, z = -0.448)
        b.addDisk(-0.16f, -0.18f, -0.448f, 0.050f, 12, 0.04f, 0.10f, 0.12f)
        // E (red) and F (green) ticks
        b.addBox(-0.195f, -0.19f, -0.445f, 0.014f, 0.012f, 0.005f, 1.0f, 0.25f, 0.25f)
        b.addBox(-0.125f, -0.19f, -0.445f, 0.014f, 0.012f, 0.005f, 0.35f, 0.95f, 0.65f)
        // Glowing car radio screen + buttons (x = 0.28, y = -0.24, z = -0.438)
        b.addBox(0.28f, -0.22f, -0.438f, 0.18f, 0.036f, 0.005f, 1.0f, 0.68f, 0.20f)
        b.addBox(0.21f, -0.27f, -0.438f, 0.024f, 0.024f, 0.005f, 0.35f, 0.90f, 0.60f)
        b.addBox(0.35f, -0.27f, -0.438f, 0.024f, 0.024f, 0.005f, 0.35f, 0.90f, 0.60f)
        return b.upload()
    }

    private fun buildSteeringWheelWithHands(): GpuMesh {
        val b = MeshBuilder()
        // Built centered at (0, 0, 0) in wheel space; renderer places it at (-0.25, -0.24, -0.36)
        val segs = 16
        val rOuter = 0.185f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val cx = (cos(a0) + cos(a1)) * 0.5f * rOuter
            val cy = (sin(a0) + sin(a1)) * 0.5f * rOuter
            b.addBox(cx, cy, 0f, 0.056f, 0.056f, 0.026f, 0.11f, 0.12f, 0.16f)
        }
        // Center horn pad & 3 spokes
        b.addBox(0f, 0f, 0f, 0.095f, 0.075f, 0.030f, 0.14f, 0.15f, 0.19f)
        b.addBox(-0.10f, 0f, 0f, 0.14f, 0.026f, 0.020f, 0.20f, 0.22f, 0.27f)
        b.addBox(0.10f, 0f, 0f, 0.14f, 0.026f, 0.020f, 0.20f, 0.22f, 0.27f)
        b.addBox(0f, -0.09f, 0f, 0.028f, 0.14f, 0.020f, 0.20f, 0.22f, 0.27f)

        // Pixelated low-poly gloved hands & jacket sleeves gripping 9 & 3 o'clock
        // Left hand & forearm
        b.addBox(-0.185f, 0.01f, 0.015f, 0.058f, 0.068f, 0.052f, 0.72f, 0.56f, 0.45f)
        b.addBox(-0.24f, -0.10f, 0.09f, 0.066f, 0.18f, 0.068f, 0.16f, 0.22f, 0.34f)
        // Right hand & forearm
        b.addBox(0.185f, 0.01f, 0.015f, 0.058f, 0.068f, 0.052f, 0.72f, 0.56f, 0.45f)
        b.addBox(0.24f, -0.10f, 0.09f, 0.066f, 0.18f, 0.068f, 0.16f, 0.22f, 0.34f)
        return b.upload()
    }

    private fun buildGaugeNeedle(): GpuMesh {
        val b = MeshBuilder()
        // Origin at pivot (0,0,0), extends +Y
        b.addBox(0f, 0.022f, 0f, 0.008f, 0.048f, 0.004f, 1.0f, 0.34f, 0.18f)
        return b.upload()
    }

    private fun buildHangingTrinket(): GpuMesh {
        val b = MeshBuilder()
        // String + little swaying pine tree air freshener hanging from origin (0,0,0) down to -Y
        b.addBox(0f, -0.025f, 0f, 0.005f, 0.05f, 0.005f, 0.75f, 0.78f, 0.82f)
        b.addTriangle(-0.022f, -0.095f, 0f, 0.022f, -0.095f, 0f, 0f, -0.048f, 0f, 0.22f, 0.76f, 0.44f)
        b.addBox(0f, -0.105f, 0f, 0.010f, 0.018f, 0.006f, 0.42f, 0.28f, 0.18f)
        return b.upload()
    }

    private fun buildDashBobbleTrinket(): GpuMesh {
        val b = MeshBuilder()
        // Little retro cassette / hula trinket sitting on dashboard shelf
        b.addBox(0f, 0.012f, 0f, 0.072f, 0.018f, 0.046f, 0.22f, 0.24f, 0.30f)
        b.addBox(0f, 0.023f, 0f, 0.052f, 0.006f, 0.024f, 0.92f, 0.56f, 0.20f)
        return b.upload()
    }

    private fun buildMirrorTrafficDot(): GpuMesh {
        val b = MeshBuilder()
        b.addBox(-0.018f, 0f, 0f, 0.010f, 0.008f, 0.002f, 1.0f, 0.90f, 0.65f)
        b.addBox(0.018f, 0f, 0f, 0.010f, 0.008f, 0.002f, 1.0f, 0.90f, 0.65f)
        return b.upload()
    }

    fun release() {
        roadSegment.release()
        roadSegmentTrees.release()
        exitRoadSegment.release()
        exitSignBody.release()
        exitSignGlow.release()
        gasStationBody.release()
        gasStationGlow.release()
        trafficCarBody.release()
        trafficCarHeadlights.release()
        trafficCarTaillights.release()
        streetLightPole.release()
        streetLightBulb.release()
        eerieFigure.release()
        eerieEyes.release()
        moonMesh.release()
        starField.release()
        cityBody.release()
        cityWindows.release()
        carInteriorFrame.release()
        carDashboardGlow.release()
        steeringWheelWithHands.release()
        gaugeNeedle.release()
        hangingTrinket.release()
        dashBobbleTrinket.release()
        mirrorTrafficDot.release()
    }
}
