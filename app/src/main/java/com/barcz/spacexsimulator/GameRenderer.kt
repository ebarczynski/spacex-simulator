package com.barcz.spacexsimulator

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.DashPathEffect
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.atan2

/**
 * Draws the entire game scene: starfield, planets, asteroids, rocket, fuel pods, particles, HUD.
 * Also draws the Elon puppet head overlay.
 */
class GameRenderer(
    private val engine: GameEngine,
    private val puppet: ElonPuppet
) {
    // Paints
    private val bgPaint = Paint().apply { isAntiAlias = true }
    private val starPaint = Paint().apply { isAntiAlias = true }
    private val marsPaint = Paint().apply { isAntiAlias = true; color = 0xFFE65100.toInt() }
    private val marsDetailPaint = Paint().apply { isAntiAlias = true; color = 0xFFBF360C.toInt() }
    private val marsGlowPaint = Paint().apply { isAntiAlias = true; color = 0x44FF6F00; style = Paint.Style.STROKE; strokeWidth = 4f }
    private val rocketBodyPaint = Paint().apply { isAntiAlias = true; color = 0xFFE0E0E0.toInt() }
    private val rocketAccentPaint = Paint().apply { isAntiAlias = true; color = 0xFF1976D2.toInt() }
    private val rocketWindowPaint = Paint().apply { isAntiAlias = true; color = 0xFF42A5F5.toInt() }
    private val rocketFlamePaint = Paint().apply { isAntiAlias = true; color = 0xFFFF6F00.toInt() }
    private val rocketFlameCorePaint = Paint().apply { isAntiAlias = true; color = 0xFFFFEB3B.toInt() }
    private val asteroidPaint = Paint().apply { isAntiAlias = true; color = 0xFF8D6E63.toInt() }
    private val asteroidDetailPaint = Paint().apply { isAntiAlias = true; color = 0xFF6D4C41.toInt() }
    private val fuelPodPaint = Paint().apply { isAntiAlias = true; color = 0xFF66BB6A.toInt() }
    private val fuelPodIconPaint = Paint().apply { isAntiAlias = true; color = 0xFFFFFFFF.toInt(); textSize = 24f; textAlign = Paint.Align.CENTER }
    private val particlePaint = Paint().apply { isAntiAlias = true }
    private val hudTextPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE; textSize = 36f; isFakeBoldText = true }
    private val hudLabelPaint = Paint().apply { isAntiAlias = true; color = 0xAAFFFFFF.toInt(); textSize = 22f }
    private val progressBarBgPaint = Paint().apply { isAntiAlias = true; color = 0x44FFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 8f }
    private val progressBarFillPaint = Paint().apply { isAntiAlias = true; color = 0xFF4CAF50.toInt(); style = Paint.Style.STROKE; strokeWidth = 8f }
    private val fuelBarBgPaint = Paint().apply { isAntiAlias = true; color = 0x44FFFFFF.toInt(); style = Paint.Style.FILL }
    private val fuelBarFillPaint = Paint().apply { isAntiAlias = true; color = 0xFFFFEB3B.toInt(); style = Paint.Style.FILL }
    private val fuelBarLowPaint = Paint().apply { isAntiAlias = true; color = 0xFFEF5350.toInt(); style = Paint.Style.FILL }
    private val dashPaint = Paint().apply { isAntiAlias = true; color = 0x33FFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f; pathEffect = DashPathEffect(floatArrayOf(10f, 20f), 0f) }
    private val trailPaint = Paint().apply { isAntiAlias = true; color = 0x66FFEB3B; style = Paint.Style.STROKE; strokeWidth = 6f }

    private var time: Float = 0f

    fun draw(canvas: Canvas, width: Float, height: Float, dt: Float, isPuppetTalking: Boolean) {
        time += dt

        // Background gradient (deep space)
        bgPaint.shader = LinearGradient(0f, 0f, 0f, height,
            intArrayOf(0xFF0a0a1a.toInt(), 0xFF1a1a2e.toInt(), 0xFF0d1b2a.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // Stars
        for (s in engine.stars) {
            val twinkle = 0.5f + 0.5f * sin(time * s.twinkleSpeed + s.x * 0.01f)
            starPaint.color = Color.WHITE
            starPaint.alpha = (s.brightness * twinkle * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(s.x, s.y, 1.5f, starPaint)
        }

        // Trajectory dash line from rocket to Mars (guidance)
        if (engine.state == GameEngine.GameState.PLAYING) {
            canvas.drawLine(engine.rocketX, engine.rocketY, engine.marsX, engine.marsY, dashPaint)
        }

        // Mars
        drawMars(canvas)

        // Fuel pods
        for (fp in engine.fuelPods) {
            val bobY = sin(fp.bob) * 5f
            // Glow
            particlePaint.color = 0x224CAF50
            canvas.drawCircle(fp.x, fp.y + bobY, fp.radius + 8f, particlePaint)
            // Pod
            canvas.drawCircle(fp.x, fp.y + bobY, fp.radius, fuelPodPaint)
            fuelPodIconPaint.color = Color.WHITE
            canvas.drawText("⛽", fp.x, fp.y + bobY + 8f, fuelPodIconPaint)
            // Pulse ring
            particlePaint.color = 0x444CAF50
            particlePaint.style = Paint.Style.STROKE
            particlePaint.strokeWidth = 2f
            val pulseR = fp.radius + 4f + sin(time * 3f + fp.x * 0.01f) * 4f
            canvas.drawCircle(fp.x, fp.y + bobY, pulseR, particlePaint)
            particlePaint.style = Paint.Style.FILL
        }

        // Asteroids
        for (a in engine.asteroids) {
            canvas.save()
            canvas.translate(a.x, a.y)
            canvas.rotate(a.rotation)
            // Irregular asteroid shape
            val path = Path()
            val pts = 8
            for (i in 0 until pts) {
                val angle = (i.toFloat() / pts) * Math.PI.toFloat() * 2f
                val r = a.radius * (0.8f + 0.2f * sin(angle * 3f + a.x))
                val px = cos(angle) * r
                val py = sin(angle) * r
                if (i == 0) path.moveTo(px, py)
                else path.lineTo(px, py)
            }
            path.close()
            canvas.drawPath(path, asteroidPaint)
            // Craters
            asteroidDetailPaint.color = 0xFF6D4C41.toInt()
            canvas.drawCircle(-a.radius * 0.3f, -a.radius * 0.2f, a.radius * 0.15f, asteroidDetailPaint)
            canvas.drawCircle(a.radius * 0.25f, a.radius * 0.1f, a.radius * 0.1f, asteroidDetailPaint)
            canvas.restore()
        }

        // Rocket trail
        if (engine.trail.size > 1) {
            for (i in 1 until engine.trail.size) {
                val alpha = (i.toFloat() / engine.trail.size) * 0.5f
                trailPaint.color = (alpha * 255).toInt().coerceIn(0, 255) * 0x01000000 or 0x00FFEB3B
                trailPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
                trailPaint.strokeWidth = (i.toFloat() / engine.trail.size) * 8f
                canvas.drawLine(engine.trail[i - 1].first, engine.trail[i - 1].second,
                    engine.trail[i].first, engine.trail[i].second, trailPaint)
            }
        }

        // Particles
        for (p in engine.particles) {
            val alpha = (p.life).coerceIn(0f, 1f)
            particlePaint.color = p.color
            particlePaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(p.x, p.y, 4f * alpha + 1f, particlePaint)
        }
        // Rocket
        if (engine.state == GameEngine.GameState.PLAYING || engine.state == GameEngine.GameState.MENU) {
            drawRocket(canvas)
        }

        // HUD
        drawHUD(canvas, width, height)

        // Puppet head — bottom-left corner, puppet-style, talking during play
        if (engine.state == GameEngine.GameState.PLAYING ||
            engine.state == GameEngine.GameState.WON ||
            engine.state == GameEngine.GameState.LOST_CRASH ||
            engine.state == GameEngine.GameState.LOST_FUEL) {
            val puppetScale = minOf(width, height) / 500f * 1.3f
            val puppetCX = width * 0.12f
            val puppetCY = height * 0.78f
            puppet.draw(canvas, puppetCX, puppetCY, puppetScale, isPuppetTalking)
        }
    }

    private fun drawMars(canvas: Canvas) {
        val mx = engine.marsX
        val my = engine.marsY
        val r = engine.marsRadius

        // Atmospheric glow
        marsGlowPaint.alpha = (60 + sin(time * 2f) * 20).toInt().coerceIn(0, 100)
        canvas.drawCircle(mx, my, r + 12f, marsGlowPaint)
        marsGlowPaint.style = Paint.Style.FILL
        marsGlowPaint.alpha = 20
        canvas.drawCircle(mx, my, r + 25f, marsGlowPaint)
        marsGlowPaint.style = Paint.Style.STROKE

        // Planet body
        marsPaint.shader = android.graphics.RadialGradient(
            mx - r * 0.3f, my - r * 0.3f, r * 1.5f,
            intArrayOf(0xFFFF7043.toInt(), 0xFFE65100.toInt(), 0xFFBF360C.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(mx, my, r, marsPaint)

        // Surface details — craters
        marsDetailPaint.color = 0xFFBF360C.toInt()
        canvas.drawCircle(mx - r * 0.4f, my - r * 0.2f, r * 0.15f, marsDetailPaint)
        canvas.drawCircle(mx + r * 0.3f, my + r * 0.1f, r * 0.12f, marsDetailPaint)
        canvas.drawCircle(mx + r * 0.1f, my - r * 0.4f, r * 0.1f, marsDetailPaint)
        canvas.drawCircle(mx - r * 0.2f, my + r * 0.35f, r * 0.08f, marsDetailPaint)

        // Label
        hudLabelPaint.color = 0xFFE65100.toInt()
        hudLabelPaint.textSize = 28f
        hudLabelPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("MARS", mx, my + r + 30f, hudLabelPaint)
        hudLabelPaint.textAlign = Paint.Align.LEFT
        hudLabelPaint.textSize = 22f
        hudLabelPaint.color = 0xAAFFFFFF.toInt()
    }

    private fun drawRocket(canvas: Canvas) {
        canvas.save()
        canvas.translate(engine.rocketX, engine.rocketY)

        // Rotate rocket to face velocity direction
        val angle = if (engine.isThrusting) atan2(engine.thrustY, engine.thrustX) else 0f
        canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat())

        // Flame (only when thrusting)
        if (engine.isThrusting && engine.fuel > 0f) {
            val flameLen = 25f + (Math.random().toFloat() * 15f)
            // Outer flame
            rocketFlamePaint.color = 0x88FF6F00.toInt()
            val flamePath = Path().apply {
                moveTo(-20f, -8f)
                lineTo(-20f - flameLen, 0f)
                lineTo(-20f, 8f)
                close()
            }
            canvas.drawPath(flamePath, rocketFlamePaint)
            // Inner flame
            rocketFlameCorePaint.color = 0xFFFFEB3B.toInt()
            val innerPath = Path().apply {
                moveTo(-20f, -4f)
                lineTo(-20f - flameLen * 0.6f, 0f)
                lineTo(-20f, 4f)
                close()
            }
            canvas.drawPath(innerPath, rocketFlameCorePaint)
        }

        // Rocket body
        val bodyPath = Path().apply {
            moveTo(20f, 0f)       // nose
            lineTo(10f, -8f)
            lineTo(-15f, -8f)
            lineTo(-15f, 8f)
            lineTo(10f, 8f)
            close()
        }
        canvas.drawPath(bodyPath, rocketBodyPaint)

        // Stripe
        rocketAccentPaint.color = 0xFF1976D2.toInt()
        canvas.drawRect(RectF(-10f, -8f, 0f, 8f), rocketAccentPaint)

        // Window
        canvas.drawCircle(8f, 0f, 4f, rocketWindowPaint)

        // Fins
        val finPaint = Paint().apply { color = 0xFFD32F2F.toInt(); isAntiAlias = true }
        val topFin = Path().apply {
            moveTo(-15f, -8f)
            lineTo(-22f, -14f)
            lineTo(-15f, -5f)
            close()
        }
        val bottomFin = Path().apply {
            moveTo(-15f, 8f)
            lineTo(-22f, 14f)
            lineTo(-15f, 5f)
            close()
        }
        canvas.drawPath(topFin, finPaint)
        canvas.drawPath(bottomFin, finPaint)

        // "SpaceX" label
        val labelPaint = Paint().apply {
            color = 0xFF333333.toInt(); textSize = 7f; isAntiAlias = true; isFakeBoldText = true
        }
        canvas.save()
        canvas.rotate(-angle * 180f / Math.PI.toFloat())
        canvas.drawText("SpaceX", -12f, 1f, labelPaint)
        canvas.restore()

        canvas.restore()
    }

    private fun drawHUD(canvas: Canvas, width: Float, height: Float) {
        if (engine.state != GameEngine.GameState.PLAYING) return

        // Fuel bar — top left
        val fbX = 30f
        val fbY = 30f
        val fbW = 200f
        val fbH = 20f

        hudLabelPaint.color = 0xAAFFFFFF.toInt()
        canvas.drawText("FUEL", fbX, fbY - 5f, hudLabelPaint)

        canvas.drawRect(fbX, fbY, fbX + fbW, fbY + fbH, fuelBarBgPaint)
        val fuelW = fbW * (engine.fuel / 100f)
        val fuelPaint = if (engine.fuel < 30f) fuelBarLowPaint else fuelBarFillPaint
        canvas.drawRect(fbX, fbY, fbX + fuelW, fbY + fbH, fuelPaint)

        // Score — top right
        hudTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("SCORE: ${engine.score}", width - 30f, 50f, hudTextPaint)
        hudTextPaint.textAlign = Paint.Align.LEFT

        // Progress bar — top center (journey from Earth to Mars)
        val pbCx = width / 2f
        val pbY = 35f
        val pbW = width * 0.4f
        progressBarBgPaint.pathEffect = null
        canvas.drawLine(pbCx - pbW / 2f, pbY, pbCx + pbW / 2f, pbY, progressBarBgPaint)
        val progress = engine.progress()
        progressBarFillPaint.color = when {
            progress > 0.9f -> 0xFF4CAF50.toInt()
            progress > 0.5f -> 0xFFFFEB3B.toInt()
            else -> 0xFFFF5722.toInt()
        }
        canvas.drawLine(pbCx - pbW / 2f, pbY, pbCx - pbW / 2f + pbW * progress, pbY, progressBarFillPaint)

        // Earth and Mars icons on progress bar
        starPaint.color = 0xFF2196F3.toInt()
        canvas.drawCircle(pbCx - pbW / 2f, pbY, 6f, starPaint)
        starPaint.color = 0xFFE65100.toInt()
        canvas.drawCircle(pbCx + pbW / 2f, pbY, 6f, starPaint)

        // Rocket position marker on progress bar
        starPaint.color = Color.WHITE
        val markerX = pbCx - pbW / 2f + pbW * progress
        canvas.drawCircle(markerX, pbY, 5f, starPaint)
    }
}
