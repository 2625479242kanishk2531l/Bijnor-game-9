package com.sigmex.game

import android.content.Context
import android.opengl.GLES30 as GL
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** KANISHK is 4.6 % shorter than the Survivor (2.045 vs 2.139): his model is scaled by KN_K so both characters stand equally tall. */
const val KN_K = 1.046f

/** Id of the store top the player wears (account.store.eq). Kept in sync by Store.load / Store.save, read by the 3D character draw calls. */
object Wear { @Volatile var id: String? = null; @Volatile var pants: String? = null; @Volatile var shoes: String? = null; @Volatile var glasses: String? = null; @Volatile var cap: String? = null; @Volatile var hair: String? = null }   // pants = account.eqCat["pants"], shoes = account.eqCat["shoes"]

/** STORE_CH of the HTML: which meshes of the character are hidden / trimmed while a top is worn + where the bare forearm ends. */
class WearCfg(val chId: String, val hide: IntArray, val cut: Map<Int, String>, val w: FloatArray, val tt: Float, val skin: Int, val pantsHide: IntArray = intArrayOf(), val shoesHide: IntArray = intArrayOf(), val hairHide: IntArray = intArrayOf(), val capHide: IntArray = intArrayOf(), val scale: Float = 1f)

/**
 * Store tops on the 3D body (port of storeInit / storeGeo / storeTubeGeo / storeCutGeo / storeApply of the HTML).
 * Every top is a skinned mesh fitted offline to the character (assets/store/store.json `bin`, 4 items), weighted to the same
 * 11-bone rig, so it follows every animation. While a top is worn the character's own jacket / suit top / vest is hidden or trimmed
 * (CharModel.ensureCut) and bare skin arms are drawn under the short sleeves.
 */
object Cloth {
    /**
     * KANISHK (v84). The Survivor's store clothes (tops, pants, shoes, glasses, caps, hairstyles) are worn by Kanishk as well.
     *  "kanishk"  = the 11-bone game model (kanishk.json, match + lobby fallback). Kanishk is drawn scaled by KN_K, so the clothes (cut for the 2.139 m Survivor) are shrunk by 1 / KN_K to sit on his body.
     *  "knnative" = the 18-bone showcase model (kn_native.json, lobby + store animation). The clothes are skinned through TINV (tools/kn_tmap.py) onto the 18-bone pose.
     * prims of Kanishk: 8 shirt, 9 vest, 10 tie, 11 trousers, 12 shoes, 13 ankles, 14 bare forearms + hands, 15 flat cap. His own head carries no hair (the cap covers it), so a store cap / hairstyle only hides the flat cap.
     */
    private fun kn(id: String) = WearCfg(id, intArrayOf(8, 9, 10), emptyMap(), floatArrayOf(-.372f, 1.0f, -.015f), 0.25f, 0xFFAC7F67.toInt(), intArrayOf(11), intArrayOf(12), intArrayOf(15), intArrayOf(15), if (id == "kanishk") 1f / KN_K else 1f)
    val CFG = mapOf(
        "survivor" to WearCfg("survivor", intArrayOf(6), mapOf(0 to "sv"), floatArrayOf(-.372f, 1.0f, -.015f), 1f, 0xFFc48e6a.toInt(), intArrayOf(7), intArrayOf(9), intArrayOf(5)),   // prim 7 = the survivor's own trousers (hidden while store pants are worn), prim 9 = his own sneakers, prim 5 = his own hair
        "kanishk" to kn("kanishk"),
        "knnative" to kn("knnative")
    )
}

/**
 * v136 KANISHK BODY FIT. Every store item is cut for the Survivor's body (store.json "fit": only "survivor"). Kanishk's body is not the Survivor's body:
 * his chest / shoulders sit 0.02 - 0.10 further back (+z), his legs are further back / thicker below the knee and his feet are 4.5 cm closer to the centre line,
 * 4.6 cm further forward and 10 % longer. The tables below were measured offline (both characters in Survivor space, same TINV mapping as KnShowcase) and
 * move every top / pants / shoes vertex from the Survivor's body onto Kanishk's body, in bind pose, BEFORE skinning (so it follows every animation).
 * Used for both Kanishk paths ("knnative" lobby / store and "kanishk" match model). Head items keep their own v135 offsets.
 */
object KnFit {
    val TORSO_Y = floatArrayOf(1.0f, 1.2f, 1.3f, 1.4f, 1.5f, 1.6f, 1.7f, 1.8f, 1.9f)
    val TORSO_DZ = floatArrayOf(0.0f, 0.006f, 0.006f, 0.016f, 0.024f, 0.045f, 0.066f, 0.100f, 0.110f)
    val LEG_Y = floatArrayOf(0.0500f, 0.1500f, 0.2500f, 0.3500f, 0.4500f, 0.5500f, 0.6500f, 0.7500f, 0.8500f, 0.9500f, 1.0500f, 1.1500f, 1.2500f)
    val LEG_XS = floatArrayOf(0.1339f, 0.1346f, 0.1357f, 0.1363f, 0.1298f, 0.1193f, 0.1104f, 0.1011f, 0.0974f, 0.0967f, 0.0906f, 0.0863f, 0.0832f)
    val LEG_XK = floatArrayOf(0.1032f, 0.1089f, 0.1076f, 0.1102f, 0.1127f, 0.1198f, 0.1222f, 0.1189f, 0.1099f, 0.1078f, 0.1065f, 0.1004f, 0.0937f)
    val LEG_ZS = floatArrayOf(0.0352f, 0.0326f, 0.0388f, 0.0235f, 0.0045f, -0.0090f, -0.0182f, -0.0169f, -0.0133f, 0.0037f, 0.0030f, -0.0016f, -0.0193f)
    val LEG_ZK = floatArrayOf(-0.0273f, -0.0216f, -0.0046f, 0.0032f, 0.0050f, 0.0052f, 0.0034f, -0.0069f, -0.0090f, 0.0045f, 0.0149f, 0.0151f, 0.0019f)
    val LEG_SX = floatArrayOf(1.1319f, 1.0595f, 1.2822f, 1.3000f, 1.3000f, 1.1426f, 0.9500f, 0.9506f, 1.0762f, 1.1023f, 1.1548f, 1.1934f, 1.1755f)
    val LEG_SZ = floatArrayOf(1.3000f, 1.2996f, 1.2093f, 1.3000f, 1.2561f, 1.1788f, 1.0229f, 0.9850f, 0.9751f, 1.0634f, 1.0366f, 1.0015f, 1.0564f)
    /** v136: Kanishk's own shirt is skinned over his hips (native bone 0), spine (2), chest (3) and neck (4); cloth bone 0 (= native 2 only) lagged behind the chest and arms in the rifle pose.
     *  Weights per height measured from his shirt / vest. Cloth bones 12 = native 0 (hips), 0 = native 2, 13 = native 3 (chest), 14 = native 4 (neck). */
    val SP_Y = floatArrayOf(1.05f, 1.125f, 1.175f, 1.225f, 1.275f, 1.325f, 1.375f, 1.425f, 1.475f, 1.525f, 1.575f, 1.725f, 1.775f, 1.825f, 1.875f)
    val SP_HIP = floatArrayOf(1.00f, 0.95f, 0.815f, 0.675f, 0.41f, 0.11f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    val SP_MID = floatArrayOf(0f, 0.05f, 0.175f, 0.325f, 0.55f, 0.70f, 0.71f, 0.56f, 0.29f, 0.09f, 0f, 0f, 0f, 0f, 0f)
    val SP_CHEST = floatArrayOf(0f, 0f, 0f, 0f, 0.04f, 0.19f, 0.29f, 0.44f, 0.71f, 0.91f, 1f, 0.98f, 0.35f, 0.08f, 0f)
    val SP_NECK = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.02f, 0.65f, 0.92f, 1f)
    const val LEG_FS = 0.75f   // how much of the measured leg thickness difference is applied (0.75 keeps the cloth shape, only follows the body)
    const val SH_XS = 0.156f; const val SH_XK = 0.1135f; const val SH_ZS = -0.065f; const val SH_ZK = -0.111f; const val SH_SZ = 1.10f; const val SH_SY = 1.09f

    /** v147 SHOULDERS (tops): Kanishk's shoulder joints sit 0.0545 m closer to the centre line than the Survivor's (0.2155 vs 0.27 in Survivor space; kn_native pivot of bone 7 * S).
     *  The cloth torso is moved inward by that amount, fading in with |x| (0 at the centre line -> full at the joint) and with height (1.3 -> 1.7 m). Weighted by the body-bone weight, so the
     *  sleeves (arm bones, already mapped onto his joints by TINV) meet the torso without the shoulder bulge v136 left. Measured: ease at y 1.5-1.8 m, Survivor vs Kanishk, 1.01 cm -> 0.79 cm mean error. */
    const val SHD_X = 0.0545f; const val SHD_X0 = 0f; const val SHD_X1 = 0.27f; const val SHD_Y0 = 1.3f; const val SHD_Y1 = 1.7f
    /** v147 WAIST (pants): Kanishk's hips are wider than the Survivor's trousers at the waistband (his trousers +-0.205 at y 1.0-1.1, the Survivor's +-0.18). x and z grow by up to 7 % between y 0.90 and 1.08
     *  (about z = 0.01), so the waist ease matches the Survivor's (+1.0..1.4 cm instead of -0.7 cm). */
    const val WAIST_K = 0.07f; const val WAIST_Y0 = 0.90f; const val WAIST_Y1 = 1.08f; const val WAIST_ZC = 0.01f

    fun sstep(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

    fun interp(xs: FloatArray, ys: FloatArray, x: Float): Float {
        val n = xs.size
        if (x <= xs[0]) return ys[0]
        if (x >= xs[n - 1]) return ys[n - 1]
        var i = 1
        while (x > xs[i]) i++
        val t = (x - xs[i - 1]) / (xs[i] - xs[i - 1])
        return ys[i - 1] + (ys[i] - ys[i - 1]) * t
    }
}

class ClothData(val id: String, val name: String, val n: Int, val ni: Int, val idxOff: Int, val siOff: Int, val swOff: Int, val colOff: Int, val fit: Map<String, Int>, val cat: String = "")

class ClothRenderer(private val ctx: Context) {
    private class Mesh(val vao: Int, val count: Int)

    private val VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec3 aCol; layout(location=3) in vec4 aSI; layout(location=4) in vec4 aSW;
uniform mat4 uVP; uniform mat4 uModel; uniform mat4 uBones[15]; uniform vec3 uEye;
out vec3 vN; out vec3 vC; out float vD;
void main(){
  mat4 sk = aSW.x*uBones[int(aSI.x+0.5)] + aSW.y*uBones[int(aSI.y+0.5)] + aSW.z*uBones[int(aSI.z+0.5)] + aSW.w*uBones[int(aSI.w+0.5)];
  vec4 lp = sk*vec4(aPos,1.0); vec3 ln = mat3(sk)*aNor;
  vec4 w = uModel*lp; gl_Position = uVP*w; vN = mat3(uModel)*ln; vC = aCol; vD = distance(w.xyz,uEye);
}"""
    private val FS = """#version 300 es
precision highp float;
in vec3 vN; in vec3 vC; in float vD;
uniform float uFog;
const vec3 SUN=vec3(-0.5652,0.6935,0.3596);
out vec4 o;
void main(){
  vec3 a = vC;
  float nl = length(vN); vec3 n = nl > 1e-6 ? vN / nl : vec3(0.0, 1.0, 0.0);   // zero normal (degenerate fold) must never give NaN = black dot
  if(!gl_FrontFacing) n=-n;
  vec3 hemi = mix(vec3(0.49,0.54,0.31), vec3(0.81,0.89,1.0), 0.5+0.5*n.y);
  vec3 lit = a*(hemi*0.62 + vec3(1.0,0.91,0.78)*max(dot(n,SUN),0.0)*0.95) + vec3(0.12,0.115,0.10)*a;
  float f = clamp((vD-160.0*uFog)/(740.0*uFog),0.0,1.0);
  o = vec4(mix(lit, vec3(0.74,0.84,0.93), f*f), 1.0);
}"""
    private var prog = 0
    private var uVP = 0; private var uModel = 0; private var uBones = 0; private var uEye = 0; private var uFog = 0
    private var items: Map<String, ClothData> = emptyMap()
    private var bin: ByteArray = ByteArray(0)
    private var loaded = false
    private val meshes = HashMap<String, Mesh?>()

    private fun compile(type: Int, src: String): Int {
        val s = GL.glCreateShader(type); GL.glShaderSource(s, src); GL.glCompileShader(s)
        val ok = IntArray(1); GL.glGetShaderiv(s, GL.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("Cloth shader: " + GL.glGetShaderInfoLog(s))
        return s
    }

    fun init() {
        meshes.clear(); loaded = false; items = emptyMap()
        try {
            prog = GL.glCreateProgram()
            GL.glAttachShader(prog, compile(GL.GL_VERTEX_SHADER, VS)); GL.glAttachShader(prog, compile(GL.GL_FRAGMENT_SHADER, FS))
            GL.glLinkProgram(prog)
            uVP = GL.glGetUniformLocation(prog, "uVP"); uModel = GL.glGetUniformLocation(prog, "uModel"); uBones = GL.glGetUniformLocation(prog, "uBones")
            uEye = GL.glGetUniformLocation(prog, "uEye"); uFog = GL.glGetUniformLocation(prog, "uFog")
        } catch (e: Throwable) { prog = 0 }
    }

    /** storeInit(): reads assets/store/store.json once (items + the shared binary blob). */
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        try {
            val j = JSONObject(ctx.assets.open("store/store.json").use { String(it.readBytes()) })
            bin = ctx.assets.open("store/store.bin").use { it.readBytes() }   // v112: raw blob (was base64 inside store.json)
            val m = HashMap<String, ClothData>()
            val arr = j.getJSONArray("items")
            for (k in 0 until arr.length()) {
                val it = arr.getJSONObject(k); val f = it.getJSONObject("fit")
                val fit = HashMap<String, Int>(); for (key in f.keys()) fit[key] = f.getInt(key)
                m[it.getString("id")] = ClothData(it.getString("id"), it.optString("name"), it.getInt("n"), it.getInt("i"), it.getInt("idx"), it.getInt("si"), it.getInt("sw"), it.getInt("col"), fit, it.optString("cat", ""))
            }
            items = m
        } catch (e: Throwable) { items = emptyMap() }
    }

    fun has(id: String?): Boolean { if (id == null || prog == 0) return false; ensureLoaded(); return items.containsKey(id) }

    // ------------------------------------------------------------------ geometry
    private fun normals(pos: FloatArray, idx: IntArray, nv: Int): FloatArray {
        val nr = FloatArray(nv * 3)
        var t = 0
        while (t + 2 < idx.size) {
            val a = idx[t] * 3; val b = idx[t + 1] * 3; val c = idx[t + 2] * 3
            val ux = pos[b] - pos[a]; val uy = pos[b + 1] - pos[a + 1]; val uz = pos[b + 2] - pos[a + 2]
            val vx = pos[c] - pos[a]; val vy = pos[c + 1] - pos[a + 1]; val vz = pos[c + 2] - pos[a + 2]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            for (q in intArrayOf(a, b, c)) { nr[q] += nx; nr[q + 1] += ny; nr[q + 2] += nz }
            t += 3
        }
        for (v in 0 until nv) {
            val l = sqrt(nr[v * 3] * nr[v * 3] + nr[v * 3 + 1] * nr[v * 3 + 1] + nr[v * 3 + 2] * nr[v * 3 + 2])
            if (l > 1e-12f) { nr[v * 3] /= l; nr[v * 3 + 1] /= l; nr[v * 3 + 2] /= l } else { nr[v * 3] = 0f; nr[v * 3 + 1] = 1f; nr[v * 3 + 2] = 0f }   // never leave a zero normal
        }
        return nr
    }

    private fun upload(vb: FloatArray, idx: IntArray): Mesh {
        val vao = IntArray(1); GL.glGenVertexArrays(1, vao, 0); GL.glBindVertexArray(vao[0])
        val b = IntArray(2); GL.glGenBuffers(2, b, 0)
        val vbb = ByteBuffer.allocateDirect(vb.size * 4).order(ByteOrder.nativeOrder()); vbb.asFloatBuffer().put(vb)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, b[0]); GL.glBufferData(GL.GL_ARRAY_BUFFER, vb.size * 4, vbb, GL.GL_STATIC_DRAW)
        val ib = ByteBuffer.allocateDirect(idx.size * 4).order(ByteOrder.nativeOrder()); ib.asIntBuffer().put(idx)
        GL.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, b[1]); GL.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER, idx.size * 4, ib, GL.GL_STATIC_DRAW)
        val st = 68
        GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, st, 0)
        GL.glEnableVertexAttribArray(1); GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, st, 12)
        GL.glEnableVertexAttribArray(2); GL.glVertexAttribPointer(2, 3, GL.GL_FLOAT, false, st, 24)
        GL.glEnableVertexAttribArray(3); GL.glVertexAttribPointer(3, 4, GL.GL_FLOAT, false, st, 36)
        GL.glEnableVertexAttribArray(4); GL.glVertexAttribPointer(4, 4, GL.GL_FLOAT, false, st, 52)
        GL.glBindVertexArray(0)
        return Mesh(vao[0], idx.size)
    }

    /** storeGeo(): the top fitted to one character (vertex colours baked in the blob). */
    private fun buildTop(it: ClothData, pos: FloatArray, bb: ByteBuffer, onHead: Boolean = false, spine: Boolean = false): Mesh {
        val n = it.n
        val idx = IntArray(it.ni) { k -> bb.getShort(it.idxOff + k * 2).toInt() and 0xFFFF }
        val nor = normals(pos, idx, n)
        val vb = FloatArray(n * 17)
        val acc = FloatArray(15)
        for (v in 0 until n) {
            val o = v * 17
            vb[o] = pos[v * 3]; vb[o + 1] = pos[v * 3 + 1]; vb[o + 2] = pos[v * 3 + 2]
            vb[o + 3] = nor[v * 3]; vb[o + 4] = nor[v * 3 + 1]; vb[o + 5] = nor[v * 3 + 2]
            for (k in 0..2) vb[o + 6 + k] = (bin[it.colOff + v * 3 + k].toInt() and 255) / 255f
            var s = 0f
            for (k in 0..3) s += (bin[it.swOff + v * 4 + k].toInt() and 255)
            if (s == 0f) s = 1f
            for (k in 0..3) { vb[o + 9 + k] = (bin[it.siOff + v * 4 + k].toInt() and 255).toFloat(); vb[o + 13 + k] = (bin[it.swOff + v * 4 + k].toInt() and 255) / s }
            if (spine) {   // v136: split the body bone over hips / spine / chest / neck by height (Kanishk's lobby model), keep the 4 strongest influences
                java.util.Arrays.fill(acc, 0f)
                val yv = pos[v * 3 + 1]
                for (k in 0..3) {
                    val b = bin[it.siOff + v * 4 + k].toInt() and 255; val w = (bin[it.swOff + v * 4 + k].toInt() and 255) / s
                    if (b == 0) {
                        acc[12] += w * KnFit.interp(KnFit.SP_Y, KnFit.SP_HIP, yv); acc[0] += w * KnFit.interp(KnFit.SP_Y, KnFit.SP_MID, yv)
                        acc[13] += w * KnFit.interp(KnFit.SP_Y, KnFit.SP_CHEST, yv); acc[14] += w * KnFit.interp(KnFit.SP_Y, KnFit.SP_NECK, yv)
                    } else acc[b] += w
                }
                var tot = 0f
                for (k in 0..3) {
                    var bi = 0; var bw = 0f
                    for (q in acc.indices) if (acc[q] > bw) { bw = acc[q]; bi = q }
                    vb[o + 9 + k] = bi.toFloat(); vb[o + 13 + k] = bw; tot += bw; acc[bi] = 0f
                }
                if (tot > 0f) for (k in 0..3) vb[o + 13 + k] /= tot
            }
            if (onHead) for (k in 0..3) { vb[o + 9 + k] = if (k == 0) 11f else 0f; vb[o + 13 + k] = if (k == 0) 1f else 0f }   // v135: glasses follow Kanishk's head
        }
        return upload(vb, idx)
    }

    /** storeTubeGeo(): bare arm (skin) under the sleeves, a tube along the rig's arm skinned to upper arm + forearm. */
    private fun tubeMesh(side: Int, wl: FloatArray, tt: Float, skin: Int, sc: Float = 1f): Mesh {
        val up = if (side < 0) 5 else 6; val fo = if (side < 0) 7 else 8; val sx = if (side < 0) 1f else -1f; val seg = 12
        val s = floatArrayOf(-.27f * sx, 1.67f, 0f); val e = floatArrayOf(-.328f * sx, 1.305f, .022f)
        val w0 = floatArrayOf(wl[0] * sx, wl[1], wl[2])
        val w = FloatArray(3) { k -> e[k] + (w0[k] - e[k]) * tt }
        fun dist(a: FloatArray, b: FloatArray) = sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]))
        val nU = max(2, (dist(e, s) / .03f).toInt()); val nF = max(2, (dist(w, e) / .03f).toInt())
        val P = ArrayList<FloatArray>()
        for (i in 0..nU) P.add(FloatArray(3) { k -> s[k] + (e[k] - s[k]) * i / nU })
        for (i in 1..nF) P.add(FloatArray(3) { k -> e[k] + (w[k] - e[k]) * i / nF })
        val n = P.size
        val L = FloatArray(n); for (i in 1 until n) L[i] = L[i - 1] + dist(P[i], P[i - 1])
        val le = dist(e, s)
        fun ip(x: Float, xs: FloatArray, ys: FloatArray): Float {
            if (x <= xs[0]) return ys[0]
            for (i in 1 until xs.size) if (x <= xs[i]) { val t = (x - xs[i - 1]) / (xs[i] - xs[i - 1]); return ys[i - 1] + (ys[i] - ys[i - 1]) * t }
            return ys[ys.size - 1]
        }
        fun sm(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        val xs = floatArrayOf(0f, .08f, le * .55f, le, le + .1f, L[n - 1]); val ys = floatArrayOf(.034f, .044f, .045f, .040f, .037f, .033f)
        val pos = ArrayList<Float>(); val si = ArrayList<Float>(); val sw = ArrayList<Float>(); val idx = ArrayList<Int>()
        for (i in 0 until n) {
            val a0 = P[max(0, i - 1)]; val a1 = P[minOf(n - 1, i + 1)]
            var t = floatArrayOf(a1[0] - a0[0], a1[1] - a0[1], a1[2] - a0[2]); val tl = sqrt(t[0] * t[0] + t[1] * t[1] + t[2] * t[2]); t = floatArrayOf(t[0] / tl, t[1] / tl, t[2] / tl)
            var a = floatArrayOf(t[1], -t[0], 0f); val al = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); a = floatArrayOf(a[0] / al, a[1] / al, a[2] / al)
            val b = floatArrayOf(t[1] * a[2] - t[2] * a[1], t[2] * a[0] - t[0] * a[2], t[0] * a[1] - t[1] * a[0])
            val r = ip(L[i], xs, ys); val wf = sm(le - .05f, le + .05f, L[i])
            for (k in 0 until seg) {
                val an = (2 * PI * k / seg).toFloat(); val c = cos(an); val sn = sin(an)
                pos.add(P[i][0] + r * (c * a[0] + sn * b[0])); pos.add(P[i][1] + r * (c * a[1] + sn * b[1])); pos.add(P[i][2] + r * (c * a[2] + sn * b[2]))
                si.add(up.toFloat()); si.add(fo.toFloat()); si.add(0f); si.add(0f)
                sw.add(1 - wf); sw.add(wf); sw.add(0f); sw.add(0f)
            }
        }
        for (i in 0 until n - 1) for (k in 0 until seg) {
            val k1 = (k + 1) % seg; val a0 = i * seg + k; val a1 = i * seg + k1; val b0 = a0 + seg; val b1 = a1 + seg
            idx.add(a0); idx.add(a1); idx.add(b1); idx.add(a0); idx.add(b1); idx.add(b0)
        }
        val c0 = pos.size / 3; pos.addAll(P[0].toList()); si.addAll(listOf(up.toFloat(), fo.toFloat(), 0f, 0f)); sw.addAll(listOf(1f, 0f, 0f, 0f))
        for (k in 0 until seg) { idx.add(c0); idx.add((k + 1) % seg); idx.add(k) }
        val c1 = pos.size / 3; pos.addAll(P[n - 1].toList()); si.addAll(listOf(up.toFloat(), fo.toFloat(), 0f, 0f)); sw.addAll(listOf(0f, 1f, 0f, 0f))
        for (k in 0 until seg) { idx.add(c1); idx.add((n - 1) * seg + k); idx.add((n - 1) * seg + (k + 1) % seg) }
        val nv = pos.size / 3
        val pa = pos.toFloatArray(); if (sc != 1f) for (q in pa.indices) pa[q] *= sc
        val ia = idx.toIntArray(); val nor = normals(pa, ia, nv)
        val cr = ((skin shr 16) and 255) / 255f; val cg = ((skin shr 8) and 255) / 255f; val cb = (skin and 255) / 255f
        val vb = FloatArray(nv * 17)
        for (v in 0 until nv) {
            val o = v * 17
            vb[o] = pa[v * 3]; vb[o + 1] = pa[v * 3 + 1]; vb[o + 2] = pa[v * 3 + 2]
            vb[o + 3] = nor[v * 3]; vb[o + 4] = nor[v * 3 + 1]; vb[o + 5] = nor[v * 3 + 2]
            vb[o + 6] = cr; vb[o + 7] = cg; vb[o + 8] = cb
            for (k in 0..3) { vb[o + 9 + k] = si[v * 4 + k]; vb[o + 13 + k] = sw[v * 4 + k] }
        }
        return upload(vb, ia)
    }

    private fun meshFor(key: String, make: () -> Mesh?): Mesh? { if (meshes.containsKey(key)) return meshes[key]; val m = try { make() } catch (e: Throwable) { null }; meshes[key] = m; return m }

    /**
     * Draws the worn top + the bare arms with the SAME 12 skinning matrices the character body was just drawn with.
     * `fileId` = "survivor". Leaves the cloth program bound (callers re-bind their own).
     */
    fun draw(wearId: String?, pantsId: String?, shoesId: String?, fileId: String, bones: FloatArray, vp: FloatArray, model: FloatArray, ex: Float, ey: Float, ez: Float, fog: Float, glassesId: String? = null, capId: String? = null, hairId: String? = null, nb: Int = CharRig.NB) {
        if (prog == 0) return
        ensureLoaded()
        val cfg = Cloth.CFG[fileId] ?: return
        val topItem = if (wearId != null) items[wearId] else null
        val pantsItem = if (pantsId != null) items[pantsId] else null
        val shoesItem = if (shoesId != null) items[shoesId] else null
        val glassesItem = if (glassesId != null) items[glassesId] else null   // v72: store glasses, one mesh fitted to the face, 100 % on bone 0 (the head has no bone of its own)
        val capItem = if (capId != null) items[capId] else null   // v78: store cap, one mesh fitted over the hair, 100 % on the head bone (11)
        val hairItem = if (hairId != null) items[hairId] else null   // v78b: store hairstyle, grown on the scalp, 100 % on the head bone (11); the character's own hair (prim 5) is hidden by CharacterModel.draw
        if (topItem == null && pantsItem == null && shoesItem == null && glassesItem == null && capItem == null && hairItem == null) return
        val top = if (topItem != null) meshFor(wearId + "|" + cfg.chId) { topMesh2(topItem, cfg.chId) } else null
        val pn = if (pantsItem != null) meshFor(pantsId + "|" + cfg.chId) { topMesh2(pantsItem, cfg.chId) } else null
        val sh = if (shoesItem != null) meshFor(shoesId + "|" + cfg.chId) { topMesh2(shoesItem, cfg.chId) } else null   // one mesh for both feet (bone 4 = right shin, bone 3 = left shin)
        val gl = if (glassesItem != null) meshFor(glassesId + "|" + cfg.chId) { topMesh2(glassesItem, cfg.chId) } else null
        val cp = if (capItem != null) meshFor(capId + "|" + cfg.chId) { topMesh2(capItem, cfg.chId) } else null
        val hr = if (hairItem != null) meshFor(hairId + "|" + cfg.chId) { topMesh2(hairItem, cfg.chId) } else null
        val tl = if (topItem != null) meshFor("tubeL|" + fileId) { tubeMesh(-1, cfg.w, cfg.tt, cfg.skin, cfg.scale) } else null
        val tr = if (topItem != null) meshFor("tubeR|" + fileId) { tubeMesh(1, cfg.w, cfg.tt, cfg.skin, cfg.scale) } else null
        GL.glUseProgram(prog)
        GL.glUniformMatrix4fv(uVP, 1, false, vp, 0); GL.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GL.glUniformMatrix4fv(uBones, nb, false, bones, 0)   // v136: 12 bones (match model) or 15 (Kanishk showcase: + hips / chest / neck)
        GL.glUniform3f(uEye, ex, ey, ez); GL.glUniform1f(uFog, fog)
        val cull = GL.glIsEnabled(GL.GL_CULL_FACE)
        if (cull) GL.glDisable(GL.GL_CULL_FACE)   // DoubleSide material of the HTML
        for (m in arrayOf(top, tl, tr, pn, sh, gl, cp, hr)) {
            if (m == null) continue
            GL.glBindVertexArray(m.vao); GL.glDrawElements(GL.GL_TRIANGLES, m.count, GL.GL_UNSIGNED_INT, 0)
        }
        GL.glBindVertexArray(0)
        if (cull) GL.glEnable(GL.GL_CULL_FACE)
    }

    private fun topMesh2(it: ClothData, chId: String): Mesh? {
        val off = it.fit[chId] ?: it.fit["survivor"] ?: return null   // v84: a character without its own fit wears the Survivor's (Kanishk)
        val sc = Cloth.CFG[chId]?.scale ?: 1f
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)
        // v135: head items are cut for the Survivor's head, which sits further forward (-z) than Kanishk's. Move them back onto his head.
        val kn = chId == "kanishk" || chId == "knnative"
        val hair = it.id.startsWith("hair_"); val glasses = it.id.startsWith("sunglasses_")
        val dz = if (!kn) 0f else when {
            hair -> 0.088f; glasses -> 0.090f
            it.id == "cap_red_baseball" -> 0.065f; it.id == "cap_brown_flat" -> 0.075f; it.id == "cap_grey_beanie" -> 0.045f
            else -> 0f
        }
        val dy = if (kn && hair) 0.008f else 0f
        val sx = if (kn && hair) 1.06f else 1f
        val pos = FloatArray(it.n * 3) { k -> val v = bb.getFloat(off + k * 4); if (k % 3 == 0) v * sx else if (k % 3 == 1) v + dy else v + dz }
        // v136: tops / pants / shoes are cut for the Survivor's body -> move them onto Kanishk's body (head items: cat cap / glasses, handled above)
        if (kn && it.cat != "cap" && it.cat != "glasses") knBodyFit(it, if (it.cat == "pants") 1 else if (it.cat == "shoes") 2 else 3, pos)
        if (sc != 1f) for (k in pos.indices) pos[k] *= sc
        return buildTop(it, pos, bb, chId == "knnative" && glasses, chId == "knnative")
    }

    /** v136: kind 1 = pants, 2 = shoes, 3 = tops. pos = Survivor-space bind positions (x, y, z per vertex), changed in place. Cloth bones: 0 body, 1/3 left thigh/shin, 2/4 right thigh/shin. */
    private fun knBodyFit(it: ClothData, kind: Int, pos: FloatArray) {
        for (v in 0 until it.n) {
            var w0 = 0f; var wl = 0f; var wr = 0f; var tot = 0f
            for (k in 0..3) {
                val w = (bin[it.swOff + v * 4 + k].toInt() and 255).toFloat()
                val b = bin[it.siOff + v * 4 + k].toInt() and 255
                tot += w
                if (b == 0) w0 += w else if (b == 1 || b == 3) wl += w else if (b == 2 || b == 4) wr += w
            }
            if (tot <= 0f) continue
            w0 /= tot; wl /= tot; wr /= tot
            val o = v * 3; val x = pos[o]; val y = pos[o + 1]; val z = pos[o + 2]
            val side = if (wr >= wl) 1f else -1f
            val ax = abs(x)
            if (kind == 2) {
                val ws = wl + wr
                if (ws > 0f) {
                    val tx = side * (KnFit.SH_XK + (ax - KnFit.SH_XS)); val tz = KnFit.SH_ZK + (z - KnFit.SH_ZS) * KnFit.SH_SZ; val ty = y * KnFit.SH_SY
                    pos[o] = x + (tx - x) * ws; pos[o + 1] = y + (ty - y) * ws; pos[o + 2] = z + (tz - z) * ws
                }
                continue
            }
            var nz = z + KnFit.interp(KnFit.TORSO_Y, KnFit.TORSO_DZ, y) * w0
            var nx = x
            if (kind == 3) nx = x - (if (x >= 0f) 1f else -1f) * KnFit.SHD_X * KnFit.sstep(KnFit.SHD_X0, KnFit.SHD_X1, ax) * KnFit.sstep(KnFit.SHD_Y0, KnFit.SHD_Y1, y) * w0   // v147 shoulders
            val ws = wl + wr
            if (kind == 1 && ws > 0f) {
                val yy = KnFit.LEG_Y
                val xcS = KnFit.interp(yy, KnFit.LEG_XS, y); val xcK = KnFit.interp(yy, KnFit.LEG_XK, y)
                val zcS = KnFit.interp(yy, KnFit.LEG_ZS, y); val zcK = KnFit.interp(yy, KnFit.LEG_ZK, y)
                val sxx = 1f + KnFit.LEG_FS * (KnFit.interp(yy, KnFit.LEG_SX, y) - 1f); val szz = 1f + KnFit.LEG_FS * (KnFit.interp(yy, KnFit.LEG_SZ, y) - 1f)
                val tx = side * (xcK + (ax - xcS) * sxx); val tz = zcK + (z - zcS) * szz
                nx = x + (tx - x) * ws; nz += (tz - z) * ws
            }
            if (kind == 1) { val f = 1f + KnFit.WAIST_K * KnFit.sstep(KnFit.WAIST_Y0, KnFit.WAIST_Y1, y); nx *= f; nz = KnFit.WAIST_ZC + (nz - KnFit.WAIST_ZC) * f }   // v147 waist
            pos[o] = nx; pos[o + 2] = nz
        }
    }
}
