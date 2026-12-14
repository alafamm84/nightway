# Nightway

A retro PS1-style late-night first-person highway driving game built natively for Android using Kotlin, OpenGL ES 3.0, and Jetpack Compose.

## Features
- **320×180 Pixel-Filtered Rendering**: Offscreen OpenGL ES 3.0 framebuffer (`GL_NEAREST`) with exponential distance fog, film grain, scanlines, and vignette.
- **First-Person Cockpit**: Turning steering wheel with pixelated hands, working speedometer & fuel gauge needles, rearview mirror, and swaying dashboard trinkets.
- **Endless Pooled Highway**: Recycled road segments, gentle curves/hills, moonlit distant city skyline, traffic with headlights/taillights, gas station exits, advancing night clock (11 PM → 3 AM), and rare roadside events.
- **Procedural Synth Audio**: Real-time `AudioTrack` synthesizer for 3 lo-fi/synth radio stations, engine hum, tire/wind noise, blinker relay, and SFX.
- **Controls & Persistence**: Landscape multi-touch pedals/steering or tilt steering, 4-position gear shifter (`R / N / D / OD`), and DataStore high-score saving.

## Building the APK
```bash
./gradlew :app:assembleDebug
```
The output APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
