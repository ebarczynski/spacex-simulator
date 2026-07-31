package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.util.LinkedList
import java.util.Random

/**
 * Racing voice system with QUEUE — clips never interrupt each other.
 * High-priority events (CRASH, WIN, OUT_OF_FUEL) clear the queue and play immediately.
 */
class VoiceManager(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val rng = Random()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Queue of clips to play sequentially */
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
        "countdown_go" to "GO! GO! GO!",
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
        "event_taco" to "First thing on Mars: a taco stand!"
    )

    @Volatile private var _caption: String = ""
    val currentCaption: String get() = _caption

    @Volatile private var _playing: Boolean = false
    val isPlaying: Boolean get() = _playing

    var onPlayStart: (() -> Unit)? = null
    var onPlayEnd: (() -> Unit)? = null

    fun playIntro() {
        enqueue("intro")
    }

    fun playRandomBabble() {
        enqueue(babbleClips[rng.nextInt(babbleClips.size)])
    }

    /** Play event — queue normal events, interrupt for critical ones */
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
            // Critical — clear queue and play NOW
            GameEngine3D.VoiceEvent.CRASH -> playNow("crash")
            GameEngine3D.VoiceEvent.OUT_OF_FUEL -> playNow("out_of_fuel")
            GameEngine3D.VoiceEvent.WIN -> playNow("win")
            GameEngine3D.VoiceEvent.LAP -> enqueue("win") // reuse
        }
    }

    /** Add to queue — will play when current clip finishes */
    private fun enqueue(name: String) {
        queue.add(name)
        if (!_playing) processQueue()
    }

    /** Clear queue and play immediately */
    private fun playNow(name: String) {
        queue.clear()
        playClip(name)
    }

    private fun processQueue() {
        if (queue.isEmpty()) return
        val name = queue.poll()
        playClip(name)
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
                    _playing = false
                    _caption = ""
                    mainHandler.post { onPlayEnd?.invoke() }
                    mp.release()
                    // Process next in queue
                    processQueue()
                }
                setOnErrorListener { mp, _, _ ->
                    _playing = false
                    _caption = ""
                    mp.release()
                    processQueue()
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            _playing = false
            processQueue() // skip and move on
        }
    }

    fun stop() {
        queue.clear()
        try { mediaPlayer?.let { if (it.isPlaying) it.stop() } } catch (_: Exception) {}
        mediaPlayer?.release()
        mediaPlayer = null
        _caption = ""
        _playing = false
    }

    fun release() {
        stop()
    }
}
