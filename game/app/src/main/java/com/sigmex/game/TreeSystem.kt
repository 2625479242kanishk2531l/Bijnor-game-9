package com.sigmex.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.opengl.GLES30 as GL
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ====================================================================================================================
//  TREES (ported from ped-3d.html: procedural branches + leaf cards) + WEATHER (sun / rain / storm) + RAIN lines.
//  - 7 tree types x 2 shapes, built once, drawn INSTANCED (one draw call per shape), wind sway done in the vertex shader (uTreeOn).
//  - Placed: never on a road, never inside a town, not in water / on the coast; groves + lone trees + a moderate number beside roads.
// ====================================================================================================================

private class V3(@JvmField val x: Float, @JvmField val y: Float, @JvmField val z: Float) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = V3(x * s, y * s, z * s)
    fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(x * x + y * y + z * z)
    fun norm(): V3 { val l = len(); return if (l < 1e-6f) V3(0f, 1f, 0f) else V3(x / l, y / l, z / l) }
    /** rotate around a UNIT axis (Rodrigues) */
    fun rot(k: V3, a: Float): V3 {
        val c = cos(a); val s = sin(a)
        val kc = k.cross(this); val kd = k.dot(this) * (1f - c)
        return V3(x * c + kc.x * s + k.x * kd, y * c + kc.y * s + k.y * kd, z * c + kc.z * s + k.z * kd)
    }
}

/** One tree type (TY of the HTML). h0/h1 = hue range, l0/l1 = lightness range. */
private class TC(
    val key: String, val bark: Int, val trunk: Float, val r: Float, val d: Int, val k: Int, val ratio: Float, val spread: Float,
    val up: Float, val twist: Float, val L: Int, val ls: Float, val cy: Float, val cr: Float,
    val h0: Float, val h1: Float, val sat: Float, val l0: Float, val l1: Float, val fall: Boolean = false, val pine: Boolean = false,
    val kind: Int = 0   // v64: 0 = tree, 1 = ROCK (solid boulder), 2 = BUSH (solid shrub core)
)

private const val TS = 12   // tree vertex: pos3 nor3 uv2 col3 flex1

private class MB {
    var v = FloatArray(TS * 2048); var nv = 0
    var ix = IntArray(6144); var ni = 0
    fun vert(p: V3, n: V3, u: Float, w: Float, r: Float, g: Float, b: Float, flex: Float): Int {
        if ((nv + 1) * TS > v.size) v = v.copyOf(v.size * 2)
        val o = nv * TS
        v[o] = p.x; v[o + 1] = p.y; v[o + 2] = p.z; v[o + 3] = n.x; v[o + 4] = n.y; v[o + 5] = n.z
        v[o + 6] = u; v[o + 7] = w; v[o + 8] = r; v[o + 9] = g; v[o + 10] = b; v[o + 11] = flex
        return nv++
    }
    fun tri(a: Int, b: Int, c: Int) {
        if (ni + 3 > ix.size) ix = ix.copyOf(ix.size * 2)
        ix[ni++] = a; ix[ni++] = b; ix[ni++] = c
    }
    fun verts(): FloatArray = v.copyOf(nv * TS)
    fun idx(): IntArray = ix.copyOf(ni)
}

private class Variant(val type: Int, val pine: Boolean, val bark: FloatArray, val barkIdx: IntArray, val leaf: FloatArray, val leafIdx: IntArray)

private class GenCtx(seed: Int, val c: TC) {
    val rnd = Random(seed)
    val B = MB(); val L = MB()
    val crown = V3(0f, c.cy, 0f)
    var sides = 5
    fun R() = rnd.nextFloat()
    fun rv(a: Float) = V3(R() - .5f, R() - .5f, R() - .5f) * (2f * a)
}

private fun hsl(h: Float, s: Float, l: Float): FloatArray {
    val hh = ((h % 1f) + 1f) % 1f
    val q = if (l < .5f) l * (1f + s) else l + s - l * s; val p = 2f * l - q
    fun f(tt: Float): Float {
        var t = tt; if (t < 0f) t += 1f; if (t > 1f) t -= 1f
        return if (t < 1f / 6f) p + (q - p) * 6f * t else if (t < .5f) q else if (t < 2f / 3f) p + (q - p) * (2f / 3f - t) * 6f else p
    }
    return floatArrayOf(f(hh + 1f / 3f), f(hh), f(hh - 1f / 3f))
}

private fun addCyl(g: GenCtx, a: V3, b: V3, r0: Float, r1: Float, shade: Float) {
    val S = g.sides
    val dv = b - a; val len = dv.len(); val d = dv.norm()
    val tmp = if (abs(d.y) < .9f) V3(0f, 1f, 0f) else V3(1f, 0f, 0f)
    val u = tmp.cross(d).norm(); val v = d.cross(u)
    val bc = g.c.bark
    val cr = ((bc shr 16) and 255) / 255f * shade; val cg = ((bc shr 8) and 255) / 255f * shade; val cb = (bc and 255) / 255f * shade
    val o = g.B.nv
    for (i in 0..S) {
        val ang = i.toFloat() / S * 6.2832f
        val n = u * cos(ang) + v * sin(ang)
        g.B.vert(a + n * r0, n, i.toFloat() / S * 2f, 0f, cr, cg, cb, 0f)
        g.B.vert(b + n * r1, n, i.toFloat() / S * 2f, len * .5f, cr, cg, cb, 0f)
    }
    for (i in 0 until S) { val a0 = o + i * 2; g.B.tri(a0, a0 + 2, a0 + 1); g.B.tri(a0 + 1, a0 + 2, a0 + 3) }
}

private fun leafCol(g: GenCtx, cn: V3): FloatArray {
    val c = g.c
    val ao = min(1f, max(.35f, (cn - g.crown).len() / c.cr))
    val hue = c.h0 + g.R() * (c.h1 - c.h0) - (if (!c.fall && c.L > 1 && g.R() < .07f) .05f else 0f)
    val lig = (c.l0 + g.R() * (c.l1 - c.l0)) * (.55f + .45f * ao) * 1.3f
    return hsl(hue, c.sat, min(.7f, lig))
}

private fun card(g: GenCtx, cn: V3, axIn: V3, w: Float, h: Float) {
    val ax = axIn.norm()
    val s = ax.cross(g.rv(1f)).norm()
    var n0 = s.cross(ax)
    val out = (cn - g.crown).norm()
    if (n0.dot(out) < 0f) n0 = n0 * -1f
    val nn = (n0 * .4f + out * .6f).norm()
    val cl = leafCol(g, cn)
    val o = g.L.nv
    val sxs = floatArrayOf(-1f, 1f, -1f, 1f); val ts = floatArrayOf(0f, 0f, 1f, 1f)
    for (i in 0 until 4) {
        val q = cn + s * (sxs[i] * w / 2f) + ax * (ts[i] * h)
        g.L.vert(q, nn, (sxs[i] + 1f) / 2f, ts[i], cl[0], cl[1], cl[2], if (ts[i] > .5f) 1f else .3f)
    }
    g.L.tri(o, o + 1, o + 2); g.L.tri(o + 2, o + 1, o + 3)
}

private const val LEAF_SCALE = 1.7f   // fewer branches than the HTML tree (phone), so each leaf card is bigger

private fun leaves(g: GenCtx, p: V3, n: Int) {
    for (i in 0 until n) {
        val s = g.c.ls * (.7f + g.R() * .6f) * LEAF_SCALE
        card(g, p + g.rv(.6f), g.rv(1f) + V3(0f, .3f, 0f), s, s * 1.3f)
    }
}

private fun grow(g: GenCtx, p: V3, dir: V3, len: Float, rad: Float, d: Int, stem: Boolean = false) {
    val c = g.c
    var cur = p; var dd = dir
    for (s in 0..1) {
        // v167: the main stem (first call) never bends: it goes dead straight up from the soil. The random draw is still made so every other tree shape stays the same.
        val tw = g.rv(if (c.twist > 0f) c.twist else .12f)
        if (!stem) dd = (dd + tw).norm()
        val nx = cur + dd * (len / 2f)
        addCyl(g, cur, nx, rad * (1f - .2f * s), rad * (1f - .2f * (s + 1)), .78f + g.R() * .4f)
        cur = nx
    }
    val lc = min(c.L, 10)
    if (d == 0) { if (lc > 0) leaves(g, cur, lc); return }
    if (d == 1 && lc > 0) leaves(g, cur, lc shr 1)
    val kids = c.k + (if (g.R() < .3f) 1 else 0) - (if (g.R() < .15f) 1 else 0)
    for (i in 0 until kids) {
        val perp = g.rv(1f).cross(dd).norm()
        var nd = dd.rot(perp, c.spread * (.5f + g.R() * .7f))
        nd = V3(nd.x, nd.y + c.up, nd.z).norm()
        grow(g, cur, nd, len * c.ratio * (.8f + g.R() * .4f), rad * .62f, d - 1)
    }
}

/** v129: NEW PINE like the reference videos: a clear bare trunk (about 3.5 m, you can see and walk under it), then 11 tiers of soft drooping boughs
 *  (3 fat needle clumps per bough), narrowing to a pointed top. About 11 m high at scale 1, about 7 m wide at the bottom tier. */
private fun genPine(g: GenCtx) {
    val H = 11f; var pr = V3(0f, 0f, 0f)
    val lean = V3((g.R() - .5f) * .5f, 0f, (g.R() - .5f) * .5f)
    for (k in 0 until 4) {
        val f = (k + 1) / 4f
        val nx = V3(lean.x * f * f, f * H, lean.z * f * f) + V3((g.R() - .5f) * .08f, 0f, (g.R() - .5f) * .08f)
        addCyl(g, pr, nx, .38f * (1f - k * .24f), .38f * (1f - (k + 1) * .24f), .85f)
        pr = nx
    }
    val K = 12; val J = 5
    for (k in 0 until K) {
        val t = k.toFloat() / (K - 1); val y = 3.6f + t * (H - 4.6f)
        val len = (2.7f * Math.pow((1f - t).toDouble(), 1.05).toFloat() + .5f) * (.9f + g.R() * .2f)
        val cx = lean.x * (y / H) * (y / H); val cz = lean.z * (y / H) * (y / H)
        for (j in 0 until J) {
            val a = k * 2.4f + j * (6.2832f / J) + g.R() * .35f
            val dir = V3(cos(a), -.08f + .3f * t + (g.R() - .5f) * .1f, sin(a)).norm()
            val b = V3(cx, y, cz); val tip = b + dir * len
            addCyl(g, b, tip, .06f + .05f * (1f - t), .015f, .85f)
            for (m in 0 until 3) {
                val ps = b + dir * (len * (.22f + m * .3f))
                val ax = dir + g.rv(.25f)
                val cw = (1.5f * (1f - t * .5f) + .55f) * (.85f + g.R() * .3f)
                card(g, ps, V3(ax.x, ax.y - .05f, ax.z), cw, cw * 1.2f)
            }
        }
    }
    // pointed top: three cards standing up
    val top = V3(lean.x, H - 1.6f, lean.z)
    for (q in 0 until 3) {
        val a = q * 2.0944f + g.R()
        card(g, top, V3(cos(a) * .22f, 1f, sin(a) * .22f), 1.3f, 2.2f)
    }
}

/** v64: a faceted boulder: a fat stack of cones + 3-4 smaller lumps leaning out of it (closed tops, no hollow tube). About 1.7 m across at scale 1. */
private fun genRock(g: GenCtx) {
    g.sides = 6
    val sh = 0.78f + g.R() * 0.3f
    addCyl(g, V3(0f, -.2f, 0f), V3(0f, .5f, 0f), .9f, .68f, sh)
    addCyl(g, V3(0f, .5f, 0f), V3(g.R() * .1f - .05f, .92f, g.R() * .1f - .05f), .68f, .1f, sh * 1.08f)
    for (k in 0 until 4) {
        val a = k * 1.57f + g.R() * .8f; val d = .5f + g.R() * .35f
        val bx = cos(a) * d; val bz = sin(a) * d; val h = .35f + g.R() * .4f
        addCyl(g, V3(bx, -.2f, bz), V3(bx * .85f, h, bz * .85f), .5f + g.R() * .2f, .08f, sh * (.85f + g.R() * .3f))
    }
}

/** v64: a dense shrub (jhaadi): a few twigs and about 70 leaf cards in a low dome, about 1.8 m across at scale 1. */
private fun genBush(g: GenCtx) {
    g.sides = 4
    for (k in 0 until 5) {
        val a = k * 1.26f + g.R() * .5f
        addCyl(g, V3(0f, 0f, 0f), V3(cos(a) * .35f, .55f + g.R() * .3f, sin(a) * .35f), .05f, .02f, .8f)
    }
    for (i in 0 until 70) {
        val a = g.R() * 6.2832f; val e = g.R() * 1.35f; val d = .25f + g.R() * .7f
        val p = V3(cos(a) * cos(e) * d, .12f + sin(e) * d * .85f, sin(a) * cos(e) * d)
        card(g, p, g.rv(1f) + V3(0f, .35f, 0f), .55f, .72f)
    }
}

/** v129: LIGHT copy of the new pine (about 130 triangles) for trees seen from far away: same height, tiers, colours. */
private fun genPineLite(g: GenCtx) {
    val H = 11f
    addCyl(g, V3(0f, 0f, 0f), V3(0f, H, 0f), .38f, .12f, .85f)
    val K = 7; val J = 4
    for (k in 0 until K) {
        val t = k.toFloat() / (K - 1); val y = 3.6f + t * (H - 4.6f)
        val len = 2.7f * Math.pow((1f - t).toDouble(), 1.05).toFloat() + .5f
        for (j in 0 until J) {
            val a = k * 2.4f + j * (6.2832f / J) + g.R() * .35f
            val dir = V3(cos(a), -.08f + .3f * t, sin(a)).norm()
            val ps = V3(0f, y, 0f) + dir * (len * .4f)
            val ax = dir + g.rv(.25f)
            val cw = (1.5f * (1f - t * .5f) + .55f) * 1.8f
            card(g, ps, V3(ax.x, ax.y - .05f, ax.z), cw, cw * 1.2f)
        }
    }
    card(g, V3(0f, H - 1.6f, 0f), V3(.1f, 1f, .1f), 1.4f, 2.4f)
}

private fun buildVariant(type: Int, c: TC, seed: Int): Variant {
    val g = GenCtx(seed, c)
    if (c.kind == 3) { g.sides = 4; genPineLite(g); return Variant(type, true, g.B.verts(), g.B.idx(), g.L.verts(), g.L.idx()) }   // v107: light pine, no root flare
    if (c.kind == 1) { genRock(g); return Variant(type, false, g.B.verts(), g.B.idx(), g.L.verts(), g.L.idx()) }
    if (c.kind == 2) { genBush(g); return Variant(type, false, g.B.verts(), g.B.idx(), g.L.verts(), g.L.idx()) }
    if (c.pine) { g.sides = 4; genPine(g) }
    else {
        g.sides = if (c.kind == 4) 4 else 5
        grow(g, V3(0f, 0f, 0f), V3(0f, 1f, 0f), c.trunk, c.r, (if (c.k >= 3) 4 else 5) - (if (c.kind == 4) 2 else 0), true)
    }
    // v166: NO root flare any more (the 6 spikes spreading from the trunk base are gone): the trunk is one straight stem from the soil up.
    // A plain stem piece reaches 0.6 m below the ground so that on a slope the trunk never floats over the soil on its low side.
    run { val q = if (c.pine) .38f else if (c.r > 0f) c.r else .34f; addCyl(g, V3(0f, -.6f, 0f), V3(0f, .25f, 0f), q, q, .85f) }
    return Variant(type, c.pine, g.B.verts(), g.B.idx(), g.L.verts(), g.L.idx())
}

/** One shape on the GPU: bark + leaf VAO (same instance buffer). */
private class GlVar(@JvmField var barkVao: Int, @JvmField var barkCnt: Int, @JvmField var leafVao: Int, @JvmField var leafCnt: Int, @JvmField var inst: Int)

private val TREE_TYPES_BASE = listOf(
    TC("broad", 0x5b4630, 2.6f, .3f, 6, 3, .74f, .75f, .22f, .18f, 7, .34f, 5.2f, 3.8f, .24f, .32f, .55f, .2f, .34f),
    TC("oak", 0x3d3024, 2.1f, .55f, 6, 3, .74f, 1f, .08f, .25f, 7, .32f, 4.6f, 4.4f, .22f, .3f, .5f, .16f, .28f),
    TC("acacia", 0x4a3a2e, 2.6f, .26f, 7, 2, .8f, .9f, .04f, .28f, 16, .3f, 5.5f, 4.6f, .2f, .28f, .55f, .22f, .34f),
    TC("dense", 0xa98a62, 2.4f, .4f, 6, 3, .78f, .55f, .32f, .1f, 9, .27f, 6f, 4.3f, .22f, .3f, .62f, .25f, .42f),
    TC("autumn", 0x4a3a30, 3.4f, .17f, 6, 3, .72f, .7f, .22f, .14f, 6, .36f, 5.4f, 3.3f, 0f, .09f, .85f, .35f, .5f, fall = true),
    // v129: 5 = olive pine, 9 = green-olive spruce, 10 = rust-gold fir (colours of the reference video); crown centre y 6.5 / radius 5.5 so the shading fits the taller tree
    TC("pine", 0x5a4030, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .17f, .22f, .46f, .20f, .32f, pine = true),
    TC("dead", 0x8a7a68, 2.4f, .62f, 6, 2, .74f, 1.2f, .12f, .5f, 0, 0f, 5f, 4f, 0f, 0f, 0f, 0f, 0f),
    // v64: boulders and shrubs (placed by placeRocks(), never picked by pickType)
    TC("rock", 0x8c887e, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 0, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, kind = 1),
    TC("bush", 0x4a3a28, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 0, .34f, .6f, 1f, .22f, .32f, .5f, .16f, .30f, kind = 2),
    // v129: 9 = spruce (green-olive), 10 = fir (rust / golden brown like the orange tree in the video). Placed by step 5 of place().
    TC("spruce", 0x54382a, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .21f, .27f, .42f, .17f, .28f, pine = true),
    TC("fir", 0x5e4230, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .06f, .12f, .50f, .22f, .34f, pine = true),
    // v129: 11 / 12 / 13 = light copies of pine / spruce / fir (never placed; draw() swaps them in beyond LOD_R metres)
    TC("pine_lite", 0x5a4030, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .17f, .22f, .46f, .20f, .32f, pine = true, kind = 3),
    TC("spruce_lite", 0x54382a, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .21f, .27f, .42f, .17f, .28f, pine = true, kind = 3),
    TC("fir_lite", 0x5e4230, 0f, 0f, 0, 0, 0f, 0f, 0f, 0f, 1, 0f, 6.5f, 5.5f, .06f, .12f, .50f, .22f, .34f, pine = true, kind = 3)
)

/** v169: SPEED, same look. A broad-leaf tree has ~400 branch pieces (about 8000 triangles). Beyond LOD_R it is drawn as a light copy: 2 branch levels fewer
 *  (about 1000 triangles), the leaf cards 'k x 0.85' bigger so the crown looks the same from far. Never placed, draw() swaps it in (see liteOf). */
private fun broadLite(c: TC) = TC(c.key + "_lite", c.bark, c.trunk, c.r, c.d, c.k, c.ratio, c.spread, c.up, c.twist, if (c.L > 0) 10 else 0, c.ls * c.k * .85f, c.cy, c.cr, c.h0, c.h1, c.sat, c.l0, c.l1, c.fall, c.pine, 4)
private val BROAD_IDS = intArrayOf(0, 1, 2, 3, 4, 6)
/** 14.. = light copies of BROAD_IDS in that order */
private val TREE_TYPES = TREE_TYPES_BASE + BROAD_IDS.map { broadLite(TREE_TYPES_BASE[it]) }

private fun makeTreeTex(pine: Boolean): Int {
    val bmp = Bitmap.createBitmap(64, 96, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (!pine) {
        p.shader = LinearGradient(0f, 95f, 0f, 0f, Color.rgb(189, 189, 189), Color.WHITE, Shader.TileMode.CLAMP)
        val path = Path(); path.moveTo(32f, 95f); path.cubicTo(0f, 70f, 2f, 25f, 32f, 2f); path.cubicTo(62f, 25f, 64f, 70f, 32f, 95f); path.close()
        c.drawPath(path, p)
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Color.rgb(196, 196, 196)
        c.drawLine(32f, 95f, 32f, 8f, p)
        for (i in 0 until 5) { val y = 80f - i * 14f; c.drawLine(32f, y, 14f, y - 14f, p); c.drawLine(32f, y, 50f, y - 14f, p) }
    } else {
        // v129: a soft needle clump: filled scalloped oval (no thin spikes), darker needle strokes inside for depth
        val path = Path(); path.moveTo(32f, 95f)
        for (i in 1..10) { val t = i / 10f; val hw = 30f * (1f - t * t) * (.6f + .4f * sin(t * 3.1416f)); path.lineTo(32f + hw + (if (i % 2 == 0) 3f else -2f), 95f - t * 93f) }
        for (i in 10 downTo 1) { val t = i / 10f; val hw = 30f * (1f - t * t) * (.6f + .4f * sin(t * 3.1416f)); path.lineTo(32f - hw - (if (i % 2 == 1) 3f else -2f), 95f - t * 93f) }
        path.close()
        p.shader = LinearGradient(0f, 95f, 0f, 0f, Color.rgb(170, 170, 170), Color.WHITE, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f; p.color = Color.rgb(135, 135, 135); p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 7) { val y = 88f - i * 12f; c.drawLine(32f, y, 32f - (22f - i * 2.5f), y - 11f, p); c.drawLine(32f, y, 32f + (22f - i * 2.5f), y - 11f, p) }
    }
    val id = IntArray(1); GL.glGenTextures(1, id, 0)
    GL.glBindTexture(GL.GL_TEXTURE_2D, id[0])
    GLUtils.texImage2D(GL.GL_TEXTURE_2D, 0, bmp, 0); bmp.recycle()
    GL.glGenerateMipmap(GL.GL_TEXTURE_2D)
    GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR_MIPMAP_LINEAR)
    GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_LINEAR)
    GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE)
    GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE)
    GlUtil.enableAniso()
    return id[0]
}

private fun meshVaoTop(verts: FloatArray, idx: IntArray, inst: Int): Int {
    val vao = IntArray(1); GL.glGenVertexArrays(1, vao, 0); GL.glBindVertexArray(vao[0])
    val b = IntArray(2); GL.glGenBuffers(2, b, 0)
    val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()); vb.asFloatBuffer().put(verts)
    GL.glBindBuffer(GL.GL_ARRAY_BUFFER, b[0]); GL.glBufferData(GL.GL_ARRAY_BUFFER, verts.size * 4, vb, GL.GL_STATIC_DRAW)
    val ib = ByteBuffer.allocateDirect(idx.size * 4).order(ByteOrder.nativeOrder()); ib.asIntBuffer().put(idx)
    GL.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, b[1]); GL.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER, idx.size * 4, ib, GL.GL_STATIC_DRAW)
    val st = TS * 4
    GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, st, 0)
    GL.glEnableVertexAttribArray(1); GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, st, 12)
    GL.glEnableVertexAttribArray(2); GL.glVertexAttribPointer(2, 2, GL.GL_FLOAT, false, st, 24)
    GL.glEnableVertexAttribArray(3); GL.glVertexAttribPointer(3, 3, GL.GL_FLOAT, false, st, 32)
    GL.glEnableVertexAttribArray(4); GL.glVertexAttribPointer(4, 1, GL.GL_FLOAT, false, st, 44)
    GL.glBindBuffer(GL.GL_ARRAY_BUFFER, inst)
    GL.glEnableVertexAttribArray(5); GL.glVertexAttribPointer(5, 4, GL.GL_FLOAT, false, 32, 0); GL.glVertexAttribDivisor(5, 1)
    GL.glEnableVertexAttribArray(6); GL.glVertexAttribPointer(6, 4, GL.GL_FLOAT, false, 32, 16); GL.glVertexAttribDivisor(6, 1)
    GL.glBindVertexArray(0)
    return vao[0]
}

class TreeSystem(private val map: MapData) {
    private val TYPES get() = TREE_TYPES
    private val variants = ArrayList<Variant>()
    private val gl = ArrayList<GlVar>()
    private val MAXI = 1000   // v107: was 640 (per tree shape per frame); forests need more
    private var liteOf = IntArray(0)   // v107: variant index -> its light copy (or -1)
    private val LOD_R2 = 55f * 55f; private val FAR_R2 = 500f * 500f; private val VFAR_R2 = 1000f * 1000f
    private var instBuf: ByteBuffer? = null
    private var instData = Array(0) { FloatArray(0) }
    private var instCnt = IntArray(0)
    private var leafTex = 0; private var needleTex = 0
    private var glReady = false

    // placed trees (parallel arrays)
    private var tx = FloatArray(0); private var ty = FloatArray(0); private var tz = FloatArray(0)
    private var tyaw = FloatArray(0); private var tscl = FloatArray(0); private var tph = FloatArray(0); private var tvar = IntArray(0)
    private val CELL = 64f
    private val GN = 80
    private var cells: Array<IntArray?> = arrayOfNulls(0)
    private var houseCells: Array<IntArray?> = arrayOfNulls(0)   // v108: declared BEFORE init{} (property initialisers run in order)
    var treeCount = 0; private set
    /** v57: x, z of every placed tree (for the satellite map). */
    fun positionsXZ(): FloatArray {   // v64: trees only (rocks / bushes are not drawn on the satellite map)
        val n = min(treeCount, min(tx.size, tz.size)); val o = ArrayList<Float>(n * 2)
        for (i in 0 until n) { if (TYPES[(tvar[i] / 2).coerceIn(0, TYPES.size - 1)].kind != 0) continue; o.add(tx[i]); o.add(tz[i]) }
        return o.toFloatArray()
    }

    /**
     * v95: how jungle-like the spot is, 0..1 (used for the bird ambience). Real trees only (no rocks / shrubs) within JUNGLE_R metres,
     * each weighted by closeness. A few lone or roadside trees stay near 0, a grove / wood gives 1.
     * To make birds start earlier lower JUNGLE_LO / JUNGLE_HI, to make them rarer raise them.
     */
    fun jungle(x: Float, z: Float): Float {
        if (treeCount == 0 || cells.isEmpty()) return 0f
        val gx0 = ((x - JUNGLE_R + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gx1 = ((x + JUNGLE_R + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
        val gz0 = ((z - JUNGLE_R + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gz1 = ((z + JUNGLE_R + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
        val r2 = JUNGLE_R * JUNGLE_R
        var s = 0f
        for (gz in gz0..gz1) for (gx in gx0..gx1) {
            val l = cells[gz * GN + gx] ?: continue
            for (i in l) {
                if (TYPES[(tvar[i] / 2).coerceIn(0, TYPES.size - 1)].kind != 0) continue
                val dx = tx[i] - x; val dz = tz[i] - z; val d2 = dx * dx + dz * dz
                if (d2 > r2) continue
                s += 1f - sqrt(d2) / JUNGLE_R
            }
        }
        val t = ((s - JUNGLE_LO) / (JUNGLE_HI - JUNGLE_LO)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
    private val JUNGLE_R = 45f; private val JUNGLE_LO = 2.0f; private val JUNGLE_HI = 5.0f

    /** v100: a few real leaf points (below 4.5 m) of trees and shrubs around (px, pz), where a butterfly can sit */
    fun perches(px: Float, pz: Float, range: Float, add: (Float, Float, Float, Float, Float, Float, Float, Float) -> Unit) {
        if (cells.isEmpty()) return
        fun g(v: Float) = ((v + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
        for (gz in g(pz - range)..g(pz + range)) for (gx in g(px - range)..g(px + range)) {
            for (i in cells[gz * GN + gx] ?: continue) {
                if (abs(tx[i] - px) > range || abs(tz[i] - pz) > range) continue
                val leaf = variants[tvar[i]].leaf
                val nv = leaf.size / 48   // leaf cards (4 vertices each)
                if (nv == 0) continue
                val c = cos(tyaw[i]); val s = sin(tyaw[i]); var found = 0
                for (t in 0 until 24) {
                    val o = ((i * 31 + t * 977) % nv) * 48
                    fun mid(a: Int) = (leaf[o + a] + leaf[o + 12 + a] + leaf[o + 24 + a] + leaf[o + 36 + a]) * 0.25f * tscl[i]
                    val x = mid(0); val y = mid(1); val z = mid(2)
                    if (y > 4.5f || y < 0.2f) continue
                    add(tx[i], ty[i], tz[i], c * x + s * z, y, -s * x + c * z, tph[i], tscl[i])
                    if (++found >= 3) break
                }
            }
        }
    }

    init {
        for ((ti, c) in TYPES.withIndex()) for (k in 0 until 2) variants.add(buildVariant(ti, c, 1000 + ti * 97 + k * 31))
        liteOf = IntArray(variants.size) { -1 }
        for (pr in arrayOf(intArrayOf(5, 11), intArrayOf(9, 12), intArrayOf(10, 13), intArrayOf(0, 14), intArrayOf(1, 15), intArrayOf(2, 16), intArrayOf(3, 17), intArrayOf(4, 18), intArrayOf(6, 19))) for (k in 0 until 2) liteOf[pr[0] * 2 + k] = pr[1] * 2 + k
        place()
    }

    // ------------------------------------------------------------------ placement
    private fun cityR(i: Int): Float = when (i) {
        0 -> 450f                                   // Bijnor (biggest)
        in 1..5, 14, 16, 17 -> 260f             // big towns
        19, 28, 13 -> 130f                          // small / quiet ones
        else -> 190f
    }

    private fun inTown(x: Float, z: Float): Boolean {
        for ((i, l) in BijnorLabels.ALL.withIndex()) {
            val dx = x - l.x; val dz = z - l.z; val r = cityR(i)
            if (dx * dx + dz * dz < r * r) return true
        }
        return false
    }

    /** a tree may stand here: land, dry, not in a town, and NO road under the trunk or the first metres of the crown */
    private fun spotOk(x: Float, z: Float): Boolean {
        if (abs(x) > MapData.LAND_HALF_X - 20f || abs(z) > MapData.LAND_HALF_Z - 20f) return false
        if (inTown(x, z)) return false
        if (map.terrainBlocked(x, z, 2f)) return false
        if (!map.onMainland(x, z)) return false
        if (map.waterDepth(x, z) > 0.02f) return false
        if (map.ground(x, z) < 1.3f) return false   // v53: was 2.0 - with the new low fields (min 1.4 m) every valley would have stayed treeless; 1.3 still keeps trees off the beach step
        if (map.roadAt(x, z)) return false
        // no trees near any house (v108: only the houses of this 64 m cell are tested, same result as testing all 1137)
        val hl = houseCells[((z + 2560f) / CELL).toInt().coerceIn(0, GN - 1) * GN + ((x + 2560f) / CELL).toInt().coerceIn(0, GN - 1)]
        if (hl != null) for (hi in hl) { val h = map.houses[hi]; if (x > h.minX - 60f && x < h.maxX + 60f && z > h.minZ - 60f && z < h.maxZ + 60f) return false }
        for (k in 0 until 8) {
            val a = k * 0.7853982f
            if (map.roadAt(x + cos(a) * 3.5f, z + sin(a) * 3.5f)) return false
            if (map.roadAt(x + cos(a) * 6.5f, z + sin(a) * 6.5f)) return false
        }
        val sp = map.spawn
        if ((x - sp[0]) * (x - sp[0]) + (z - sp[2]) * (z - sp[2]) < 14f * 14f) return false
        return true
    }

    /** v108: for every 64 m cell the houses whose box (+60 m) touches it, so spotOk() does not loop over every house for every try */
    private fun buildHouseCells() {
        val lists = Array(GN * GN) { ArrayList<Int>() }
        for ((hi, h) in map.houses.withIndex()) {
            val gx0 = ((h.minX - 60f + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gx1 = ((h.maxX + 60f + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
            val gz0 = ((h.minZ - 60f + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gz1 = ((h.maxZ + 60f + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
            for (gz in gz0..gz1) for (gx in gx0..gx1) lists[gz * GN + gx].add(hi)
        }
        houseCells = Array(GN * GN) { k -> if (lists[k].isEmpty()) null else lists[k].toIntArray() }
    }

    private fun place() {
        buildHouseCells()
        val rnd = Random(20260611)
        val xs = ArrayList<Float>(); val zs = ArrayList<Float>(); val yw = ArrayList<Float>(); val sc = ArrayList<Float>()
        val ph = ArrayList<Float>(); val vr = ArrayList<Int>()
        val grid = HashMap<Int, ArrayList<Int>>()
        fun key(ix: Int, iz: Int) = (ix + 500) * 1000 + (iz + 500)
        fun free(x: Float, z: Float, d: Float): Boolean {
            val cx = floor(x / 8f).toInt(); val cz = floor(z / 8f).toInt()
            val rr = (d / 8f).toInt() + 1
            for (a in -rr..rr) for (b in -rr..rr) {
                val l = grid[key(cx + a, cz + b)] ?: continue
                for (i in l) { val dx = xs[i] - x; val dz = zs[i] - z; if (dx * dx + dz * dz < d * d) return false }
            }
            return true
        }
        fun add(x: Float, z: Float, type: Int, scl: Float = -1f) {
            val i = xs.size
            xs.add(x); zs.add(z); yw.add(rnd.nextFloat() * 6.2832f); val rsc = 0.85f + rnd.nextFloat() * 0.55f; sc.add(if (scl > 0f) scl else rsc)
            ph.add(rnd.nextFloat() * 6.2832f); vr.add(type * 2 + rnd.nextInt(2))
            grid.getOrPut(key(floor(x / 8f).toInt(), floor(z / 8f).toInt())) { ArrayList() }.add(i)
        }
        fun pickType(main: Int): Int {
            if (main >= 0 && rnd.nextFloat() < .7f) return main
            val r = rnd.nextFloat()
            return when {
                r < .27f -> 0
                r < .47f -> 3
                r < .65f -> 2
                r < .77f -> 1
                r < .85f -> 5
                r < .93f -> 4
                else -> 6
            }
        }
        // 1) groves / small woods
        var groves = 0; var tries = 0
        while (groves < 48 && tries < 4000) {
            tries++
            val cx = (rnd.nextFloat() * 2f - 1f) * (MapData.LAND_HALF_X - 60f); val cz = (rnd.nextFloat() * 2f - 1f) * (MapData.LAND_HALF_Z - 60f)
            if (!spotOk(cx, cz)) continue
            val rad = 35f + rnd.nextFloat() * 75f; val n = 14 + rnd.nextInt(30)
            val main = rnd.nextInt(7)
            var placed = 0; var t2 = 0
            while (placed < n && t2 < n * 14) {
                t2++
                val a = rnd.nextFloat() * 6.2832f; val d = sqrt(rnd.nextFloat()) * rad
                val x = cx + cos(a) * d; val z = cz + sin(a) * d
                if (!spotOk(x, z) || !free(x, z, 5.5f)) continue
                add(x, z, pickType(main)); placed++
            }
            groves++
        }
        // 2) lone trees in the fields
        var lone = 0; tries = 0
        while (lone < 330 && tries < 20000) {
            tries++
            val x = (rnd.nextFloat() * 2f - 1f) * MapData.LAND_HALF_X; val z = (rnd.nextFloat() * 2f - 1f) * MapData.LAND_HALF_Z
            if (!spotOk(x, z) || !free(x, z, 14f)) continue
            add(x, z, pickType(-1)); lone++
        }
        // 3) beside the roads: a random point ON a road, walk away from it until the asphalt ends, then 7-13 m further
        //    (even spread along every road, moderate number, never on the asphalt, never in a town)
        val tri = ArrayList<FloatArray>()
        for (ly in map.roadLayers) {
            var q = 0
            while (q + 2 < ly.idx.size) {
                tri.add(floatArrayOf(ly.xz[ly.idx[q] * 2], ly.xz[ly.idx[q] * 2 + 1], ly.xz[ly.idx[q + 1] * 2], ly.xz[ly.idx[q + 1] * 2 + 1], ly.xz[ly.idx[q + 2] * 2], ly.xz[ly.idx[q + 2] * 2 + 1]))
                q += 3
            }
        }
        var side = 0; tries = 0
        if (tri.isNotEmpty()) while (side < 650 && tries < 60000) {
            tries++
            val t = tri[rnd.nextInt(tri.size)]
            val u = sqrt(rnd.nextFloat()); val v = rnd.nextFloat()
            val bx = t[0] * (1f - u) + t[2] * u * (1f - v) + t[4] * u * v
            val bz = t[1] * (1f - u) + t[3] * u * (1f - v) + t[5] * u * v
            val ang = rnd.nextFloat() * 6.2832f; val dx = cos(ang); val dz = sin(ang)
            var st = 0f
            while (st < 24f && map.roadAt(bx + dx * st, bz + dz * st)) st += 1f
            val dd = st + 7f + rnd.nextFloat() * 6f
            val x = bx + dx * dd; val z = bz + dz * dd
            if (!spotOk(x, z) || !free(x, z, 12f)) continue
            val r = rnd.nextFloat()
            add(x, z, if (r < .4f) 0 else if (r < .65f) 3 else if (r < .85f) 2 else if (r < .92f) 1 else 4)
            side++
        }
        // 4) v64: BOULDERS (type 7, solid) and SHRUBS (type 8, solid core). Own random stream, so the trees above stay exactly where they were.
        run {
            val rr = Random(640064)
            var rocks = 0; var rt = 0
            while (rocks < 520 && rt < 30000) {   // single boulders and small piles of 2-4 beside each other
                rt++
                val x = (rr.nextFloat() * 2f - 1f) * MapData.LAND_HALF_X; val z = (rr.nextFloat() * 2f - 1f) * MapData.LAND_HALF_Z
                if (!spotOk(x, z) || !free(x, z, 6f)) continue
                add(x, z, 7); rocks++
                val extra = rr.nextInt(4)
                for (e in 0 until extra) {
                    val a = rr.nextFloat() * 6.2832f; val d = 1.9f + rr.nextFloat() * 1.6f
                    val x2 = x + cos(a) * d; val z2 = z + sin(a) * d
                    if (!spotOk(x2, z2) || !free(x2, z2, 1.8f)) continue
                    add(x2, z2, 7); rocks++
                }
            }
            var bushes = 0; rt = 0
            while (bushes < 800 && rt < 40000) {   // shrubs: lone ones and hedgerow-like clumps
                rt++
                val x = (rr.nextFloat() * 2f - 1f) * MapData.LAND_HALF_X; val z = (rr.nextFloat() * 2f - 1f) * MapData.LAND_HALF_Z
                if (!spotOk(x, z) || !free(x, z, 4f)) continue
                add(x, z, 8); bushes++
                val extra = rr.nextInt(4)
                for (e in 0 until extra) {
                    val a = rr.nextFloat() * 6.2832f; val d = 1.5f + rr.nextFloat() * 1.5f
                    val x2 = x + cos(a) * d; val z2 = z + sin(a) * d
                    if (!spotOk(x2, z2) || !free(x2, z2, 1.4f)) continue
                    add(x2, z2, 8); bushes++
                }
            }
        }
        // 5) v129: NEW PINE GROVES (the old v107 dense "jungle" - 55 forests, ~9000 big spiky pines - is gone).
        //    Like the reference videos: loose groups of olive / golden pines with a clear trunk, 9+ m apart, so you can see and walk between them.
        //    types: 5 = olive pine, 9 = green-olive spruce, 10 = rust-gold fir. Same rules as every tree (spotOk: never on a road / in a town / near a house / in water).
        //    More groves: raise GROVE_COUNT. Thicker: raise GROVE_DENSITY (trees per m2, 0.0018 = one per about 550 m2) or lower MIN_GAP. Slow phone: lower both.
        run {
            val rf = Random(1290129)
            val GROVE_COUNT = 40; val GROVE_DENSITY = 0.0018f; val LONE_PINES = 260; val MIN_GAP = 9f
            fun pinePick(main: Int): Int {
                if (main >= 0 && rf.nextFloat() < .6f) return main
                val r = rf.nextFloat()
                return if (r < .45f) 5 else if (r < .85f) 9 else 10
            }
            var groves = 0; var ft = 0
            while (groves < GROVE_COUNT && ft < 8000) {
                ft++
                val cx = (rf.nextFloat() * 2f - 1f) * (MapData.LAND_HALF_X - 60f); val cz = (rf.nextFloat() * 2f - 1f) * (MapData.LAND_HALF_Z - 60f)
                if (!spotOk(cx, cz)) continue
                val rad = 45f + rf.nextFloat() * 55f
                val want = (rad * rad * 3.1416f * GROVE_DENSITY).toInt()
                val main = intArrayOf(5, 9, 10)[rf.nextInt(3)]
                var placed = 0; var t2 = 0
                while (placed < want && t2 < want * 10) {
                    t2++
                    val a = rf.nextFloat() * 6.2832f; val d = sqrt(rf.nextFloat()) * rad
                    val x = cx + cos(a) * d; val z = cz + sin(a) * d
                    if (!spotOk(x, z) || !free(x, z, MIN_GAP)) continue
                    add(x, z, pinePick(main), 0.9f + rf.nextFloat() * 0.4f); placed++
                }
                groves++
            }
            var lp = 0; ft = 0
            while (lp < LONE_PINES && ft < 20000) {   // single pines standing in the fields
                ft++
                val x = (rf.nextFloat() * 2f - 1f) * MapData.LAND_HALF_X; val z = (rf.nextFloat() * 2f - 1f) * MapData.LAND_HALF_Z
                if (!spotOk(x, z) || !free(x, z, 14f)) continue
                add(x, z, pinePick(-1), 0.9f + rf.nextFloat() * 0.45f); lp++
            }
        }
        val n = xs.size
        treeCount = n
        tx = FloatArray(n); ty = FloatArray(n); tz = FloatArray(n); tyaw = FloatArray(n); tscl = FloatArray(n); tph = FloatArray(n); tvar = IntArray(n)
        for (i in 0 until n) {
            tx[i] = xs[i]; tz[i] = zs[i]; ty[i] = map.meshY(xs[i], zs[i]) - 0.06f
            tyaw[i] = yw[i]; tscl[i] = sc[i]; tph[i] = ph[i]; tvar[i] = vr[i]
        }
        // spatial cells for the per-frame lookup
        val lists = Array(GN * GN) { ArrayList<Int>() }
        for (i in 0 until n) {
            val cx = ((tx[i] + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val cz = ((tz[i] + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
            lists[cz * GN + cx].add(i)
        }
        cells = Array(GN * GN) { k -> if (lists[k].isEmpty()) null else lists[k].toIntArray() }
        // v63: tree trunks are SOLID (before, you walked straight through every tree). Radius = the drawn trunk radius of the type x tree scale (pine: 0.25 m), at least 0.22 m.
        val cr = FloatArray(n) { i ->
            val tc = TYPES[(tvar[i] / 2).coerceIn(0, TYPES.size - 1)]
            when (tc.kind) {
                1 -> 0.72f * tscl[i]   // v64 boulder: solid, the cone base is 0.9 m, the visible mass about 0.75 m
                2 -> 0.42f * tscl[i]   // v64 shrub: the thick core stops you, the outer leaves you brush through
                else -> max(0.22f, (if (tc.pine) 0.25f else tc.r) * tscl[i])
            }
        }
        map.setCircleColliders(tx.copyOf(), tz.copyOf(), cr)
    }

    // ------------------------------------------------------------------ GL
    private fun makeTex(pine: Boolean): Int = makeTreeTex(pine)

    private fun meshVao(verts: FloatArray, idx: IntArray, inst: Int): Int = meshVaoTop(verts, idx, inst)

    /** call from onSurfaceCreated (GL thread); safe to call again after the GL context was lost */
    fun initGl() {
        gl.clear()
        leafTex = makeTex(false); needleTex = makeTex(true)
        instBuf = ByteBuffer.allocateDirect(MAXI * 32).order(ByteOrder.nativeOrder())
        instData = Array(variants.size) { FloatArray(MAXI * 8) }
        instCnt = IntArray(variants.size)
        for (v in variants) {
            val ib = IntArray(1); GL.glGenBuffers(1, ib, 0)
            GL.glBindBuffer(GL.GL_ARRAY_BUFFER, ib[0])
            GL.glBufferData(GL.GL_ARRAY_BUFFER, MAXI * 32, ByteBuffer.allocateDirect(MAXI * 32).order(ByteOrder.nativeOrder()), GL.GL_DYNAMIC_DRAW)
            val bv = meshVao(v.bark, v.barkIdx, ib[0])
            val lv = if (v.leafIdx.isNotEmpty()) meshVao(v.leaf, v.leafIdx, ib[0]) else 0
            gl.add(GlVar(bv, v.barkIdx.size, lv, v.leafIdx.size, ib[0]))
        }
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
        glReady = true
    }

    /**
     * Draw every tree within [range] m of the camera (cx, cz) that is not behind it (fx, fz = horizontal view direction).
     * The caller sets uTreeOn = 1 and the wind uniforms before; texture unit 0 is used for the leaf cards.
     */
    fun draw(uMode: Int, cx: Float, cz: Float, fx: Float, fz: Float, range: Float) {
        if (!glReady || treeCount == 0) return
        java.util.Arrays.fill(instCnt, 0)
        val gx0 = ((cx - range + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gx1 = ((cx + range + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
        val gz0 = ((cz - range + 2560f) / CELL).toInt().coerceIn(0, GN - 1); val gz1 = ((cz + range + 2560f) / CELL).toInt().coerceIn(0, GN - 1)
        val r2 = range * range
        val fl = sqrt(fx * fx + fz * fz); val useDir = fl > 0.35f
        val ux = if (useDir) fx / fl else 0f; val uz = if (useDir) fz / fl else 0f
        for (gz in gz0..gz1) for (gx in gx0..gx1) {
            val l = cells[gz * GN + gx] ?: continue
            for (i in l) {
                val dx = tx[i] - cx; val dz = tz[i] - cz
                val d2 = dx * dx + dz * dz
                if (d2 > r2) continue
                if (useDir && d2 > 400f && dx * ux + dz * uz < -14f) continue
                // v169 SPEED: on foot (range < 1000) trees far outside the screen sides are not sent to the GPU at all: further than 30 m, more than ~75 deg off the view direction
                if (useDir && range < 1000f && d2 > 900f) { val dd = dx * ux + dz * uz; if (dd < 0f || dd * dd < 0.0670f * d2) continue }
                // v107: far pines use the light copy; from the plane (range 2200 m) the far ones are also thinned (every 2nd beyond 500 m, every 4th beyond 1000 m)
                val tv = tvar[i]; val lv = liteOf[tv]; var v = tv
                if (lv >= 0 && d2 > LOD_R2) {
                    if (variants[tv].pine && d2 > FAR_R2 && ((i and 1) != 0 || (d2 > VFAR_R2 && (i and 3) != 0))) continue
                    v = lv
                }
                val c = instCnt[v]
                if (c >= MAXI) continue
                val a = instData[v]; val o = c * 8
                a[o] = tx[i]; a[o + 1] = ty[i]; a[o + 2] = tz[i]; a[o + 3] = tyaw[i]; a[o + 4] = tscl[i]; a[o + 5] = tph[i]; a[o + 6] = 0f; a[o + 7] = 0f
                instCnt[v] = c + 1
            }
        }
        val bb = instBuf ?: return
        for (v in variants.indices) {
            val c = instCnt[v]; if (c == 0) continue
            bb.clear(); bb.asFloatBuffer().put(instData[v], 0, c * 8)
            GL.glBindBuffer(GL.GL_ARRAY_BUFFER, gl[v].inst)
            GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, c * 32, bb)
        }
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
        // bark + branches (vertex colour)
        GL.glUniform1i(uMode, 8)
        for (v in variants.indices) {
            val c = instCnt[v]; if (c == 0) continue
            GL.glBindVertexArray(gl[v].barkVao); GL.glDrawElementsInstanced(GL.GL_TRIANGLES, gl[v].barkCnt, GL.GL_UNSIGNED_INT, 0, c)
        }
        // leaves: alpha-tested cards
        GL.glUniform1i(uMode, 7); GL.glActiveTexture(GL.GL_TEXTURE0)
        for (pass in 0..1) {
            GL.glBindTexture(GL.GL_TEXTURE_2D, if (pass == 0) leafTex else needleTex)
            for (v in variants.indices) {
                if (variants[v].pine != (pass == 1)) continue
                val c = instCnt[v]; if (c == 0 || gl[v].leafVao == 0) continue
                GL.glBindVertexArray(gl[v].leafVao); GL.glDrawElementsInstanced(GL.GL_TRIANGLES, gl[v].leafCnt, GL.GL_UNSIGNED_INT, 0, c)
            }
        }
        GL.glBindVertexArray(0)
    }
}

// ====================================================================================================================
//  WEATHER: sunny -> rain -> storm -> rain -> sunny ... (automatic). Wind / rain / cloud follow the targets smoothly.
// ====================================================================================================================
class WeatherSystem {
    /** 0.4 = light breeze, 0.8 rain, 1.7 storm */
    var wind = 0.4f; private set
    /** 0 = none, 1 = rain, 1.7 = storm rain */
    var rain = 0f; private set
    /** 0 = clear sun, 1 = black storm sky */
    var cloud = 0f; private set
    var wet = 0f; private set
    /** v57: 0..1 water standing in puddles / hollows. Fills while it rains (a storm faster), dries out slowly in the sun. */
    var pud = 0f; private set
    var flash = 0f; private set
    var time = 0f; private set
    var skyR = 0.74f; private set
    var skyG = 0.84f; private set
    var skyB = 0.93f; private set

    // duration (s), wind, rain, cloud
    private val PH = arrayOf(
        floatArrayOf(170f, 0.4f, 0f, 0f),     // sunshine
        floatArrayOf(120f, 0.8f, 1f, 0.7f),   // rain
        floatArrayOf(95f, 1.7f, 1.7f, 1f),    // storm (strong wind + lightning)
        floatArrayOf(45f, 0.8f, 1f, 0.7f),    // rain easing
        floatArrayOf(150f, 0.5f, 0f, 0.1f)    // sun again
    )
    private var phase = 0; private var phaseT = 0f
    private var nextFlash = 5f; private var pulse2 = -1f
    private val rnd = Random(91)

    val sunDim: Float get() = 0.82f * cloud
    val hemiDim: Float get() = 0.35f * cloud
    /** multiplier of the fog distance on the ground (rain / storm shorten the view) */
    val fogMul: Float get() = 1f - 0.55f * cloud

    fun update(dt: Float) {
        time += dt; phaseT += dt
        if (phaseT > PH[phase][0]) { phaseT = 0f; phase = (phase + 1) % PH.size }
        val p = PH[phase]; val k = min(1f, dt * 0.35f)
        wind += (p[1] - wind) * k; rain += (p[2] - rain) * k; cloud += (p[3] - cloud) * k
        wet += dt * (0.18f * min(rain, 1.2f) - (if (rain < 0.1f) 0.025f * (1f - cloud) else 0f) - 0.004f)
        wet = wet.coerceIn(0f, 1f)
        pud += dt * (0.012f * min(rain, 1.7f) - (if (rain < 0.1f) 0.0035f * (1f - 0.5f * cloud) else 0f))
        pud = pud.coerceIn(0f, 1f)
        if (rain > 1.3f) {
            nextFlash -= dt
            if (nextFlash <= 0f) { flash = 1f; nextFlash = 3f + rnd.nextFloat() * 9f; pulse2 = 0.16f }
        }
        if (pulse2 > 0f) { pulse2 -= dt; if (pulse2 <= 0f) flash = max(flash, 0.8f) }
        flash *= exp(-dt * 9f)
        val c = cloud * 0.85f
        var r = 0.74f + (0.27f - 0.74f) * c; var g = 0.84f + (0.30f - 0.84f) * c; var b = 0.93f + (0.35f - 0.93f) * c
        val f = min(1f, flash) * 0.8f
        r += (0.87f - r) * f; g += (0.91f - g) * f; b += (1.0f - b) * f
        skyR = r; skyG = g; skyB = b
    }
}

// ====================================================================================================================
//  RAIN: thin lines in a box around the camera.
// ====================================================================================================================
class RainFx {
    private val N = 1500
    private val p = FloatArray(N * 3)
    private val ln = FloatArray(N * 6)
    private var vbo = 0
    var vao = 0; private set
    var vertexCount = 0; private set
    private var bb: ByteBuffer? = null
    private val rnd = Random(5)
    private var seeded = false

    fun init() {
        val v = IntArray(1); GL.glGenVertexArrays(1, v, 0); vao = v[0]; GL.glBindVertexArray(vao)
        val b = IntArray(1); GL.glGenBuffers(1, b, 0); vbo = b[0]
        bb = ByteBuffer.allocateDirect(N * 24).order(ByteOrder.nativeOrder())
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, vbo); GL.glBufferData(GL.GL_ARRAY_BUFFER, N * 24, bb, GL.GL_DYNAMIC_DRAW)
        GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, 12, 0)
        GL.glBindVertexArray(0)
    }

    /** [map] (optional): drops that are under a roof are not drawn, so it never rains inside a house (v53). */
    fun update(cx: Float, cy: Float, cz: Float, dt: Float, wind: Float, rain: Float, map: MapData? = null) {
        val half = 22f; val hgt = 26f
        if (!seeded) { for (i in 0 until N) { p[i * 3] = cx + (rnd.nextFloat() * 2f - 1f) * half; p[i * 3 + 1] = cy + rnd.nextFloat() * hgt - 6f; p[i * 3 + 2] = cz + (rnd.nextFloat() * 2f - 1f) * half }; seeded = true }
        val n = (N * min(1f, rain)).toInt()
        val vx = 2f + wind * 3.5f; val vy = -24f - rain * 5f
        map?.rainPrepare(cx, cz, half + 4f)
        var m = 0   // drops actually drawn
        for (i in 0 until n) {
            var x = p[i * 3] + vx * dt; var y = p[i * 3 + 1] + vy * dt; var z = p[i * 3 + 2]
            var dx = x - cx; dx -= 2f * half * floor((dx + half) / (2f * half)); x = cx + dx
            var dz = z - cz; dz -= 2f * half * floor((dz + half) / (2f * half)); z = cz + dz
            var dy = y - (cy - 6f); dy -= hgt * floor(dy / hgt); y = cy - 6f + dy
            p[i * 3] = x; p[i * 3 + 1] = y; p[i * 3 + 2] = z
            if (map != null && map.roofOver(x, y, z)) continue   // under a roof: no rain here
            val o = m * 6; m++
            ln[o] = x; ln[o + 1] = y; ln[o + 2] = z
            ln[o + 3] = x - vx * 0.03f; ln[o + 4] = y - vy * 0.03f; ln[o + 5] = z
        }
        vertexCount = m * 2
        val buf = bb ?: return
        if (m > 0) {
            buf.clear(); buf.asFloatBuffer().put(ln, 0, m * 6)
            GL.glBindBuffer(GL.GL_ARRAY_BUFFER, vbo); GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, m * 24, buf); GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
        }
    }
}

// ====================================================================================================================
//  LOBBY FOREST: the SAME tree / pine / bush models as the match map (buildVariant + leaf-card textures), drawn instanced
//  behind the lobby character. Own small shader (golden-hour light + fog like LobbyScene3D), gentle wind sway.
//  spot = [x, y, z, yaw, scale, phase, type, shape]   (y is relative to the lobby feet level; type = index of TREE_TYPES)
// ====================================================================================================================
class LobbyForest {
    private class Grp(val barkVao: Int, val barkCnt: Int, val leafVao: Int, val leafCnt: Int, val pine: Boolean, val count: Int)

    private val groups = ArrayList<Grp>()
    private var prog = 0
    private var uVP = 0; private var uT = 0; private var uW = 0; private var uOff = 0; private var uEye = 0; private var uTex = 0; private var uLeaf = 0
    private var leafTex = 0; private var needleTex = 0
    private var ready = false

    private fun compile(type: Int, src: String): Int {
        val s = GL.glCreateShader(type); GL.glShaderSource(s, src); GL.glCompileShader(s)
        val ok = IntArray(1); GL.glGetShaderiv(s, GL.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) { android.util.Log.e("LobbyForest", GL.glGetShaderInfoLog(s)); return 0 }
        return s
    }

    fun init(spots: List<FloatArray>) {
        ready = false; groups.clear()
        val v = compile(GL.GL_VERTEX_SHADER, VS); val f = compile(GL.GL_FRAGMENT_SHADER, FS)
        if (v == 0 || f == 0) return
        prog = GL.glCreateProgram(); GL.glAttachShader(prog, v); GL.glAttachShader(prog, f); GL.glLinkProgram(prog)
        val ok = IntArray(1); GL.glGetProgramiv(prog, GL.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) { android.util.Log.e("LobbyForest", GL.glGetProgramInfoLog(prog)); prog = 0; return }
        uVP = GL.glGetUniformLocation(prog, "uVP"); uT = GL.glGetUniformLocation(prog, "uT"); uW = GL.glGetUniformLocation(prog, "uW")
        uOff = GL.glGetUniformLocation(prog, "uOffY"); uEye = GL.glGetUniformLocation(prog, "uEye")
        uTex = GL.glGetUniformLocation(prog, "uTex"); uLeaf = GL.glGetUniformLocation(prog, "uLeaf")
        leafTex = makeTreeTex(false); needleTex = makeTreeTex(true)

        // group the spots by (type, shape) so each model is built once and drawn with one instanced call
        val byKey = LinkedHashMap<Int, ArrayList<FloatArray>>()
        for (s in spots) byKey.getOrPut(s[6].toInt() * 2 + (s[7].toInt() and 1)) { ArrayList() }.add(s)
        for ((key, list) in byKey) {
            val type = key / 2; val shape = key % 2
            val tc = TREE_TYPES[type.coerceIn(0, TREE_TYPES.size - 1)]
            val va = try { buildVariant(type, tc, 1000 + type * 97 + shape * 31) } catch (e: Exception) { continue }
            val data = FloatArray(list.size * 8)
            for ((i, s) in list.withIndex()) {
                val o = i * 8
                data[o] = s[0]; data[o + 1] = s[1]; data[o + 2] = s[2]; data[o + 3] = s[3]
                data[o + 4] = s[4]; data[o + 5] = s[5]; data[o + 6] = 0f; data[o + 7] = 0f
            }
            val ib = IntArray(1); GL.glGenBuffers(1, ib, 0)
            val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()); bb.asFloatBuffer().put(data)
            GL.glBindBuffer(GL.GL_ARRAY_BUFFER, ib[0]); GL.glBufferData(GL.GL_ARRAY_BUFFER, data.size * 4, bb, GL.GL_STATIC_DRAW)
            val bv = meshVaoTop(va.bark, va.barkIdx, ib[0])
            val lv = if (va.leafIdx.isNotEmpty()) meshVaoTop(va.leaf, va.leafIdx, ib[0]) else 0
            groups.add(Grp(bv, va.barkIdx.size, lv, va.leafIdx.size, va.pine, list.size))
        }
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, 0)
        ready = groups.isNotEmpty()
    }

    fun draw(vp: FloatArray, ex: Float, ey: Float, ez: Float, feetY: Float, time: Float) {
        if (!ready || prog == 0) return
        GL.glEnable(GL.GL_DEPTH_TEST); GL.glDepthMask(true); GL.glDisable(GL.GL_CULL_FACE); GL.glDisable(GL.GL_BLEND)
        GL.glUseProgram(prog)
        GL.glUniformMatrix4fv(uVP, 1, false, vp, 0)
        GL.glUniform1f(uT, time); GL.glUniform1f(uW, 0.5f); GL.glUniform1f(uOff, feetY)
        GL.glUniform3f(uEye, ex, ey, ez); GL.glUniform1i(uTex, 0)
        GL.glActiveTexture(GL.GL_TEXTURE0)
        // bark + branches (vertex colour)
        GL.glUniform1i(uLeaf, 0)
        for (g in groups) { GL.glBindVertexArray(g.barkVao); GL.glDrawElementsInstanced(GL.GL_TRIANGLES, g.barkCnt, GL.GL_UNSIGNED_INT, 0, g.count) }
        // leaf cards (alpha tested)
        GL.glUniform1i(uLeaf, 1)
        for (pass in 0..1) {
            GL.glBindTexture(GL.GL_TEXTURE_2D, if (pass == 0) leafTex else needleTex)
            for (g in groups) {
                if (g.pine != (pass == 1) || g.leafVao == 0) continue
                GL.glBindVertexArray(g.leafVao); GL.glDrawElementsInstanced(GL.GL_TRIANGLES, g.leafCnt, GL.GL_UNSIGNED_INT, 0, g.count)
            }
        }
        GL.glBindVertexArray(0); GL.glBindTexture(GL.GL_TEXTURE_2D, 0)
    }

    companion object {
        private const val VS = """#version 300 es
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec2 aUV; layout(location=3) in vec3 aCol;
layout(location=4) in float aFlex; layout(location=5) in vec4 iPos; layout(location=6) in vec4 iPar;
uniform mat4 uVP; uniform vec3 uEye; uniform float uT; uniform float uW; uniform float uOffY;
out vec3 vN; out vec2 vUV; out vec3 vCol; out float vD; out vec3 vW;
void main(){
  float cy=cos(iPos.w), sy=sin(iPos.w);
  vec3 lp=aPos*iPar.x;
  vec3 rel=vec3(cy*lp.x+sy*lp.z, lp.y, -sy*lp.x+cy*lp.z);
  float hh=max(rel.y,0.0);
  float gust=0.65+0.35*sin(uT*0.7+iPar.y*0.3)+0.25*sin(uT*1.9+1.0);
  float k=(hh*hh*0.009+length(rel.xz)*0.05*min(hh,1.0))*uW*gust;
  vec3 sw=vec3(k*0.55+sin(uT*1.4+rel.y*0.35+iPar.y)*k*0.35, 0.0, sin(uT*1.1+rel.x*0.4+iPar.y)*k*0.25);
  float fl=aFlex*uW*0.12*(0.4+gust);
  sw+=vec3(sin(uT*7.0+rel.x*3.0+rel.y), cos(uT*6.0+rel.z*4.0), sin(uT*8.0+rel.y*5.0))*fl;
  vec4 w=vec4(iPos.xyz+vec3(0.0,uOffY,0.0)+rel+sw,1.0);
  vN=normalize(vec3(cy*aNor.x+sy*aNor.z, aNor.y, -sy*aNor.x+cy*aNor.z));
  vUV=aUV; vCol=aCol; vD=distance(w.xyz,uEye); vW=w.xyz;
  gl_Position=uVP*w;
}"""
        private const val FS = """#version 300 es
precision highp float;
in vec3 vN; in vec2 vUV; in vec3 vCol; in float vD; in vec3 vW;
uniform sampler2D uTex; uniform int uLeaf;
out vec4 o;
const vec3 SUN = normalize(vec3(-0.52, 0.34, -0.78));
void main(){
  vec3 base;
  if(uLeaf==1){
    vec4 tx = texture(uTex, vUV);
    if(tx.a < 0.5) discard;
    base = clamp(vCol * tx.rgb * 1.12, 0.0, 1.0);
  } else base = vCol;
  vec3 n = normalize(vN);
  if(!gl_FrontFacing) n = -n;
  float diff = max(dot(n, SUN), 0.0) * 0.85 + max(dot(-n, SUN), 0.0) * 0.30;
  vec3 hemi = mix(vec3(0.24, 0.22, 0.20), vec3(0.48, 0.60, 0.85), 0.5 + 0.5 * n.y);
  vec3 sunC = vec3(1.0, 0.86, 0.66);
  float ao = (uLeaf==1) ? mix(0.80, 1.0, clamp((vW.y + 2.0) / 9.0, 0.0, 1.0)) : 1.0;
  vec3 lit = base * (hemi * 0.72 + sunC * diff * 0.95) * ao;
  float fog = smoothstep(26.0, 88.0, vD);
  vec3 col = mix(lit, vec3(0.68, 0.52, 0.46), fog * 0.82);
  col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
  o = vec4(clamp(col, 0.0, 1.0), 1.0);
}"""
    }
}
