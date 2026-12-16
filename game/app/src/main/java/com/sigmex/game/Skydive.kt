package com.sigmex.game

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v121 SKYDIVE - the whole drop (plane exit -> free fall -> parachute -> touch-down) rebuilt frame by frame from the reference video.
 * The old skate-stance / skateboard / HTML descend() system is gone. No GL in here, plain math only; GameRenderer reads the numbers and draws.
 *
 * What the video shows, in order (and what this file does):
 *  1. EXIT      the soldier stands at the plane, drops FEET FIRST with both arms up and bent (0 - 0.2 s) ...
 *  2. TIP OVER  ... then tips forward in ~0.55 s into the belly-down spread-eagle: arms out and a little up, elbows bent, knees bent, feet up.
 *  3. CLOUD     about half a second later he falls through one big white cloud for ~2.5 s (the screen goes white around him).
 *  4. FLY       belly-down glide. Stick forward = head-first DIVE (arms swept back, legs together, much faster), stick back = slower. The
 *               body follows its travel direction and banks into turns. The camera sits ~5 m behind and ~4 m above, the body in the middle.
 *  5. OPEN      the CHUTE button shows from 300 m. The pack bursts open, the camera swings level (sky + horizon), the canopy inflates in ~0.6 s,
 *               the body is thrown BACK behind the canopy (60 deg) and swings under it in ~1.5 s, the arms go up on the risers.
 *  6. GLIDE     hanging under the canopy, drifting forward, steerable. Camera ~7 m behind, canopy big at the top of the screen.
 *  7. LAND      legs swing forward in the flare, feet touch down, the player STANDS and keeps control at once. There is NO hands-on-the-ground /
 *               get-up animation any more. The empty canopy collapses behind him and shrinks away by itself (gameplay is not blocked).
 */
object Sky {
    const val PIVOT_FALL = 1.0f     // the body turns round its waist in free fall
    const val PIVOT_HANG = 2.1f     // ... and round the riser point (hands up on the lines) under the canopy

    /** seconds the canopy needs to go from the flat "pancake" above the head to its full size (video 28.73 s -> 28.90 s) */
    const val OPEN_T = 0.22f

    fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    fun mix(a: Float, b: Float, k: Float): Float = a + (b - a) * k

    /**
     * How far (rad) the body trails behind the canopy [tc] seconds after the chute opened, read from the video:
     *  - the first 0.08 s the body is still UPRIGHT with both arms up (the frame right after the camera cut),
     *  - then the snatch whips it back to ~70 deg in 0.16 s and it STAYS there for about 2 s while the dive speed is still being bled off,
     *  - afterwards it trails by an angle that follows the horizontal speed [hs] (fast = flat, slow = hanging nearly straight),
     *  - [fl] = landing flare 0..1: the body swings upright under the canopy so the player touches down on his feet.
     */
    fun swing(tc: Float, hs: Float, fl: Float = 0f): Float {
        val tgt = (hs * 0.04f).coerceIn(0.08f, 1.15f)
        val u = tc - 0.08f
        if (u <= 0f) return 0f
        val ramp = smooth(u / 0.16f)
        val d = max(0f, u - 0.16f)
        val peak = max(tgt, 1.22f)
        val a = tgt + (peak - tgt) * exp(-0.55f * d) + 0.09f * sin(5f * d) * exp(-1.3f * d)
        return a * ramp * (1f - 0.88f * fl.coerceIn(0f, 1f))
    }
}

/**
 * The look of ONE fighter in the air (player and bots share it): body angles + every limb angle, smoothed so the poses blend into each other.
 * Draw matrix = T(pos) * T(0, pivotY, 0) * Ry(rotY) * Rx(rotX) * Rz(rotZ) * Ry(rotL) * T(0, -pivotY, 0) * Scale.
 * rotX < 0 tips the face down (-90 deg = flat belly-down, beyond that = head-first dive); under the canopy rotX = -swing (feet trail behind).
 * rotL = roll round the body's long axis (banking in free fall).
 */
class SkyPose {
    /** the pose the character renderer draws (mode AIR, every angle explicit) */
    val cp = CharPose()
    private val sv = FloatArray(24)
    private val has = BooleanArray(24)
    private var hdInit = false
    private var turn = 0f
    private var bank = 0f
    private var cw = 0f            // 0 = free fall .. 1 = under the canopy (blends pivot, pitch and limbs)

    var hd = 0f                    // heading = travel direction (atan2(-vx, -vz))
    var rotX = 0f; var rotY = 0f; var rotZ = 0f; var rotL = 0f
    var pivotY = Sky.PIVOT_FALL

    fun reset() {
        java.util.Arrays.fill(has, false)
        hdInit = false; turn = 0f; bank = 0f; cw = 0f
        hd = 0f; rotX = 0f; rotY = 0f; rotZ = 0f; rotL = 0f; pivotY = Sky.PIVOT_FALL
    }

    private fun kk(d: Float, r: Float): Float = 1f - exp(-d * r)

    /** The pack opens: the video CUTS to the level view and the body is upright under the canopy with both arms up (28.73 - 28.9 s), then the snatch whips it back. */
    fun snapToChute() { cw = 1f; rotX = 0f; rotZ = 0f; rotL = 0f; bank = 0f; pivotY = Sky.PIVOT_HANG }

    private fun sm(d: Float, i: Int, tg: Float, r: Float): Float {
        if (!has[i]) { has[i] = true; sv[i] = tg }
        sv[i] += (tg - sv[i]) * (1f - exp(-d * r))
        return sv[i]
    }

    /**
     * chute = under the canopy. tip 0..1 = upright (just left the plane) -> belly-down flight. dive 0..1 = head-first dive. fl = landing flare 0..1.
     * v* = velocity (m/s), t = clock (s, only for the little wobble), swing = see Sky.swing().
     */
    fun step(dt: Float, chute: Boolean, tip: Float, dive: Float, fl: Float, vx: Float, vy: Float, vz: Float, t: Float, swing: Float) {
        val d = if (dt < 0.0005f) 0.0005f else dt
        val hs = sqrt(vx * vx + vz * vz)
        // heading follows the travel direction; turn = how fast it changes (the body banks into the turn)
        if (!hdInit || hs > 0.25f) {
            val tt = atan2(-vx, -vz)
            if (!hdInit) { hd = tt; hdInit = true; turn = 0f }
            val s = atan2(sin(tt - hd), cos(tt - hd)) * kk(d, 7f)
            hd += s
            turn += (s / d - turn) * kk(d, 6f)
        }
        cw += ((if (chute) 1f else 0f) - cw) * kk(d, 7f)
        val te = Sky.smooth(tip)

        // body angles
        val pFall = -(1.48f + 0.9f * dive) * te
        val pT = pFall * (1f - cw) + (-swing) * cw
        rotX += (pT - rotX) * kk(d, if (chute) 14f else 9f)
        val bT = (-turn * 0.3f).coerceIn(-0.55f, 0.55f)
        bank += (bT - bank) * kk(d, 5f)
        rotL = bank * (1f - cw) * te
        rotZ = (0.06f * sin(t * 1.4f + hd * 2f) + bank * 0.35f) * cw
        rotY = hd
        pivotY = Sky.mix(Sky.PIVOT_FALL, Sky.PIVOT_HANG, cw)

        // ---- limbs. Free fall: upright exit pose -> belly spread-eagle -> dive; canopy: hands up on the risers, legs hang, swing forward in the flare
        cp.mode = CharPose.AIR
        cp.speed = 0f; cp.crouch = 0f; cp.sprint = false; cp.aimPitch = 0f
        cp.exTw = 0f; cp.headYaw = 0f
        val flap = sin(t * 3.1f) * 0.05f * (1f - dive) * te
        val aRz = Sky.mix(2.3f, Sky.mix(1.9f, 0.18f, dive), te) + flap
        val fRx = Sky.mix(-0.6f, Sky.mix(-0.35f, 0f, dive), te)
        val fRz = Sky.mix(0.3f, Sky.mix(0.25f, 0f, dive), te)
        val lLx = Sky.mix(0.05f, Sky.mix(0.1f, 0.03f, dive), te)
        val lLz = Sky.mix(0.12f, Sky.mix(0.3f, 0.04f, dive), te)
        val lKn = Sky.mix(-0.15f, Sky.mix(-0.55f, -0.05f, dive), te)
        val kick = sin(t * 1.9f) * 0.05f
        val cArm = 2.8f - 0.25f * fl
        val cLxL = 0.22f + 0.5f * fl + kick
        val cLxR = 0.12f + 0.45f * fl - kick
        val cKnL = -0.25f - 0.5f * fl
        val cKnR = -0.2f - 0.45f * fl
        val r = 10f
        cp.exArmRz = sm(d, 2, Sky.mix(aRz, cArm, cw), r); cp.exArmLz = sm(d, 3, -Sky.mix(aRz, cArm, cw), r)
        cp.exArmRx = sm(d, 4, 0f, r); cp.exArmLx = sm(d, 5, 0f, r)
        cp.exForeRx = sm(d, 6, Sky.mix(fRx, -0.2f, cw), r); cp.exForeLx = sm(d, 7, Sky.mix(fRx, -0.2f, cw), r)
        cp.exForeRz = sm(d, 8, Sky.mix(fRz, 0.35f, cw), r); cp.exForeLz = sm(d, 9, -Sky.mix(fRz, 0.35f, cw), r)
        cp.exLegLx = sm(d, 10, Sky.mix(lLx, cLxL, cw), r); cp.exLegLz = sm(d, 11, -Sky.mix(lLz, 0.04f, cw), r); cp.exKneeL = sm(d, 12, Sky.mix(lKn, cKnL, cw), r)
        cp.exLegRx = sm(d, 13, Sky.mix(lLx, cLxR, cw), r); cp.exLegRz = sm(d, 14, Sky.mix(lLz, 0.04f, cw), r); cp.exKneeR = sm(d, 15, Sky.mix(lKn, cKnR, cw), r)
        // the head looks forward (up along the body) while lying belly-down
        cp.headPitch = sm(d, 16, 0.9f * te * (1f - cw), 8f)
    }
}

/**
 * The player's own drop. Owns the velocity, the stage clocks, the camera boom, the cloud bank and the canopy that collapses after the landing.
 * GameRenderer integrates the position (collision with roofs / walls / ground) and tells this class when the feet touched down.
 */
class Skydive {
    val pose = SkyPose()

    /** 0 = not used, 1 = free fall, 2 = under the canopy, 3 = on the ground (only the collapsing canopy is still running) */
    var phase = 0
    var t = 0f            // seconds since the exit
    var tc = 0f           // seconds since the canopy opened
    var vx = 0f; var vy = 0f; var vz = 0f
    var tip = 0f          // 0 upright .. 1 belly-down
    var dive = 0f         // 0 spread-eagle .. 1 head-first dive
    var chuteK = 0f       // canopy inflation 0..1
    var swing = 0f        // rad the body trails behind the canopy
    var flare = 0f        // 0..1 landing flare (legs swing forward)

    // camera (smoothed): boom length behind the body, height of the look-at point above the feet
    var camBoom = 6.5f
    var camUp = 1.0f

    // canopy that collapses behind the player after touch-down (colT < 0 = nothing to draw)
    var colT = -1f
    var colX = 0f; var colY = 0f; var colZ = 0f; var colHead = 0f
    var colVx = 0f; var colVz = 0f

    // the one big cloud the body falls through right after the jump: PUFFS soft white discs (x, y, z, radius)
    val puffs = FloatArray(PUFFS * 4)
    var cloudOn = false

    companion object { const val PUFFS = 28 }

    private fun kk(d: Float, r: Float): Float = 1f - exp(-d * r)

    fun reset() {
        phase = 0; t = 0f; tc = 0f; vx = 0f; vy = 0f; vz = 0f; tip = 0f; dive = 0f; chuteK = 0f; swing = 0f; flare = 0f
        camBoom = 6.5f; camUp = 1.0f; colT = -1f; cloudOn = false
        pose.reset()
    }

    /** The jump: the body leaves the plane with the plane's speed, upright, falling feet first. (x, y, z) = feet. */
    fun begin(x: Float, y: Float, z: Float, planeVx: Float, planeVz: Float, yaw: Float, rnd: java.util.Random) {
        reset()
        phase = 1
        vx = planeVx; vz = planeVz; vy = -2f
        camBoom = 6.8f; camUp = 1.0f
        val fx = sin(yaw); val fz = -cos(yaw)
        val cx = x + fx * 30f; val cz = z + fz * 30f
        for (i in 0 until PUFFS) {
            val o = i * 4
            puffs[o] = cx + (rnd.nextFloat() * 2f - 1f) * 40f
            puffs[o + 1] = y - 8f - rnd.nextFloat() * 54f
            puffs[o + 2] = cz + (rnd.nextFloat() * 2f - 1f) * 40f
            puffs[o + 3] = 16f + rnd.nextFloat() * 16f
        }
        cloudOn = true
        pose.step(0.016f, false, 0f, 0f, 0f, vx, vy, vz, 0f, 0f)
    }

    /** Free fall. f = stick forward (-1..1), r = stick right (-1..1), yaw = where the camera looks (the body flies that way). */
    fun stepFall(dt: Float, f: Float, r: Float, yaw: Float, clock: Float) {
        t += dt
        tip = ((t - 0.2f) / 0.55f).coerceIn(0f, 1f)
        val dv = if (f > 0.35f) ((f - 0.35f) / 0.5f).coerceIn(0f, 1f) else 0f
        dive += (dv - dive) * kk(dt, 3f)
        val fb = if (f < 0f) 1f + 0.55f * f else 1f              // stick back = slower glide
        val hT = 22f * fb + 14f * dive
        val vT = -(24f + 36f * dive) + (if (f < 0f) -7f * f else 0f)   // belly 24 m/s, dive up to 60 m/s, stick back 17 m/s
        val sx = sin(yaw); val sz = -cos(yaw); val rx = cos(yaw); val rz = sin(yaw)
        val tx = sx * hT + rx * 22f * r; val tz = sz * hT + rz * 22f * r   // stick sideways = the body really turns that way (video 17 s and 24 - 28 s: it flies side-on to the camera)
        val hr = if (t < 0.6f) 0.9f else 1.6f                   // the plane's 47 m/s bleeds off in about 2 s
        vx += (tx - vx) * kk(dt, hr); vz += (tz - vz) * kk(dt, hr)
        vy += (vT - vy) * kk(dt, if (t < 0.6f) 3f else 1.5f)
        camBoom += (5.2f - camBoom) * kk(dt, 2f); camUp += (1.0f - camUp) * kk(dt, 3f)
        if (t > 4.5f) cloudOn = false                              // video: the white-out starts at 0.45 s, is total from 1 to 2.4 s and is gone at ~3 s
        pose.step(dt, false, tip, dive, 0f, vx, vy, vz, clock, 0f)
    }

    /** The pack opens: from now on the canopy inflates, the body swings back, the camera pulls out. */
    fun openChute() {
        if (phase != 1) return
        phase = 2; tc = 0f; chuteK = 0f; cloudOn = false; swing = 0f
        pose.snapToChute()
        camBoom = 8.6f; camUp = 2.6f   // the camera cuts to the level chase view the moment the pack opens (video 28.73 s)
    }

    /** Under the canopy. It always drifts forward (9 m/s, up to 17 with the stick forward), the stick steers; agl = height above the ground / roof. */
    fun stepChute(dt: Float, f: Float, r: Float, yaw: Float, agl: Float, clock: Float) {
        t += dt; tc += dt
        chuteK = Sky.smooth(tc / Sky.OPEN_T)
        flare = max(0f, 1f - agl / 14f)
        val vT = -6.5f + 4.0f * flare
        vy += (vT - vy) * kk(dt, if (tc < 2f) 1.5f else 2.6f)        // the fall speed is bled off over ~1.5 s, not in one jerk
        val sx = sin(yaw); val sz = -cos(yaw); val rx = cos(yaw); val rz = sin(yaw)
        val fw = 10f + 9f * f.coerceIn(-1f, 1f)
        val lat = 9f * r.coerceIn(-1f, 1f)
        val sp = 1f - 0.5f * flare
        val rate = 0.9f + 1.5f * Sky.smooth((tc - 1.5f) / 2f)        // the dive's horizontal speed lingers ~2 s, then the canopy speed takes over
        vx += ((sx * fw + rx * lat) * sp - vx) * kk(dt, rate)
        vz += ((sz * fw + rz * lat) * sp - vz) * kk(dt, rate)
        swing = Sky.swing(tc, sqrt(vx * vx + vz * vz), flare)
        val bT = if (tc < 1.2f) 8.6f else 7.2f
        camBoom += (bT - camBoom) * kk(dt, 2.2f); camUp += (2.6f - camUp) * kk(dt, 2.5f)
        pose.step(dt, true, 1f, 0f, flare, vx, vy, vz, clock, swing)
    }

    /** Feet touched the ground at (x, y, z). The player stands and has control at once; the empty canopy collapses and drifts on a little. */
    fun touchdown(x: Float, y: Float, z: Float) {
        colT = 0f; colX = x; colY = y; colZ = z; colHead = pose.rotY
        colVx = vx * 0.45f; colVz = vz * 0.45f
        phase = 3
        vx = 0f; vy = 0f; vz = 0f; cloudOn = false
    }

    /** Runs while the player is already walking: collapses the canopy. */
    fun stepGround(dt: Float) {
        if (colT < 0f) return
        colT += dt
        val k = exp(-1.6f * dt)
        colX += colVx * dt; colZ += colVz * dt; colVx *= k; colVz *= k
        if (colT > 2.6f) colT = -1f
    }

    fun fov(): Float = if (phase == 2) 68f else 64f
}
