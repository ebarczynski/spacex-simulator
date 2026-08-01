package com.barcz.spacexsimulator.engine3d

import kotlin.math.*
import java.util.Random

/**
 * MARS GRAND PRIX — Racing Engine
 *
 * On-rails racer: auto-forward, steer left/right.
 * Planets create big visible gravity wells on the track.
 * Obstacles are lane-based with collision zones matching visual size.
 */
class GameEngine3D {

    enum class GameState { MENU, COUNTDOWN, PLAYING, WON, LOST_CRASH, LOST_FUEL }

    var state = GameState.MENU
        private set

    // === Settings ===
    var useCybertruck = false  // false = rocket, true = cybertruck
        private set

    // === Ship ===
    var shipX = 0f
        private set
    var trackProgress = 0f
        private set
    var shipSpeed = 80f
        private set
    var shipBoost = 0f
        private set

    // === Resources ===
    var fuel = 100f
        private set
    var score = 0
        private set
    var rank = 6
        private set
    var lap = 1
        private set

    // === Track ===
    val trackLength = 10000f
    val trackHalfWidth = 1.0f

    // === Obstacles ===
    data class Obstacle(
        var progress: Float,
        var lane: Float,
        var type: Type,
        var hit: Boolean = false,
        var phase: Float = 0f,
        var planetName: String = "",
        var planetRadius: Float = 0f,
        var planetColor: Vec3 = Vec3(0.5f, 0.5f, 0.5f)
    ) {
        enum class Type { ASTEROID, FUEL_POD, BOOST_PAD, GRAVITY_WELL, PLANET }
    }
    val obstacles = mutableListOf<Obstacle>()

    // === AI Racers ===
    data class Racer(
        val name: String, var progress: Float, var lane: Float,
        var speed: Float, val color: Vec3
    )
    val racers = mutableListOf<Racer>()

    // === Particles ===
    data class Particle(
        var x: Float, var y: Float, var life: Float, var maxLife: Float,
        var r: Float, var g: Float, var b: Float, var size: Float
    )
    val particles = mutableListOf<Particle>()

    // === Stars ===
    data class Star(val x: Float, val y: Float, val brightness: Float, val phase: Float)
    val stars = mutableListOf<Star>()

    // === Popups ===
    data class Popup(var text: String, var life: Float, var maxLife: Float, val color: Vec3)
    val popups = mutableListOf<Popup>()

    // === Input ===
    var steerInput = 0f
        private set
    var boostInput = false
        private set

    // === Camera ===
    var camFollowX = 0f
        private set

    private val rng = Random()
    private var elapsed = 0f
    private var countdownTimer = 3f
    private var nearMissCooldown = 0f

    enum class VoiceEvent {
        NONE, INTRO, COUNTDOWN_GO, BOOST, FUEL_PICKUP, GRAVITY_WELL_HIT,
        NEAR_MISS, CRASH, OUT_OF_FUEL, WIN, BABBLES,
        EVENT_INVESTORS, EVENT_TACO, EVENT_DOGECOIN, EVENT_NEURALINK
    }
    var pendingVoiceEvent = VoiceEvent.NONE
        private set
    var babbleTimer = 0f
    private var eventTimer = 12f

    init {
        generateStars()
    }

    private fun generateStars() {
        stars.clear()
        repeat(200) {
            stars.add(Star(
                (rng.nextFloat() - 0.5f) * 4f,
                rng.nextFloat() * 2f,
                0.3f + rng.nextFloat() * 0.7f,
                rng.nextFloat() * 6.28f
            ))
        }
    }

    fun setVehicle(isCybertruck: Boolean) {
        useCybertruck = isCybertruck
    }

    fun startGame() {
        state = GameState.COUNTDOWN
        shipX = 0f
        trackProgress = 0f
        shipSpeed = 0f
        shipBoost = 0f
        fuel = 100f
        score = 0
        lap = 1
        elapsed = 0f
        countdownTimer = 3f
        obstacles.clear()
        particles.clear()
        popups.clear()
        babbleTimer = 6f
        eventTimer = 12f
        nearMissCooldown = 0f

        generateTrack()
        generateRacers()
        pendingVoiceEvent = VoiceEvent.INTRO
    }

    private val planetData = listOf(
        Triple("Vesta", Vec3(0.85f, 0.65f, 0.35f), 0.45f),
        Triple("Ceres", Vec3(0.6f, 0.6f, 0.45f), 0.55f),
        Triple("Eros", Vec3(0.6f, 0.4f, 0.7f), 0.35f),
        Triple("Pallas", Vec3(0.4f, 0.7f, 0.6f), 0.40f)
    )

    private fun generateTrack() {
        obstacles.clear()
        var pos = 500f
        var planetIdx = 0

        while (pos < trackLength - 500f) {
            val roll = rng.nextFloat()

            when {
                // PLANET — big gravity well, every ~1500 units
                pos > 1200f && planetIdx < planetData.size && (pos - 500f) > planetIdx * 1800f -> {
                    val (name, color, radius) = planetData[planetIdx]
                    val lane = if (rng.nextBoolean()) -0.5f else 0.5f
                    obstacles.add(Obstacle(
                        progress = pos, lane = lane, type = Obstacle.Type.PLANET,
                        phase = rng.nextFloat() * 6.28f,
                        planetName = name, planetRadius = radius, planetColor = color
                    ))
                    planetIdx++
                    pos += 400f + rng.nextFloat() * 200f
                }
                // Hazard wave — asteroids only
                roll < 0.45f -> {
                    val lanes = mutableListOf(-0.6f, 0f, 0.6f)
                    val count = if (rng.nextFloat() < 0.4f) 2 else 1
                    for (i in 0 until count) {
                        if (lanes.isEmpty()) break
                        val lane = lanes.removeAt(rng.nextInt(lanes.size))
                        obstacles.add(Obstacle(pos, lane + (rng.nextFloat() - 0.5f) * 0.08f,
                            Obstacle.Type.ASTEROID, phase = rng.nextFloat() * 6.28f))
                    }
                    pos += 220f + rng.nextFloat() * 280f
                }
                // Pickup wave — safe stuff
                else -> {
                    val lanes = mutableListOf(-0.6f, 0f, 0.6f)
                    val count = if (rng.nextFloat() < 0.3f) 2 else 1
                    for (i in 0 until count) {
                        if (lanes.isEmpty()) break
                        val lane = lanes.removeAt(rng.nextInt(lanes.size))
                        val typeRoll = rng.nextFloat()
                        val type = when {
                            typeRoll < 0.45f -> Obstacle.Type.FUEL_POD
                            typeRoll < 0.75f -> Obstacle.Type.BOOST_PAD
                            else -> Obstacle.Type.GRAVITY_WELL
                        }
                        obstacles.add(Obstacle(pos, lane + (rng.nextFloat() - 0.5f) * 0.08f,
                            type, phase = rng.nextFloat() * 6.28f))
                    }
                    pos += 220f + rng.nextFloat() * 280f
                }
            }
        }
    }

    private fun generateRacers() {
        racers.clear()
        val names = listOf("Falcon", "Dragon", "Starlink", "Cybertruck", "Optimus")
        val colors = listOf(
            Vec3(0.2f, 0.8f, 1f), Vec3(1f, 0.2f, 0.2f),
            Vec3(0.9f, 0.9f, 0.1f), Vec3(0.3f, 1f, 0.3f), Vec3(0.9f, 0.3f, 0.9f)
        )
        for (i in names.indices) {
            racers.add(Racer(names[i],
                -50f + rng.nextFloat() * 50f,
                (rng.nextFloat() * 2f - 1f) * 0.7f,
                70f + rng.nextFloat() * 20f, colors[i]))
        }
    }

    fun setSteer(dir: Float) { steerInput = dir.coerceIn(-1f, 1f) }
    fun setBoost(active: Boolean) { boostInput = active }

    fun update(dt: Float) {
        updateParticles(dt)
        updatePopups(dt)
        if (state == GameState.MENU) return

        if (state == GameState.COUNTDOWN) {
            countdownTimer -= dt
            if (countdownTimer <= 0f) {
                state = GameState.PLAYING
                pendingVoiceEvent = VoiceEvent.COUNTDOWN_GO
            }
            return
        }
        if (state != GameState.PLAYING) return

        elapsed += dt
        nearMissCooldown -= dt

        // === SPEED ===
        val baseSpeed = 120f
        val targetSpeed = if (boostInput && fuel > 0f && shipBoost <= 0f) baseSpeed * 1.5f else baseSpeed
        if (shipBoost > 0f) {
            shipBoost -= dt
            shipSpeed = baseSpeed * 1.8f
        } else {
            shipSpeed += (targetSpeed - shipSpeed) * 2f * dt
        }
        if (boostInput && fuel > 0f) {
            fuel -= 8f * dt
            if (fuel < 0f) fuel = 0f
        }

        trackProgress += shipSpeed * dt * 2f

        // === STEERING ===
        shipX += steerInput * 1.8f * dt
        shipX = shipX.coerceIn(-trackHalfWidth, trackHalfWidth)

        // === OBSTACLE INTERACTIONS ===
        for (obs in obstacles) {
            if (obs.hit) continue
            val dist = obs.progress - trackProgress
            if (dist < -50f) { obs.hit = true; continue }

            if (dist < 0f) {
                // Near miss check
                if (dist > -30f && obs.type == Obstacle.Type.ASTEROID) {
                    val lateralDist = abs(obs.lane - shipX)
                    if (lateralDist > 0.08f && lateralDist < 0.20f && nearMissCooldown <= 0f) {
                        nearMissCooldown = 1f
                        score += 50
                        popups.add(Popup("NICE!", 1f, 1f, Vec3(1f, 0.8f, 0.2f)))
                        pendingVoiceEvent = VoiceEvent.NEAR_MISS
                    }
                }
                obs.hit = true
                continue
            }

            // Hit detection — MATCH visual sizes!
            if (dist < 40f) {
                val lateralDist = abs(obs.lane - shipX)
                when (obs.type) {
                    Obstacle.Type.ASTEROID -> {
                        // Visual radius ~0.08 lane units. Collision must match.
                        if (lateralDist < 0.09f && dist < 20f) {
                            state = GameState.LOST_CRASH
                            burst(0f, 1f, 0.3f, 0f, 40)
                            pendingVoiceEvent = VoiceEvent.CRASH
                            return
                        }
                    }
                    Obstacle.Type.PLANET -> {
                        // BIG planet — visible, huge gravity well
                        val planetVisRadius = obs.planetRadius
                        if (lateralDist < planetVisRadius * 0.8f && dist < 25f) {
                            // Crashed into planet
                            state = GameState.LOST_CRASH
                            burst(0f, 1f, 0.3f, 0f, 50)
                            pendingVoiceEvent = VoiceEvent.CRASH
                            return
                        }
                        // Gravity pull from planet — strong but steerable
                        if (dist < 200f) {
                            val pull = (1f - dist / 200f) * 0.20f * dt
                            shipX += (obs.lane - shipX) * pull
                        }
                    }
                    Obstacle.Type.FUEL_POD -> {
                        if (lateralDist < 0.12f && dist < 30f) {
                            obs.hit = true
                            fuel = minOf(100f, fuel + 25f)
                            score += 100
                            burst(0.1f, 0.8f, 0.2f, 0.2f, 15)
                            popups.add(Popup("+25 FUEL", 1f, 1f, Vec3(0.3f, 1f, 0.3f)))
                            pendingVoiceEvent = VoiceEvent.FUEL_PICKUP
                        }
                    }
                    Obstacle.Type.BOOST_PAD -> {
                        if (lateralDist < 0.12f && dist < 30f) {
                            obs.hit = true
                            shipBoost = 2.5f
                            score += 150
                            burst(0.1f, 0.6f, 1f, 1f, 20)
                            popups.add(Popup("BOOST!", 1f, 1f, Vec3(0.2f, 0.6f, 1f)))
                            pendingVoiceEvent = VoiceEvent.BOOST
                        }
                    }
                    Obstacle.Type.GRAVITY_WELL -> {
                        if (dist < 150f) {
                            val pull = (1f - dist / 150f) * 0.15f * dt
                            shipX += (obs.lane - shipX) * pull
                            if (lateralDist < 0.20f && dist < 35f) {
                                obs.hit = true
                                score += 200
                                shipBoost = 1.5f
                                burst(0.6f, 0.2f, 0.9f, 1f, 25)
                                popups.add(Popup("SLINGSHOT! +200", 1.2f, 1.2f, Vec3(0.8f, 0.3f, 1f)))
                                pendingVoiceEvent = VoiceEvent.GRAVITY_WELL_HIT
                            }
                        }
                    }
                }
            }
            obs.phase += dt * 3f
        }

        // === FUEL DEATH ===
        if (fuel <= 0f && shipBoost <= 0f) {
            state = GameState.LOST_FUEL
            pendingVoiceEvent = VoiceEvent.OUT_OF_FUEL
            return
        }

        // === WIN ===
        if (trackProgress >= trackLength) {
            state = GameState.WON
            score += fuel.toInt() * 5
            score += (7 - rank) * 500
            pendingVoiceEvent = VoiceEvent.WIN
            return
        }

        // === AI RACERS ===
        for (r in racers) {
            r.progress += r.speed * dt * 2f
            r.lane += sin(elapsed * 0.5f + r.progress * 0.01f) * 0.3f * dt
            r.lane = r.lane.coerceIn(-0.8f, 0.8f)
        }

        val allProgress = racers.map { it.progress } + trackProgress
        rank = allProgress.count { it > trackProgress } + 1

        score += (dt * 30f * shipSpeed / 120f).toInt()

        // === COMEDY EVENTS ===
        eventTimer -= dt
        if (eventTimer <= 0f) {
            eventTimer = 12f + rng.nextFloat() * 12f
            pendingVoiceEvent = when (rng.nextInt(4)) {
                0 -> VoiceEvent.EVENT_INVESTORS
                1 -> VoiceEvent.EVENT_TACO
                2 -> VoiceEvent.EVENT_DOGECOIN
                else -> VoiceEvent.EVENT_NEURALINK
            }
        }
        babbleTimer -= dt
    }

    private fun burst(offsetX: Float, r: Float, g: Float, b: Float, count: Int) {
        repeat(count) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = 0.3f + rng.nextFloat() * 0.7f
            particles.add(Particle(
                offsetX + cos(angle) * 0.1f, 0.5f + sin(angle) * 0.1f,
                0.3f + rng.nextFloat() * 0.7f, 1f,
                r + (rng.nextFloat() - 0.5f) * 0.2f,
                g + (rng.nextFloat() - 0.5f) * 0.2f,
                b, 2f + rng.nextFloat() * 3f))
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += (rng.nextFloat() - 0.5f) * 0.05f
            p.y -= 0.5f * dt
            p.life -= dt
            if (p.life <= 0f) it.remove()
        }
    }

    private fun updatePopups(dt: Float) {
        val it = popups.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) it.remove()
        }
    }

    fun consumeVoiceEvent(): VoiceEvent {
        val ev = pendingVoiceEvent
        pendingVoiceEvent = VoiceEvent.NONE
        return ev
    }

    fun isReadyToBabble(): Boolean {
        if (babbleTimer <= 0f && state == GameState.PLAYING) {
            babbleTimer = 6f + rng.nextFloat() * 6f
            return true
        }
        return false
    }

    fun progress(): Float = (trackProgress / trackLength).coerceIn(0f, 1f)

    fun trackCenterAt(progress: Float): Float = sin(progress * 0.0003f) * 0.15f
}
