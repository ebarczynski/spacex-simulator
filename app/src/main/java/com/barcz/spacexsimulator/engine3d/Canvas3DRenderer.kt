package com.barcz.spacexsimulator.engine3d

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.*

/**
 * Pseudo-3D racing renderer with planets, cybertruck, big vehicle.
 */
class Canvas3DRenderer {

    private var time = 0f
    private var screenW = 1920f
    private var screenH = 1080f

    private val horizonY get() = screenH * 0.32f
    private val roadScale get() = screenW * 0.45f

    private val skyPaint = Paint().apply { isAntiAlias = true }
    private val roadPaint = Paint().apply { isAntiAlias = true }
    private val linePaint = Paint().apply { isAntiAlias = true; strokeWidth = 3f }
    private val starPaint = Paint().apply { isAntiAlias = true }
    private val obstaclePaint = Paint().apply { isAntiAlias = true }
    private val particlePaint = Paint().apply { isAntiAlias = true }
    private val popupPaint = Paint().apply { isAntiAlias = true; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
    private val racerPaint = Paint().apply { isAntiAlias = true }
    private val marsPaint = Paint().apply { isAntiAlias = true }

    fun setScreenSize(w: Float, h: Float) { screenW = w; screenH = h }

    private fun project(zProgress: Float, lateral: Float): FloatArray? {
        if (zProgress < 0f) return null
        val scale = 1f / (1f + zProgress * 0.04f)
        val sy = horizonY + (screenH - horizonY) * scale
        val sx = screenW / 2f + lateral * roadScale * scale
        return floatArrayOf(sx, sy, scale)
    }

    fun draw(canvas: Canvas, engine: GameEngine3D, dt: Float) {
        time += dt

        // Sky
        skyPaint.shader = LinearGradient(0f, 0f, 0f, horizonY + 50f,
            intArrayOf(0xFF040414.toInt(), 0xFF0A0A30.toInt(), 0xFF1A0A40.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, screenW, horizonY + 50f, skyPaint)

        // Stars
        for (s in engine.stars) {
            val twinkle = 0.5f + 0.5f * sin(time * 2f + s.phase)
            starPaint.color = Color.WHITE
            starPaint.alpha = (s.brightness * twinkle * 200).toInt().coerceIn(20, 255)
            val sx = screenW / 2f + s.x * screenW * 0.5f
            canvas.drawCircle(sx, s.y * horizonY, s.brightness * 1.5f, starPaint)
        }

        // Mars on horizon
        val marsGlow = 0.9f + 0.1f * sin(time)
        marsPaint.shader = RadialGradient(screenW / 2f, horizonY * 0.55f, 35f * marsGlow,
            intArrayOf(0xFFFF4400.toInt(), 0xFFCC2200.toInt(), 0x00CC2200),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(screenW / 2f, horizonY * 0.55f, 35f * marsGlow, marsPaint)

        // Ground
        roadPaint.shader = null; roadPaint.color = 0xFF0A0A18.toInt()
        canvas.drawRect(0f, horizonY, screenW, screenH, roadPaint)

        drawRoad(canvas, engine)
        drawObstacles(canvas, engine)
        drawRacers(canvas, engine)

        // Particles
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val proj = project(0f, p.x) ?: continue
            particlePaint.color = Color.rgb(
                (p.r * 255).toInt().coerceIn(0, 255),
                (p.g * 255).toInt().coerceIn(0, 255),
                (p.b * 255).toInt().coerceIn(0, 255))
            particlePaint.alpha = (alpha * 255).toInt()
            canvas.drawCircle(proj[0], proj[1] + p.y * 50f, p.size * (1f + alpha), particlePaint)
        }

        // Popups
        for (popup in engine.popups) {
            val alpha = (popup.life / popup.maxLife).coerceIn(0f, 1f)
            popupPaint.textSize = 56f * (1f + (1f - alpha) * 0.5f)
            popupPaint.color = Color.rgb(
                (popup.color.x * 255).toInt().coerceIn(0, 255),
                (popup.color.y * 255).toInt().coerceIn(0, 255),
                (popup.color.z * 255).toInt().coerceIn(0, 255))
            popupPaint.alpha = (alpha * 255).toInt()
            popupPaint.setShadowLayer(8f, 0f, 0f, popupPaint.color)
            canvas.drawText(popup.text, screenW / 2f, screenH * 0.4f, popupPaint)
            popupPaint.clearShadowLayer()
        }

        drawVehicle(canvas, engine)
    }

    private fun drawRoad(canvas: Canvas, engine: GameEngine3D) {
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

            val seg = ((trackOffset / 50f) + i).toInt()
            val isLight = seg % 2 == 0
            roadPaint.color = if (isLight) 0xFF121228.toInt() else 0xFF0E0E1E.toInt()
            canvas.drawPath(Path().apply {
                moveTo(p1[0], p1[1]); lineTo(p2[0], p2[1])
                lineTo(p3[0], p3[1]); lineTo(p4[0], p4[1]); close()
            }, roadPaint)

            val edgeAlpha = (255 * (1f - zFar / 480f)).toInt().coerceIn(30, 255)
            linePaint.color = 0xFF00DDFF.toInt()
            linePaint.alpha = edgeAlpha
            linePaint.strokeWidth = maxOf(1f, p3[2] * 4f)
            canvas.drawLine(p4[0], p4[1], p1[0], p1[1], linePaint)
            canvas.drawLine(p3[0], p3[1], p2[0], p2[1], linePaint)

            if (isLight) {
                val c1 = project(zFar, curveFar) ?: continue
                val c2 = project(zNear, curveNear) ?: continue
                linePaint.color = 0xFFFFEE00.toInt()
                linePaint.alpha = edgeAlpha
                linePaint.strokeWidth = maxOf(1f, p3[2] * 3f)
                canvas.drawLine(c1[0], c1[1], c2[0], c2[1], linePaint)
            }
        }
    }

    private fun drawObstacles(canvas: Canvas, engine: GameEngine3D) {
        for (obs in engine.obstacles) {
            if (obs.hit) continue
            val distAhead = obs.progress - engine.trackProgress
            if (distAhead < -10f || distAhead > 480f) continue

            val curve = engine.trackCenterAt(obs.progress)
            val lateral = obs.lane + curve
            val proj = project(distAhead * 0.08f, lateral) ?: continue

            when (obs.type) {
                GameEngine3D.Obstacle.Type.PLANET -> drawPlanet(canvas, obs, proj, distAhead)
                GameEngine3D.Obstacle.Type.ASTEROID -> {
                    val r = 35f * proj[2]
                    if (r < 1f) continue
                    obstaclePaint.color = 0xFF6D4C41.toInt()
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r, obstaclePaint)
                    obstaclePaint.color = 0xFF8D6E63.toInt()
                    canvas.drawCircle(proj[0] - r * 0.15f, proj[1] - r * 0.65f, r * 0.7f, obstaclePaint)
                    if (r > 6f) {
                        obstaclePaint.color = 0xFF4E342E.toInt()
                        canvas.drawCircle(proj[0] + r * 0.2f, proj[1] - r * 0.3f, r * 0.15f, obstaclePaint)
                    }
                }
                GameEngine3D.Obstacle.Type.FUEL_POD -> {
                    val r = 22f * proj[2]
                    if (r < 0.5f) continue
                    val pulse = 1f + sin(time * 4f + obs.phase) * 0.15f
                    obstaclePaint.color = 0x444CAF50
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r * 2f * pulse, obstaclePaint)
                    obstaclePaint.color = 0xFF4CAF50.toInt()
                    canvas.drawCircle(proj[0], proj[1] - r * 0.5f, r * pulse, obstaclePaint)
                }
                GameEngine3D.Obstacle.Type.BOOST_PAD -> {
                    val w = 60f * proj[2]
                    if (w < 2f) continue
                    val pulse = 0.7f + 0.3f * sin(time * 6f + obs.phase)
                    obstaclePaint.color = Color.argb(200, 0, (180 * pulse).toInt(), 255)
                    canvas.drawPath(Path().apply {
                        moveTo(proj[0], proj[1] - 30f * proj[2])
                        lineTo(proj[0] + w / 2, proj[1])
                        lineTo(proj[0], proj[1] + 10f * proj[2])
                        lineTo(proj[0] - w / 2, proj[1]); close()
                    }, obstaclePaint)
                }
                GameEngine3D.Obstacle.Type.GRAVITY_WELL -> drawGravityWell(canvas, obs, proj, distAhead)
            }
        }
    }

    private fun drawPlanet(canvas: Canvas, obs: GameEngine3D.Obstacle, proj: FloatArray, distAhead: Float) {
        val r = obs.planetRadius * roadScale * proj[2]
        if (r < 2f) return
        val c = obs.planetColor
        val pulse = 0.9f + 0.1f * sin(time * 2f + obs.phase)

        // === GRAVITY FIELD — big vectorized arrows ===
        val fieldR = r * 2f
        if (fieldR > 10f) {
            val fieldAlpha = (50 + 80 * (1f - distAhead / 480f)).toInt().coerceIn(30, 130)
            val arrowPaint = Paint().apply {
                color = Color.argb(fieldAlpha, (c.x * 200).toInt(), (c.y * 150).toInt(), (c.z * 255).toInt())
                isAntiAlias = true; strokeWidth = maxOf(1f, proj[2] * 3f); style = Paint.Style.STROKE
            }
            val arrowFill = Paint().apply {
                color = arrowPaint.color; isAntiAlias = true; style = Paint.Style.FILL
            }
            // 10 arrows pointing inward
            for (i in 0..9) {
                val angle = (i / 10f) * 2f * Math.PI.toFloat() + time * 0.5f
                val sx = proj[0] + cos(angle) * fieldR
                val sy = proj[1] + sin(angle) * fieldR * 0.5f
                val ex = proj[0] + cos(angle) * fieldR * 0.65f
                val ey = proj[1] + sin(angle) * fieldR * 0.35f
                canvas.drawLine(sx, sy, ex, ey, arrowPaint)
                val aSize = maxOf(3f, proj[2] * 8f)
                canvas.drawPath(Path().apply {
                    moveTo(ex, ey)
                    lineTo(ex - cos(angle) * aSize + sin(angle) * aSize * 0.4f,
                           ey - sin(angle) * aSize * 0.5f - cos(angle) * aSize * 0.2f)
                    lineTo(ex - cos(angle) * aSize - sin(angle) * aSize * 0.4f,
                           ey - sin(angle) * aSize * 0.5f + cos(angle) * aSize * 0.2f)
                    close()
                }, arrowFill)
            }
        }

        // Planet glow
        obstaclePaint.color = Color.argb(60, (c.x * 255).toInt(), (c.y * 255).toInt(), (c.z * 255).toInt())
        canvas.drawCircle(proj[0], proj[1], r * 1.4f * pulse, obstaclePaint)

        // Planet body — radial gradient
        obstaclePaint.shader = RadialGradient(
            proj[0] - r * 0.3f, proj[1] - r * 0.5f, r,
            intArrayOf(
                Color.rgb(min(255, (c.x * 255 + 60).toInt()), min(255, (c.y * 255 + 60).toInt()), min(255, (c.z * 255 + 60).toInt())),
                Color.rgb((c.x * 255).toInt(), (c.y * 255).toInt(), (c.z * 255).toInt()),
                Color.rgb((c.x * 128).toInt(), (c.y * 128).toInt(), (c.z * 128).toInt())
            ), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(proj[0], proj[1], r, obstaclePaint)
        obstaclePaint.shader = null

        // Label
        if (r > 15f) {
            val lp = Paint().apply {
                color = android.graphics.Color.WHITE; textSize = maxOf(16f, r * 0.35f)
                textAlign = Paint.Align.CENTER; isAntiAlias = true; isFakeBoldText = true
            }
            lp.setShadowLayer(6f, 0f, 0f, 0xFF000000.toInt())
            canvas.drawText(obs.planetName.uppercase(), proj[0], proj[1] + r * 1.3f, lp)
        }
    }

    private fun drawGravityWell(canvas: Canvas, obs: GameEngine3D.Obstacle, proj: FloatArray, distAhead: Float) {
        val r = 45f * proj[2]
        if (r < 1f) return
        val rot = time * 3f + obs.phase
        val pulse = 0.85f + 0.15f * sin(time * 4f + obs.phase)

        // Gravity field arrows
        val fieldR = r * 2.5f
        if (fieldR > 5f) {
            val fieldAlpha = (60 + 100 * (1f - distAhead / 400f)).toInt().coerceIn(30, 160)
            val arrowPaint = Paint().apply {
                color = Color.argb(fieldAlpha, 180, 80, 255)
                isAntiAlias = true; strokeWidth = maxOf(1f, proj[2] * 3f); style = Paint.Style.STROKE
            }
            val arrowFill = Paint().apply { color = arrowPaint.color; isAntiAlias = true; style = Paint.Style.FILL }
            for (i in 0..7) {
                val angle = (i / 8f) * 2f * Math.PI.toFloat() + rot * 0.3f
                val sx = proj[0] + cos(angle) * fieldR
                val sy = proj[1] + sin(angle) * fieldR * 0.5f
                val ex = proj[0] + cos(angle) * fieldR * 0.6f
                val ey = proj[1] + sin(angle) * fieldR * 0.3f
                canvas.drawLine(sx, sy, ex, ey, arrowPaint)
                val aSize = maxOf(2f, proj[2] * 6f)
                canvas.drawPath(Path().apply {
                    moveTo(ex, ey)
                    lineTo(ex - cos(angle) * aSize + sin(angle) * aSize * 0.5f,
                           ey - sin(angle) * aSize * 0.5f - cos(angle) * aSize * 0.25f)
                    lineTo(ex - cos(angle) * aSize - sin(angle) * aSize * 0.5f,
                           ey - sin(angle) * aSize * 0.5f + cos(angle) * aSize * 0.25f)
                    close()
                }, arrowFill)
            }
            arrowPaint.alpha = 40
            canvas.drawOval(android.graphics.RectF(proj[0] - fieldR, proj[1] - fieldR * 0.5f,
                proj[0] + fieldR, proj[1] + fieldR * 0.5f), arrowPaint)
        }

        obstaclePaint.color = Color.argb(80, 170, 0, 255)
        canvas.drawCircle(proj[0], proj[1], r * 1.8f * pulse, obstaclePaint)
        obstaclePaint.color = Color.argb(120, 200, 50, 255)
        canvas.drawCircle(proj[0], proj[1], r * 1.3f * pulse, obstaclePaint)
        obstaclePaint.style = Paint.Style.STROKE
        obstaclePaint.color = 0xFFCC44FF.toInt()
        obstaclePaint.strokeWidth = maxOf(2f, proj[2] * 5f)
        obstaclePaint.alpha = 200
        for (ring in 0..3) {
            val rr = r * (0.3f + ring * 0.22f) * (1f + sin(rot + ring * 1.5f) * 0.12f)
            canvas.drawCircle(proj[0], proj[1], rr, obstaclePaint)
        }
        obstaclePaint.style = Paint.Style.FILL
        obstaclePaint.color = Color.argb(200, 220, 100, 255)
        canvas.drawCircle(proj[0], proj[1], r * 0.2f * pulse, obstaclePaint)
        obstaclePaint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(proj[0], proj[1], r * 0.08f, obstaclePaint)

        if (r > 20f) {
            val lp = Paint().apply {
                color = 0xFFCC44FF.toInt(); textSize = 22f; textAlign = Paint.Align.CENTER
                isAntiAlias = true; isFakeBoldText = true
            }
            lp.setShadowLayer(6f, 0f, 0f, 0xFFCC44FF.toInt())
            canvas.drawText("GRAVITY WELL", proj[0], proj[1] + r * 1.8f, lp)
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
                (r.color.z * 255).toInt().coerceIn(0, 255))
            canvas.drawCircle(proj[0], proj[1] - size * 0.5f, size, racerPaint)
            racerPaint.alpha = 80
            canvas.drawCircle(proj[0], proj[1] - size * 0.3f, size * 0.7f, racerPaint)
            racerPaint.alpha = 255
        }
    }

    private fun drawVehicle(canvas: Canvas, engine: GameEngine3D) {
        val cx = screenW / 2f + engine.shipX * roadScale * 0.8f
        val cy = screenH * 0.80f
        // Bigger vehicle
        val baseSize = minOf(screenW, screenH) * 0.10f

        // Shadow
        obstaclePaint.color = 0x44000000
        canvas.drawOval(android.graphics.RectF(cx - baseSize, cy + baseSize * 0.3f,
            cx + baseSize, cy + baseSize * 0.6f), obstaclePaint)

        // Flame
        val flameLen = baseSize * (0.8f + sin(time * 20f) * 0.2f)
        if (engine.shipBoost > 0f) {
            obstaclePaint.color = 0x88FFFF00.toInt()
            canvas.drawOval(android.graphics.RectF(cx - baseSize * 0.3f, cy + baseSize * 0.2f,
                cx + baseSize * 0.3f, cy + baseSize * 0.2f + flameLen * 1.5f), obstaclePaint)
        }
        obstaclePaint.color = 0x88FF6600.toInt()
        canvas.drawOval(android.graphics.RectF(cx - baseSize * 0.25f, cy + baseSize * 0.2f,
            cx + baseSize * 0.25f, cy + baseSize * 0.2f + flameLen), obstaclePaint)
        obstaclePaint.color = 0xFFFFEE00.toInt()
        canvas.drawOval(android.graphics.RectF(cx - baseSize * 0.15f, cy + baseSize * 0.2f,
            cx + baseSize * 0.15f, cy + baseSize * 0.2f + flameLen * 0.6f), obstaclePaint)

        val tilt = engine.steerInput * baseSize * 0.15f

        if (engine.useCybertruck) {
            drawCybertruck(canvas, cx, cy, baseSize, tilt)
        } else {
            drawRocket(canvas, cx, cy, baseSize, tilt)
        }
    }

    private fun drawRocket(canvas: Canvas, cx: Float, cy: Float, sz: Float, tilt: Float) {
        val body = Paint().apply { isAntiAlias = true; color = 0xFFE8E8E8.toInt() }
        val fin = Paint().apply { isAntiAlias = true; color = 0xFFD32F2F.toInt() }
        val window = Paint().apply { isAntiAlias = true; color = 0xFF42A5F5.toInt() }
        val stripe = Paint().apply { color = 0xFF1976D2.toInt(); isAntiAlias = true }

        // Fins
        canvas.drawPath(Path().apply {
            moveTo(cx - sz * 0.3f + tilt, cy + sz * 0.1f)
            lineTo(cx - sz * 0.6f + tilt, cy + sz * 0.3f)
            lineTo(cx - sz * 0.2f + tilt, cy + sz * 0.1f); close()
        }, fin)
        canvas.drawPath(Path().apply {
            moveTo(cx + sz * 0.3f - tilt, cy + sz * 0.1f)
            lineTo(cx + sz * 0.6f - tilt, cy + sz * 0.3f)
            lineTo(cx + sz * 0.2f - tilt, cy + sz * 0.1f); close()
        }, fin)

        // Body
        canvas.drawPath(Path().apply {
            moveTo(cx, cy - sz * 0.8f)
            lineTo(cx + sz * 0.3f, cy - sz * 0.2f)
            lineTo(cx + sz * 0.3f, cy + sz * 0.2f)
            lineTo(cx - sz * 0.3f, cy + sz * 0.2f)
            lineTo(cx - sz * 0.3f, cy - sz * 0.2f); close()
        }, body)

        canvas.drawCircle(cx, cy - sz * 0.3f, sz * 0.15f, window)
        canvas.drawRect(cx - sz * 0.3f, cy - sz * 0.1f, cx + sz * 0.3f, cy + sz * 0.0f, stripe)
    }

    private fun drawCybertruck(canvas: Canvas, cx: Float, cy: Float, sz: Float, tilt: Float) {
        val body = Paint().apply { isAntiAlias = true; color = 0xFFAAAAAA.toInt() } // stainless steel
        val dark = Paint().apply { isAntiAlias = true; color = 0xFF333333.toInt() }
        val glass = Paint().apply { isAntiAlias = true; color = 0xFF222244.toInt() }
        val light = Paint().apply { isAntiAlias = true; color = 0xFFFFFFCC.toInt() } // light bar

        // Cybertruck silhouette — angular wedge from top-down
        val path = Path().apply {
            // Front (pointing up/forward)
            moveTo(cx, cy - sz * 0.9f)
            // Right side — angular
            lineTo(cx + sz * 0.5f, cy - sz * 0.3f)
            lineTo(cx + sz * 0.45f, cy + sz * 0.2f)
            lineTo(cx + sz * 0.35f, cy + sz * 0.5f)
            // Back
            lineTo(cx - sz * 0.35f, cy + sz * 0.5f)
            lineTo(cx - sz * 0.45f, cy + sz * 0.2f)
            lineTo(cx - sz * 0.5f, cy - sz * 0.3f)
            close()
        }
        canvas.drawPath(path, body)

        // Cybertruck signature angular lines (darker outline)
        dark.style = Paint.Style.STROKE; dark.strokeWidth = 2f
        canvas.drawPath(path, dark)
        dark.style = Paint.Style.FILL

        // Windshield (front wedge)
        val wsPath = Path().apply {
            moveTo(cx, cy - sz * 0.7f)
            lineTo(cx + sz * 0.35f, cy - sz * 0.2f)
            lineTo(cx - sz * 0.35f, cy - sz * 0.2f)
            close()
        }
        canvas.drawPath(wsPath, glass)

        // Front light bar (LED strip across the front)
        canvas.drawRect(cx - sz * 0.2f, cy - sz * 0.85f, cx + sz * 0.2f, cy - sz * 0.78f, light)

        // Bed (back)
        canvas.drawRect(cx - sz * 0.3f, cy + sz * 0.1f, cx + sz * 0.3f, cy + sz * 0.4f, dark)
    }
}
