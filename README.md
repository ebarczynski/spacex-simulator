# 🚀 SpaceX Simulator

A SpaceX rocket simulator game for Android featuring a **caricature puppet of Elon Musk** that babbles "Mars I cooome!" and other Elon-isms while you pilot your rocket through an asteroid field to Mars.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![Min SDK](https://img.shields.io/badge/min%20SDK-26-blue)
![Target SDK](https://img.shields.io/badge/target%20SDK-35-blue)

## 🎮 Gameplay

- **Pilot your SpaceX rocket** from Earth across deep space to the Red Planet
- **Drag anywhere** on screen to thrust your rocket in that direction
- **Avoid asteroids** — one hit and it's "rapid unscheduled disassembly"
- **Collect fuel pods** (⛽) to refuel — run dry and you're stranded
- **Watch your fuel gauge** — thrusting burns fuel fast
- **Listen to Elon** — the puppet head babbels catchphrases using Android TTS:
  - "Mars! I cooome!"
  - "Multi-planetary!"
  - "Nuke Mars! Just kidding!"
  - "Rocket go brrr!"
  - and many more...

## 🎭 Features

- **Hand-drawn Elon Musk puppet** rendered entirely with Canvas graphics — no image assets needed
  - Animated talking mouth (opens and closes with TTS)
  - Blinking eyes with tracking pupils
  - Head bobbing (more enthusiastic when "talking")
  - Visible puppet strings and control bar
  - Speech bubble showing current babble
  - Rosy cheeks, expressive eyebrows, signature smirk

- **Physics-based rocket** with momentum, drag, and velocity capping
- **Procedural starfield** with twinkling background stars
- **Particle effects** for thrust flames, explosions, and fuel pod collection
- **Difficulty scaling** — asteroids spawn faster over time
- **Score system** — survival time + fuel pod bonuses + remaining fuel bonus on Mars arrival

## 📥 Download

Download the latest APK from the [Releases page](../../releases).

### Installation

1. Download the `spacex-simulator.apk` file
2. Enable "Install unknown apps" in your Android settings
3. Tap the downloaded file to install
4. Launch **SpaceX Simulator** and press **LAUNCH TO MARS**

## 🔧 Building from Source

### Requirements

- JDK 17+
- Android SDK with:
  - Platform android-35
  - Build Tools 35.0.0
- Gradle 8.10+ (wrapper included)

### Build

```bash
# Set up environment
export JAVA_HOME=/path/to/jdk-17+
export ANDROID_HOME=/path/to/android-sdk

# Build debug APK
./gradlew assembleDebug

# APK will be at: app/build/outputs/apk/debug/app-debug.apk
```

## 🛠 Tech Stack

- **Kotlin** — 100% Kotlin
- **Jetpack Compose** — UI overlays (menu, game over)
- **SurfaceView** — High-performance game loop rendering
- **Android Canvas** — All graphics drawn procedurally
- **TextToSpeech API** — Elon's voice
- **Min SDK 26** (Android 8.0), **Target SDK 35** (Android 15)

## 📁 Project Structure

```
app/src/main/java/com/barcz/spacexsimulator/
├── MainActivity.kt       # Compose UI, menu/game-over overlays
├── GameView.kt           # SurfaceView game loop + touch input
├── GameEngine.kt         # Pure game logic (physics, collisions, spawning)
├── GameRenderer.kt       # Canvas drawing (space, rocket, Mars, HUD)
├── ElonPuppet.kt         # Caricature puppet head drawing + animation
└── ElonBabbler.kt        # TTS manager with Elon-isms
```

## 🎨 Disclaimer

This is a parody/satire game. The puppet is a caricature. No actual rockets were harmed.

---

*"I would like to die on Mars, just not on impact." — Elon Musk (allegedly)*
