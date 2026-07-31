package com.barcz.spacexsimulator.engine3d

import android.opengl.GLES20
import android.util.Log

/**
 * Compiles and links GLSL shader programs.
 */
class ShaderProgram(vertexSrc: String, fragmentSrc: String) {

    val program: Int
    private val uniforms = HashMap<String, Int>()
    private val attribs = HashMap<String, Int>()

    init {
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        // Bind attribute locations explicitly
        GLES20.glBindAttribLocation(program, 0, "aPosition")
        GLES20.glBindAttribLocation(program, 1, "aNormal")
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] != GLES20.GL_TRUE) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            Log.e("ShaderProgram", "Link failed: $log")
            throw RuntimeException("Shader link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
    }

    fun uniform(name: String): Int {
        if (!uniforms.containsKey(name)) {
            val loc = GLES20.glGetUniformLocation(program, name)
            uniforms[name] = loc
        }
        return uniforms[name]!!
    }

    fun use() {
        GLES20.glUseProgram(program)
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] != GLES20.GL_TRUE) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            Log.e("ShaderProgram", "Compile failed: $log")
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }
}
