package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.util.Random

/**
 * Plays pre-generated Elon voice clips from assets.
 * Prioritizes the "Mars I come" clip — it's the signature line.
 */
class VoiceManager(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val rng = Random()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val babbleClips = listOf(
        "babble_1", "babble_2", "babble_3", "babble_4",
        "babble_5", "babble_6", "babble_7", "babble_8",
        "babble_9", "babble_10", "babble_11", "babble_12"
    )

    // Caption for each clip — shown in the speech bubble
    private val captions = mapOf(
        "intro" to "Welcome to SpaceX Simulator! I am Elon, your puppet captain! Today we go to Mars!",
        "babble_1" to "MARS! I COOOME for you! The red planet is my dream!",
        "babble_2" to "Look at those gravity wells! The planets pull us in!",
        "babble_3" to "We're making life multi-planetary, baby!",
        "babble_4" to "Steer around the asteroids! Don't explode!",
        "babble_5" to "I'd like to die on Mars! Just not on impact!",
        "babble_6" to "Gravity bends spacetime itself! Einstein would be proud!",
        "babble_7" to "Grab the fuel pods! Or we float in the void forever!",
        "babble_8" to "Rocket go brrr! That's the technical term!",
        "babble_9" to "Mars is minus sixty degrees! We'll nuke it warm!",
        "babble_10" to "Every asteroid dodged = one step to Mars!",
        "babble_11" to "Look at the vector field! Gravity is beautiful!",
        "babble_12" to "I tweet at 3am about Mars, cybertrucks, and dogecoin!",
        "win_1" to "MARS! We made it! I am a Martian now!",
        "win_2" to "Multi-planetary life achieved! Greatest day!",
        "crash_1" to "Rapid unscheduled disassembly! But we learn!",
        "crash_2" to "Boom! But the footage looks amazing on the internet!",
        "crash_3" to "We crashed! If you're not crashing you're not innovating!",
        "fuel_1" to "Out of fuel! Should have charged at a Supercharger!",
        "fuel_2" to "Fuel depleted! Mars will have to wait!"
    )

    private val winClips = listOf("win_1", "win_2")
    private val crashClips = listOf("crash_1", "crash_2", "crash_3")
    private val fuelClips = listOf("fuel_1", "fuel_2")

    private var lastBabbleIdx = -1

    /** Current caption — the speech bubble shows this */
    @Volatile var currentCaption: String = ""
        private set

    /** Called when a clip starts playing */
    var onPlayStart: (() -> Unit)? = null
    var onPlayEnd: (() -> Unit)? = null

    fun playIntro() {
        play("intro")
    }

    fun playRandomBabble() {
        // 50% chance to play "Mars I come" — it's the signature line
        val name = if (rng.nextFloat() < 0.5f) {
            "babble_1"
        } else {
            var idx = rng.nextInt(babbleClips.size)
            while (idx == lastBabbleIdx && babbleClips.size > 1) {
                idx = rng.nextInt(babbleClips.size)
            }
            lastBabbleIdx = idx
            babbleClips[idx]
        }
        play(name)
    }

    fun playWin() {
        play(winClips[rng.nextInt(winClips.size)])
    }

    fun playCrash() {
        play(crashClips[rng.nextInt(crashClips.size)])
    }

    fun playFuel() {
        play(fuelClips[rng.nextInt(fuelClips.size)])
    }

    private fun play(name: String) {
        try {
            mediaPlayer?.release()
            currentCaption = captions[name] ?: ""
            mediaPlayer = MediaPlayer().apply {
                val afd = context.assets.openFd("voice/$name.mp3")
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnPreparedListener { mp ->
                    mp.start()
                    mainHandler.post { onPlayStart?.invoke() }
                }
                setOnCompletionListener { mp ->
                    mainHandler.post { onPlayEnd?.invoke() }
                    mp.release()
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            // Silently skip
        }
    }

    fun stop() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()
            it.release()
        }
        mediaPlayer = null
        currentCaption = ""
    }

    fun release() {
        stop()
    }
}
