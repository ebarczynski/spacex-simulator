package com.barcz.spacexsimulator.engine3d

import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.sin
import java.util.Random

/**
 * 3D Game state with gravity well physics.
 * The game plays in the XZ plane (top-down 3D view) with Y as up.
 * Planets exert gravity on the ship — visible vector field shows the pull.
 */
class GameEngine3D {

    enum class GameState { MENU, PLAYING, WON, LOST_CRASH, LOST_FUEL }

    var state = GameState.MENU
        private set

    // Ship
    var shipPos = Vec3(-14f, 0f, 0f)
        private set
    var shipVel = Vec3(0f, 0f, 0f)
        private set
    var shipRot = 0f // yaw angle (radians)
        private set

    // Camera (third-person follow — behind and above ship)
    var camPos = Vec3(-22f, 5f, 0f)
        private set
    var camLook = Vec3(-8f, 0f, 0f)
        private set

    var fuel = 100f
        private set
    var score = 0
        private set

    // Planets — gravity well sources
    data class Planet(
        val pos: Vec3,
        val radius: Float,
        val mass: Float,       // gravitational mass
        val color: Vec3,       // RGB 0-1
        val name: String,
        var rotation: Float = 0f,
        val rotSpeed: Float = 0.3f,
        val isGoal: Boolean = false
    )
    val planets = mutableListOf<Planet>()

    // Asteroids
    data class Asteroid(
        var pos: Vec3,
        var vel: Vec3,
        var radius: Float,
        var rotation: Vec3,
        var rotSpeed: Vec3,
        val seed: Long
    )
    val asteroids = mutableListOf<Asteroid>()

    // Fuel pods
    data class FuelPod(var pos: Vec3, var bobPhase: Float)
    val fuelPods = mutableListOf<FuelPod>()

    // Particles
    data class Particle(
        var pos: Vec3, var vel: Vec3,
        var life: Float, var maxLife: Float,
        var r: Float, var g: Float, var b: Float
    )
    val particles = mutableListOf<Particle>()

    // Stars (far background)
    data class Star3D(val pos: Vec3, val brightness: Float)
    val stars = mutableListOf<Star3D>()

    private val rng = Random()
    private var elapsed = 0f
    private var asteroidTimer = 0f
    private var fuelTimer = 0f
    private var distanceStart = -14f
    private var distanceTotal = 34f // -14 to 20

    // Thrust input
    var thrustDir = Vec3(0f, 0f, 0f)
        private set
    var isThrusting = false
        private set

    // Vector field grid for gravity visualization
    data class FieldSample(val pos: Vec3, val dir: Vec3, val magnitude: Float)
    val fieldSamples = mutableListOf<FieldSample>()

    // Babble index tracking
    var lastBabbleIndex = -1
    var babbleTrigger = 0f

    init {
        generateStars()
        setupPlanets()
        generateFieldSamples()
    }

    private fun generateStars() {
        stars.clear()
        repeat(300) {
            val theta = rng.nextFloat() * 2f * Math.PI.toFloat()
            val phi = (rng.nextFloat() - 0.5f) * Math.PI.toFloat()
            val r = 80f + rng.nextFloat() * 20f
            stars.add(Star3D(
                Vec3(
                    r * cos(phi) * cos(theta),
                    r * sin(phi) + 5f,
                    r * cos(phi) * sin(theta)
                ),
                0.3f + rng.nextFloat() * 0.7f
            ))
        }
    }

    fun startGame() {
        state = GameState.PLAYING
        // Ship starts well clear of Earth (Earth is at -20 with radius 2.5)
        shipPos = Vec3(-14f, 0f, 0f)
        shipVel = Vec3(3f, 0f, 0f)
        shipRot = 0f
        fuel = 100f
        score = 0
        elapsed = 0f
        asteroidTimer = 3f
        fuelTimer = 5f
        asteroids.clear()
        fuelPods.clear()
        particles.clear()

        setupPlanets()
        distanceStart = shipPos.x
        distanceTotal = planets.find { it.isGoal }!!.pos.x - distanceStart

        // Set camera directly behind ship, looking toward Mars
        camPos = Vec3(shipPos.x - 8f, 5f, 0f)
        camLook = Vec3(shipPos.x + 6f, 0f, 0f)

        generateFieldSamples()
        babbleTrigger = 2f
    }

    private fun setupPlanets() {
        planets.clear()
        // Earth (start)
        planets.add(Planet(
            Vec3(-20f, 0f, 0f), radius = 2.5f, mass = 15f,
            color = Vec3(0.2f, 0.5f, 0.9f), name = "Earth", rotSpeed = 0.5f
        ))
        // Intermediate planets — gravity well hazards
        planets.add(Planet(
            Vec3(-8f, 0f, 6f), radius = 1.8f, mass = 8f,
            color = Vec3(0.9f, 0.6f, 0.3f), name = "Vesta", rotSpeed = 0.8f
        ))
        planets.add(Planet(
            Vec3(0f, 0f, -7f), radius = 2.2f, mass = 12f,
            color = Vec3(0.7f, 0.7f, 0.5f), name = "Ceres", rotSpeed = 0.4f
        ))
        planets.add(Planet(
            Vec3(8f, 0f, 5f), radius = 1.5f, mass = 6f,
            color = Vec3(0.6f, 0.4f, 0.8f), name = "Eros", rotSpeed = 1f
        ))
        // Mars (goal)
        planets.add(Planet(
            Vec3(20f, 0f, 0f), radius = 2.8f, mass = 20f,
            color = Vec3(0.9f, 0.3f, 0.1f), name = "Mars",
            rotSpeed = 0.3f, isGoal = true
        ))
    }

    /**
     * Compute gravitational force on a body at the given position.
     * Returns force vector.
     */
    fun gravityAt(pos: Vec3): Vec3 {
        var fx = 0f; var fy = 0f; var fz = 0f
        for (p in planets) {
            val dx = p.pos.x - pos.x
            val dy = p.pos.y - pos.y
            val dz = p.pos.z - pos.z
            val distSq = dx * dx + dy * dy + dz * dz + 0.5f // softening
            val dist = sqrt(distSq)
            val force = p.mass / distSq
            fx += force * dx / dist
            fy += force * dy / dist
            fz += force * dz / dist
        }
        return Vec3(fx, fy, fz)
    }

    /**
     * Sample the gravity field on a 2D grid for visualization.
     */
    private fun generateFieldSamples() {
        fieldSamples.clear()
        val range = 22f
        val step = 2.5f
        var x = -range
        while (x <= range) {
            var z = -range
            while (z <= range) {
                val pos = Vec3(x, 0f, z)
                val g = gravityAt(pos)
                val mag = g.length()
                if (mag > 0.01f) {
                    fieldSamples.add(FieldSample(pos, g.normalized(), mag.coerceAtMost(3f)))
                }
                z += step
            }
            x += step
        }
    }

    fun setThrust(dir: Vec3) {
        thrustDir = dir.normalized()
        isThrusting = true
    }

    fun clearThrust() {
        isThrusting = false
        thrustDir = Vec3.ZERO
    }

    fun update(dt: Float) {
        // Rotate planets always
        for (p in planets) p.rotation += p.rotSpeed * dt

        if (state != GameState.PLAYING) {
            updateParticles(dt)
            return
        }

        elapsed += dt

        // --- Ship physics ---

        // Apply gravity
        val gravity = gravityAt(shipPos)
        shipVel = shipVel + gravity * dt * 2f

        // Apply thrust
        if (isThrusting && fuel > 0f) {
            val thrustAccel = 25f
            shipVel = shipVel + thrustDir * thrustAccel * dt
            fuel -= 6f * dt
            if (fuel < 0f) fuel = 0f
            emitThrust(dt)
        }

        // Drag
        shipVel = shipVel * (1f - 0.15f * dt)

        // Cap velocity
        val maxSpeed = 20f
        val speed = shipVel.length()
        if (speed > maxSpeed) {
            shipVel = shipVel * (maxSpeed / speed)
        }

        // Update ship position
        shipPos = shipPos + shipVel * dt

        // Ship rotation follows velocity
        val speed2d = sqrt(shipVel.x * shipVel.x + shipVel.z * shipVel.z)
        if (speed2d > 0.1f) {
            val targetRot = kotlin.math.atan2(shipVel.x, shipVel.z)
            // Smooth rotation
            var diff = targetRot - shipRot
            while (diff > Math.PI.toFloat()) diff -= 2f * Math.PI.toFloat()
            while (diff < -Math.PI.toFloat()) diff += 2f * Math.PI.toFloat()
            shipRot += diff * 5f * dt
        }

        // Clamp play area
        if (shipPos.x < -24f) { shipPos = Vec3(-24f, shipPos.y, shipPos.z); shipVel = Vec3(kotlin.math.abs(shipVel.x), shipVel.y, shipVel.z) }
        if (shipPos.x > 24f) { shipPos = Vec3(24f, shipPos.y, shipPos.z); shipVel = Vec3(-kotlin.math.abs(shipVel.x), shipVel.y, shipVel.z) }
        if (shipPos.z < -15f) { shipPos = Vec3(shipPos.x, shipPos.y, -15f); shipVel = Vec3(shipVel.x, shipVel.y, kotlin.math.abs(shipVel.z)) }
        if (shipPos.z > 15f) { shipPos = Vec3(shipPos.x, shipPos.y, 15f); shipVel = Vec3(shipVel.x, shipVel.y, -kotlin.math.abs(shipVel.z)) }

        // --- Check planet collisions / gravity well death ---
        for (p in planets) {
            val dist = (p.pos - shipPos).length()
            if (dist < p.radius + 0.5f) {
                if (p.isGoal) {
                    state = GameState.WON
                    score += fuel.toInt() * 5
                    explode(shipPos, 0.9f, 0.5f, 0.1f)
                    return
                } else {
                    state = GameState.LOST_CRASH
                    explode(shipPos, 1f, 0.3f, 0f)
                    return
                }
            }
        }

        // Out of fuel check (give a small grace period)
        if (fuel <= 0f && elapsed > 3f) {
            state = GameState.LOST_FUEL
            return
        }

        // --- Asteroids ---
        asteroidTimer -= dt
        if (asteroidTimer <= 0f) {
            spawnAsteroid()
            asteroidTimer = maxOf(1.5f, 4f - elapsed * 0.04f)
        }

        val aIt = asteroids.iterator()
        while (aIt.hasNext()) {
            val a = aIt.next()
            // Asteroids also affected by gravity
            val ag = gravityAt(a.pos)
            a.vel = a.vel + ag * dt * 0.5f
            a.pos = a.pos + a.vel * dt
            a.rotation = a.rotation + a.rotSpeed * dt

            // Remove far off-range
            if (a.pos.x < -30 || a.pos.x > 30 || a.pos.z < -20 || a.pos.z > 20) {
                aIt.remove(); continue
            }

            // Collision with ship
            val dist = (a.pos - shipPos).length()
            if (dist < a.radius + 0.6f) {
                state = GameState.LOST_CRASH
                explode(shipPos, 1f, 0.3f, 0f)
                return
            }
        }

        // --- Fuel pods ---
        fuelTimer -= dt
        if (fuelTimer <= 0f) {
            fuelPods.add(FuelPod(
                Vec3(-12f + rng.nextFloat() * 24f, 0f, -10f + rng.nextFloat() * 20f),
                rng.nextFloat() * 6.28f
            ))
            fuelTimer = 5f + rng.nextFloat() * 5f
        }

        val fpIt = fuelPods.iterator()
        while (fpIt.hasNext()) {
            val fp = fpIt.next()
            fp.bobPhase += dt * 3f
            val dist = (fp.pos - shipPos).length()
            if (dist < 1.5f) {
                fuel = minOf(100f, fuel + 30f)
                score += 100
                explode(fp.pos, 0.2f, 0.8f, 0.2f)
                fpIt.remove()
            }
        }

        // --- Camera (chase cam — directly behind ship, looking toward Mars) ---
        // Camera sits behind the ship on the -X side, elevated, looking forward
        val camTarget = Vec3(
            shipPos.x - 8f,   // behind the ship
            5f,               // elevated above the plane
            shipPos.z * 0.3f  // slight Z follow but mostly behind
        )
        camPos = camPos.lerp(camTarget, 3f * dt)
        // Look at a point ahead of the ship toward Mars
        camLook = camLook.lerp(Vec3(shipPos.x + 6f, 0f, shipPos.z * 0.5f), 4f * dt)

        // Score
        score += (dt * 20f).toInt()

        // Babble trigger
        babbleTrigger -= dt
    }

    private fun spawnAsteroid() {
        val side = rng.nextInt(4)
        val pos = when (side) {
            0 -> Vec3(-22f + rng.nextFloat() * 44f, 0f, -14f)
            1 -> Vec3(-22f + rng.nextFloat() * 44f, 0f, 14f)
            2 -> Vec3(-22f, 0f, -14f + rng.nextFloat() * 28f)
            else -> Vec3(22f, 0f, -14f + rng.nextFloat() * 28f)
        }
        val speed = 1f + rng.nextFloat() * 2f + elapsed * 0.03f
        val towardCenter = Vec3(-pos.x, 0f, -pos.z).normalized()
        val vel = towardCenter * speed + Vec3(
            (rng.nextFloat() - 0.5f) * 2f, 0f, (rng.nextFloat() - 0.5f) * 2f
        )
        val seed = rng.nextLong()
        asteroids.add(Asteroid(
            pos = pos, vel = vel,
            radius = 0.5f + rng.nextFloat() * 0.8f,
            rotation = Vec3(0f, 0f, 0f),
            rotSpeed = Vec3(
                (rng.nextFloat() - 0.5f) * 3f,
                (rng.nextFloat() - 0.5f) * 3f,
                (rng.nextFloat() - 0.5f) * 3f
            ),
            seed = seed
        ))
    }

    private fun emitThrust(dt: Float) {
        val count = 2
        val backward = Vec3(-sin(shipRot) * 0.5f, 0f, -cos(shipRot) * 0.5f)
        repeat(count) {
            val pos = shipPos + backward + Vec3(
                (rng.nextFloat() - 0.5f) * 0.3f, 0f, (rng.nextFloat() - 0.5f) * 0.3f
            )
            val vel = backward * 3f + Vec3(
                (rng.nextFloat() - 0.5f) * 1f, 0f, (rng.nextFloat() - 0.5f) * 1f
            )
            particles.add(Particle(
                pos, vel,
                life = 0.4f, maxLife = 0.4f,
                r = 1f, g = 0.5f + rng.nextFloat() * 0.3f, b = 0.1f
            ))
        }
    }

    private fun explode(pos: Vec3, r: Float, g: Float, b: Float) {
        repeat(40) {
            val theta = rng.nextFloat() * 2f * Math.PI.toFloat()
            val phi = (rng.nextFloat() - 0.5f) * Math.PI.toFloat()
            val speed = 2f + rng.nextFloat() * 5f
            val vel = Vec3(
                speed * cos(phi) * cos(theta),
                speed * sin(phi),
                speed * cos(phi) * sin(theta)
            )
            particles.add(Particle(
                pos, vel,
                life = 0.5f + rng.nextFloat() * 1f,
                maxLife = 1.5f,
                r = r + (rng.nextFloat() - 0.5f) * 0.2f,
                g = g + (rng.nextFloat() - 0.5f) * 0.2f,
                b = b
            ))
        }
    }

    private fun updateParticles(dt: Float) {
        val pIt = particles.iterator()
        while (pIt.hasNext()) {
            val p = pIt.next()
            p.pos = p.pos + p.vel * dt
            p.vel = p.vel * (1f - 1.5f * dt)
            p.life -= dt
            if (p.life <= 0f) pIt.remove()
        }
    }

    fun progress(): Float {
        if (distanceTotal <= 0f) return 0f
        return ((shipPos.x - distanceStart) / distanceTotal).coerceIn(0f, 1f)
    }

    fun isReadyToBabble(): Boolean {
        if (babbleTrigger <= 0f && state == GameState.PLAYING) {
            babbleTrigger = 8f + rng.nextFloat() * 6f
            return true
        }
        return false
    }
}
