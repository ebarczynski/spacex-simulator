package com.barcz.spacexsimulator.engine3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A 3D mesh: vertex positions + normals + indices.
 * Interleaved vertex format: [x, y, z, nx, ny, nz] = 6 floats per vertex.
 */
class Mesh(
    val vertices: FloatArray,  // interleaved: pos(3) + normal(3)
    val indices: ShortArray
) {
    private var vertexBuffer: FloatBuffer? = null
    private var indexBuffer: ShortBuffer? = null
    private var glVertexBuffer = 0
    private var glIndexBuffer = 0
    private var uploaded = false

    fun getVertexBuffer(): FloatBuffer {
        if (vertexBuffer == null) {
            vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer().put(vertices)
            vertexBuffer!!.position(0)
        }
        return vertexBuffer!!
    }

    fun getIndexBuffer(): ShortBuffer {
        if (indexBuffer == null) {
            indexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer().put(indices)
            indexBuffer!!.position(0)
        }
        return indexBuffer!!
    }

    fun upload() {
        if (uploaded) return
        val buffers = IntArray(2)
        GLES20.glGenBuffers(2, buffers, 0)
        glVertexBuffer = buffers[0]
        glIndexBuffer = buffers[1]

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, glVertexBuffer)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.size * 4, getVertexBuffer(), GLES20.GL_STATIC_DRAW)

        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, glIndexBuffer)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, getIndexBuffer(), GLES20.GL_STATIC_DRAW)

        uploaded = true
    }

    fun draw() {
        if (!uploaded) upload()

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, glVertexBuffer)
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, STRIDE, 0)
        GLES20.glEnableVertexAttribArray(0)

        GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, STRIDE, 12) // normals at offset 12
        GLES20.glEnableVertexAttribArray(1)

        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, glIndexBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.size, GLES20.GL_UNSIGNED_SHORT, 0)

        GLES20.glDisableVertexAttribArray(0)
        GLES20.glDisableVertexAttribArray(1)
    }

    companion object {
        const val STRIDE = 6 * 4 // 6 floats × 4 bytes
    }
}

/**
 * Generates 3D meshes procedurally.
 */
object MeshFactory {

    /**
     * UV Sphere with smooth normals.
     */
    fun sphere(radius: Float, segments: Int = 24, rings: Int = 16): Mesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Short>()

        for (ring in 0..rings) {
            val phi = Math.PI.toFloat() * ring / rings // 0 to PI
            for (seg in 0..segments) {
                val theta = 2f * Math.PI.toFloat() * seg / segments // 0 to 2PI
                val x = radius * sin(phi) * cos(theta)
                val y = radius * cos(phi)
                val z = radius * sin(phi) * sin(theta)
                verts.add(x); verts.add(y); verts.add(z)
                // Normal = normalized position
                val nx = x / radius; val ny = y / radius; val nz = z / radius
                verts.add(nx); verts.add(ny); verts.add(nz)
            }
        }

        for (ring in 0 until rings) {
            for (seg in 0 until segments) {
                val a = (ring * (segments + 1) + seg).toShort()
                val b = (ring * (segments + 1) + seg + 1).toShort()
                val c = ((ring + 1) * (segments + 1) + seg).toShort()
                val d = ((ring + 1) * (segments + 1) + seg + 1).toShort()
                indices.add(a); indices.add(c); indices.add(b)
                indices.add(b); indices.add(c); indices.add(d)
            }
        }

        return Mesh(verts.toFloatArray(), indices.toShortArray())
    }

    /**
     * Cone or cylinder rocket body — elongated cylinder with nose cone.
     */
    fun rocketBody(length: Float, bodyRadius: Float): Mesh {
        val verts = mutableListOf<Float>()
        val indices = mutableListOf<Short>()

        val segs = 16
        val bodyLen = length * 0.65f
        val coneLen = length * 0.35f

        // Body cylinder vertices
        for (i in 0..segs) {
            val angle = 2f * Math.PI.toFloat() * i / segs
            val x = bodyRadius * cos(angle)
            val z = bodyRadius * sin(angle)
            // Bottom ring (tail)
            verts.add(x); verts.add(-length / 2f); verts.add(z)
            verts.add(cos(angle)); verts.add(0f); verts.add(sin(angle))
            // Top ring (where cone starts)
            verts.add(x); verts.add(-length / 2f + bodyLen); verts.add(z)
            verts.add(cos(angle)); verts.add(0f); verts.add(sin(angle))
        }

        for (i in 0 until segs) {
            val base = (i * 2).toShort()
            val base2 = ((i + 1) * 2).toShort()
            // Two triangles per segment
            indices.add(base); indices.add((base + 1).toShort()); indices.add(base2)
            indices.add(base2); indices.add((base + 1).toShort()); indices.add((base2 + 1).toShort())
        }

        // Cone tip
        val coneTipIdx = (verts.size / 6).toShort()
        verts.add(0f); verts.add(-length / 2f + bodyLen + coneLen); verts.add(0f)
        verts.add(0f); verts.add(1f); verts.add(0f) // normal up

        val topRingStart = 1 // every other vertex from body
        for (i in 0 until segs) {
            val a = (topRingStart + i * 2).toShort()
            val b = (topRingStart + (i + 1) * 2).toShort()
            indices.add(a); indices.add(coneTipIdx); indices.add(b)
        }

        // Fins (3 small triangular fins at the tail)
        for (fin in 0..2) {
            val fAngle = 2f * Math.PI.toFloat() * fin / 3f
            val baseV = verts.size / 6
            val finW = bodyRadius * 1.6f
            val finH = length * 0.2f
            // Base attachment point
            val bx = bodyRadius * cos(fAngle)
            val bz = bodyRadius * sin(fAngle)
            // Tip point (outward)
            val tx = finW * cos(fAngle)
            val tz = finW * sin(fAngle)
            // Normal (radially outward)
            val nx = cos(fAngle); val nz = sin(fAngle)

            // Triangle 1: lower
            verts.add(bx); verts.add(-length / 2f); verts.add(bz)
            verts.add(nx); verts.add(0f); verts.add(nz)
            verts.add(tx); verts.add(-length / 2f); verts.add(tz)
            verts.add(nx); verts.add(0f); verts.add(nz)
            verts.add(bx); verts.add(-length / 2f + finH); verts.add(bz)
            verts.add(nx); verts.add(0f); verts.add(nz)
            // Triangle 2: upper
            verts.add(tx); verts.add(-length / 2f); verts.add(tz)
            verts.add(nx); verts.add(0f); verts.add(nz)
            verts.add(finW * cos(fAngle)); verts.add(-length / 2f + finH); verts.add(finW * sin(fAngle))
            verts.add(nx); verts.add(0f); verts.add(nz)
            verts.add(bx); verts.add(-length / 2f + finH); verts.add(bz)
            verts.add(nx); verts.add(0f); verts.add(nz)

            val b0 = (baseV).toShort()
            val b1 = (baseV + 1).toShort()
            val b2 = (baseV + 2).toShort()
            val b3 = (baseV + 3).toShort()
            val b4 = (baseV + 4).toShort()
            val b5 = (baseV + 5).toShort()
            indices.add(b0); indices.add(b1); indices.add(b2)
            indices.add(b3); indices.add(b4); indices.add(b5)
        }

        return Mesh(verts.toFloatArray(), indices.toShortArray())
    }

    /**
     * Irregular asteroid — sphere with random vertex displacement.
     */
    fun asteroid(baseRadius: Float, irregularity: Float = 0.3f, seed: Long): Mesh {
        val rng = java.util.Random(seed)
        val temp = sphere(baseRadius, segments = 8, rings = 6)
        val v = temp.vertices

        // Displace each vertex position along its normal
        var i = 0
        while (i < v.size) {
            val disp = 1f + (rng.nextFloat() - 0.5f) * 2f * irregularity
            v[i] *= disp
            v[i + 1] *= disp
            v[i + 2] *= disp
            // Recompute normal = new position normalized
            val len = sqrt(v[i] * v[i] + v[i + 1] * v[i + 1] + v[i + 2] * v[i + 2])
            if (len > 1e-6f) {
                v[i + 3] = v[i] / len
                v[i + 4] = v[i + 1] / len
                v[i + 5] = v[i + 2] / len
            }
            i += 6
        }

        return Mesh(v, temp.indices)
    }
}
