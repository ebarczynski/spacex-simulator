package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.util.Random

/**
 * Comedy voice system for Mars or Bust.
 * Plays context-appropriate voice clips triggered by gameplay events.
 * Each clip has a caption for the speech bubble.
 */
class VoiceManager(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val rng = Random()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Clips grouped by category */
    private val babbleClips = listOf(
        "babble_mars_come", "babble_gravity_explain", "babble_tsiolkovsky",
        "babble_escape_vel", "babble_lightspeed", "babble_orbital",
        "babble_relativity", "babble_asteroid_field", "babble_fuel_math",
        "babble_radiation", "babble_perseverance", "babble_time_dilation",
        "babble_elon_tweet", "babble_hohmann", "babble_quantum"
    )

    /** Captions for speech bubble — shorter than the full TTS text */
    private val captions = mapOf(
        "intro" to "Welcome to Mars or Bust! We'll use real gravitational physics!",
        "babble_mars_come" to "MARS! I COOOME for you!",
        "babble_gravity_explain" to "F = GM/r² — Newton's law, running on your phone!",
        "babble_tsiolkovsky" to "Tsiolkovsky: Δv = ve × ln(m0/mf)",
        "babble_escape_vel" to "Escape velocity from Earth: 11.2 km/s!",
        "babble_lightspeed" to "At light speed, Mars is 4-24 min away!",
        "babble_orbital" to "Orbit = falling sideways and missing the ground!",
        "babble_relativity" to "Gravity = curved spacetime (Einstein)",
        "babble_asteroid_field" to "Real asteroid belts are mostly empty space!",
        "babble_fuel_math" to "Rockets are 90% fuel — recursive nightmare!",
        "babble_radiation" to "Mars has no magnetic field — cosmic ray scramble!",
        "babble_perseverance" to "Perseverance rover is up there, lonely!",
        "babble_time_dilation" to "Time dilation: arrive younger than you left!",
        "babble_elon_tweet" to "Live-tweeting the mission! Decentralized risk!",
        "babble_hohmann" to "Hohmann transfer: most fuel-efficient orbit!",
        "babble_quantum" to "Everything is quantum, but Newton is close enough!",
        "babble_slingshot" to "Gravity assist = free Δv from a planet!",
        "approach_vesta" to "Vesta! 525km asteroid — don't crash!",
        "approach_ceres" to "Ceres! Dwarf planet with subsurface ocean!",
        "approach_eros" to "Eros! Peanut-shaped, 22km long!",
        "approach_mars" to "MARS! I see it! Don't crash at 10,000 km/h!",
        "slingshot_1" to "YES! Gravity assist! Free Δv!",
        "slingshot_2" to "Slingshot! Stole momentum from a planet!",
        "slingshot_3" to "Orbital mechanics billiards! Almost died!",
        "low_fuel_1" to "Fuel critical! Tsiolkovsky equation undefeated!",
        "low_fuel_2" to "Running on fumes! Grab a fuel pod!",
        "death_crash_1" to "Rapid unscheduled disassembly! KE = ½mv²!",
        "death_crash_2" to "Newton's 3rd law — planet won, it had more mass!",
        "death_crash_3" to "50,000 G deceleration! We are paste! Heroic paste!",
        "death_fuel_1" to "Out of fuel! Tsiolkovsky claims another victim!",
        "death_fuel_2" to "No thrust. Pure orbital mechanics. Drift forever.",
        "win_1" to "MARS! Touchdown! Multi-planetary species!",
        "win_2" to "Physics worked! Newton, Einstein, Tsiolkovsky — all right!",
        "event_investors" to "INVESTOR CALL! Sound professional!",
        "event_taco" to "First thing on Mars: a taco stand! Priorities!"
    )

    private val slingshotClips = listOf("slingshot_1", "slingshot_2", "slingshot_3")
    private val crashClips = listOf("death_crash_1", "death_crash_2", "death_crash_3")
    private val fuelDeathClips = listOf("death_fuel_1", "death_fuel_2")
    private val winClips = listOf("win_1", "win_2")

    /** Current caption — shown in the speech bubble */
    @Volatile private var _caption: String = ""
    val currentCaption: String get() = _caption

    /** Whether voice is currently playing */
    @Volatile private var _playing: Boolean = false
    val isPlaying: Boolean get() = _playing

    var onPlayStart: (() -> Unit)? = null
    var onPlayEnd: (() -> Unit)? = null

    fun playIntro() {
        play("intro")
    }

    fun playRandomBabble() {
        val clip = babbleClips[rng.nextInt(babbleClips.size)]
        play(clip)
    }

    /** Play a clip for a specific game event */
    fun playEvent(event: GameEngine3D.GameEvent) {
        val clip = when (event) {
            GameEngine3D.GameEvent.APPROACH_VESTA -> "approach_vesta"
            GameEngine3D.GameEvent.APPROACH_CERES -> "approach_ceres"
            GameEngine3D.GameEvent.APPROACH_EROS -> "approach_eros"
            GameEngine3D.GameEvent.APPROACH_MARS -> "approach_mars"
            GameEngine3D.GameEvent.SLINGSHOT -> slingshotClips[rng.nextInt(slingshotClips.size)]
            GameEngine3D.GameEvent.LOW_FUEL -> if (rng.nextBoolean()) "low_fuel_1" else "low_fuel_2"
            GameEngine3D.GameEvent.DEATH_CRASH -> crashClips[rng.nextInt(crashClips.size)]
            GameEngine3D.GameEvent.DEATH_FUEL -> fuelDeathClips[rng.nextInt(fuelDeathClips.size)]
            GameEngine3D.GameEvent.WIN -> winClips[rng.nextInt(winClips.size)]
            GameEngine3D.GameEvent.EVENT_INVESTORS -> "event_investors"
            GameEngine3D.GameEvent.EVENT_TACO -> "event_taco"
            else -> return
        }
        play(clip)
    }

    private fun play(name: String) {
        try {
            mediaPlayer?.release()
            _caption = captions[name] ?: ""
            mediaPlayer = MediaPlayer().apply {
                val afd = context.assets.openFd("voice/$name.mp3")
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnPreparedListener { mp ->
                    mp.start()
                    _playing = true
                    _caption = this@VoiceManager._caption
                    mainHandler.post { onPlayStart?.invoke() }
                }
                setOnCompletionListener { mp ->
                    _playing = false
                    _caption = ""
                    mainHandler.post { onPlayEnd?.invoke() }
                    mp.release()
                }
                setOnErrorListener { mp, _, _ ->
                    _playing = false
                    _caption = ""
                    mp.release()
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            // Silently skip if clip not found
        }
    }

    fun stop() {
        mediaPlayer?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) {}
            it.release()
        }
        mediaPlayer = null
        _caption = ""
        _playing = false
    }

    fun release() {
        stop()
    }
}
