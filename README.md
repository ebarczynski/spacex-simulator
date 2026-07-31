# 🚀 SpaceX Simulator 3D

A **3D** SpaceX rocket simulator for Android featuring a **caricature puppet of Elon Musk** with a **realistic voice** that babbles "Mars I cooome!" and other Elon-isms while you pilot through a **gravity field** with visible vector arrows.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![Min SDK](https://img.shields.io/badge/min%20SDK-26-blue)
![Target SDK](https://img.shields.io/badge/target%20SDK-35-blue)
![3D](https://img.shields.io/badge/rendering-OpenGL%20ES%202.0-green)

## 🎮 Gameplay

Navigate your SpaceX rocket from Earth to Mars through a 3D solar system where **planets exert real gravitational pull** on your ship. The gravity field is visualized as **blue vector arrows** on the play plane — watch them bend toward each planet's gravity well!

- **Drag anywhere** on screen to thrust your rocket in that direction
- **Gravity wells pull your ship** — use them for slingshot maneuvers or fight against them
- **Blue vector field arrows** show the direction and strength of gravitational pull at every point
- **Avoid asteroids and planets** (except Mars — that's the goal!)
- **Collect fuel pods** (⛽) to refuel
- **Listen to Elon babble** with pre-generated realistic voice clips

## 🎭 Features

### 3D Engine (OpenGL ES 2.0)
- Custom **3D math library** (Vec3, Mat4, perspective/look-at matrices)
- **Phong-lit GLSL shaders** for 3D objects with ambient + diffuse + specular lighting
- **Procedural meshes**: UV spheres, rocket body with nose cone + fins, irregular asteroids
- **Third-person follow camera** with smooth interpolation
- **Particle system**: thrust flames, explosions, fuel pod collection
- **300-star background** with depth

### Gravity Physics
- **5 planets** with different masses: Earth, Vesta, Ceres, Eros, Mars
- **Inverse-square law** gravitational attraction
- **Visible vector field** — blue arrows sampled on a 2D grid showing gravity direction + magnitude
- **Asteroids also affected** by gravity — they curve through space too
- **Slingshot potential** — skilled pilots can use gravity wells to gain speed

### Elon Musk Puppet
- Hand-drawn caricature with **animated talking mouth** synced to voice playback
- Blinking eyes, head bobbing, puppet strings and control bar
- **Pre-generated voice** using edge-tts (Microsoft Neural TTS) with deep pitch
- 20 voice clips, each 8-13 seconds of longer Elon-isms:
  - "Mars! I cooome for you! The red planet has been my dream since I was a little kid reading science fiction in South Africa!"
  - "Look at those gravity wells! The planets are pulling us in like cosmic magnets!"
  - "I would like to die on Mars, just not on impact!"
  - And 17 more...

## 📥 Download

Download the latest APK from the [Releases page](../../releases).

### Installation

1. Download `spacex-simulator-v2.0.0.apk`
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
- Optional: `edge-tts` Python package for regenerating voice clips

### Build

```bash
# Set up environment
export JAVA_HOME=/path/to/jdk-17+
export ANDROID_HOME=/path/to/android-sdk

# Build debug APK
./gradlew assembleDebug

# APK at: app/build/outputs/apk/debug/app-debug.apk
```

### Regenerating Voice Clips

```bash
# Requires edge-tts (pip install edge-tts)
bash generate_voice.sh
```

## 🛠 Tech Stack

- **Kotlin** — 100% Kotlin
- **OpenGL ES 2.0** — Custom 3D rendering pipeline with GLSL shaders
- **Jetpack Compose** — UI overlays (menu, HUD, game over, puppet head)
- **Android MediaPlayer** — Voice clip playback
- **edge-tts** — Voice generation (en-US-GuyNeural, pitch-shifted)
- **Min SDK 26** (Android 8.0), **Target SDK 35** (Android 15)

## 📁 Project Structure

```
app/src/main/java/com/barcz/spacexsimulator/
├── MainActivity.kt              # Compose UI: menu, HUD, puppet overlay, game-over
└── engine3d/
    ├── Math3D.kt                # Vec3, Mat4 math
    ├── Mesh.kt                  # Mesh class + MeshFactory (sphere, rocket, asteroid)
    ├── Shaders.kt              # GLSL shader source (lit + flat)
    ├── ShaderProgram.kt        # Shader compile/link manager
    ├── GameEngine3D.kt         # Game logic: physics, gravity, collisions, spawning
    ├── Renderer3D.kt           # OpenGL rendering: meshes, vector field, particles
    ├── GameView3D.kt           # GLSurfaceView: game loop, touch input, voice
    └── VoiceManager.kt         # MediaPlayer voice clip player

app/src/main/assets/voice/       # 20 pre-generated Elon voice MP3s
```

## 🎨 Disclaimer

This is a parody/satire game. The puppet is a caricature. The voice is AI-generated. No actual rockets or billionaires were harmed.

---

*"I would like to die on Mars, just not on impact." — Elon Musk (allegedly)*
