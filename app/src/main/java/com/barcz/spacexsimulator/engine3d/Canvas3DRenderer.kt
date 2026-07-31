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

    // Camera parameters — top-down view for clarity
    private val fov = 600f
    private val camHeight = 22f    // camera height above the plane (zoom level)
    private var camFollowX = -14f  // camera smoothly follows ship X
    private var camFollowZ = 0f    // camera smoothly follows ship Z

    /**
     * Top-down orthographic-ish projection.
     * Camera looks straight down at the XZ plane.
     * World X (toward Mars) maps to screen Y (up = forward).
     * World Z (left/right) maps to screen X (right = +Z).
     * Camera smoothly follows the ship.
     */
    private fun projectPoint(wx: Float, wy: Float, wz: Float, camX: Float): FloatArray? {
        val dx = wx - camFollowX
        val dz = wz - camFollowZ

        // Perspective scaling based on height
        val scale = fov / camHeight

        // Screen X = centered + Z offset
        val sx = screenW / 2f + dz * scale
        // Screen Y = centered - X offset (forward = up on screen)
        // Also add small Y offset for objects above the plane (for 3D feel)
        val sy = screenH / 2f - dx * scale - wy * scale * 0.3f

        val depth = dx // for fade/sorting

        return floatArrayOf(sx, sy, depth)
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

        // Smooth camera follow — center the ship on screen with slight forward bias
        val targetCamX = engine.shipPos.x + 3f  // look slightly ahead
        val targetCamZ = engine.shipPos.z * 0.5f
        camFollowX += (targetCamX - camFollowX) * minOf(1f, 3f * dt)
        camFollowZ += (targetCamZ - camFollowZ) * minOf(1f, 3f * dt)

        val camX = camFollowX // not used by projectPoint anymore, but keep for API compat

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
        val scale = fov / camHeight
        val screenRadius = p.radius * scale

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
        val scale = fov / camHeight
        val screenRadius = a.radius * scale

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
        val scale = fov / camHeight
        val screenRadius = 0.5f * scale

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
        val scale = fov / camHeight

        // Rocket body size in screen pixels
        val bodyLen = 3f * scale
        val bodyR = 0.6f * scale

        canvas.save()
        canvas.translate(sx, sy)
        // In top-down view: shipRot is yaw where atan2(vx, vz)
        // Forward (+X) should point UP on screen
        // The world-to-screen mapping has +X = up, +Z = right
        // So the screen angle should be: 90° - shipRot converted appropriately
        // shipRot = atan2(vx, vz), where vx = forward, vz = right
        // On screen, forward = up = -90° in canvas rotation (0° = right in canvas)
        // Screen angle = atan2(vx_world, vz_world) converted to screen coords
        // Since +Z = right on screen and +X = up on screen:
        // screen angle from horizontal = atan2(vx, vz) but in canvas terms
        val screenAngle = Math.toDegrees(
            atan2(engine.shipVel.x.toDouble(), engine.shipVel.z.toDouble())
        ).toFloat() - 90f
        canvas.rotate(screenAngle)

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
