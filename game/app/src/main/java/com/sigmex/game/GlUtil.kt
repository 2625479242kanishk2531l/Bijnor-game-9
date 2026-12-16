package com.sigmex.game

import android.opengl.GLES30 as GL
import kotlin.math.min

/** Shared OpenGL ES 3.0 helpers (anisotropic filtering detection & application). */
object GlUtil {
    private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
    private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

    @Volatile private var checked = false
    @Volatile private var anisoSupported = false
    @Volatile private var maxAniso = 1f

    /** Enables anisotropic filtering on the currently bound 2D texture when supported by the GPU. */
    fun enableAniso(target: Int = GL.GL_TEXTURE_2D, preferred: Float = 16f) {
        if (!checked) {
            val ext = GL.glGetString(GL.GL_EXTENSIONS) ?: ""
            anisoSupported = ext.contains("GL_EXT_texture_filter_anisotropic")
            if (anisoSupported) {
                val out = FloatArray(1)
                GL.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, out, 0)
                maxAniso = if (out[0] > 1f) out[0] else 8f
            }
            checked = true
        }
        if (anisoSupported) {
            val level = when (Prefs.gfx) {
                "ultra" -> min(preferred, maxAniso)
                "high" -> min(8f, maxAniso)
                "mid" -> min(4f, maxAniso)
                else -> 1f
            }
            if (level > 1f) GL.glTexParameterf(target, GL_TEXTURE_MAX_ANISOTROPY_EXT, level)
        }
    }
}
