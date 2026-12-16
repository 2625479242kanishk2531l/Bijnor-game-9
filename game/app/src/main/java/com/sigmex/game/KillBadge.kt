package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.os.SystemClock

/** v118: kill logo - slams in big with a flash, holds, then fades. Counts up with every kill of the match. */
class KillBadge(private val ctx: Context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val logo: Bitmap? by lazy { try { ctx.assets.open("ui/kill_logo.png").use { BitmapFactory.decodeStream(it) } } catch (_: Throwable) { null } }
    private var seen = -1
    private var start = -10000L

    private fun title(n: Int) = when (n) { 1 -> "KILL"; 2 -> "DOUBLE KILL"; 3 -> "TRIPLE KILL"; 4 -> "QUADRA KILL"; 5 -> "PENTA KILL"; else -> "$n KILLS" }

    fun draw(c: Canvas, w: Float, h: Float, kills: Int, victim: String) {
        val now = SystemClock.uptimeMillis()
        if (seen >= 0 && kills > seen) start = now
        if (kills < seen) start = -10000L
        seen = kills
        val t = (now - start) / 1000f
        if (t > 2.2f) return
        val hit = (t / 0.16f).coerceIn(0f, 1f)
        val scale = 1f + 1.2f * (1f - hit) * (1f - hit)
        val a = (255 * minOf(1f, t / 0.06f, (2.2f - t) / 0.4f)).toInt().coerceIn(0, 255)
        val cx = w / 2; val cy = h * 0.27f; val s = h * 0.22f
        c.save(); c.scale(scale, scale, cx, cy)
        // red flash behind the logo at the moment of the kill
        if (t < 0.35f) { p.color = Color.argb((170 * (1f - t / 0.35f)).toInt().coerceIn(0, 255), 255, 40, 30); c.drawCircle(cx, cy, s * (0.35f + t), p) }
        p.color = Color.WHITE; p.alpha = a
        logo?.let { val lw = s * it.width / it.height; c.drawBitmap(it, null, RectF(cx - lw / 2, cy - s / 2, cx + lw / 2, cy + s / 2), p) }
        p.typeface = Ui.FONT_BOLD; p.textAlign = Paint.Align.CENTER; p.textSize = h * 0.055f
        val ty = cy + s * 0.55f
        p.style = Paint.Style.STROKE; p.strokeWidth = h * 0.01f; p.color = Color.argb(a, 90, 0, 0); c.drawText(title(kills), cx, ty, p)
        p.style = Paint.Style.FILL; p.color = Color.argb(a, 255, 255, 255); c.drawText(title(kills), cx, ty, p)
        if (victim.isNotEmpty()) {
            p.color = Color.argb(a * 3 / 4, 70, 5, 5); c.drawRect(cx - s, ty + h * 0.012f, cx + s, ty + h * 0.062f, p)
            p.textSize = h * 0.033f; p.color = Color.argb(a, 255, 255, 255); c.drawText(victim, cx, ty + h * 0.049f, p)
        }
        p.textSize = h * 0.032f; p.color = Color.argb(a, 255, 200, 30); c.drawText("+10 COINS", cx, ty + h * 0.1f, p)
        c.restore()
    }
}
