package com.sigmex.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * v158: the glossy "game UI" bar used everywhere a line / slider / progress bar is shown:
 * silver rounded plate with a soft drop shadow, dark inner groove, glossy coloured fill and (optional) round glass knob with a white ring.
 */
object GlossBar {
    const val BLUE = 0xFF1FB2F2.toInt()
    const val GREEN = 0xFF72C94A.toInt()
    const val RED = 0xFFF2453A.toInt()
    const val MAGENTA = 0xFFE838E8.toInt()
    const val ORANGE = 0xFFFFA90A.toInt()
    val PALETTE = intArrayOf(BLUE, GREEN, RED, MAGENTA, ORANGE)

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rf = RectF()

    private fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.argb(
            255,
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
        )
    }

    /**
     * @param l,r  horizontal extent of the whole plate; [cy] vertical centre; [h] plate height (px)
     * @param frac 0..1 fill
     * @param knob draw the round knob at the end of the fill (sliders); progress bars pass false
     */
    fun draw(c: Canvas, l: Float, r: Float, cy: Float, h: Float, frac: Float, color: Int, d: Float, knob: Boolean) {
        val f = frac.coerceIn(0f, 1f)
        val t = cy - h / 2f; val b = cy + h / 2f
        val rad = h / 2f
        p.style = Paint.Style.FILL; p.shader = null; p.clearShadowLayer()

        // drop shadow of the plate
        p.color = 0x33000000
        rf.set(l, t + h * 0.14f, r, b + h * 0.14f); c.drawRoundRect(rf, rad, rad, p)

        // silver plate
        rf.set(l, t, r, b)
        p.shader = LinearGradient(0f, t, 0f, b, intArrayOf(0xFFFFFFFF.toInt(), 0xFFE9EAEC.toInt(), 0xFFC4C6CA.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(rf, rad, rad, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, d * 0.8f); p.color = 0xFFB5B7BC.toInt()
        c.drawRoundRect(rf, rad, rad, p); p.style = Paint.Style.FILL

        // dark groove
        val inset = h * 0.20f
        val gl = l + inset; val gr = r - inset; val gt = t + inset; val gb = b - inset
        val gh = gb - gt; val gRad = gh / 2f
        rf.set(gl, gt, gr, gb)
        p.shader = LinearGradient(0f, gt, 0f, gb, intArrayOf(0xFF2B2B2F.toInt(), 0xFF4A4A50.toInt(), 0xFF56565C.toInt()), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(rf, gRad, gRad, p); p.shader = null

        // coloured fill
        val fillR = gl + (gr - gl) * f
        if (fillR - gl > 1f) {
            val fr = maxOf(fillR, gl + gh)   // never narrower than a round cap
            rf.set(gl, gt, if (f >= 0.999f) gr else minOf(fr, gr), gb)
            val hi = mix(color, Color.WHITE, 0.45f); val lo = mix(color, Color.BLACK, 0.22f)
            p.shader = LinearGradient(0f, gt, 0f, gb, intArrayOf(hi, color, lo), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            c.drawRoundRect(rf, gRad, gRad, p); p.shader = null
            // glossy highlight strip
            val sh = RectF(rf.left + gh * 0.35f, rf.top + gh * 0.12f, rf.right - gh * 0.35f, rf.top + gh * 0.42f)
            if (sh.width() > 2f) { p.color = 0x59FFFFFF; c.drawRoundRect(sh, gh * 0.15f, gh * 0.15f, p) }
        }

        if (knob) {
            val kr = h * 0.62f
            val kx = gl + (gr - gl) * f
            // knob shadow
            p.color = 0x40000000; c.drawCircle(kx, cy + kr * 0.16f, kr, p)
            // white / silver ring
            p.shader = RadialGradient(kx - kr * 0.3f, cy - kr * 0.4f, kr * 1.5f, intArrayOf(0xFFFFFFFF.toInt(), 0xFFE6E7EA.toInt(), 0xFFB8BABF.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(kx, cy, kr, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, d * 0.8f); p.color = 0xFFAAACB2.toInt(); c.drawCircle(kx, cy, kr, p); p.style = Paint.Style.FILL
            // coloured glass bead
            val br = kr * 0.66f
            p.shader = RadialGradient(kx - br * 0.3f, cy - br * 0.4f, br * 1.6f, intArrayOf(mix(color, Color.WHITE, 0.55f), color, mix(color, Color.BLACK, 0.30f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(kx, cy, br, p); p.shader = null
            p.color = 0x99FFFFFF.toInt(); rf.set(kx - br * 0.55f, cy - br * 0.78f, kx + br * 0.15f, cy - br * 0.30f); c.drawOval(rf, p)
        }
    }
}
