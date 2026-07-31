package com.barcz.spacexsimulator.engine3d

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the 3D scene: planets, asteroids, rocket, stars, particles,
 * and the gravity vector field as visible arrows on the play plane.
 */
class Renderer3D {

    private lateinit var litShader: ShaderProgram
    private lateinit var flatShader: ShaderProgram

    // Shared meshes
    private var sphereMesh: Mesh? = null
    private var rocketMesh: Mesh? = null
    private val asteroidMeshes = HashMap<Long, Mesh>()

    // Reusable matrices
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)

    // Vector field arrow vertex buffer (rebuilt each frame)
    private var fieldBuffer: FloatBuffer? = null
    private var fieldVertexCount = 0

    // Particle buffer
    private var particleBuffer: FloatBuffer? = null

    private var width = 0f
    private var height = 0f
    private var time = 0f

    fun onSurfaceCreated() {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0.02f, 0.02f, 0.06f, 1f)

        litShader = ShaderProgram(Shaders.LIT_VERTEX, Shaders.LIT_FRAGMENT)
        flatShader = ShaderProgram(Shaders.FLAT_VERTEX, Shaders.FLAT_FRAGMENT)

        sphereMesh = MeshFactory.sphere(1f, 24, 16)
        rocketMesh = MeshFactory.rocketBody(3f, 0.4f)
        sphereMesh!!.upload()
        rocketMesh!!.upload()

        // Allocate field buffer for max ~400 arrows × 6 verts × 3 floats
        fieldBuffer = ByteBuffer.allocateDirect(400 * 6 * 3 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        particleBuffer = ByteBuffer.allocateDirect(500 * 3 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
    }

    fun onSurfaceChanged(w: Int, h: Int) {
        width = w.toFloat(); height = h.toFloat()
        GLES20.glViewport(0, 0, w, h)
        val aspect = w.toFloat() / h.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 60f * Math.PI.toFloat() / 180f, aspect, 0.1f, 200f)
    }

    fun drawFrame(engine: GameEngine3D, dt: Float) {
        time += dt
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Build view matrix from camera
        Matrix.setLookAtM(viewMatrix, 0,
            engine.camPos.x, engine.camPos.y, engine.camPos.z,
            engine.camLook.x, engine.camLook.y, engine.camLook.z,
            0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // === Stars (flat shader, small points) ===
        drawStars(engine)

        // === Gravity vector field ===
        if (engine.state == GameEngine3D.GameState.PLAYING ||
            engine.state == GameEngine3D.GameState.MENU) {
            drawGravityField(engine)
        }

        // === Planets ===
        for (p in engine.planets) {
            drawPlanet(p)
        }

        // === Asteroids ===
        for (a in engine.asteroids) {
            drawAsteroid(a)
        }

        // === Fuel pods ===
        for (fp in engine.fuelPods) {
            drawFuelPod(fp)
        }

        // === Particles ===
        drawParticles(engine)

        // === Rocket ===
        if (engine.state == GameEngine3D.GameState.PLAYING ||
            engine.state == GameEngine3D.GameState.MENU) {
            drawRocket(engine)
        }
    }

    private fun drawStars(engine: GameEngine3D) {
        flatShader.use()
        val mvpLoc = flatShader.uniform("uMVPMatrix")
        val colorLoc = flatShader.uniform("uColor")

        for (s in engine.stars) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, s.pos.x, s.pos.y, s.pos.z)
            Matrix.scaleM(modelMatrix, 0, s.brightness * 0.15f, s.brightness * 0.15f, s.brightness * 0.15f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            val twinkle = 0.7f + 0.3f * sin(time * 2f + s.pos.x)
            GLES20.glUniform4f(colorLoc, twinkle, twinkle, twinkle, 1f)
            sphereMesh!!.draw()
        }
    }

    /**
     * Draws the gravity vector field as visible arrows on the XZ plane.
     * Arrow length and brightness encode field magnitude.
     */
    private fun drawGravityField(engine: GameEngine3D) {
        val fb = fieldBuffer ?: return
        fb.clear()
        var count = 0

        val arrowLen = 1.2f
        for (s in engine.fieldSamples) {
            val sx = s.pos.x; val sz = s.pos.z
            val dx = s.dir.x; val dz = s.dir.z
            val mag = s.magnitude
            val len = arrowLen * (0.3f + mag * 0.25f).coerceAtMost(1f)
            val brightness = (0.15f + mag * 0.12f).coerceAtMost(0.6f)

            // Arrow shaft: 2 vertices (line)
            fb.put(sx); fb.put(0.05f); fb.put(sz)
            fb.put(sx + dx * len); fb.put(0.05f); fb.put(sz + dz * len)
            count += 2

            // Arrow head: 4 vertices (triangle)
            val tipX = sx + dx * len
            val tipZ = sz + dz * len
            val headSize = len * 0.3f
            val perpX = -dz
            val perpZ = dx

            fb.put(tipX); fb.put(0.05f); fb.put(tipZ)
            fb.put(tipX - dx * headSize + perpX * headSize * 0.4f); fb.put(0.05f); fb.put(tipZ - dz * headSize + perpZ * headSize * 0.4f)
            fb.put(tipX - dx * headSize - perpX * headSize * 0.4f); fb.put(0.05f); fb.put(tipZ - dz * headSize - perpZ * headSize * 0.4f)
            count += 3
        }

        fb.position(0)
        fieldVertexCount = count

        // Draw as lines + triangles using vertex array
        flatShader.use()
        val mvpLoc = flatShader.uniform("uMVPMatrix")
        GLES20.glUniformMatrix4fv(mvpLoc, 1, false, vpMatrix, 0)

        // Create a temp vertex buffer handle
        val bufIds = IntArray(1)
        GLES20.glGenBuffers(1, bufIds, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, bufIds[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, count * 3 * 4, fb, GLES20.GL_DYNAMIC_DRAW)
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 0, 0)
        GLES20.glEnableVertexAttribArray(0)

        // Draw lines (arrows shafts) — each pair is a line
        // Draw all as GL_LINES for simplicity
        GLES20.glUniform4f(flatShader.uniform("uColor"), 0.15f, 0.4f, 0.8f, 0.4f)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, count)

        GLES20.glDisableVertexAttribArray(0)
        GLES20.glDeleteBuffers(1, bufIds, 0)
    }

    private fun drawPlanet(p: GameEngine3D.Planet) {
        litShader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
        Matrix.rotateM(modelMatrix, 0, p.rotation * 180f / Math.PI.toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, p.radius, p.radius, p.radius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform3f(litShader.uniform("uColor"), p.color.x, p.color.y, p.color.z)
        GLES20.glUniform3f(litShader.uniform("uLightDir"), 0.5f, 0.8f, 0.3f)
        GLES20.glUniform3f(litShader.uniform("uViewPos"), 0f, 10f, 6f)
        GLES20.glUniform1f(litShader.uniform("uEmissive"), if (p.isGoal) 0.15f else 0.05f)
        sphereMesh!!.draw()
    }

    private fun drawAsteroid(a: GameEngine3D.Asteroid) {
        litShader.use()
        // Get or cache the mesh for this seed
        val mesh = asteroidMeshes.getOrPut(a.seed) {
            MeshFactory.asteroid(1f, 0.35f, a.seed).also { it.upload() }
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.pos.x, a.pos.y, a.pos.z)
        Matrix.rotateM(modelMatrix, 0, a.rotation.x * 180f / Math.PI.toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, a.rotation.y * 180f / Math.PI.toFloat(), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, a.radius, a.radius, a.radius)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform3f(litShader.uniform("uColor"), 0.55f, 0.45f, 0.35f)
        GLES20.glUniform3f(litShader.uniform("uLightDir"), 0.5f, 0.8f, 0.3f)
        GLES20.glUniform3f(litShader.uniform("uViewPos"), 0f, 10f, 6f)
        GLES20.glUniform1f(litShader.uniform("uEmissive"), 0f)
        mesh.draw()
    }

    private fun drawFuelPod(fp: GameEngine3D.FuelPod) {
        litShader.use()
        val bob = sin(fp.bobPhase) * 0.2f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, fp.pos.x, bob, fp.pos.z)
        val pulse = 1f + sin(time * 4f + fp.bobPhase) * 0.08f
        Matrix.scaleM(modelMatrix, 0, 0.35f * pulse, 0.35f * pulse, 0.35f * pulse)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform3f(litShader.uniform("uColor"), 0.2f, 0.8f, 0.2f)
        GLES20.glUniform3f(litShader.uniform("uLightDir"), 0.5f, 0.8f, 0.3f)
        GLES20.glUniform3f(litShader.uniform("uViewPos"), 0f, 10f, 6f)
        GLES20.glUniform1f(litShader.uniform("uEmissive"), 0.4f)
        sphereMesh!!.draw()
    }

    private fun drawParticles(engine: GameEngine3D) {
        if (engine.particles.isEmpty()) return
        flatShader.use()
        val mvpLoc = flatShader.uniform("uMVPMatrix")
        val colorLoc = flatShader.uniform("uColor")

        for (p in engine.particles) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val sz = 0.15f * alpha + 0.03f
            Matrix.scaleM(modelMatrix, 0, sz, sz, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(colorLoc, p.r, p.g, p.b, alpha)
            sphereMesh!!.draw()
        }
    }

    private fun drawRocket(engine: GameEngine3D) {
        litShader.use()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, engine.shipPos.x, engine.shipPos.y, engine.shipPos.z)
        // Rotate to face velocity direction (yaw)
        Matrix.rotateM(modelMatrix, 0, engine.shipRot * 180f / Math.PI.toFloat(), 0f, 1f, 0f)
        // Scale up for visibility
        Matrix.scaleM(modelMatrix, 0, 1.5f, 1.5f, 1.5f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uniform("uMVPMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uniform("uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniform3f(litShader.uniform("uColor"), 0.9f, 0.9f, 0.95f)
        GLES20.glUniform3f(litShader.uniform("uLightDir"), 0.5f, 0f, 0.3f)
        GLES20.glUniform3f(litShader.uniform("uViewPos"), engine.camPos.x, engine.camPos.y, engine.camPos.z)
        GLES20.glUniform1f(litShader.uniform("uEmissive"), 0.1f)
        rocketMesh!!.draw()
    }
}
