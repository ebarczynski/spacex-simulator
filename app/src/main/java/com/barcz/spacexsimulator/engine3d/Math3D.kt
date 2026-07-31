package com.barcz.spacexsimulator.engine3d

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3D Vector with standard operations.
 * Column-vector convention for matrix math.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun div(s: Float) = Vec3(x / s, y / s, z / s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun length() = sqrt(x * x + y * y + z * z)
    fun lengthSq() = x * x + y * y + z * z
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else this
    }
    fun lerp(o: Vec3, t: Float) = Vec3(
        x + (o.x - x) * t,
        y + (o.y - y) * t,
        z + (o.z - z) * t
    )
    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)
        val FORWARD = Vec3(0f, 0f, -1f)
        val RIGHT = Vec3(1f, 0f, 0f)
    }
}

/**
 * 4x4 Matrix stored column-major for OpenGL ES.
 * m[col * 4 + row]
 */
class Mat4 {
    val m = FloatArray(16)

    init {
        setIdentity()
    }

    fun setIdentity(): Mat4 {
        java.util.Arrays.fill(m, 0f)
        m[0] = 1f; m[5] = 1f; m[10] = 1f; m[15] = 1f
        return this
    }

    /** Multiply this × other, return new Mat4 */
    fun multiply(other: Mat4): Mat4 {
        val result = Mat4()
        for (col in 0..3) {
            for (row in 0..3) {
                var sum = 0f
                for (i in 0..3) {
                    sum += m[i * 4 + row] * other.m[col * 4 + i]
                }
                result.m[col * 4 + row] = sum
            }
        }
        return result
    }

    fun translate(x: Float, y: Float, z: Float): Mat4 {
        m[12] += x
        m[13] += y
        m[14] += z
        return this
    }

    fun scale(s: Float): Mat4 {
        m[0] *= s; m[1] *= s; m[2] *= s; m[3] *= s
        m[4] *= s; m[5] *= s; m[6] *= s; m[7] *= s
        m[8] *= s; m[9] *= s; m[10] *= s; m[11] *= s
        return this
    }

    companion object {
        fun identity() = Mat4()

        fun translation(x: Float, y: Float, z: Float): Mat4 {
            val r = Mat4()
            r.m[12] = x; r.m[13] = y; r.m[14] = z
            return r
        }

        fun scaling(s: Float): Mat4 {
            val r = Mat4()
            r.m[0] = s; r.m[5] = s; r.m[10] = s
            return r
        }

        fun rotationX(angleRad: Float): Mat4 {
            val r = Mat4()
            val c = cos(angleRad); val s = sin(angleRad)
            r.m[5] = c; r.m[6] = s
            r.m[9] = -s; r.m[10] = c
            return r
        }

        fun rotationY(angleRad: Float): Mat4 {
            val r = Mat4()
            val c = cos(angleRad); val s = sin(angleRad)
            r.m[0] = c; r.m[2] = -s
            r.m[8] = s; r.m[10] = c
            return r
        }

        fun rotationZ(angleRad: Float): Mat4 {
            val r = Mat4()
            val c = cos(angleRad); val s = sin(angleRad)
            r.m[0] = c; r.m[1] = s
            r.m[4] = -s; r.m[5] = c
            return r
        }

        /**
         * Perspective projection matrix (column-major).
         * @param fovY field of view in radians
         * @param aspect width / height
         * @param near near clip plane
         * @param far far clip plane
         */
        fun perspective(fovY: Float, aspect: Float, near: Float, far: Float): Mat4 {
            val r = Mat4()
            val f = 1f / kotlin.math.tan(fovY / 2f)
            r.m[0] = f / aspect
            r.m[5] = f
            r.m[10] = (far + near) / (near - far)
            r.m[11] = -1f
            r.m[14] = (2f * far * near) / (near - far)
            r.m[15] = 0f
            return r
        }

        /**
         * Look-at camera matrix (like gluLookAt).
         */
        fun lookAt(eye: Vec3, center: Vec3, up: Vec3): Mat4 {
            val f = (center - eye).normalized()
            var s = f.cross(up).normalized()
            val u = s.cross(f)

            val r = Mat4()
            r.m[0] = s.x;  r.m[4] = s.y;  r.m[8] = s.z;   r.m[12] = -s.dot(eye)
            r.m[1] = u.x;  r.m[5] = u.y;  r.m[9] = u.z;   r.m[13] = -u.dot(eye)
            r.m[2] = -f.x; r.m[6] = -f.y; r.m[10] = -f.z; r.m[14] = f.dot(eye)
            r.m[15] = 1f
            return r
        }
    }
}
