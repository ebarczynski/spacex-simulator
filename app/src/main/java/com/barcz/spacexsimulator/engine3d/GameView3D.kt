package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/**
 * Racing game view — on-rails, left/right steering + boost.
 * Touch left/right half of screen to steer, hold both sides to boost.
 */
class GameView3D(context: Context) : View(context) {

    val engine = GameEngine3D()
    private val renderer = Canvas3DRenderer()
    private val voice = VoiceManager(context)

    var onGameOver: ((GameEngine3D.GameState, Int) -> Unit)? = null
    var onHudUpdate: ((Float, Int, Float, Int, Int, Float) -> Unit)? = null
    var onVoicePlaying: ((Boolean) -> Unit)? = null
    var onCaptionChanged: ((String) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var gameThread: Thread? = null
    @Volatile private var running = false

    // Touch state — dual-touch steering
    private var leftTouch = false
    private var rightTouch = false
    private var leftTouchId = -1
    private var rightTouchId = -1

    private var lastFrameTime = System.currentTimeMillis()
    private var hudThrottle = 0f

    init {
        running = true
        gameThread = Thread {
            while (running) {
                val now = System.currentTimeMillis()
                val dt = minOf((now - lastFrameTime) / 1000f, 0.05f)
                lastFrameTime = now

                updateGame(dt)
                postInvalidate()

                val frameTime = System.currentTimeMillis() - now
                val sleepTime = (16 - frameTime).coerceAtLeast(1)
                Thread.sleep(sleepTime)
            }
        }.also { it.name = "GameLoop"; it.isDaemon = true; it.start() }
    }

    fun startGame() {
        engine.startGame()
        voice.onPlayStart = {
            mainHandler.post { onVoicePlaying?.invoke(true) }
            mainHandler.post { onCaptionChanged?.invoke(voice.currentCaption) }
        }
        voice.onPlayEnd = {
            mainHandler.post { onVoicePlaying?.invoke(false) }
            mainHandler.post { onCaptionChanged?.invoke("") }
        }
        voice.playIntro()
        voice.startMusic()
    }

    fun setVehicle(isCybertruck: Boolean) {
        engine.setVehicle(isCybertruck)
    }

    private fun updateGame(dt: Float) {
        if (width == 0 || height == 0) return
        renderer.setScreenSize(width.toFloat(), height.toFloat())

        // Steering from touch state
        var steer = 0f
        if (leftTouch) steer -= 1f
        if (rightTouch) steer += 1f
        engine.setSteer(steer)

        // Boost = hold both sides
        engine.setBoost(leftTouch && rightTouch)

        val prevState = engine.state
        engine.update(dt)

        // Handle voice events
        val event = engine.consumeVoiceEvent()
        if (event != GameEngine3D.VoiceEvent.NONE) {
            voice.playEvent(event)
        }

        // Babble
        if (engine.isReadyToBabble()) {
            voice.playRandomBabble()
        }

        // State transitions
        if (prevState == GameEngine3D.GameState.PLAYING && engine.state != GameEngine3D.GameState.PLAYING) {
            val finalState = engine.state
            val finalScore = engine.score
            mainHandler.post { onGameOver?.invoke(finalState, finalScore) }
        }

        // HUD update
        hudThrottle += dt
        if (hudThrottle > 0.1f) {
            hudThrottle = 0f
            val f = engine.fuel; val s = engine.score; val p = engine.progress()
            val r = engine.rank; val l = engine.lap; val sp = engine.shipSpeed
            mainHandler.post { onHudUpdate?.invoke(f, s, p, r, l, sp) }
        }
    }

    override fun onDraw(canvas: Canvas) {
        renderer.draw(canvas, engine, 0.016f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val center = width / 2f
                if (event.x < center) {
                    leftTouch = true; leftTouchId = event.getPointerId(0)
                } else {
                    rightTouch = true; rightTouchId = event.getPointerId(0)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val x = event.getX(idx)
                val center = width / 2f
                val pid = event.getPointerId(idx)
                if (x < center && !leftTouch) {
                    leftTouch = true; leftTouchId = pid
                } else if (x >= center && !rightTouch) {
                    rightTouch = true; rightTouchId = pid
                }
            }
            MotionEvent.ACTION_UP -> {
                leftTouch = false; rightTouch = false
                leftTouchId = -1; rightTouchId = -1
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                if (pid == leftTouchId) { leftTouch = false; leftTouchId = -1 }
                if (pid == rightTouchId) { rightTouch = false; rightTouchId = -1 }
            }
        }
        return true
    }

    fun destroy() {
        running = false
        voice.release()
    }
}
