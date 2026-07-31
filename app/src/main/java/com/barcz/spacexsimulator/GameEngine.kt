package com.barcz.spacexsimulator

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.Random
import kotlin.math.abs

/**
 * Game engine — pure state, no Android UI dependencies.
 * All positions are in "game units" relative to a virtual canvas.
 * The renderer maps game-space to screen-space.
 */
class GameEngine(val width: Float, val height: Float) {

    enum class GameState { MENU, PLAYING, WON, LOST_FUEL, LOST_CRASH }

    var state: GameState = GameState.MENU
        private set

    // Rocket
    var rocketX: Float = width * 0.08f
        private set
    var rocketY: Float = height * 0.5f
        private set
    private var velX: Float = 0f
    private var velY: Float = 0f

    // Mars target
    val marsX: Float = width * 0.92f
    val marsY: Float = height * 0.5f
    val marsRadius: Float = minOf(width, height) * 0.07f

    // Resources
    var fuel: Float = 100f
        private set
    var score: Int = 0
        private set

    // Asteroids
    data class Asteroid(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var radius: Float,
        var rotation: Float = 0f,
        var rotSpeed: Float = 0f
    )
    val asteroids = mutableListOf<Asteroid>()

    // Fuel pods
    data class FuelPod(var x: Float, var y: Float, var radius: Float = 22f, var bob: Float = 0f)
    val fuelPods = mutableListOf<FuelPod>()

    // Particles (explosion / thrust)
    data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, var color: Int)
    val particles = mutableListOf<Particle>()

    // Stars (background)
    data class Star(var x: Float, var y: Float, var brightness: Float, var twinkleSpeed: Float)
    val stars = mutableListOf<Star>()

    // Thrust input
    var thrustX: Float = 0f
        private set
    var thrustY: Float = 0f
        private set
    var isThrusting: Boolean = false
        private set

    private val rng = Random()
    private var asteroidTimer: Float = 0f
    private var fuelPodTimer: Float = 0f
    private var distanceTraveled: Float = 0f
    private var elapsed: Float = 0f

    // Thrust trail
    val trail = mutableListOf<Pair<Float, Float>>()

    init {
        generateStars()
    }

    private fun generateStars() {
        stars.clear()
        repeat(120) {
            stars.add(Star(
                x = rng.nextFloat() * width,
                y = rng.nextFloat() * height,
                brightness = 0.3f + rng.nextFloat() * 0.7f,
                twinkleSpeed = 0.5f + rng.nextFloat() * 2f
            ))
        }
    }

    fun startGame() {
        state = GameState.PLAYING
        rocketX = width * 0.08f
        rocketY = height * 0.5f
        velX = 0f
        velY = 0f
        fuel = 100f
        score = 0
        distanceTraveled = 0f
        elapsed = 0f
        asteroids.clear()
        fuelPods.clear()
        particles.clear()
        trail.clear()
        asteroidTimer = 2f
        fuelPodTimer = 5f
    }

    fun setThrust(dx: Float, dy: Float) {
        thrustX = dx
        thrustY = dy
        isThrusting = true
    }

    fun clearThrust() {
        isThrusting = false
        thrustX = 0f
        thrustY = 0f
    }

    private fun spawnAsteroid() {
        val side = rng.nextInt(4) // 0=top, 1=right, 2=bottom, 3=left
        val radius = 18f + rng.nextFloat() * 35f
        val speed = 60f + rng.nextFloat() * 120f + elapsed * 2f

        var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        when (side) {
            0 -> { x = rng.nextFloat() * width; y = -radius; vx = (rng.nextFloat() - 0.5f) * 40f; vy = speed }
            1 -> { x = width + radius; y = rng.nextFloat() * height; vx = -speed; vy = (rng.nextFloat() - 0.5f) * 40f }
            2 -> { x = rng.nextFloat() * width; y = height + radius; vx = (rng.nextFloat() - 0.5f) * 40f; vy = -speed }
            else -> { x = -radius; y = rng.nextFloat() * height; vx = speed; vy = (rng.nextFloat() - 0.5f) * 40f }
        }
        asteroids.add(Asteroid(
            x = x, y = y, vx = vx, vy = vy,
            radius = radius,
            rotation = rng.nextFloat() * 360f,
            rotSpeed = (rng.nextFloat() - 0.5f) * 120f
        ))
    }

    private fun spawnFuelPod() {
        fuelPods.add(FuelPod(
            x = width * 0.15f + rng.nextFloat() * width * 0.7f,
            y = height * 0.1f + rng.nextFloat() * height * 0.8f
        ))
    }

    private fun explode(x: Float, y: Float, baseColor: Int) {
        repeat(30) {
            val angle = rng.nextFloat() * Math.PI.toFloat() * 2f
            val speed = 50f + rng.nextFloat() * 200f
            particles.add(Particle(
                x = x, y = y,
                vx = kotlin.math.cos(angle) * speed,
                vy = kotlin.math.sin(angle) * speed,
                life = 0.5f + rng.nextFloat() * 0.8f,
                color = baseColor
            ))
        }
    }

    private fun emitThrustParticle(x: Float, y: Float) {
        val angle = (rng.nextFloat() - 0.5f) * 0.5f
        val speed = 80f + rng.nextFloat() * 60f
        val colors = intArrayOf(0xFFFF5722.toInt(), 0xFFFFC107.toInt(), 0xFFFFEB3B.toInt())
        particles.add(Particle(
            x = x, y = y,
            vx = kotlin.math.cos(angle) * speed * -1f + velX * 0.3f,
            vy = kotlin.math.sin(angle) * speed + velY * 0.3f,
            life = 0.3f + rng.nextFloat() * 0.4f,
            color = colors[rng.nextInt(colors.size)]
        ))
    }

    fun update(dt: Float) {
        // Update stars twinkling
        for (s in stars) {
            // brightness oscillation handled in renderer via time
        }

        if (state != GameState.PLAYING) {
            // Still update particles for explosion effect
            updateParticles(dt)
            return
        }

        elapsed += dt

        // Apply thrust
        if (isThrusting && fuel > 0f) {
            val accel = 400f
            velX += thrustX * accel * dt
            velY += thrustY * accel * dt
            fuel -= 8f * dt
            if (fuel < 0f) fuel = 0f

            // Emit thrust particles behind rocket
            emitThrustParticle(rocketX - 18f, rocketY)
        } else if (fuel <= 0f) {
            state = GameState.LOST_FUEL
            explode(rocketX, rocketY, 0xFFFF5722.toInt())
            return
        }

        // Mild space drag
        velX *= (1f - 0.3f * dt)
        velY *= (1f - 0.3f * dt)

        // Cap velocity
        val maxVel = 350f
        val speed = kotlin.math.sqrt(velX * velX + velY * velY)
        if (speed > maxVel) {
            velX = velX / speed * maxVel
            velY = velY / speed * maxVel
        }

        // Update rocket position
        rocketX += velX * dt
        rocketY += velY * dt

        // Clamp to screen
        val r = 20f
        if (rocketX < r) { rocketX = r; velX = abs(velX) * 0.5f }
        if (rocketX > width - r) { rocketX = width - r; velX = -abs(velX) * 0.5f }
        if (rocketY < r) { rocketY = r; velY = abs(velY) * 0.5f }
        if (rocketY > height - r) { rocketY = height - r; velY = -abs(velY) * 0.5f }

        distanceTraveled = (rocketX - width * 0.08f) / (marsX - width * 0.08f)

        // Update trail
        trail.add(rocketX to rocketY)
        if (trail.size > 15) trail.removeAt(0)

        // Spawn asteroids
        asteroidTimer -= dt
        if (asteroidTimer <= 0f) {
            spawnAsteroid()
            asteroidTimer = maxOf(0.8f, 2.5f - elapsed * 0.03f)
        }

        // Spawn fuel pods
        fuelPodTimer -= dt
        if (fuelPodTimer <= 0f) {
            spawnFuelPod()
            fuelPodTimer = 6f + rng.nextFloat() * 4f
        }

        // Update asteroids
        val it = asteroids.iterator()
        while (it.hasNext()) {
            val a = it.next()
            a.x += a.vx * dt
            a.y += a.vy * dt
            a.rotation += a.rotSpeed * dt

            // Remove off-screen
            if (a.x < -100 || a.x > width + 100 || a.y < -100 || a.y > height + 100) {
                it.remove()
                continue
            }

            // Collision with rocket
            val dx = a.x - rocketX
            val dy = a.y - rocketY
            if (dx * dx + dy * dy < (a.radius + 18f) * (a.radius + 18f)) {
                state = GameState.LOST_CRASH
                explode(rocketX, rocketY, 0xFFEF5350.toInt())
                return
            }
        }

        // Update fuel pods
        val fpIt = fuelPods.iterator()
        while (fpIt.hasNext()) {
            val fp = fpIt.next()
            fp.bob += dt * 3f
            val dx = fp.x - rocketX
            val dy = fp.y - rocketY
            if (dx * dx + dy * dy < (fp.radius + 18f) * (fp.radius + 18f)) {
                fuel = minOf(100f, fuel + 35f)
                score += 50
                explode(fp.x, fp.y, 0xFF4CAF50.toInt())
                fpIt.remove()
            }
        }

        // Check victory
        val dxMars = marsX - rocketX
        val dyMars = marsY - rocketY
        if (dxMars * dxMars + dyMars * dyMars < (marsRadius + 20f) * (marsRadius + 20f)) {
            state = GameState.WON
            score += (fuel.toInt()) // bonus for remaining fuel
            explode(marsX, marsY, 0xFFFF6F00.toInt())
        }

        // Survival score
        score += (dt * 10f).toInt()

        updateParticles(dt)
    }

    private fun updateParticles(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= (1f - 1.5f * dt)
            p.vy *= (1f - 1.5f * dt)
            p.life -= dt
            if (p.life <= 0f) pIt.remove()
        }
    }

    fun progress(): Float = distanceTraveled.coerceIn(0f, 1f)
}
