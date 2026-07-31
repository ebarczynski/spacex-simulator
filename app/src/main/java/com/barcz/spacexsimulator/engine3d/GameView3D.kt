package com.barcz.spacexsimulator.engine3d

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sqrt

/**
 * GLSurfaceView that runs the 3D game loop.
 * Touch drag controls: the drag direction relative to ship sets thrust direction.
 */
class GameView3D(context: Context) : GLSurfaceView(context) {

    private val engine = GameEngine3D()
    private val renderer = Renderer3D()
    private val voice = VoiceManager(context)

    var onGameOver: ((GameEngine3D.GameState, Int) -> Unit)? = null
    var onHudUpdate: ((Float, Int, Float) -> Unit)? = null
    var onVoicePlaying: ((Boolean) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    // Touch state
    private var touchActive = false
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchCurX = 0f
    private var touchCurY = 0f

    init {
        setEGLContextClientVersion(2)
        // Don't use explicit config chooser — let the system pick defaults
        // This avoids config-matching issues on some devices

        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                try {
                    renderer.onSurfaceCreated()
                } catch (e: Exception) {
                    android.util.Log.e("GameView3D", "onSurfaceCreated FAILED", e)
                }
            }

            override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
                renderer.onSurfaceChanged(w, h)
            }

            override fun onDrawFrame(gl: GL10?) {
                val dt = lastFrameTime.let {
                    val now = System.currentTimeMillis()
                    val d = minOf((now - it) / 1000f, 0.05f)
                    lastFrameTime = now
                    d
                }
                updateGame(dt)
                try {
                    renderer.drawFrame(engine, dt)
                } catch (e: Exception) {
                    android.util.Log.e("GameView3D", "drawFrame FAILED", e)
                }
            }
        })

        renderMode = RENDERMODE_CONTINUOUSLY
    }

    private var lastFrameTime = System.currentTimeMillis()

    fun startGame() {
        queueEvent { engine.startGame() }
        voice.onPlayStart = { onVoicePlaying?.invoke(true) }
        voice.onPlayEnd = { onVoicePlaying?.invoke(false) }
        voice.playIntro()
    }

    private fun updateGame(dt: Float) {
        // Thrust from touch
        if (engine.state == GameEngine3D.GameState.PLAYING && touchActive) {
            val dx = touchCurX - touchStartX
            val dy = touchCurY - touchStartY
            val len = sqrt(dx * dx + dy * dy)
            if (len > 15f) {
                // Screen drag maps to world thrust direction
                // dx → thrust in +x (toward Mars), dy → thrust in -z (up on screen)
                val nx = (dx / len).coerceIn(-1f, 1f)
                val nz = -(dy / len).coerceIn(-1f, 1f) // invert Y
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

        // Random babble during play
        if (engine.isReadyToBabble()) {
            voice.playRandomBabble()
        }

        // HUD update callback (throttled to ~10fps to avoid Compose spam)
        hudThrottle += dt
        if (hudThrottle > 0.1f) {
            hudThrottle = 0f
            val f = engine.fuel; val s = engine.score; val p = engine.progress()
            mainHandler.post { onHudUpdate?.invoke(f, s, p) }
        }
    }

    private var hudThrottle = 0f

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
        voice.release()
    }
}
