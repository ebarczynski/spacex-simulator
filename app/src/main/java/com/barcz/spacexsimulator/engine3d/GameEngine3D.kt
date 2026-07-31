package com.barcz.spacexsimulator.engine3d

import kotlin.math.*
import java.util.Random

/**
 * MARS OR BUST — Scientific Space Comedy
 *
 * Real physics:
 *  - Inverse-square gravity: F = G * M / r²
 *  - Gravity assists (slingshots) actually work — passing close to a planet
 *    can increase your velocity for free
 *  - Fuel follows simplified Tsiolkovsky: every burn costs fuel proportional
 *    to thrust duration
 *  - Drag simulates faint atmospheric/ion drag (not physically accurate but
 *    keeps the game from spiraling forever)
 *
 * The game plays top-down on the XZ plane (X = forward toward Mars, Z = lateral).
 */
class GameEngine3D {

    enum class GameState { MENU, PLAYING, WON, LOST_CRASH, LOST_FUEL }
    enum class GameEvent {
        NONE, APPROACH_VESTA, APPROACH_CERES, APPROACH_EROS, APPROACH_MARS,
        SLINGSHOT, LOW_FUEL, BABBLES, DEATH_CRASH, DEATH_FUEL, WIN,
        EVENT_INVESTORS, EVENT_TACO
    }

    var state = GameState.MENU
        private set

    // === Ship ===
    var shipPos = Vec3(-14f, 0f, 0f)
        private set
    var shipVel = Vec3(0f, 0f, 0f)
        private set
    var shipRot = 0f
        private set
    var shipSpeed = 0f
        private set

    // === Resources ===
    var fuel = 100f
        private set
    var score = 0
        private set
    var slingshotCount = 0
        private set
    var maxGForce = 0f
        private set

    // === Planets ===
    data class Planet(
        val pos: Vec3,
        val radius: Float,
        val mass: Float,
        val color: Vec3,
        val name: String,
        var rotation: Float = 0f,
        val rotSpeed: Float = 0.3f,
        val isGoal: Boolean = false,
        var approached: Boolean = false
    )
    val planets = mutableListOf<Planet>()

    // === Asteroids ===
    data class Asteroid(
        var pos: Vec3, var vel: Vec3, var radius: Float,
        var rotation: Float, val rotSpeed: Float, val seed: Long
    )
    val asteroids = mutableListOf<Asteroid>()

    // === Fuel pods ===
    data class FuelPod(var pos: Vec3, var bobPhase: Float)
    val fuelPods = mutableListOf<FuelPod>()

    // === Particles ===
    data class Particle(
        var pos: Vec3, var vel: Vec3,
        var life: Float, var maxLife: Float,
        var r: Float, var g: Float, var b: Float, var size: Float
    )
    val particles = mutableListOf<Particle>()

    // === Stars ===
    data class Star3D(val pos: Vec3, val brightness: Float, val twinklePhase: Float)
    val stars = mutableListOf<Star3D>()

    // === Gravity field ===
    data class FieldSample(val pos: Vec3, val dir: Vec3, val magnitude: Float)
    val fieldSamples = mutableListOf<FieldSample>()

    // === Camera follow ===
    var camFollowX = -14f
        private set
    var camFollowZ = 0f
        private set

    private val rng = Random()
    private var elapsed = 0f
    private var asteroidTimer = 0f
    private var fuelTimer = 0f
    private var eventTimer = 0f
    private var distanceStart = -14f
    private var distanceTotal = 34f

    // === Input ===
    var thrustDir = Vec3(0f, 0f, 0f)
        private set
    var isThrusting = false
        private set

    // === Comedy event system ===
    var pendingEvent = GameEvent.NONE
        private set
    private var lastApproachTimer = 0f
    private var lowFuelAnnounced = false
    private var prevPlanetDist = mutableMapOf<String, Float>()

    init {
        generateStars()
        setupPlanets()
        generateFieldSamples()
    }

    private fun generateStars() {
        stars.clear()
        repeat(400) {
            stars.add(Star3D(
                Vec3(
                    (rng.nextFloat() - 0.5f) * 80f,
                    rng.nextFloat() * 20f + 2f,
                    (rng.nextFloat() - 0.5f) * 60f
                ),
                0.2f + rng.nextFloat() * 0.8f,
                rng.nextFloat() * 6.28f
            ))
        }
    }

    fun startGame() {
        state = GameState.PLAYING
        shipPos = Vec3(-14f, 0f, 0f)
        shipVel = Vec3(4f, 0f, 0f)
        shipRot = 0f
        fuel = 100f
        score = 0
        slingshotCount = 0
        maxGForce = 0f
        elapsed = 0f
        asteroidTimer = 4f
        fuelTimer = 6f
        eventTimer = 12f
        asteroids.clear()
        fuelPods.clear()
        particles.clear()
        camFollowX = -14f
        camFollowZ = 0f
        lowFuelAnnounced = false

        setupPlanets()
        distanceStart = shipPos.x
        distanceTotal = planets.find { it.isGoal }!!.pos.x - distanceStart
        generateFieldSamples()
        babbleTrigger = 2.5f
    }

    private fun setupPlanets() {
        planets.clear()
        // Earth (starting area)
        planets.add(Planet(
            Vec3(-20f, 0f, 0f), radius = 2.5f, mass = 12f,
            color = Vec3(0.2f, 0.5f, 0.9f), name = "Earth", rotSpeed = 0.5f
        ))
        // Vesta — small, close to start, good slingshot
        planets.add(Planet(
            Vec3(-8f, 0f, 5f), radius = 1.5f, mass = 6f,
            color = Vec3(0.85f, 0.65f, 0.35f), name = "Vesta", rotSpeed = 0.8f
        ))
        // Ceres — larger, mid-field, strong gravity
        planets.add(Planet(
            Vec3(0f, 0f, -6f), radius = 2.0f, mass = 10f,
            color = Vec3(0.6f, 0.6f, 0.45f), name = "Ceres", rotSpeed = 0.4f
        ))
        // Eros — small, near Mars, tricky
        planets.add(Planet(
            Vec3(8f, 0f, 5f), radius = 1.2f, mass = 4f,
            color = Vec3(0.6f, 0.4f, 0.7f), name = "Eros", rotSpeed = 1f
        ))
        // Mars (goal)
        planets.add(Planet(
            Vec3(20f, 0f, 0f), radius = 2.8f, mass = 15f,
            color = Vec3(0.85f, 0.3f, 0.1f), name = "Mars",
            rotSpeed = 0.3f, isGoal = true
        ))
    }

    /**
     * REAL inverse-square gravity.
     * F = G * M / r²  directed toward the planet.
     */
    fun gravityAt(pos: Vec3): Vec3 {
        var fx = 0f; var fz = 0f
        for (p in planets) {
            val dx = p.pos.x - pos.x
            val dz = p.pos.z - pos.z
            val distSq = dx * dx + dz * dz + 0.5f // softening to avoid singularity
            val dist = sqrt(distSq)
            val force = p.mass / distSq
            fx += force * dx / dist
            fz += force * dz / dist
        }
        return Vec3(fx, 0f, fz)
    }

    private fun generateFieldSamples() {
        fieldSamples.clear()
        val range = 24f
        val step = 2.2f
        var x = -range
        while (x <= range) {
            var z = -range
            while (z <= range) {
                val pos = Vec3(x, 0f, z)
                val g = gravityAt(pos)
                val mag = g.length()
                if (mag > 0.005f) {
                    fieldSamples.add(FieldSample(pos, g.normalized(), mag.coerceAtMost(3f)))
                }
                z += step
            }
            x += step
        }
    }

    fun setThrust(dir: Vec3) {
        thrustDir = dir
        isThrusting = true
    }

    fun clearThrust() {
        isThrusting = false
    }

    var babbleTrigger = 0f

    fun update(dt: Float) {
        for (p in planets) p.rotation += p.rotSpeed * dt

        if (state != GameState.PLAYING) {
            updateParticles(dt)
            return
        }

        elapsed += dt

        // === GRAVITY ===
        val prevSpeed = shipVel.length()
        val gravity = gravityAt(shipPos)
        shipVel = shipVel + gravity * dt * 2.5f
        shipSpeed = shipVel.length()

        // Detect slingshot: speed increased significantly from gravity
        if (shipSpeed > prevSpeed + 1.5f && prevSpeed > 0.5f) {
            slingshotCount++
            score += 200
            triggerEvent(GameEvent.SLINGSHOT)
            // Particle burst
            burst(shipPos, 0.3f, 0.8f, 1f, 20)
        }

        // === THRUST (Tsiolkovsky-inspired fuel cost) ===
        if (isThrusting && fuel > 0f) {
            val thrustAccel = 22f
            shipVel = shipVel + thrustDir * thrustAccel * dt
            // Fuel cost proportional to thrust (Δm ∝ thrust * dt)
            fuel -= 5.5f * dt
            if (fuel < 0f) fuel = 0f
            emitThrust(dt)
        }

        // Drag (simulates tiny atmospheric/ion drag for playability)
        shipVel = shipVel * (1f - 0.12f * dt)

        // Cap velocity
        val maxSpeed = 22f
        if (shipSpeed > maxSpeed) {
            shipVel = shipVel * (maxSpeed / shipSpeed)
        }

        // Update position
        shipPos = shipPos + shipVel * dt

        // Ship rotation follows velocity
        val speed2d = sqrt(shipVel.x * shipVel.x + shipVel.z * shipVel.z)
        if (speed2d > 0.1f) {
            val targetRot = atan2(shipVel.x, shipVel.z)
            var diff = targetRot - shipRot
            while (diff > Math.PI.toFloat()) diff -= 2f * Math.PI.toFloat()
            while (diff < -Math.PI.toFloat()) diff += 2f * Math.PI.toFloat()
            shipRot += diff * 5f * dt
        }

        // Clamp play area
        if (shipPos.x < -24f) { shipPos = Vec3(-24f, shipPos.y, shipPos.z); shipVel = Vec3(abs(shipVel.x), shipVel.y, shipVel.z) }
        if (shipPos.x > 24f) { shipPos = Vec3(24f, shipPos.y, shipPos.z); shipVel = Vec3(-abs(shipVel.x), shipVel.y, shipVel.z) }
        if (shipPos.z < -16f) { shipPos = Vec3(shipPos.x, shipPos.y, -16f); shipVel = Vec3(shipVel.x, shipVel.y, abs(shipVel.z)) }
        if (shipPos.z > 16f) { shipPos = Vec3(shipPos.x, shipPos.y, 16f); shipVel = Vec3(shipVel.x, shipVel.y, -abs(shipVel.z)) }

        // === PLANET INTERACTIONS ===
        for (p in planets) {
            val dist = sqrt(
                (p.pos.x - shipPos.x).pow(2) +
                (p.pos.z - shipPos.z).pow(2)
            )

            // Collision
            if (dist < p.radius + 0.5f) {
                if (p.isGoal) {
                    state = GameState.WON
                    score += fuel.toInt() * 5
                    score += slingshotCount * 200
                    burst(shipPos, 0.9f, 0.5f, 0.1f, 50)
                    triggerEvent(GameEvent.WIN)
                    return
                } else {
                    state = GameState.LOST_CRASH
                    burst(shipPos, 1f, 0.3f, 0f, 60)
                    triggerEvent(GameEvent.DEATH_CRASH)
                    return
                }
            }

            // Approach detection (for comedy events)
            val prevDist = prevPlanetDist[p.name] ?: 999f
            if (dist < 5f && !p.approached && !p.isGoal) {
                p.approached = true
                when (p.name) {
                    "Vesta" -> triggerEvent(GameEvent.APPROACH_VESTA)
                    "Ceres" -> triggerEvent(GameEvent.APPROACH_CERES)
                    "Eros" -> triggerEvent(GameEvent.APPROACH_EROS)
                }
                lastApproachTimer = 2f
            }
            if (p.isGoal && dist < 6f && !p.approached) {
                p.approached = true
                triggerEvent(GameEvent.APPROACH_MARS)
            }
            prevPlanetDist[p.name] = dist
        }

        // === LOW FUEL WARNING ===
        if (fuel < 25f && !lowFuelAnnounced) {
            lowFuelAnnounced = true
            triggerEvent(GameEvent.LOW_FUEL)
        }

        // === FUEL DEPLETION ===
        if (fuel <= 0f && elapsed > 3f) {
            // Give a 3-second grace period of drift before death
            if (fuel <= 0f && shipSpeed < 0.5f) {
                state = GameState.LOST_FUEL
                triggerEvent(GameEvent.DEATH_FUEL)
                return
            }
        }

        // === ASTEROIDS ===
        asteroidTimer -= dt
        if (asteroidTimer <= 0f) {
            spawnAsteroid()
            asteroidTimer = maxOf(1.2f, 3.5f - elapsed * 0.03f)
        }

        val aIt = asteroids.iterator()
        while (aIt.hasNext()) {
            val a = aIt.next()
            val ag = gravityAt(a.pos)
            a.vel = a.vel + ag * dt * 0.5f
            a.pos = a.pos + a.vel * dt
            a.rotation += a.rotSpeed * dt

            if (a.pos.x < -30 || a.pos.x > 30 || a.pos.z < -20 || a.pos.z > 20) {
                aIt.remove(); continue
            }

            val dist = sqrt((a.pos.x - shipPos.x).pow(2) + (a.pos.z - shipPos.z).pow(2))
            if (dist < a.radius + 0.6f) {
                state = GameState.LOST_CRASH
                burst(shipPos, 1f, 0.3f, 0f, 60)
                triggerEvent(GameEvent.DEATH_CRASH)
                return
            }
        }

        // === FUEL PODS ===
        fuelTimer -= dt
        if (fuelTimer <= 0f) {
            fuelPods.add(FuelPod(
                Vec3(-10f + rng.nextFloat() * 22f, 0f, -10f + rng.nextFloat() * 20f),
                rng.nextFloat() * 6.28f
            ))
            fuelTimer = 4f + rng.nextFloat() * 4f
        }

        val fpIt = fuelPods.iterator()
        while (fpIt.hasNext()) {
            val fp = fpIt.next()
            fp.bobPhase += dt * 3f
            val dist = sqrt((fp.pos.x - shipPos.x).pow(2) + (fp.pos.z - shipPos.z).pow(2))
            if (dist < 1.5f) {
                fuel = minOf(100f, fuel + 30f)
                score += 100
                burst(fp.pos, 0.2f, 0.8f, 0.2f, 15)
                fpIt.remove()
                lowFuelAnnounced = false // re-allow low fuel warning
            }
        }

        // === RANDOM COMEDY EVENTS ===
        eventTimer -= dt
        if (eventTimer <= 0f) {
            eventTimer = 15f + rng.nextFloat() * 15f
            triggerEvent(if (rng.nextBoolean()) GameEvent.EVENT_INVESTORS else GameEvent.EVENT_TACO)
        }

        // === CAMERA FOLLOW ===
        val targetCamX = shipPos.x + 3f
        val targetCamZ = shipPos.z * 0.4f
        camFollowX += (targetCamX - camFollowX) * minOf(1f, 2.5f * dt)
        camFollowZ += (targetCamZ - camFollowZ) * minOf(1f, 2.5f * dt)

        // Score
        score += (dt * 15f).toInt()
        babbleTrigger -= dt
    }

    var pendingEventConsumed = true

    private fun triggerEvent(event: GameEvent) {
        pendingEvent = event
        pendingEventConsumed = false
    }

    fun consumeEvent(): GameEvent {
        val ev = pendingEvent
        pendingEvent = GameEvent.NONE
        pendingEventConsumed = true
        return ev
    }

    fun isReadyToBabble(): Boolean {
        if (babbleTrigger <= 0f && state == GameState.PLAYING) {
            babbleTrigger = 4f + rng.nextFloat() * 4f
            return true
        }
        return false
    }

    private fun spawnAsteroid() {
        val side = rng.nextInt(4)
        val pos = when (side) {
            0 -> Vec3(-22f + rng.nextFloat() * 44f, 0f, -14f)
            1 -> Vec3(-22f + rng.nextFloat() * 44f, 0f, 14f)
            2 -> Vec3(-22f, 0f, -14f + rng.nextFloat() * 28f)
            else -> Vec3(22f, 0f, -14f + rng.nextFloat() * 28f)
        }
        val speed = 1f + rng.nextFloat() * 1.5f + elapsed * 0.02f
        val towardCenter = Vec3(-pos.x, 0f, -pos.z).normalized()
        val vel = towardCenter * speed + Vec3(
            (rng.nextFloat() - 0.5f) * 2f, 0f, (rng.nextFloat() - 0.5f) * 2f
        )
        asteroids.add(Asteroid(
            pos = pos, vel = vel,
            radius = 0.5f + rng.nextFloat() * 0.7f,
            rotation = 0f,
            rotSpeed = (rng.nextFloat() - 0.5f) * 4f,
            seed = rng.nextLong()
        ))
    }

    private fun emitThrust(dt: Float) {
        val backward = Vec3(-sin(shipRot) * 0.5f, 0f, -cos(shipRot) * 0.5f)
        repeat(3) {
            particles.add(Particle(
                pos = shipPos + backward + Vec3(
                    (rng.nextFloat() - 0.5f) * 0.3f, 0f, (rng.nextFloat() - 0.5f) * 0.3f
                ),
                vel = backward * 4f + Vec3(
                    (rng.nextFloat() - 0.5f) * 1.5f, 0f, (rng.nextFloat() - 0.5f) * 1.5f
                ),
                life = 0.3f + rng.nextFloat() * 0.3f, maxLife = 0.6f,
                r = 1f, g = 0.5f + rng.nextFloat() * 0.3f, b = 0.1f, size = 3f
            ))
        }
    }

    fun burst(pos: Vec3, r: Float, g: Float, b: Float, count: Int) {
        repeat(count) {
            val theta = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = 2f + rng.nextFloat() * 6f
            particles.add(Particle(
                pos = pos,
                vel = Vec3(speed * cos(theta), 0f, speed * sin(theta)),
                life = 0.4f + rng.nextFloat() * 1.2f, maxLife = 1.6f,
                r = r + (rng.nextFloat() - 0.5f) * 0.2f,
                g = g + (rng.nextFloat() - 0.5f) * 0.2f,
                b = b, size = 2f + rng.nextFloat() * 3f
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
}
