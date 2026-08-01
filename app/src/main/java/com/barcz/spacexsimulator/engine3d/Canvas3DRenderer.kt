package com.barcz.spacexsimulator.engine3d

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.*

/**
 * Pseudo-3D racing renderer — perspective road receding into distance.
 * Classic arcade racer style (like OutRun/Pole Position).
 * Neon space aesthetic.
 */
class Canvas3DRenderer {

    private var time = 0f
    private var screenW = 1920f
    private var screenH = 1080f

    // Horizon position (vanishing point)
    private val horizonY get() = screenH * 0.32f
    private val roadScale get() = screenW * 0.45f

    // === Paints ===
    private val skyPaint = Paint().apply { isAntiAlias = true }
    private val roadPaint = Paint().apply { isAntiAlias = true }
    private val linePaint = Paint().apply { isAntiAlias = true; strokeWidth = 3f }
    private val starPaint = Paint().apply { isAntiAlias = true }
    private val obstaclePaint = Paint().apply { isAntiAlias = true }
    private val particlePaint = Paint().apply { isAntiAlias = true }
    private val popupPaint = Paint().apply { isAntiAlias = true; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
    private val racerPaint = Paint().apply { isAntiAlias = true }
    private val marsPaint = Paint().apply { isAntiAlias = true }
    private val labelPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE; textSize = 22f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    fun setScreenSize(w: Float, h: Float) {
        screenW = w; screenH = h
    }

    /**
     * Project a road position to screen coordinates.
     * @param zProgress distance ahead (0 = at ship, increasing = farther)
     * @param lateral lateral position (-1 = left edge, 1 = right edge, 0 = center)
     * @return floatArrayOf(screenX, screenY, scale) or null if too far
     */
    private fun project(zProgress: Float, lateral: Float): FloatArray? {
        if (zProgress < 0f) return null
        // Perspective: farther = closer to horizon, smaller scale
        val scale = 1f / (1f + zProgress * 0.04f)
        val sy = horizonY + (screenH - horizonY) * scale
        val sx = screenW / 2f + lateral * roadScale * scale
        return floatArrayOf(sx, sy, scale)
    }

    fun draw(canvas: Canvas, engine: GameEngine3D, dt: Float) {
        time += dt

        // === SKY ===
        skyPaint.shader = LinearGradient(0f, 0f, 0f, horizonY + 50f,
            intArrayOf(0xFF040414.toInt(), 0xFF0A0A30.toInt(), 0xFF1A0A40.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, screenW, horizonY + 50f, skyPaint)

        // === STARS ===
        for (s in engine.stars) {
            val twinkle = 0.5f + 0.5f * sin(time * 2f + s.phase)
            starPaint.color = Color.WHITE
            starPaint.alpha = (s.brightness * twinkle * 200).toInt().coerceIn(20, 255)
            val sx = screenW / 2f + s.x * screenW * 0.5f
            canvas.drawCircle(sx, s.y * horizonY, s.brightness * 1.5f, starPaint)
        }

        // === MARS on horizon ===
        val marsGlow = 0.9f + 0.1f * sin(time)
        marsPaint.shader = RadialGradient(
            screenW / 2f, horizonY * 0.55f, 30f * marsGlow,
            intArrayOf(0xFFFF4400.toInt(), 0xFFCC2200.toInt(), 0x00CC2200),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(screenW / 2f, horizonY * 0.55f, 30f * marsGlow, marsPaint)

        // === GROUND ===
        canvas.drawRect(0f, horizonY, screenW, screenH, roadPaint.apply { shader = null; color = 0xFF0A0A18.toInt() })

        // === ROAD ===
        drawRoad(canvas, engine)

        // === OBSTACLES ===
        drawObstacles(canvas, engine)

        // === AI RACERS ===
        drawRacers(canvas, engine)

        // === PARTICLES ===
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val proj = project(0f, p.x) ?: continue
            particlePaint.color = Color.rgb(
                (p.r * 255).toInt().coerceIn(0, 255),
                (p.g * 255).toInt().coerceIn(0, 255),
                (p.b * 255).toInt().coerceIn(0, 255)
            )
            particlePaint.alpha = (alpha * 255).toInt()
            canvas.drawCircle(proj[0], proj[1] + p.y * 50f, p.size * (1f + alpha), particlePaint)
        }

        // === POPUPS ===
        for (popup in engine.popups) {
            val alpha = (popup.life / popup.maxLife).coerceIn(0f, 1f)
            popupPaint.textSize = 56f * (1f + (1f - alpha) * 0.5f)
            popupPaint.color = Color.rgb(
                (popup.color.x * 255).toInt().coerceIn(0, 255),
                (popup.color.y * 255).toInt().coerceIn(0, 255),
                (popup.color.z * 255).toInt().coerceIn(0, 255)
            )
            popupPaint.alpha = (alpha * 255).toInt()
            popupPaint.setShadowLayer(8f, 0f, 0f, popupPaint.color)
            canvas.drawText(popup.text, screenW / 2f, screenH * 0.4f, popupPaint)
            popupPaint.clearShadowLayer()
        }

        // === PLAYER SHIP (bottom center) ===
        drawShip(canvas, engine)
    }

    private fun drawRoad(canvas: Canvas, engine: GameEngine3D) {
        // Draw road as a series of trapezoid segments for perspective
        val trackOffset = engine.trackProgress
        val segments = 60
        for (i in segments downTo 1) {
            val zFar = (i - 1) * 8f
            val zNear = i * 8f
            val curveFar = engine.trackCenterAt(trackOffset + zFar * 50f)
            val curveNear = engine.trackCenterAt(trackOffset + zNear * 50f)

            val p1 = project(zFar, -1f + curveFar) ?: continue
            val p2 = project(zFar, 1f + curveFar) ?: continue
            val p3 = project(zNear, 1f + curveNear) ?: continue
            val p4 = project(zNear, -1f + curveNear) ?: continue

            // Alternating road colors for speed sensation
            val seg = ((trackOffset / 50f) + i).toInt()
            val isLight = seg % 2 == 0

            val roadColor = if (isLight) 0xFF121228.toInt() else 0xFF0E0E1E.toInt()
            roadPaint.color = roadColor
            val path = Path().apply {
                moveTo(p1[0], p1[1]); lineTo(p2[0], p2[1])
                lineTo(p3[0], p3[1]); lineTo(p4[0], p4[1]); close()
            }
            canvas.drawPath(path, roadPaint)

            // Neon edge lines (cyan)
            val edgeAlpha = (255 * (1f - zFar / 480f)).toInt().coerceIn(30, 255)
            linePaint.color = 0xFF00DDFF.toInt()
            linePaint.alpha = edgeAlpha
            linePaint.strokeWidth = maxOf(1f, p3[2] * 4f)
            // Left edge
            canvas.drawLine(p4[0], p4[1], p1[0], p1[1], linePaint)
            // Right edge
            canvas.drawLine(p3[0], p3[1], p2[0], p2[1], linePaint)

            // Center dashed line (yellow)
            if (isLight) {
                val c1 = project(zFar, curveFar) ?: continue
                val c2 = project(zNear, curveNear) ?: continue
                linePaint.color = 0xFFFFEE00.toInt()
                linePaint.alpha = edgeAlpha
                linePaint.strokeWidth = maxOf(1f, p3[2] * 3f)
                canvas.drawLine(c1[0], c1[1], c2[0], c2[1], linePaint)
            }

            // Hazard stripes on edges every few segments
            if (seg % 4 == 0 && p3[2] > 0.05f) {
                linePaint.color = if (isLight) 0xFF222222.toInt() else 0xFF444444.toInt()
                linePaint.alpha = 200
                linePaint.strokeWidth = maxOf(1f, p3[2] * 5f)
                // Left hazard
                val hp1 = project(zFar, -1.15f + curveFar) ?: continue
                val hp2 = project(zNear, -1.15f + curveNear) ?: continue
                canvas.drawLine(hp1[0], hp1[1], hp2[0], hp2[1], linePaint)
                val hp3 = project(zFar, 1.15f + curveFar) ?: continue
                val hp4 = project(zNear, 1.15f + curveNear) ?: continue
                canvas.drawLine(hp3[0], hp3[1], hp4[0], hp4[1], linePaint)
            }
        }
    }

    private fun drawObstacles(canvas: Canvas, engine: GameEngine3D) {
        for (obs in engine.obstacles) {
            if (obs.hit) continue
            val distAhead = obs.progress - engine.trackProgress
            if (distAhead < 0f || distAhead > 480f) continue

            val curve = engine.trackCenterAt(obs.progress)
            val lateral = obs.lane + curve
            val proj = project(distAhead * 0.08f, lateral) ?: continue

            when (obs.type) {
                GameEngine3D.Obstacle.Type.ASTEROID -> {
                    val r = 40f * proj[2]
                    if (r < 1f) continue
                    // Brown rocky asteroid with shadow
                    obstaclePaint.color = 0xFF6D4C41.toInt()
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r, obstaclePaint)
                    // Lighter top
                    obstaclePaint.color = 0xFF8D6E63.toInt()
                    canvas.drawCircle(proj[0] - r * 0.15f, proj[1] - r * 0.65f, r * 0.7f, obstaclePaint)
                    // Crater details
                    if (r > 6f) {
                        obstaclePaint.color = 0xFF4E342E.toInt()
                        canvas.drawCircle(proj[0] + r * 0.2f, proj[1] - r * 0.3f, r * 0.15f, obstaclePaint)
                        canvas.drawCircle(proj[0] - r * 0.3f, proj[1] - r * 0.7f, r * 0.1f, obstaclePaint)
                    }
                }
                GameEngine3D.Obstacle.Type.FUEL_POD -> {
                    val r = 18f * proj[2]
                    if (r < 0.5f) continue
                    val pulse = 1f + sin(time * 4f + obs.phase) * 0.15f
                    // Glow
                    obstaclePaint.color = 0x444CAF50
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r * 2f * pulse, obstaclePaint)
                    obstaclePaint.color = 0xFF4CAF50.toInt()
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r * pulse, obstaclePaint)
                }
                GameEngine3D.Obstacle.Type.BOOST_PAD -> {
                    val w = 60f * proj[2]
                    val h = 30f * proj[2]
                    if (w < 2f) continue
                    val pulse = 0.7f + 0.3f * sin(time * 6f + obs.phase)
                    obstaclePaint.color = Color.argb(200, 0, (180 * pulse).toInt(), 255)
                    val path = Path().apply {
                        moveTo(proj[0], proj[1] - h)      // top
                        lineTo(proj[0] + w / 2, proj[1])  // right
                        lineTo(proj[0], proj[1] + h * 0.3f) // bottom
                        lineTo(proj[0] - w / 2, proj[1])  // left
                        close()
                    }
                    canvas.drawPath(path, obstaclePaint)
                }
                GameEngine3D.Obstacle.Type.GRAVITY_WELL -> {
                    val r = 50f * proj[2]
                    if (r < 1f) continue
                    // BIG glowing purple vortex on the road surface
                    val rot = time * 3f + obs.phase
                    val pulse = 0.85f + 0.15f * sin(time * 4f + obs.phase)

                    // === GRAVITY FIELD OF ACTION — vector arrows pointing inward ===
                    // Draw arrows on a ring around the well showing pull direction
                    val fieldR = r * 2.5f  // field radius
                    if (fieldR > 5f) {
                        val fieldAlpha = (60 + 100 * (1f - distAhead / 400f)).toInt().coerceIn(30, 160)
                        val arrowPaint = Paint().apply {
                            color = Color.argb(fieldAlpha, 180, 80, 255)
                            isAntiAlias = true
                            strokeWidth = maxOf(1f, proj[2] * 3f)
                            style = Paint.Style.STROKE
                        }
                        val arrowFill = Paint().apply {
                            color = Color.argb(fieldAlpha, 180, 80, 255)
                            isAntiAlias = true
                            style = Paint.Style.FILL
                        }
                        // Draw 8 arrows around the ring, pointing inward
                        val numArrows = 8
                        for (i in 0 until numArrows) {
                            val angle = (i.toFloat() / numArrows) * 2f * Math.PI.toFloat() + rot * 0.3f
                            // Arrow start (outer ring) — pointing toward center
                            val startX = proj[0] + cos(angle) * fieldR
                            val startY = proj[1] + sin(angle) * fieldR * 0.5f // flatten for road perspective
                            // Arrow end (closer to center)
                            val endX = proj[0] + cos(angle) * fieldR * 0.6f
                            val endY = proj[1] + sin(angle) * fieldR * 0.3f

                            canvas.drawLine(startX, startY, endX, endY, arrowPaint)

                            // Arrowhead at end
                            val arrowSize = maxOf(2f, proj[2] * 6f)
                            val perpX = -sin(angle) * arrowSize
                            val perpY = cos(angle) * arrowSize * 0.5f
                            val arrowPath = Path().apply {
                                moveTo(endX, endY)
                                lineTo(endX - cos(angle) * arrowSize + perpX * 0.5f,
                                       endY - sin(angle) * arrowSize * 0.5f + perpY * 0.5f)
                                lineTo(endX - cos(angle) * arrowSize - perpX * 0.5f,
                                       endY - sin(angle) * arrowSize * 0.5f - perpY * 0.5f)
                                close()
                            }
                            canvas.drawPath(arrowPath, arrowFill)
                        }

                        // Faint field boundary ring
                        arrowPaint.alpha = 40
                        canvas.drawOval(android.graphics.RectF(
                            proj[0] - fieldR, proj[1] - fieldR * 0.5f,
                            proj[0] + fieldR, proj[1] + fieldR * 0.5f), arrowPaint)
                    }

                    // === The well itself ===
                    // Outer glow
                    obstaclePaint.color = Color.argb(80, 170, 0, 255)
                    canvas.drawCircle(proj[0], proj[1], r * 1.8f * pulse, obstaclePaint)
                    obstaclePaint.color = Color.argb(120, 200, 50, 255)
                    canvas.drawCircle(proj[0], proj[1], r * 1.3f * pulse, obstaclePaint)

                    // Spiral arms
                    obstaclePaint.style = Paint.Style.STROKE
                    obstaclePaint.color = 0xFFCC44FF.toInt()
                    obstaclePaint.strokeWidth = maxOf(2f, proj[2] * 5f)
                    obstaclePaint.alpha = 200
                    for (ring in 0..3) {
                        val rr = r * (0.3f + ring * 0.22f) * (1f + sin(rot + ring * 1.5f) * 0.12f)
                        canvas.drawCircle(proj[0], proj[1], rr, obstaclePaint)
                    }

                    // Bright center
                    obstaclePaint.style = Paint.Style.FILL
                    obstaclePaint.color = Color.argb(200, 220, 100, 255)
                    canvas.drawCircle(proj[0], proj[1], r * 0.2f * pulse, obstaclePaint)
                    obstaclePaint.color = 0xFFFFFFFF.toInt()
                    canvas.drawCircle(proj[0], proj[1], r * 0.08f, obstaclePaint)

                    // Label
                    if (r > 20f) {
                        val labelPaint2 = android.graphics.Paint().apply {
                            color = 0xFFCC44FF.toInt(); textSize = 24f; textAlign = Paint.Align.CENTER
                            isAntiAlias = true; isFakeBoldText = true
                        }
                        labelPaint2.setShadowLayer(6f, 0f, 0f, 0xFFCC44FF.toInt())
                        canvas.drawText("GRAVITY WELL", proj[0], proj[1] + r * 1.8f, labelPaint2)
                    }
                }
            }
        }
    }

    private fun drawRacers(canvas: Canvas, engine: GameEngine3D) {
        for (r in engine.racers) {
            val distAhead = r.progress - engine.trackProgress
            if (distAhead < -10f || distAhead > 480f) continue
            val z = if (distAhead < 0f) 0f else distAhead * 0.08f
            val curve = engine.trackCenterAt(r.progress)
            val proj = project(z, r.lane + curve) ?: continue

            val size = 20f * proj[2]
            if (size < 1f) continue

            racerPaint.color = Color.rgb(
                (r.color.x * 255).toInt().coerceIn(0, 255),
                (r.color.y * 255).toInt().coerceIn(0, 255),
                (r.color.z * 255).toInt().coerceIn(0, 255)
            )
            canvas.drawCircle(proj[0], proj[1] - size * 0.5f, size, racerPaint)
            // Trail
            racerPaint.alpha = 80
            canvas.drawCircle(proj[0], proj[1] - size * 0.3f, size * 0.7f, racerPaint)
            racerPaint.alpha = 255
        }
    }

    private fun drawShip(canvas: Canvas, engine: GameEngine3D) {
        val cx = screenW / 2f + engine.shipX * roadScale * 0.8f
        val cy = screenH * 0.82f
        val baseSize = minOf(screenW, screenH) * 0.06f

        // Ship shadow
        obstaclePaint.color = 0x44000000
        canvas.drawOval(android.graphics.RectF(cx - baseSize, cy + baseSize * 0.3f, cx + baseSize, cy + baseSize * 0.6f), obstaclePaint)

        // Flame (always burning — auto-forward)
        val flameLen = baseSize * (0.8f + sin(time * 20f) * 0.2f)
        if (engine.shipBoost > 0f) {
            // Boost flame — blue/cyan
            obstaclePaint.color = 0x88FFFF00.toInt()
            canvas.drawOval(android.graphics.RectF(
                cx - baseSize * 0.3f, cy + baseSize * 0.2f,
                cx + baseSize * 0.3f, cy + baseSize * 0.2f + flameLen * 1.5f), obstaclePaint)
        }
        obstaclePaint.color = 0x88FF6600.toInt()
        canvas.drawOval(android.graphics.RectF(
            cx - baseSize * 0.25f, cy + baseSize * 0.2f,
            cx + baseSize * 0.25f, cy + baseSize * 0.2f + flameLen), obstaclePaint)
        obstaclePaint.color = 0xFFFFEE00.toInt()
        canvas.drawOval(android.graphics.RectF(
            cx - baseSize * 0.15f, cy + baseSize * 0.2f,
            cx + baseSize * 0.15f, cy + baseSize * 0.2f + flameLen * 0.6f), obstaclePaint)

        // Ship body — top-down view of a rocket
        val bodyPaint = Paint().apply { isAntiAlias = true; color = 0xFFE8E8E8.toInt() }
        val finPaint = Paint().apply { isAntiAlias = true; color = 0xFFD32F2F.toInt() }
        val windowPaint = Paint().apply { isAntiAlias = true; color = 0xFF42A5F5.toInt() }

        // Tilt based on steering
        val tilt = engine.steerInput * baseSize * 0.15f

        // Fins
        val finPath = Path().apply {
            moveTo(cx - baseSize * 0.3f + tilt, cy + baseSize * 0.1f)
            lineTo(cx - baseSize * 0.6f + tilt, cy + baseSize * 0.3f)
            lineTo(cx - baseSize * 0.2f + tilt, cy + baseSize * 0.1f)
            close()
        }
        canvas.drawPath(finPath, finPaint)
        finPath.rewind()
        finPath.moveTo(cx + baseSize * 0.3f - tilt, cy + baseSize * 0.1f)
        finPath.lineTo(cx + baseSize * 0.6f - tilt, cy + baseSize * 0.3f)
        finPath.lineTo(cx + baseSize * 0.2f - tilt, cy + baseSize * 0.1f)
        finPath.close()
        canvas.drawPath(finPath, finPaint)

        // Body — elongated diamond pointing up
        val bodyPath = Path().apply {
            moveTo(cx, cy - baseSize * 0.8f)           // nose
            lineTo(cx + baseSize * 0.3f, cy - baseSize * 0.2f)
            lineTo(cx + baseSize * 0.3f, cy + baseSize * 0.2f)
            lineTo(cx - baseSize * 0.3f, cy + baseSize * 0.2f)
            lineTo(cx - baseSize * 0.3f, cy - baseSize * 0.2f)
            close()
        }
        canvas.drawPath(bodyPath, bodyPaint)

        // Window
        canvas.drawCircle(cx, cy - baseSize * 0.3f, baseSize * 0.15f, windowPaint)

        // Blue stripe
        val stripePaint = Paint().apply { color = 0xFF1976D2.toInt(); isAntiAlias = true }
        canvas.drawRect(cx - baseSize * 0.3f, cy - baseSize * 0.1f, cx + baseSize * 0.3f, cy + baseSize * 0.0f, stripePaint)
    }
}
