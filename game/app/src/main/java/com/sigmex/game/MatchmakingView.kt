package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

/**
 * v162 MATCHMAKING: shown on top of the lobby when START is pressed (Free Fire style): a round timer 00:00, "Matchmaking..." and a CANCEL button.
 * While it is on screen the island map is parsed and the match screen is built + uploaded to the GPU in the background (see MainActivity.startMatchLoading).
 */
class MatchmakingView(ctx: Context) : View(ctx) {
    var onCancel: (() -> Unit)? = null
    private var t0 = 0L
    private var running = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cancelRect = RectF()
    private var cancelDown = false

    fun start() {
        t0 = System.currentTimeMillis(); running = true; cancelDown = false
        visibility = VISIBLE; bringToFront(); invalidate()
    }
    fun stop() { running = false; visibility = GONE }
    fun elapsedMs(): Long = if (running) System.currentTimeMillis() - t0 else 0L

    override fun onDraw(c: Canvas) {
        if (!running) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val ms = System.currentTimeMillis() - t0
        val sec = (ms / 1000L).toInt()
        // soft dark veil so the panel reads on top of the lobby, the character stays visible on the left
        p.style = Paint.Style.FILL; p.shader = null; p.color = 0x55000000
        c.drawRect(0f, 0f, w, h, p)

        val pw = (h * 0.62f).coerceAtMost(w * 0.42f); val ph = h * 0.74f
        val cx = w * 0.60f; val cy = h * 0.50f
        val panel = RectF(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2)
        p.color = 0xB3000000.toInt(); c.drawRoundRect(panel, 10f * d, 10f * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = 0x66FFFFFF; c.drawRoundRect(panel, 10f * d, 10f * d, p)

        // round timer
        val rr = ph * 0.20f; val rcy = panel.top + ph * 0.30f
        p.style = Paint.Style.STROKE; p.strokeWidth = 5f * d; p.strokeCap = Paint.Cap.ROUND
        p.color = 0x44FFFFFF; c.drawCircle(cx, rcy, rr, p)
        val sweep = 90f + ((ms % 2400L) / 2400f) * 360f
        p.color = Color.WHITE
        c.drawArc(RectF(cx - rr, rcy - rr, cx + rr, rcy + rr), sweep, 100f, false, p)
        p.strokeCap = Paint.Cap.BUTT

        p.style = Paint.Style.FILL; p.typeface = Ui.FONT_BOLD; p.textAlign = Paint.Align.CENTER
        p.textSize = rr * 0.62f; p.color = Color.WHITE
        c.drawText(String.format(java.util.Locale.US, "%02d:%02d", sec / 60, sec % 60), cx, rcy + rr * 0.22f, p)

        p.textSize = ph * 0.085f
        c.drawText("Matchmaking...", cx, panel.top + ph * 0.60f, p)

        // CANCEL
        val bw = pw * 0.62f; val bh = ph * 0.15f; val bt = panel.top + ph * 0.72f
        cancelRect.set(cx - bw / 2, bt, cx + bw / 2, bt + bh)
        p.color = if (cancelDown) 0xFFD97A10.toInt() else 0xFFF7941D.toInt()
        c.drawRoundRect(cancelRect, 3f * d, 3f * d, p)
        p.color = Color.WHITE; p.textSize = bh * 0.52f
        c.drawText("CANCEL", cancelRect.centerX(), cancelRect.centerY() + bh * 0.18f, p)
        p.textAlign = Paint.Align.LEFT
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { cancelDown = cancelRect.contains(e.x, e.y); invalidate() }
            MotionEvent.ACTION_UP -> { val hit = cancelDown && cancelRect.contains(e.x, e.y); cancelDown = false; invalidate(); if (hit) onCancel?.invoke() }
            MotionEvent.ACTION_CANCEL -> { cancelDown = false; invalidate() }
        }
        return true   // the lobby underneath gets no touches while matchmaking
    }
}
