package com.example.game.render

import android.opengl.GLES30
import android.util.Log

object ShaderPrograms {

    private const val TAG = "ShaderPrograms"

    const val SCENE_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec3 aPosition;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec3 aColor;

        uniform mat4 uModel;
        uniform mat4 uViewProj;
        uniform vec3 uCamPos;
        uniform float uCurvatureX;
        uniform float uCurvatureY;
        uniform int uApplyCurve;
        uniform int uSnapVertices;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec3 vColor;
        out float vDist;

        void main() {
            vec4 worldPos = uModel * vec4(aPosition, 1.0);
            if (uApplyCurve == 1) {
                float dz = max(0.0, uCamPos.z - worldPos.z);
                float curveFactor = dz * dz;
                worldPos.x += uCurvatureX * curveFactor * 0.00018;
                worldPos.y += uCurvatureY * curveFactor * 0.00009;
            }

            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vColor = aColor;
            vDist = length(worldPos.xyz - uCamPos);

            vec4 clipPos = uViewProj * worldPos;
            if (uSnapVertices == 1 && clipPos.w > 0.001) {
                vec2 grid = vec2(220.0, 124.0);
                vec3 ndc = clipPos.xyz / clipPos.w;
                ndc.xy = floor(grid * ndc.xy + 0.5) / grid;
                clipPos.xyz = ndc * clipPos.w;
            }
            gl_Position = clipPos;
        }
    """

    const val SCENE_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec3 vColor;
        in float vDist;

        uniform vec3 uColorTint;
        uniform float uEmissive;
        uniform vec3 uHeadlightPosL;
        uniform vec3 uHeadlightPosR;
        uniform vec3 uHeadlightDir;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uAmbientLevel;
        uniform vec3 uPointLightPos;
        uniform vec3 uPointLightColor;
        uniform float uPointLightIntensity;
        uniform float uHeadlightPower;

        out vec4 fragColor;

        float computeHeadlight(vec3 lightPos, vec3 lightDir, vec3 fragPos, vec3 normal) {
            vec3 toFrag = fragPos - lightPos;
            float dist = length(toFrag);
            if (dist > 95.0 || dist < 0.05) return 0.0;
            vec3 dirToFrag = toFrag / dist;
            float spotCos = dot(dirToFrag, normalize(lightDir));
            float cone = smoothstep(0.84, 0.965, spotCos);
            float atten = 1.0 / (1.0 + 0.025 * dist + 0.0018 * dist * dist);
            float ndotl = max(dot(normal, -dirToFrag), 0.28);
            return cone * atten * ndotl * 2.4;
        }

        void main() {
            vec3 baseColor = vColor * uColorTint;
            vec3 n = normalize(vNormal);

            // Moon directional light
            vec3 moonDir = normalize(vec3(-0.35, 0.78, -0.52));
            float moonDiff = max(dot(n, moonDir), 0.0) * 0.34;

            // Night ambient
            vec3 litColor = baseColor * (uAmbientLevel + moonDiff);

            // Warm dual headlights
            float hlL = computeHeadlight(uHeadlightPosL, uHeadlightDir, vWorldPos, n);
            float hlR = computeHeadlight(uHeadlightPosR, uHeadlightDir, vWorldPos, n);
            vec3 warmBeam = vec3(1.0, 0.87, 0.60);
            litColor += baseColor * warmBeam * (hlL + hlR) * uHeadlightPower;

            // Nearby streetlight / gas station canopy point light
            if (uPointLightIntensity > 0.01) {
                vec3 toP = uPointLightPos - vWorldPos;
                float pDist = length(toP);
                if (pDist < 36.0) {
                    float pAtten = 1.0 / (1.0 + 0.08 * pDist + 0.022 * pDist * pDist);
                    float pDiff = max(dot(n, normalize(toP)), 0.3);
                    litColor += baseColor * uPointLightColor * pAtten * pDiff * uPointLightIntensity;
                }
            }

            // Emissive surfaces (moon, glowing windows, signs, lamps, gauges)
            vec3 combined = mix(litColor, baseColor, clamp(uEmissive, 0.0, 1.0));

            // Exponential distance fog (emissive elements fade much less)
            float fogStrength = uFogDensity * mix(1.0, 0.22, clamp(uEmissive, 0.0, 1.0));
            float fogFactor = clamp(exp(-pow(vDist * fogStrength, 2.0)), 0.0, 1.0);
            vec3 finalRgb = mix(uFogColor, combined, fogFactor);

            fragColor = vec4(finalRgb, 1.0);
        }
    """

    const val POST_VERTEX_SHADER = """#version 300 es
        layout(location = 0) in vec2 aPosition;
        layout(location = 1) in vec2 aTexCoord;

        out vec2 vUv;

        void main() {
            vUv = aTexCoord;
            gl_Position = vec4(aPosition, 0.0, 1.0);
        }
    """

    const val POST_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;

        in vec2 vUv;

        uniform sampler2D uSceneTex;
        uniform float uTime;
        uniform vec3 uFlashColor;
        uniform float uFlashAmount;
        uniform float uLowFuelPulse;

        out vec4 fragColor;

        float hash12(vec2 p) {
            vec3 p3 = fract(vec3(p.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        void main() {
            vec3 color = texture(uSceneTex, vUv).rgb;

            // Subtle CRT scanline at 180p vertical resolution
            float scan = sin(vUv.y * 180.0 * 6.2831853) * 0.025;
            color -= scan;

            // Film grain on 320x180 pixel grid
            vec2 pixelCoord = floor(vUv * vec2(320.0, 180.0));
            float grain = (hash12(pixelCoord + floor(uTime * 24.0)) - 0.5) * 0.055;
            color += grain;

            // Moody radial vignette
            vec2 centered = vUv - 0.5;
            float distSq = dot(centered, centered);
            float vignette = 1.0 - smoothstep(0.18, 0.72, distSq) * 0.52;
            color *= vignette;

            // Low-fuel edge amber warning pulse
            if (uLowFuelPulse > 0.01) {
                float edge = smoothstep(0.24, 0.65, distSq);
                color = mix(color, vec3(0.95, 0.32, 0.12), edge * uLowFuelPulse * 0.45);
            }

            // Crash / refuel flash
            color = mix(color, uFlashColor, clamp(uFlashAmount, 0.0, 0.75));

            fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
        }
    """

    fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            Log.e(TAG, "Program link failed: $log")
            GLES30.glDeleteProgram(program)
            throw IllegalStateException("OpenGL program link failed: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            Log.e(TAG, "Shader compile failed: $log")
            GLES30.glDeleteShader(shader)
            throw IllegalStateException("OpenGL shader compile failed: $log")
        }
        return shader
    }
}
