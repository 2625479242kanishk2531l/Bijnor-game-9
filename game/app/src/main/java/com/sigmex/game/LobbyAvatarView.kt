package com.sigmex.game

import android.content.Context
import android.opengl.GLES30 as GL
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Full 3D tactical lobby view:
 * - Renders a complete 3D environment behind the character (3D sky dome, terrain/courtyard, pedestal, crates, drums, trees, embers)
 * - Touch & drag on the character actor rotates ONLY the character
 * - Touch & drag on the 3D background orbits/slides the 3D lobby camera view around the scene
 */
class LobbyAvatarView(ctx: Context) : GLSurfaceView(ctx) {
    private companion object {
        const val FOV_Y = 28f        // vertical field of view
        const val CAM_Y = 1.0f       // camera look-at height
        const val CAM_Z = 6.6f       // camera orbit distance
        const val CHAR_SCALE = 1.18f // character mesh height ~2.54 world units
        const val FEET_GAP = 0.105f  // free space under the boots
        const val DRAG_NONE = 0
        const val DRAG_ACTOR = 1
        const val DRAG_BG = 2
    }

    @Volatile var charId = "survivor"
    @Volatile var firstFrame = false
    @Volatile var panel = false
    @Volatile var panelFrac = 0.30f
    @Volatile var panelLeft = false
    @Volatile var usePreview = false
    @Volatile var previewChar: String? = null
    @Volatile var previewWear: String? = null
    @Volatile var previewPants: String? = null
    @Volatile var previewShoes: String? = null
    @Volatile var previewGlasses: String? = null
    @Volatile var previewCap: String? = null
    @Volatile var previewHair: String? = null
    @Volatile var fixedSpin: Float? = null

    @Volatile private var surfW = 1
    @Volatile private var surfH = 1
    fun rotateBy(dx: Float) { spin += dx * 0.012f; idleFrom = System.nanoTime() }

    @Volatile private var spin = 0.35f
    @Volatile private var spinVel = 0f
    @Volatile private var camYaw = 0.08f
    @Volatile private var camPitch = 0.04f
    @Volatile private var camYawVel = 0f
    @Volatile private var camPitchVel = 0f

    private var dragMode = DRAG_NONE
    private var lastX = 0f
    private var lastY = 0f
    @Volatile private var idleFrom = 0L
    @Volatile private var bgIdleFrom = 0L
    @Volatile private var actorBox = floatArrayOf(-1f, -1f, -1f, -1f)

    private val r = object : Renderer {
        private val chars = CharRenderer(ctx)
        private val kn = KnShowcase(ctx, chars)
        private val scene3d = LobbyScene3D()
        private val pose = CharPose()
        private val proj = FloatArray(16)
        private val view = FloatArray(16)
        private val vp = FloatArray(16)
        private val model = FloatArray(16)
        private val ptIn = FloatArray(4)
        private val ptOut = FloatArray(4)
        private val t0 = System.nanoTime()
        private var framePrev = 0L

        private var knLast = 0L; private var knPlaying = false
        private fun knRifle(): Boolean { knPlaying = true; return true }

        private var svLast = 0L; private var svPlaying = false; private var svWait = 0.0; private var svClock = 0.0; private var svIdx = 0; private var svWasLoop = false
        private fun svAction(dt: Double, loop: Boolean): Boolean {
            if (loop) {
                if (!svWasLoop) { svWasLoop = true; svPlaying = true; svClock = 0.0 }
                svWait = 0.0; svClock += dt
                if (svClock >= SurvivorIdle.DUR[svIdx]) { svClock = 0.0; svIdx = (svIdx + 1) % SurvivorIdle.COUNT }
                return true
            }
            if (svWasLoop) { svWasLoop = false; svPlaying = false; svWait = 0.0 }
            if (svPlaying) {
                svClock += dt
                if (svClock >= SurvivorIdle.DUR[svIdx]) { svPlaying = false; svWait = 0.0; svIdx = (svIdx + 1) % SurvivorIdle.COUNT }
                return svPlaying
            }
            svWait += dt
            if (svWait >= 10.0) { svPlaying = true; svClock = 0.0 }
            return svPlaying
        }

        private fun updateActorScreenBox(feetY: Float, vx: Int, vy: Int, vw: Int, vh: Int, sh: Int) {
            var minX = 1e9f; var minY = 1e9f; var maxX = -1e9f; var maxY = -1e9f
            var any = false
            val xs = floatArrayOf(-0.46f, 0.46f)
            val ys = floatArrayOf(feetY - 0.04f, feetY + 2.58f)
            val zs = floatArrayOf(-0.42f, 0.42f)
            for (x in xs) for (y in ys) for (z in zs) {
                ptIn[0] = x; ptIn[1] = y; ptIn[2] = z; ptIn[3] = 1f
                Matrix.multiplyMV(ptOut, 0, vp, 0, ptIn, 0)
                if (ptOut[3] > 0.05f) {
                    val nx = ptOut[0] / ptOut[3]
                    val ny = ptOut[1] / ptOut[3]
                    val sx = vx + (nx * 0.5f + 0.5f) * vw
                    val sy = sh - (vy + (ny * 0.5f + 0.5f) * vh)
                    minX = min(minX, sx); maxX = max(maxX, sx)
                    minY = min(minY, sy); maxY = max(maxY, sy)
                    any = true
                }
            }
            if (any) actorBox = floatArrayOf(minX, minY, maxX, maxY)
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            chars.init(); kn.init(); scene3d.init()
            GL.glClearColor(0.08f, 0.09f, 0.14f, 1f)
            GL.glEnable(GL.GL_DEPTH_TEST)
        }

        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
            surfW = w; surfH = h
            GL.glViewport(0, 0, w, h)
            Matrix.perspectiveM(proj, 0, FOV_Y, w.toFloat() / maxOf(h, 1), 0.1f, 160f)
        }

        override fun onDrawFrame(gl: GL10?) {
            val nowNs = System.nanoTime()
            val dtFrame = if (framePrev == 0L) 0.016f else ((nowNs - framePrev) / 1e9f).coerceIn(0.001f, 0.05f)
            framePrev = nowNs
            val t = (nowNs - t0) / 1e9f

            GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)
            val sw = surfW; val sh = surfH
            val vx: Int; val vw: Int
            if (panel) {
                vw = (sw * panelFrac).toInt().coerceAtLeast(1)
                vx = if (panelLeft) 0 else sw - vw
            } else {
                vx = 0; vw = sw
            }
            GL.glViewport(vx, 0, vw, sh)
            Matrix.perspectiveM(proj, 0, FOV_Y, vw.toFloat() / maxOf(sh, 1), 0.1f, 160f)

            // Smooth touch inertia damping
            if (dragMode != DRAG_ACTOR && abs(spinVel) > 1e-4f) {
                spin += spinVel * (dtFrame * 60f)
                spinVel *= exp(-dtFrame * 7.5f)
            }
            if (dragMode != DRAG_BG) {
                if (abs(camYawVel) > 1e-4f) {
                    camYaw += camYawVel * (dtFrame * 60f)
                    camYawVel *= exp(-dtFrame * 6.5f)
                }
                if (abs(camPitchVel) > 1e-4f) {
                    camPitch = (camPitch + camPitchVel * (dtFrame * 60f)).coerceIn(-0.12f, 0.36f)
                    camPitchVel *= exp(-dtFrame * 6.5f)
                }
            }

            val effYaw = if (panel || fixedSpin != null) 0f else camYaw
            val effPitch = if (panel || fixedSpin != null) 0.02f else camPitch
            val cp = cos(effPitch.toDouble()).toFloat()
            val ex = sin(effYaw.toDouble()).toFloat() * cp * CAM_Z
            val ey = CAM_Y + sin(effPitch.toDouble()).toFloat() * CAM_Z
            val ez = cos(effYaw.toDouble()).toFloat() * cp * CAM_Z

            val halfH = Math.tan(Math.toRadians(FOV_Y / 2.0)).toFloat() * CAM_Z
            val feetY = CAM_Y - halfH + FEET_GAP * 2f * halfH
            Matrix.setLookAtM(view, 0, ex, ey, ez, 0f, CAM_Y, 0f, 0f, 1f, 0f)
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
            updateActorScreenBox(feetY, vx, 0, vw, sh, sh)

            // Draw full 3D lobby scene behind the character
            scene3d.draw(vp, ex, ey, ez, feetY, t)

            val showId = if (usePreview) (previewChar ?: charId) else charId
            if (!chars.ready || !chars.has(showId)) return

            if (dragMode != DRAG_ACTOR && nowNs - idleFrom > 4_000_000_000L && !(showId == "kanishk" && kn.ready && (usePreview || knPlaying)) && !(showId != "kanishk" && svPlaying)) {
                spin += 0.004f
            }
            fixedSpin?.let { spin = it }

            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, 0f, 0.015f * sin(t * 1.6f), 0f)
            Matrix.rotateM(model, 0, Math.toDegrees(spin.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.translateM(model, 0, 0f, feetY, 0f)
            Matrix.scaleM(model, 0, CHAR_SCALE, CHAR_SCALE, CHAR_SCALE)

            pose.mode = CharPose.RELAXED; pose.speed = 0f; pose.walk = 0f; pose.sprint = false; pose.crouch = 0f
            val wearId = if (usePreview) previewWear else Wear.id
            val pantsId = if (usePreview) previewPants else Wear.pants
            val shoesId = if (usePreview) previewShoes else Wear.shoes
            val glassesId = if (usePreview) previewGlasses else Wear.glasses
            val capId = if (usePreview) previewCap else Wear.cap
            val hairId = if (usePreview) previewHair else Wear.hair

            if (showId == "kanishk" && kn.ready) {
                val dt = if (knLast == 0L) 0.016 else ((nowNs - knLast) / 1e9).coerceIn(0.0, 0.05); knLast = nowNs
                val rifle = knRifle()
                kn.step(dt.toFloat(), rifle)
                if (rifle && fixedSpin == null && dragMode != DRAG_ACTOR && nowNs - idleFrom > 4_000_000_000L) {
                    val baseAim = effYaw + PI.toFloat()
                    val tgt = (floor((spin - baseAim) / (2 * PI) + 0.5) * 2 * PI + baseAim).toFloat()
                    spin += ((tgt - spin) * (1.0 - exp(-dt * 2.5))).toFloat()
                }
                kn.draw(vp, model, ex, ey, ez, 8f, wearId, pantsId, shoesId, glassesId, capId, hairId)
            } else {
                val dt = if (svLast == 0L) 0.016 else ((nowNs - svLast) / 1e9).coerceIn(0.0, 0.05); svLast = nowNs
                val act = svAction(dt, false)
                if (act) SurvivorIdle.apply(pose, svIdx, svClock.toFloat()) else SurvivorIdle.clear(pose)
                if (act && fixedSpin == null && dragMode != DRAG_ACTOR && nowNs - idleFrom > 4_000_000_000L) {
                    val baseAim = effYaw + PI.toFloat()
                    val tgt = (floor((spin - baseAim) / (2 * PI) + 0.5) * 2 * PI + baseAim).toFloat()
                    spin += ((tgt - spin) * (1.0 - exp(-dt * 2.5))).toFloat()
                }
                chars.draw(showId, vp, model, ex, ey, ez, 8f, pose, wear = wearId, pants = pantsId, shoes = shoesId, glasses = glassesId, cap = capId, hair = hairId)
            }
            firstFrame = true
        }
    }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        setRenderer(r)
        setPreserveEGLContextOnPause(true)
        renderMode = RENDERMODE_CONTINUOUSLY
        holder.addCallback(Refresh.surfaceCallback)
    }

    private fun hitActor(x: Float, y: Float): Boolean {
        val box = actorBox
        if (box[2] <= box[0] || box[3] <= box[1]) return false
        val pad = 16f * resources.displayMetrics.density
        return x >= box[0] - pad && x <= box[2] + pad && y >= box[1] - pad && y <= box[3] + pad
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = e.x; lastY = e.y
                dragMode = if (panel || fixedSpin != null || hitActor(e.x, e.y)) DRAG_ACTOR else DRAG_BG
                if (dragMode == DRAG_ACTOR) spinVel = 0f else { camYawVel = 0f; camPitchVel = 0f }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - lastX; val dy = e.y - lastY
                lastX = e.x; lastY = e.y
                if (dragMode == DRAG_ACTOR) {
                    spin += dx * 0.012f
                    spinVel = dx * 0.008f
                    idleFrom = System.nanoTime()
                } else if (dragMode == DRAG_BG) {
                    camYaw -= dx * 0.0068f
                    camPitch = (camPitch + dy * 0.0045f).coerceIn(-0.12f, 0.36f)
                    camYawVel = -dx * 0.0048f
                    camPitchVel = dy * 0.0030f
                    bgIdleFrom = System.nanoTime()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragMode == DRAG_ACTOR) idleFrom = System.nanoTime()
                else if (dragMode == DRAG_BG) bgIdleFrom = System.nanoTime()
                dragMode = DRAG_NONE
            }
        }
        return true
    }
}

