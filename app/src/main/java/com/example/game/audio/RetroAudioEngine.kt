package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.GamePhase
import com.example.game.model.Gear
import com.example.game.model.RadioStation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class RetroAudioEngine {

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val BUFFER_SAMPLES = 512
        private const val TWO_PI = (2.0 * PI).toFloat()

        // MIDI note frequencies for lo-fi / synth chords
        private val LOFI_CHORDS = arrayOf(
            floatArrayOf(220.0f, 261.63f, 329.63f, 392.0f), // Am7
            floatArrayOf(174.61f, 220.0f, 261.63f, 329.63f), // Fmaj7
            floatArrayOf(146.83f, 174.61f, 220.0f, 261.63f), // Dm7
            floatArrayOf(164.81f, 196.0f, 246.94f, 293.66f), // Em7
        )

        private val SYNTH_ARPS = arrayOf(
            floatArrayOf(110.0f, 164.81f, 220.0f, 261.63f), // Am
            floatArrayOf(87.31f, 130.81f, 174.61f, 220.0f), // F
            floatArrayOf(98.0f, 146.83f, 196.0f, 246.94f),  // G
            floatArrayOf(82.41f, 123.47f, 164.81f, 196.0f), // Em
        )
    }

    @Volatile private var running = false
    @Volatile private var isMuted = false
    @Volatile private var station = RadioStation.LOFI
    @Volatile private var phase = GamePhase.MAIN_MENU
    @Volatile private var speedMetersPerSec = 0f
    @Volatile private var gasPressed = false
    @Volatile private var gear = Gear.DRIVE

    // One-shot SFX envelope timers (in samples)
    @Volatile private var blinkerEnv = 0
    @Volatile private var shiftEnv = 0
    @Volatile private var refuelEnv = 0
    @Volatile private var crashEnv = 0
    @Volatile private var staticBurstEnv = 0

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (running) return
        running = true

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(BUFFER_SAMPLES * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        audioThread = Thread({
            runSynthesisLoop(track)
        }, "NightwayAudioThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        audioThread?.join(300)
        audioThread = null
        audioTrack?.let {
            runCatching {
                it.pause()
                it.flush()
                it.release()
            }
        }
        audioTrack = null
    }

    fun updateTelemetry(
        gamePhase: GamePhase,
        speed: Float,
        gas: Boolean,
        currentGear: Gear,
        radioStation: RadioStation,
        muted: Boolean,
    ) {
        if (this.station != radioStation) {
            this.station = radioStation
            staticBurstEnv = (SAMPLE_RATE * 0.16f).toInt()
        }
        this.phase = gamePhase
        this.speedMetersPerSec = speed
        this.gasPressed = gas
        this.gear = currentGear
        this.isMuted = muted
    }

    fun playBlinkerTick() {
        blinkerEnv = (SAMPLE_RATE * 0.032f).toInt()
    }

    fun playGearShift() {
        shiftEnv = (SAMPLE_RATE * 0.065f).toInt()
    }

    fun playRefuel() {
        refuelEnv = (SAMPLE_RATE * 0.35f).toInt()
    }

    fun playCrash() {
        crashEnv = (SAMPLE_RATE * 0.42f).toInt()
    }

    private fun runSynthesisLoop(track: AudioTrack) {
        val pcm = ShortArray(BUFFER_SAMPLES)
        var enginePhase1 = 0f
        var enginePhase2 = 0f
        var rpmSmoothed = 0f
        var lowPassNoise = 0f
        var lowPassEngine = 0f
        var musicClock = 0.0
        var lofiFilter = 0f
        var noiseSeed = 135792468

        val chordPhases = FloatArray(4)
        var arpPhase = 0f
        var dronePhase = 0f

        while (running) {
            val activeDriving = (phase == GamePhase.DRIVING || phase == GamePhase.MAIN_MENU)
            val targetRpm = when {
                !activeDriving -> 0f
                phase == GamePhase.MAIN_MENU -> 0.34f
                else -> {
                    val spdNorm = (abs(speedMetersPerSec) / 44f).coerceIn(0f, 1f)
                    val gasBoost = if (gasPressed && gear != Gear.NEUTRAL) 0.24f else if (gasPressed) 0.35f else 0f
                    (0.18f + spdNorm * 0.65f + gasBoost).coerceIn(0.15f, 1.15f)
                }
            }

            for (i in 0 until BUFFER_SAMPLES) {
                if (isMuted) {
                    pcm[i] = 0
                    continue
                }

                // Fast pseudo-random white noise
                noiseSeed = noiseSeed * 1664525 + 1013904223
                val white = ((noiseSeed ushr 16) and 0xFFFF) / 32768f - 1f

                rpmSmoothed += (targetRpm - rpmSmoothed) * 0.0012f
                val engineFreq = 36f + rpmSmoothed * 74f
                enginePhase1 = (enginePhase1 + engineFreq / SAMPLE_RATE) % 1f
                enginePhase2 = (enginePhase2 + (engineFreq * 1.012f) / SAMPLE_RATE) % 1f

                // Warm low-passed saw/triangle engine hum
                val saw1 = enginePhase1 * 2f - 1f
                val tri2 = 1f - 4f * abs(enginePhase2 - 0.5f)
                val rawEngine = (saw1 * 0.45f + tri2 * 0.55f)
                lowPassEngine += (rawEngine - lowPassEngine) * 0.08f
                val engineGain = if (activeDriving) (0.08f + rpmSmoothed * 0.09f) else 0f
                var mix = lowPassEngine * engineGain

                // Tire & wind noise filtered by road speed
                val speedRatio = if (activeDriving) (abs(speedMetersPerSec) / 44f).coerceIn(0f, 1f) else 0f
                lowPassNoise += (white - lowPassNoise) * (0.04f + speedRatio * 0.12f)
                mix += lowPassNoise * speedRatio * 0.14f

                // Radio music synthesis (plays even in menu at soft volume, paused cleanly if muted/off)
                if (phase != GamePhase.PAUSED && station != RadioStation.OFF) {
                    musicClock += 1.0 / SAMPLE_RATE
                    when (station) {
                        RadioStation.LOFI -> {
                            val beatPos = (musicClock * 1.25) // ~75 BPM
                            val chordIdx = (beatPos.toInt() / 4) % LOFI_CHORDS.size
                            val barFrac = (beatPos % 4.0).toFloat() / 4.0f
                            val env = (1f - barFrac * 0.62f) * (barFrac * 18f).coerceAtMost(1f)
                            val chord = LOFI_CHORDS[chordIdx]
                            var chordSum = 0f
                            for (n in 0..3) {
                                chordPhases[n] = (chordPhases[n] + chord[n] / SAMPLE_RATE) % 1f
                                chordSum += sin(chordPhases[n] * TWO_PI) * (0.35f - n * 0.04f)
                            }
                            lofiFilter += (chordSum * env - lofiFilter) * 0.12f
                            // Gentle vinyl crackle
                            val crackle = if (abs(white) > 0.985f) white * 0.08f else 0f
                            mix += lofiFilter * 0.22f + crackle
                        }
                        RadioStation.SYNTH -> {
                            val stepRate = musicClock * 4.8 // 16th-ish retro pulse
                            val stepIdx = stepRate.toInt()
                            val chordIdx = (stepIdx / 8) % SYNTH_ARPS.size
                            val noteIdx = stepIdx % 4
                            val stepFrac = (stepRate % 1.0).toFloat()
                            val env = (1f - stepFrac * 0.72f) * (stepFrac * 24f).coerceAtMost(1f)
                            val freq = SYNTH_ARPS[chordIdx][noteIdx]
                            arpPhase = (arpPhase + freq / SAMPLE_RATE) % 1f
                            val sawArp = (arpPhase * 2f - 1f) * env
                            // Warm root pad
                            dronePhase = (dronePhase + (SYNTH_ARPS[chordIdx][0] * 1.003f) / SAMPLE_RATE) % 1f
                            val pad = sin(dronePhase * TWO_PI) * 0.4f
                            lofiFilter += (sawArp * 0.45f + pad - lofiFilter) * 0.18f
                            mix += lofiFilter * 0.20f
                        }
                        RadioStation.DRIFT -> {
                            dronePhase = (dronePhase + 55.0f / SAMPLE_RATE) % 1f
                            chordPhases[0] = (chordPhases[0] + 82.41f / SAMPLE_RATE) % 1f
                            val drone = (sin(dronePhase * TWO_PI) * 0.6f + sin(chordPhases[0] * TWO_PI) * 0.4f)
                            // Sparse bell chime every ~2.5s
                            val bellT = (musicClock % 2.6).toFloat()
                            val bellEnv = if (bellT < 1.2f) (1f - bellT / 1.2f) else 0f
                            val bellFreq = if ((musicClock / 2.6).toInt() % 2 == 0) 440f else 392f
                            chordPhases[1] = (chordPhases[1] + bellFreq / SAMPLE_RATE) % 1f
                            val bell = sin(chordPhases[1] * TWO_PI) * bellEnv * bellEnv * 0.35f
                            mix += (drone * 0.14f + bell * 0.22f)
                        }
                        RadioStation.OFF -> Unit
                    }
                }

                // Station-switch FM static burst
                if (staticBurstEnv > 0) {
                    val sNorm = staticBurstEnv / (SAMPLE_RATE * 0.16f)
                    mix += white * 0.18f * sNorm
                    staticBurstEnv--
                }

                // Blinker relay click
                if (blinkerEnv > 0) {
                    val bNorm = blinkerEnv / (SAMPLE_RATE * 0.032f)
                    val pulse = sin((1f - bNorm) * 28f) * bNorm
                    mix += pulse * 0.30f
                    blinkerEnv--
                }

                // Gear shift clunk
                if (shiftEnv > 0) {
                    val gNorm = shiftEnv / (SAMPLE_RATE * 0.065f)
                    mix += (sin((1f - gNorm) * 18f) * 0.5f + white * 0.4f) * gNorm * 0.32f
                    shiftEnv--
                }

                // Refuel chime
                if (refuelEnv > 0) {
                    val total = SAMPLE_RATE * 0.35f
                    val progress = 1f - refuelEnv / total
                    val freq = if (progress < 0.45f) 523.25f else 659.25f
                    val env = if (progress < 0.45f) (1f - progress / 0.45f) else (1f - (progress - 0.45f) / 0.55f)
                    mix += sin(progress * freq * TWO_PI * 0.35f) * env * 0.28f
                    refuelEnv--
                }

                // Crash impact thud
                if (crashEnv > 0) {
                    val total = SAMPLE_RATE * 0.42f
                    val cNorm = crashEnv / total
                    val thud = sin((1f - cNorm) * 22f)
                    mix += (white * 0.7f + thud * 0.6f) * cNorm * cNorm * 0.55f
                    crashEnv--
                }

                val sampleFloat = (mix * 0.85f).coerceIn(-0.98f, 0.98f)
                pcm[i] = (sampleFloat * 32767f).toInt().toShort()
            }

            if (running) {
                track.write(pcm, 0, BUFFER_SAMPLES)
            }
        }
    }
}
