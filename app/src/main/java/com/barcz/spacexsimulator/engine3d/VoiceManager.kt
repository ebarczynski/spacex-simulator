package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.util.LinkedList
import java.util.Random

/**
 * Racing voice system with QUEUE + background music.
 */
class VoiceManager(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var musicPlayer: MediaPlayer? = null
    private val rng = Random()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val queue = LinkedList<String>()

    private val babbleClips = listOf(
        "babble_mars_come", "babble_gravity_explain", "babble_tsiolkovsky",
        "babble_escape_vel", "babble_lightspeed", "babble_orbital",
        "babble_relativity", "babble_asteroid_field", "babble_fuel_math",
        "babble_radiation", "babble_perseverance", "babble_time_dilation",
        "babble_elon_tweet", "babble_hohmann", "babble_quantum"
    )

    private val captions = mapOf(
        "intro" to "Welcome to Mars Grand Prix!",
        "countdown_go" to "GO! Full throttle!",
        "babble_mars_come" to "MARS! I COOOME for you!",
        "babble_gravity_explain" to "F = GM/r² — Newton's law!",
        "babble_tsiolkovsky" to "Δv = ve × ln(m₀/mₑ)",
        "babble_escape_vel" to "Escape velocity: 11.2 km/s!",
        "babble_lightspeed" to "At light speed, Mars is 4-24 min away!",
        "babble_orbital" to "Orbit = falling sideways, missing ground!",
        "babble_relativity" to "Gravity = curved spacetime!",
        "babble_asteroid_field" to "Asteroid belts are mostly empty space!",
        "babble_fuel_math" to "Rockets are 90% fuel!",
        "babble_radiation" to "Mars has no magnetic field!",
        "babble_perseverance" to "Perseverance rover is up there!",
        "babble_time_dilation" to "Time dilation: arrive younger!",
        "babble_elon_tweet" to "Live-tweeting the race!",
        "babble_hohmann" to "Hohmann transfer: fuel-efficient!",
        "babble_quantum" to "Everything is quantum, Newton is close enough!",
        "boost" to "BOOST! Free Δv!",
        "fuel_pickup" to "Fuel! +25!",
        "gravity_well_hit" to "SLINGSHOT! Stole momentum!",
        "near_miss" to "NICE! Close one!",
        "crash" to "Rapid unscheduled disassembly!",
        "out_of_fuel" to "Out of fuel! Tsiolkovsky wins again!",
        "win" to "MARS REACHED! Multi-planetary!",
        "event_investors" to "INVESTOR CALL! Sound professional!",
        "event_taco" to "First thing on Mars: a taco stand!",
        "event_dogecoin" to "To the moon! Wrong moon! DOGE!",
        "event_neuralink" to "Neuralink in my brain — think rocket to Mars!"
    )

    @Volatile private var _caption: String = ""
    val currentCaption: String get() = _caption
    @Volatile private var _playing: Boolean = false
    val isPlaying: Boolean get() = _playing
    @Volatile private var _musicPlaying: Boolean = false
    val isMusicPlaying: Boolean get() = _musicPlaying

    var onPlayStart: (() -> Unit)? = null
    var onPlayEnd: (() -> Unit)? = null

    fun playIntro() { enqueue("intro") }
    fun playRandomBabble() { enqueue(babbleClips[rng.nextInt(babbleClips.size)]) }

    fun playEvent(event: GameEngine3D.VoiceEvent) {
        when (event) {
            GameEngine3D.VoiceEvent.NONE -> {}
            GameEngine3D.VoiceEvent.INTRO -> enqueue("intro")
            GameEngine3D.VoiceEvent.COUNTDOWN_GO -> enqueue("countdown_go")
            GameEngine3D.VoiceEvent.BOOST -> enqueue("boost")
            GameEngine3D.VoiceEvent.FUEL_PICKUP -> enqueue("fuel_pickup")
            GameEngine3D.VoiceEvent.GRAVITY_WELL_HIT -> enqueue("gravity_well_hit")
            GameEngine3D.VoiceEvent.NEAR_MISS -> enqueue("near_miss")
            GameEngine3D.VoiceEvent.BABBLES -> playRandomBabble()
            GameEngine3D.VoiceEvent.EVENT_INVESTORS -> enqueue("event_investors")
            GameEngine3D.VoiceEvent.EVENT_TACO -> enqueue("event_taco")
            GameEngine3D.VoiceEvent.EVENT_DOGECOIN -> enqueue("event_dogecoin")
            GameEngine3D.VoiceEvent.EVENT_NEURALINK -> enqueue("event_neuralink")
            GameEngine3D.VoiceEvent.CRASH -> playNow("crash")
            GameEngine3D.VoiceEvent.OUT_OF_FUEL -> playNow("out_of_fuel")
            GameEngine3D.VoiceEvent.WIN -> playNow("win")
        }
    }

    // === BACKGROUND MUSIC ===
    fun startMusic() {
        try {
            musicPlayer?.release()
            musicPlayer = MediaPlayer().apply {
                val afd = context.assets.openFd("music/coconuts_loop.mp3")
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = true
                setVolume(0.25f, 0.25f)  // quiet background
                setOnPreparedListener { mp -> mp.start(); _musicPlaying = true }
                setOnErrorListener { _, _, _ -> _musicPlaying = false; true }
                prepareAsync()
            }
        } catch (e: Exception) { /* no music file yet */ }
    }

    fun stopMusic() {
        try { musicPlayer?.let { if (it.isPlaying) it.stop() } } catch (_: Exception) {}
        musicPlayer?.release()
        musicPlayer = null
        _musicPlaying = false
    }

    private fun enqueue(name: String) {
        queue.add(name)
        if (!_playing) processQueue()
    }

    private fun playNow(name: String) {
        queue.clear()
        playClip(name)
    }

    private fun processQueue() {
        if (queue.isEmpty()) return
        playClip(queue.poll())
    }

    private fun playClip(name: String) {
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
                    mainHandler.post { onPlayStart?.invoke() }
                }
                setOnCompletionListener { mp ->
                    _playing = false; _caption = ""
                    mainHandler.post { onPlayEnd?.invoke() }
                    mp.release()
                    processQueue()
                }
                setOnErrorListener { mp, _, _ ->
                    _playing = false; _caption = ""
                    mp.release(); processQueue(); true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            _playing = false
            processQueue()
        }
    }

    fun stop() {
        queue.clear()
        try { mediaPlayer?.let { if (it.isPlaying) it.stop() } } catch (_: Exception) {}
        mediaPlayer?.release()
        mediaPlayer = null
        _caption = ""; _playing = false
    }

    fun release() { stop(); stopMusic() }
}
