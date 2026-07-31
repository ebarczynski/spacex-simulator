package com.barcz.spacexsimulator.engine3d

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.*

/**
 * Renders the 3D scene using 2D Android Canvas.
 *
 * Instead of OpenGL, we project 3D points to 2D screen coordinates manually
 * and draw shapes with Canvas. This eliminates the SurfaceView/Compose compositing
 * problems that caused blank screens.
 *
 * The projection is a simple perspective projection:
 *   screenX = cx + (worldX - camX) * fov / (camZ + worldZ + distance)
 *   screenY = cy - (worldY - camY) * fov / (camZ + worldZ + distance)
 *
 * With a top-down camera angled forward (pitched), we rotate world points
 * around the X axis before projecting.
 */
class Canvas3DRenderer {

    private var time = 0f

    // Paints (reused — never create per-frame)
    private val bgPaint = Paint().apply { isAntiAlias = true }
    private val starPaint = Paint().apply { isAntiAlias = true }
    private val planetPaint = Paint().apply { isAntiAlias = true }
    private val planetShadowPaint = Paint().apply { isAntiAlias = true }
    private val rocketBodyPaint = Paint().apply { isAntiAlias = true; color = 0xFFE8E8E8.toInt() }
    private val rocketStripePaint = Paint().apply { isAntiAlias = true; color = 0xFF1976D2.toInt() }
    private val rocketWindowPaint = Paint().apply { isAntiAlias = true; color = 0xFF42A5F5.toInt() }
    private val rocketFinPaint = Paint().apply { isAntiAlias = true; color = 0xFFD32F2F.toInt() }
    private val rocketFlameOuter = Paint().apply { isAntiAlias = true }
    private val rocketFlameInner = Paint().apply { isAntiAlias = true }
    private val asteroidPaint = Paint().apply { isAntiAlias = true; color = 0xFF8D6E63.toInt() }
    private val asteroidCraterPaint = Paint().apply { isAntiAlias = true; color = 0xFF5D4037.toInt() }
    private val fuelPaint = Paint().apply { isAntiAlias = true }
    private val particlePaint = Paint().apply { isAntiAlias = true }
    private val fieldArrowPaint = Paint().apply { isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = 2f }
    private val fieldArrowFill = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
    private val labelPaint = Paint().apply { isAntiAlias = true; color = Color.WHITE; textSize = 28f; textAlign = Paint.Align.CENTER }

    // Screen dimensions (set on surface changed)
    private var screenW = 1920f
    private var screenH = 1080f

    // Camera parameters
    private val fov = 800f
    private val camDistance = 14f  // how far behind the ship
    private val camHeight = 7f     // how high above the plane
    private val camPitch = 0.35f   // tilt angle (radians) — looking down at the plane

    /**
     * Project a 3D world point to 2D screen coordinates.
     * Camera is positioned behind the ship, looking forward and slightly down.
     *
     * Returns null if the point is behind the camera.
     */
    private fun project(worldX: Float, worldY: Float, worldZ: Float, shipX: Float): Pair<Float, Float>? {
        // Translate relative to camera position (camera follows ship on X)
        val relX = worldX - shipX + camDistance
        val relY = worldY
        val relZ = worldZ

        // Rotate around X axis (pitch the camera down)
        val cosP = cos(camPitch)
        val sinP = sin(camPitch)
        val ry = relY * cosP - camHeight * cosP + relZ * sinP + camHeight
        val rz = -relY * sinP + camHeight * sinP + relZ * cosP

        // Perspective divide (camera looks along +X after rotation)
        val depth = relX
        if (depth < 0.1f) return null

        val scale = fov / depth
        val sx = screenW / 2f + (screenW * 0.15f - 0f) * 0f // unused
        val screenX = screenW / 2f + relZ * scale  // Z maps to screen X
        val screenY = screenH / 2f - (worldY + camHeight * 0f) * 0f // unused

        // Recalculate properly:
        // After camera translation, relX is depth (into screen)
        // relZ maps to horizontal screen position
        // relY (modified by pitch) maps to vertical screen position
        val projX = screenW / 2f + relZ * scale
        val projY = screenH / 2f - ry * scale

        return Pair(projX, projY)
    }

    /**
     * Simplified projection: camera behind ship looking forward (+X).
     * Pitch applied so we see the ground plane receding into distance.
     */
    private fun projectPoint(wx: Float, wy: Float, wz: Float, camX: Float): FloatArray? {
        // Relative to camera
        var dx = wx - camX
        val dy = wy - camHeight
        val dz = wz

        if (dx < 0.5f) return null

        // Apply pitch: rotate around the horizontal axis
        // This tilts the view so distant objects appear higher on screen
        val cosP = cos(camPitch)
        val sinP = sin(camPitch)
        val ry = dy * cosP - dz * sinP  // new Y after pitch
        val rz = dy * sinP + dz * cosP  // new Z after pitch

        val scale = fov / dx

        val sx = screenW / 2f + rz * scale
        val sy = screenH / 2f - ry * scale

        return floatArrayOf(sx, sy, dx) // return depth for sorting/scaling
    }

    fun setScreenSize(w: Float, h: Float) {
        screenW = w
        screenH = h
    }

    fun draw(canvas: Canvas, engine: GameEngine3D, dt: Float) {
        time += dt

        // Background gradient (deep space — vertical)
        bgPaint.shader = LinearGradient(0f, 0f, 0f, screenH,
            intArrayOf(0xFF050518.toInt(), 0xFF0A0A24.toInt(), 0xFF080820.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, screenW, screenH, bgPaint)

        val camX = engine.shipPos.x - camDistance

        // === Stars ===
        for (s in engine.stars) {
            val p = projectPoint(s.pos.x, s.pos.y, s.pos.z, camX) ?: continue
            val twinkle = 0.5f + 0.5f * sin(time * 2f + s.pos.x * 0.1f)
            val sz = s.brightness * twinkle * 2f
            if (sz > 0.3f) {
                starPaint.color = Color.WHITE
                starPaint.alpha = (s.brightness * twinkle * 255).toInt().coerceIn(20, 255)
                canvas.drawCircle(p[0], p[1], sz, starPaint)
            }
        }

        // === Gravity vector field arrows ===
        if (engine.state == GameEngine3D.GameState.PLAYING ||
            engine.state == GameEngine3D.GameState.MENU) {
            drawGravityField(canvas, engine, camX)
        }

        // === Planets ===
        for (p in engine.planets) {
            drawPlanet(canvas, p, camX)
        }

        // === Fuel pods ===
        for (fp in engine.fuelPods) {
            drawFuelPod(canvas, fp, camX)
        }

        // === Asteroids ===
        for (a in engine.asteroids) {
            drawAsteroid(canvas, a, camX)
        }

        // === Particles ===
        for (p in engine.particles) {
            val proj = projectPoint(p.pos.x, p.pos.y, p.pos.z, camX) ?: continue
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val sz = (10f / maxOf(proj[2], 1f)) * alpha + 1f
            particlePaint.color = Color.rgb(
                (p.r * 255).toInt().coerceIn(0, 255),
                (p.g * 255).toInt().coerceIn(0, 255),
                (p.b * 255).toInt().coerceIn(0, 255)
            )
            particlePaint.alpha = (alpha * 255).toInt()
            canvas.drawCircle(proj[0], proj[1], sz, particlePaint)
        }

        // === Rocket ===
        if (engine.state == GameEngine3D.GameState.PLAYING ||
            engine.state == GameEngine3D.GameState.MENU) {
            drawRocket(canvas, engine, camX)
        }
    }

    private fun drawGravityField(canvas: Canvas, engine: GameEngine3D, camX: Float) {
        fieldArrowPaint.color = 0x882060C0.toInt()
        fieldArrowPaint.strokeWidth = 1.5f

        for (s in engine.fieldSamples) {
            val start = projectPoint(s.pos.x, 0.02f, s.pos.z, camX) ?: continue
            val endX = s.pos.x + s.dir.x * 0.8f
            val endZ = s.pos.z + s.dir.z * 0.8f
            val end = projectPoint(endX, 0.02f, endZ, camX) ?: continue

            val alpha = (40 + s.magnitude * 40).toInt().coerceIn(20, 160)
            fieldArrowPaint.alpha = alpha
            canvas.drawLine(start[0], start[1], end[0], end[1], fieldArrowPaint)

            // Small arrowhead dot
            fieldArrowFill.color = 0xFF2060C0.toInt()
            fieldArrowFill.alpha = alpha
            canvas.drawCircle(end[0], end[1], 2f, fieldArrowFill)
        }
    }

    private fun drawPlanet(canvas: Canvas, p: GameEngine3D.Planet, camX: Float) {
        val proj = projectPoint(p.pos.x, p.pos.y, p.pos.z, camX) ?: return
        val sx = proj[0]; val sy = proj[1]; val depth = proj[2]
        val screenRadius = p.radius * fov / depth

        if (screenRadius < 1f) return

        // Atmospheric glow for Mars
        if (p.isGoal) {
            planetPaint.color = 0x22FF6F00
            canvas.drawCircle(sx, sy, screenRadius * 1.3f, planetPaint)
        }

        // Planet body with radial gradient
        val c = p.color
        val r = (c.x * 255).toInt(); val g = (c.y * 255).toInt(); val b = (c.z * 255).toInt()
        planetPaint.shader = android.graphics.RadialGradient(
            sx - screenRadius * 0.3f, sy - screenRadius * 0.3f, screenRadius,
            intArrayOf(
                Color.rgb(min(255, r + 60), min(255, g + 60), min(255, b + 60)),
                Color.rgb(r, g, b),
                Color.rgb((r * 0.5f).toInt(), (g * 0.5f).toInt(), (b * 0.5f).toInt())
            ),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(sx, sy, screenRadius, planetPaint)
        planetPaint.shader = null

        // Surface craters/details
        planetShadowPaint.color = Color.rgb((r * 0.6f).toInt(), (g * 0.6f).toInt(), (b * 0.6f).toInt())
        val cr = screenRadius * 0.15f
        canvas.drawCircle(sx - screenRadius * 0.35f, sy - screenRadius * 0.15f, cr, planetShadowPaint)
        canvas.drawCircle(sx + screenRadius * 0.25f, sy + screenRadius * 0.1f, cr * 0.8f, planetShadowPaint)

        // Name label
        if (screenRadius > 8f) {
            labelPaint.color = if (p.isGoal) 0xFFFF6F00.toInt() else 0xCCFFFFFF.toInt()
            labelPaint.textSize = min(28f, screenRadius * 0.5f)
            canvas.drawText(p.name.uppercase(), sx, sy + screenRadius + labelPaint.textSize + 4f, labelPaint)
        }
    }

    private fun drawAsteroid(canvas: Canvas, a: GameEngine3D.Asteroid, camX: Float) {
        val proj = projectPoint(a.pos.x, a.pos.y, a.pos.z, camX) ?: return
        val sx = proj[0]; val sy = proj[1]; val depth = proj[2]
        val screenRadius = a.radius * fov / depth

        if (screenRadius < 0.5f) return

        asteroidPaint.color = 0xFF8D6E63.toInt()
        canvas.drawCircle(sx, sy, screenRadius, asteroidPaint)

        if (screenRadius > 4f) {
            asteroidCraterPaint.alpha = 150
            canvas.drawCircle(sx - screenRadius * 0.3f, sy - screenRadius * 0.2f, screenRadius * 0.2f, asteroidCraterPaint)
        }
    }

    private fun drawFuelPod(canvas: Canvas, fp: GameEngine3D.FuelPod, camX: Float) {
        val bob = sin(fp.bobPhase) * 0.3f
        val proj = projectPoint(fp.pos.x, bob, fp.pos.z, camX) ?: return
        val sx = proj[0]; val sy = proj[1]; val depth = proj[2]
        val screenRadius = 0.5f * fov / depth

        if (screenRadius < 1f) return

        // Glow
        fuelPaint.color = 0x224CAF50
        canvas.drawCircle(sx, sy, screenRadius * 2f, fuelPaint)
        // Body
        fuelPaint.color = 0xFF4CAF50.toInt()
        canvas.drawCircle(sx, sy, screenRadius, fuelPaint)
        // Pulse ring
        val pulse = 1f + sin(time * 4f + fp.bobPhase) * 0.2f
        fuelPaint.color = 0x444CAF50
        fuelPaint.style = Paint.Style.STROKE
        fuelPaint.strokeWidth = 2f
        canvas.drawCircle(sx, sy, screenRadius * pulse, fuelPaint)
        fuelPaint.style = Paint.Style.FILL
    }

    private fun drawRocket(canvas: Canvas, engine: GameEngine3D, camX: Float) {
        val proj = projectPoint(engine.shipPos.x, engine.shipPos.y, engine.shipPos.z, camX) ?: return
        val sx = proj[0]; val sy = proj[1]; val depth = proj[2]
        val scale = fov / depth

        // Rocket body size in screen pixels
        val bodyLen = 2.5f * scale
        val bodyR = 0.5f * scale

        canvas.save()
        canvas.translate(sx, sy)
        canvas.rotate(Math.toDegrees(engine.shipRot.toDouble()).toFloat())

        // Flame (when thrusting)
        if (engine.isThrusting && engine.fuel > 0f) {
            val flameLen = bodyLen * 0.6f + (Math.random().toFloat() * 10f)
            rocketFlameOuter.color = 0x88FF6F00.toInt()
            val flamePath = Path().apply {
                moveTo(-bodyLen * 0.4f, -bodyR * 0.6f)
                lineTo(-bodyLen * 0.4f - flameLen, 0f)
                lineTo(-bodyLen * 0.4f, bodyR * 0.6f)
                close()
            }
            canvas.drawPath(flamePath, rocketFlameOuter)
            rocketFlameInner.color = 0xFFFFEB3B.toInt()
            val innerPath = Path().apply {
                moveTo(-bodyLen * 0.4f, -bodyR * 0.3f)
                lineTo(-bodyLen * 0.4f - flameLen * 0.6f, 0f)
                lineTo(-bodyLen * 0.4f, bodyR * 0.3f)
                close()
            }
            canvas.drawPath(innerPath, rocketFlameInner)
        }

        // Fins
        val finPath = Path().apply {
            moveTo(-bodyLen * 0.3f, bodyR * 0.6f)
            lineTo(-bodyLen * 0.45f, bodyR * 1.5f)
            lineTo(-bodyLen * 0.15f, bodyR * 0.6f)
            close()
        }
        canvas.drawPath(finPath, rocketFinPaint)
        finPath.rewind()
        finPath.moveTo(-bodyLen * 0.3f, -bodyR * 0.6f)
        finPath.lineTo(-bodyLen * 0.45f, -bodyR * 1.5f)
        finPath.lineTo(-bodyLen * 0.15f, -bodyR * 0.6f)
        finPath.close()
        canvas.drawPath(finPath, rocketFinPaint)

        // Body
        rocketBodyPaint.color = 0xFFE8E8E8.toInt()
        val bodyPath = Path().apply {
            moveTo(bodyLen * 0.4f, 0f)  // nose
            lineTo(bodyLen * 0.2f, -bodyR * 0.7f)
            lineTo(-bodyLen * 0.4f, -bodyR * 0.7f)
            lineTo(-bodyLen * 0.4f, bodyR * 0.7f)
            lineTo(bodyLen * 0.2f, bodyR * 0.7f)
            close()
        }
        canvas.drawPath(bodyPath, rocketBodyPaint)

        // Stripe
        canvas.drawRect(RectF(-bodyLen * 0.2f, -bodyR * 0.7f, -bodyLen * 0.05f, bodyR * 0.7f), rocketStripePaint)

        // Window
        rocketWindowPaint.color = 0xFF42A5F5.toInt()
        canvas.drawCircle(bodyLen * 0.15f, 0f, bodyR * 0.3f, rocketWindowPaint)

        canvas.restore()
    }
}
