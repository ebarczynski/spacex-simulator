package com.barcz.spacexsimulator.engine3d

import kotlin.math.*
import java.util.Random

/**
 * RACING ENGINE — Mars Grand Prix
 *
 * On-rails racing: ship auto-accelerates forward (toward Mars).
 * Player steers left/right to dodge asteroids, ride gravity wells,
 * and collect boost pads. Racing AI competitors.
 */
class GameEngine3D {

    enum class GameState { MENU, COUNTDOWN, PLAYING, WON, LOST_CRASH, LOST_FUEL }

    var state = GameState.MENU
        private set

    // === Ship ===
    var shipX = 0f        // lateral position on track (-1 to 1 normalized, track width)
        private set
    var trackProgress = 0f  // 0 to totalLength — how far along the track
        private set
    var shipSpeed = 80f    // km/h (display)
        private set
    var shipBoost = 0f     // boost timer
        private set

    // === Resources ===
    var fuel = 100f
        private set
    var score = 0
        private set
    var rank = 6           // current race position (1=first)
        private set
    var lap = 1
        private set

    // === Track ===
    val trackLength = 10000f
    val trackHalfWidth = 1.0f

    // === Obstacles ===
    data class Obstacle(
        var progress: Float,   // position along track
        var lane: Float,       // lateral position (-1 to 1)
        var type: Type,        // asteroid, fuelpod, boostpad, gravitywell
        var hit: Boolean = false,
        var phase: Float = 0f  // animation phase
    ) {
        enum class Type { ASTEROID, FUEL_POD, BOOST_PAD, GRAVITY_WELL }
    }
    val obstacles = mutableListOf<Obstacle>()

    // === AI Racers ===
    data class Racer(
        val name: String,
        var progress: Float,
        var lane: Float,
        var speed: Float,
        val color: Vec3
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

    // === Popup messages ===
    data class Popup(var text: String, var life: Float, var maxLife: Float, val color: Vec3)
    val popups = mutableListOf<Popup>()

    // === Input ===
    var steerInput = 0f  // -1 (left) to +1 (right)
        private set
    var boostInput = false
        private set

    private val rng = Random()
    private var elapsed = 0f
    private var countdownTimer = 3f
    private var distanceStart = 0f

    // === Comedy events ===
    enum class VoiceEvent {
        NONE, INTRO, COUNTDOWN_GO, BOOST, FUEL_PICKUP, GRAVITY_WELL_HIT,
        NEAR_MISS, CRASH, OUT_OF_FUEL, WIN, LAP, BABBLES,
        EVENT_INVESTORS, EVENT_TACO
    }
    var pendingVoiceEvent = VoiceEvent.NONE
        private set

    var babbleTimer = 0f
    private var eventTimer = 12f
    private var nearMissCooldown = 0f
    private var lastObstacleLane = 0f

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
        distanceStart = 0f

        // Generate track obstacles
        generateTrack()
        // Generate AI racers
        generateRacers()

        pendingVoiceEvent = VoiceEvent.INTRO
    }

    private fun generateTrack() {
        obstacles.clear()
        var pos = 400f
        while (pos < trackLength - 500f) {
            // Each wave is EITHER hazards (asteroids) OR pickups (fuel/boost/gravitywell)
            // NEVER mix asteroids with gravity wells — prevents pull-into-death
            val isHazardWave = rng.nextFloat() < 0.45f

            if (isHazardWave) {
                // 1-2 asteroids, always leave a gap
                val availableLanes = mutableListOf(-0.6f, 0f, 0.6f)
                val count = if (rng.nextFloat() < 0.4f) 2 else 1
                for (i in 0 until count) {
                    if (availableLanes.isEmpty()) break
                    val laneIdx = rng.nextInt(availableLanes.size)
                    val lane = availableLanes.removeAt(laneIdx)
                    val laneJitter = lane + (rng.nextFloat() - 0.5f) * 0.1f
                    obstacles.add(Obstacle(pos, laneJitter, Obstacle.Type.ASTEROID, phase = rng.nextFloat() * 6.28f))
                }
            } else {
                // Pickup wave: fuel, boost, or gravity well — safe to hit!
                val availableLanes = mutableListOf(-0.6f, 0f, 0.6f)
                val count = if (rng.nextFloat() < 0.3f) 2 else 1
                for (i in 0 until count) {
                    if (availableLanes.isEmpty()) break
                    val laneIdx = rng.nextInt(availableLanes.size)
                    val lane = availableLanes.removeAt(laneIdx)
                    val typeRoll = rng.nextFloat()
                    val type = when {
                        typeRoll < 0.45f -> Obstacle.Type.FUEL_POD
                        typeRoll < 0.75f -> Obstacle.Type.BOOST_PAD
                        else -> Obstacle.Type.GRAVITY_WELL
                    }
                    val laneJitter = lane + (rng.nextFloat() - 0.5f) * 0.1f
                    obstacles.add(Obstacle(pos, laneJitter, type, phase = rng.nextFloat() * 6.28f))
                }
            }
            // Gap between waves
            pos += 220f + rng.nextFloat() * 280f
        }
    }

    private fun generateRacers() {
        racers.clear()
        val names = listOf("Falcon", "Dragon", "Starlink", "Cybertruck", "Optimus")
        val colors = listOf(
            Vec3(0.2f, 0.8f, 1f),   // cyan
            Vec3(1f, 0.2f, 0.2f),   // red
            Vec3(0.9f, 0.9f, 0.1f), // yellow
            Vec3(0.3f, 1f, 0.3f),   // green
            Vec3(0.9f, 0.3f, 0.9f)  // magenta
        )
        for (i in names.indices) {
            racers.add(Racer(
                names[i],
                progress = -50f + rng.nextFloat() * 50f,
                lane = (rng.nextFloat() * 2f - 1f) * 0.7f,
                speed = 70f + rng.nextFloat() * 20f,
                color = colors[i]
            ))
        }
    }

    fun setSteer(dir: Float) {
        steerInput = dir.coerceIn(-1f, 1f)
    }

    fun setBoost(active: Boolean) {
        boostInput = active
    }

    fun update(dt: Float) {
        // Update particles always
        updateParticles(dt)
        updatePopups(dt)

        if (state == GameState.MENU) return

        // Countdown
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

        // Boost drains fuel
        if (boostInput && fuel > 0f) {
            fuel -= 8f * dt
            if (fuel < 0f) fuel = 0f
        }

        // === PROGRESS ===
        trackProgress += shipSpeed * dt * 2f  // scale for game pacing

        // === STEERING ===
        val steerSpeed = 1.8f
        shipX += steerInput * steerSpeed * dt
        shipX = shipX.coerceIn(-trackHalfWidth, trackHalfWidth)

        // === OBSTACLE INTERACTIONS ===
        for (obs in obstacles) {
            if (obs.hit) continue
            val dist = obs.progress - trackProgress
            if (dist < 0f) {
                // Passed — check near miss
                if (dist > -30f && !obs.hit && obs.type == Obstacle.Type.ASTEROID) {
                    val lateralDist = abs(obs.lane - shipX)
                    if (lateralDist > 0.12f && lateralDist < 0.25f && nearMissCooldown <= 0f) {
                        nearMissCooldown = 1f
                        score += 50
                        popups.add(Popup("NICE!", 1f, 1f, Vec3(1f, 0.8f, 0.2f)))
                        pendingVoiceEvent = VoiceEvent.NEAR_MISS
                    }
                }
                obs.hit = true
                continue
            }
            // Hit detection
            if (dist < 40f) {
                val lateralDist = abs(obs.lane - shipX)
                when (obs.type) {
                    Obstacle.Type.ASTEROID -> {
                        if (lateralDist < 0.15f && dist < 25f) {
                            // CRASH
                            state = GameState.LOST_CRASH
                            burst(0f, 1f, 0.3f, 0f, 40)
                            pendingVoiceEvent = VoiceEvent.CRASH
                            return
                        }
                    }
                    Obstacle.Type.FUEL_POD -> {
                        if (lateralDist < 0.2f && dist < 30f) {
                            obs.hit = true
                            fuel = minOf(100f, fuel + 25f)
                            score += 100
                            burst(0.1f, 0.8f, 0.2f, 0.2f, 15)
                            popups.add(Popup("+25 FUEL", 1f, 1f, Vec3(0.3f, 1f, 0.3f)))
                            pendingVoiceEvent = VoiceEvent.FUEL_PICKUP
                        }
                    }
                    Obstacle.Type.BOOST_PAD -> {
                        if (lateralDist < 0.2f && dist < 30f) {
                            obs.hit = true
                            shipBoost = 2.5f
                            score += 150
                            burst(0.1f, 0.6f, 1f, 1f, 20)
                            popups.add(Popup("BOOST!", 1f, 1f, Vec3(0.2f, 0.6f, 1f)))
                            pendingVoiceEvent = VoiceEvent.BOOST
                        }
                    }
                    Obstacle.Type.GRAVITY_WELL -> {
                        // Gravity well gently pulls ship toward center of the well
                        if (dist < 150f) {
                            val pull = (1f - dist / 150f) * 0.15f * dt
                            shipX += (obs.lane - shipX) * pull
                            // Slingshot reward — wider hit zone, always beneficial
                            if (lateralDist < 0.25f && dist < 35f) {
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

        // === OUT OF FUEL ===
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
            // Slight lane weaving
            r.lane += sin(elapsed * 0.5f + r.progress * 0.01f) * 0.3f * dt
            r.lane = r.lane.coerceIn(-0.8f, 0.8f)
        }

        // === RANK CALCULATION ===
        val allProgress = racers.map { it.progress } + trackProgress
        rank = allProgress.count { it > trackProgress } + 1

        // === SCORE ===
        score += (dt * 30f * shipSpeed / 120f).toInt()

        // === COMEDY EVENTS ===
        eventTimer -= dt
        if (eventTimer <= 0f) {
            eventTimer = 15f + rng.nextFloat() * 15f
            pendingVoiceEvent = if (rng.nextBoolean()) VoiceEvent.EVENT_INVESTORS else VoiceEvent.EVENT_TACO
        }

        babbleTimer -= dt
    }

    private fun burst(offsetX: Float, r: Float, g: Float, b: Float, count: Int) {
        repeat(count) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = 0.3f + rng.nextFloat() * 0.7f
            particles.add(Particle(
                x = offsetX + cos(angle) * 0.1f,
                y = 0.5f + sin(angle) * 0.1f,
                life = 0.3f + rng.nextFloat() * 0.7f, maxLife = 1f,
                r = r + (rng.nextFloat() - 0.5f) * 0.2f,
                g = g + (rng.nextFloat() - 0.5f) * 0.2f,
                b = b, size = 2f + rng.nextFloat() * 3f
            ))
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
        if (ev == VoiceEvent.BABBLES) {
            babbleTimer = 8f + rng.nextFloat() * 6f
        }
        pendingVoiceEvent = VoiceEvent.NONE
        return ev
    }

    fun isReadyToBabble(): Boolean {
        if (babbleTimer <= 0f && state == GameState.PLAYING) {
            babbleTimer = 8f + rng.nextFloat() * 6f
            return true
        }
        return false
    }

    fun progress(): Float = (trackProgress / trackLength).coerceIn(0f, 1f)

    // === Track generation for rendering ===
    // Returns the lateral offset of the track centerline at a given progress
    // (slight curves for visual interest)
    fun trackCenterAt(progress: Float): Float {
        return sin(progress * 0.0003f) * 0.15f
    }
}
