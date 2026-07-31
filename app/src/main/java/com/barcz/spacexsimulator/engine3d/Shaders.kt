package com.barcz.spacexsimulator.engine3d

/**
 * GLSL shader source code for the 3D engine.
 * Uses layout qualifiers for attribute locations (GLES 2.0 compatible via glBindAttribLocation).
 */
object Shaders {

    /** Phong-lit mesh shader: position + normal + model/view/projection + color */
    const val LIT_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        void main() {
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LIT_FRAGMENT = """
        precision mediump float;
        uniform vec3 uColor;
        uniform vec3 uLightDir;
        uniform vec3 uViewPos;
        uniform float uEmissive;
        varying vec3 vNormal;
        varying vec3 vWorldPos;
        void main() {
            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightDir);
            float diff = max(dot(N, L), 0.0);
            // Ambient + diffuse
            vec3 ambient = uColor * 0.25;
            vec3 diffuse = uColor * diff * 0.8;
            // Specular
            vec3 V = normalize(uViewPos - vWorldPos);
            vec3 H = normalize(L + V);
            float spec = pow(max(dot(N, H), 0.0), 32.0) * 0.5;
            vec3 color = ambient + diffuse + vec3(spec) + uColor * uEmissive;
            gl_FragColor = vec4(color, 1.0);
        }
    """

    /** Flat color shader for vector field arrows and HUD overlays */
    const val FLAT_VERTEX = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        void main() {
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val FLAT_FRAGMENT = """
        precision mediump float;
        uniform vec4 uColor;
        void main() {
            gl_FragColor = uColor;
        }
    """
}
