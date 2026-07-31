package com.barcz.spacexsimulator

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * SurfaceView-based game view with a dedicated render thread.
 * Handles touch input (drag to thrust) and runs the game loop at ~60fps.
 */
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private var engine: GameEngine? = null
    private val puppet = ElonPuppet()
    private var renderer: GameRenderer? = null
    private val babbler = ElonBabbler(context)

    var onGameOver: ((GameEngine.GameState, Int) -> Unit)? = null

    private val running = AtomicBoolean(false)
    private val isReady = AtomicBoolean(false)
    private var babbleTimer = 0f
    private val rng = Random()

    // Touch state
    private var touchActive = false
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchCurX = 0f
    private var touchCurY = 0f

    // Current babble text to show in speech bubble
    private var currentBabble: String? = null

    private val babbles = listOf(
        "Mars! I cooome!",
        "Multi-planetary!",
        "Nuke Mars! Just kidding!",
        "Rocket go brrr!",
        "Red planet, here I come!",
        "I am a puppet of Mars!",
        "Cybertruck on Mars when?",
        "Pedantry 101! I mean Mars!",
    )

    init {
        holder.addCallback(this)
    }

    fun startGame() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w > 0 && h > 0) {
            engine = GameEngine(w, h)
            renderer = GameRenderer(engine!!, puppet)
            engine!!.startGame()
            currentBabble = "Mars! I cooome!"
            puppet.speechText = currentBabble
            babbler.sayRandom()
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isReady.set(true)
        // Initialize engine if not yet done (for menu background)
        if (engine == null && width > 0 && height > 0) {
            engine = GameEngine(width.toFloat(), height.toFloat())
            renderer = GameRenderer(engine!!, puppet)
        }
        startLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        // Recreate engine with new dimensions if needed
        if (engine == null && width > 0 && height > 0) {
            engine = GameEngine(width.toFloat(), height.toFloat())
            renderer = GameRenderer(engine!!, puppet)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isReady.set(false)
        stopLoop()
    }

    private fun startLoop() {
        if (running.get()) return
        running.set(true)
        thread(start = true, name = "GameLoop") {
            var lastTime = System.currentTimeMillis()
            while (running.get()) {
                if (!isReady.get()) {
                    Thread.sleep(50)
                    continue
                }
                val now = System.currentTimeMillis()
                val dt = minOf((now - lastTime) / 1000f, 0.05f)
                lastTime = now

                update(dt)
                drawFrame(dt)

                val frameTime = System.currentTimeMillis() - now
                val sleepTime = (16 - frameTime).coerceAtLeast(0)
                if (sleepTime > 0) Thread.sleep(sleepTime)
            }
        }
    }

    private fun stopLoop() {
        running.set(false)
    }

    private fun update(dt: Float) {
        val eng = engine ?: return
        val isPlaying = eng.state == GameEngine.GameState.PLAYING

        // Handle thrust input
        if (isPlaying && touchActive) {
            val dx = touchCurX - touchStartX
            val dy = touchCurY - touchStartY
            val len = sqrt(dx * dx + dy * dy)
            if (len > 10f) {
                eng.setThrust(dx / len, dy / len)
            } else {
                eng.setThrust(0f, 0f)
            }
        } else {
            eng.clearThrust()
        }

        // Update engine
        val prevState = eng.state
        eng.update(dt)

        // Check for state transitions
        if (prevState == GameEngine.GameState.PLAYING && eng.state != GameEngine.GameState.PLAYING) {
            when (eng.state) {
                GameEngine.GameState.WON -> {
                    currentBabble = "Mars! I made it!"
                    puppet.speechText = currentBabble
                    babbler.sayWin()
                }
                GameEngine.GameState.LOST_CRASH -> {
                    currentBabble = "Rapid unscheduled disassembly!"
                    puppet.speechText = currentBabble
                    babbler.sayCrash()
                }
                GameEngine.GameState.LOST_FUEL -> {
                    currentBabble = "Out of fuel! Mars is patient."
                    puppet.speechText = currentBabble
                    babbler.sayFuelLow()
                }
                else -> {}
            }
            onGameOver?.invoke(eng.state, eng.score)
        }

        // Babble timer — Elon says random things during play
        if (isPlaying) {
            babbleTimer -= dt
            if (babbleTimer <= 0f) {
                currentBabble = babbles[rng.nextInt(babbles.size)]
                puppet.speechText = currentBabble
                babbler.sayRandom()
                babbleTimer = 4f + rng.nextFloat() * 4f
            }
        }

        // Update puppet — always animating
        val isTalking = isPlaying || eng.state == GameEngine.GameState.WON ||
                        eng.state == GameEngine.GameState.LOST_CRASH ||
                        eng.state == GameEngine.GameState.LOST_FUEL
        puppet.update(dt, isTalking)
    }

    private fun drawFrame(dt: Float) {
        val eng = engine ?: return
        val rend = renderer ?: return
        val holder = holder
        var canvas: Canvas? = null
        try {
            canvas = holder.lockCanvas() ?: return
            val isTalking = eng.state == GameEngine.GameState.PLAYING ||
                            eng.state == GameEngine.GameState.WON ||
                            eng.state == GameEngine.GameState.LOST_CRASH ||
                            eng.state == GameEngine.GameState.LOST_FUEL
            rend.draw(
                canvas = canvas,
                width = width.toFloat(),
                height = height.toFloat(),
                dt = dt,
                isPuppetTalking = isTalking
            )
        } catch (e: Exception) {
            // ignore
        } finally {
            if (canvas != null) holder.unlockCanvasAndPost(canvas)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchActive = true
                touchStartX = event.x
                touchStartY = event.y
                touchCurX = event.x
                touchCurY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                touchCurX = event.x
                touchCurY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchActive = false
            }
        }
        return true
    }

    fun destroy() {
        stopLoop()
        babbler.shutdown()
    }
}
