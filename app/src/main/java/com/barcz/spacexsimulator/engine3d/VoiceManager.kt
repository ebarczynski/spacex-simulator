package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.content.res.AssetManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.util.Random

/**
 * Plays pre-generated Elon voice clips from assets.
 * Clips are 8-13 second MP3 files generated with edge-tts.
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

    private val winClips = listOf("win_1", "win_2")
    private val crashClips = listOf("crash_1", "crash_2", "crash_3")
    private val fuelClips = listOf("fuel_1", "fuel_2")

    private var lastBabbleIdx = -1

    /** Called when a clip starts playing — used to animate the puppet mouth */
    var onPlayStart: (() -> Unit)? = null
    var onPlayEnd: (() -> Unit)? = null

    fun playIntro() {
        play("intro")
    }

    fun playRandomBabble() {
        var idx = rng.nextInt(babbleClips.size)
        while (idx == lastBabbleIdx && babbleClips.size > 1) {
            idx = rng.nextInt(babbleClips.size)
        }
        lastBabbleIdx = idx
        play(babbleClips[idx])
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
            // Silently skip if clip not available
        }
    }

    fun stop() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()
            it.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stop()
    }
}
