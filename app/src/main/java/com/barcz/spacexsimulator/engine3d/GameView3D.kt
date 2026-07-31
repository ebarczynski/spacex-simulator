package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.math.sqrt

/**
 * Game view using Android Canvas (NOT OpenGL).
 * Runs the game loop on a background thread, calls invalidate() to redraw.
 * This avoids all SurfaceView/Compose compositing problems.
 */
class GameView3D(context: Context) : View(context) {

    val engine = GameEngine3D()
    private val renderer = Canvas3DRenderer()
    private val voice = VoiceManager(context)

    var onGameOver: ((GameEngine3D.GameState, Int) -> Unit)? = null
    var onHudUpdate: ((Float, Int, Float) -> Unit)? = null
    var onVoicePlaying: ((Boolean) -> Unit)? = null
    var onCaptionChanged: ((String) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var gameThread: Thread? = null
    @Volatile private var running = false

    // Touch state
    private var touchActive = false
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchCurX = 0f
    private var touchCurY = 0f

    private var lastFrameTime = System.currentTimeMillis()
    private var hudThrottle = 0f

    init {
        // Start game loop thread
        running = true
        gameThread = Thread {
            while (running) {
                val now = System.currentTimeMillis()
                val dt = minOf((now - lastFrameTime) / 1000f, 0.05f)
                lastFrameTime = now

                updateGame(dt)

                // Trigger redraw on main thread
                postInvalidate()

                // Sleep to target ~60fps
                val frameTime = System.currentTimeMillis() - now
                val sleepTime = (16 - frameTime).coerceAtLeast(1)
                Thread.sleep(sleepTime)
            }
        }.also { it.name = "GameLoop"; it.start() }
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
    }

    private fun updateGame(dt: Float) {
        if (width == 0 || height == 0) return

        renderer.setScreenSize(width.toFloat(), height.toFloat())

        // Thrust from touch — intuitive mapping:
        // Drag UP on screen = thrust FORWARD (toward Mars, +X)
        // Drag LEFT/RIGHT on screen = thrust LEFT/RIGHT (-Z / +Z)
        if (engine.state == GameEngine3D.GameState.PLAYING && touchActive) {
            val dx = touchCurX - touchStartX
            val dy = touchCurY - touchStartY
            val len = sqrt(dx * dx + dy * dy)
            if (len > 15f) {
                // Screen dy inverted: dragging up = negative dy on screen
                // Forward = -dy (up) → +X thrust
                // Right = +dx → +Z thrust
                val nx = -(dy / len).coerceIn(-1f, 1f)  // up = forward
                val nz = (dx / len).coerceIn(-1f, 1f)   // right = right
                engine.setThrust(Vec3(nx, 0f, nz))
            } else {
                engine.clearThrust()
            }
        } else {
            engine.clearThrust()
        }

        val prevState = engine.state
        engine.update(dt)

        // State transitions
        if (prevState == GameEngine3D.GameState.PLAYING && engine.state != GameEngine3D.GameState.PLAYING) {
            when (engine.state) {
                GameEngine3D.GameState.WON -> voice.playWin()
                GameEngine3D.GameState.LOST_CRASH -> voice.playCrash()
                GameEngine3D.GameState.LOST_FUEL -> voice.playFuel()
                else -> {}
            }
            val finalState = engine.state
            val finalScore = engine.score
            mainHandler.post { onGameOver?.invoke(finalState, finalScore) }
        }

        // Random babble
        if (engine.isReadyToBabble()) {
            voice.playRandomBabble()
        }

        // HUD throttle
        hudThrottle += dt
        if (hudThrottle > 0.1f) {
            hudThrottle = 0f
            val f = engine.fuel; val s = engine.score; val p = engine.progress()
            mainHandler.post { onHudUpdate?.invoke(f, s, p) }
        }
    }

    override fun onDraw(canvas: Canvas) {
        renderer.draw(canvas, engine, 0.016f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchActive = true
                touchStartX = event.x; touchStartY = event.y
                touchCurX = event.x; touchCurY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                touchCurX = event.x; touchCurY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchActive = false
            }
        }
        return true
    }

    fun destroy() {
        running = false
        voice.release()
    }
}
