package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import org.json.JSONObject

/**
 * Per-item downloads of the store. TEST MODE: the data is still inside the APK, progress is timed from the real size
 * of each item. For real server downloads only [tick] has to be replaced.
 */
object Downloads {
    class Entry(val id: String, val name: String, val bytes: Long)
    private const val SPEED = 400_000.0   // bytes per second in test mode
    private var list: List<Entry>? = null
    private val done = HashSet<String>()
    private val queue = ArrayList<String>()
    private var got = 0.0
    private var last = 0L

    fun all(ctx: Context): List<Entry> {
        list?.let { return it }
        done.addAll(ctx.getSharedPreferences("downloads", 0).getStringSet("done", emptySet()) ?: emptySet())
        val out = ArrayList<Entry>()
        try {
            val j = JSONObject(ctx.assets.open("store/store.json").use { String(it.readBytes()) })
            val total = j.getLong("binSize")   // v112: size of assets/store/store.bin
            val a = j.getJSONArray("items")
            val o = (0 until a.length()).map { a.getJSONObject(it) }
            val starts = o.filter { it.has("idx") }.map { it.getLong("idx") }.sorted()
            for (x in o) {
                val s = x.optLong("idx", -1L)
                val size = if (s < 0) x.optString("thumb").length * 3L / 4 else (starts.firstOrNull { it > s } ?: total) - s
                out.add(Entry(x.getString("id"), x.optString("name", x.getString("id")).uppercase(), size))
            }
            val dir = "models/character"
            val kn = ctx.assets.list(dir).orEmpty().filter { it.startsWith("kn") }
                .sumOf { f -> ctx.assets.open("$dir/$f").use { it.readBytes().size.toLong() } }
            out.add(Entry("char:kanishk", "KANISHK (CHARACTER)", kn))
        } catch (e: Exception) { }
        list = out
        return out
    }

    fun has(ctx: Context, id: String): Boolean { val l = all(ctx); return id in done || l.none { it.id == id } }
    fun queued(id: String) = id in queue
    fun add(ctx: Context, id: String) { if (!has(ctx, id) && id !in queue) { if (queue.isEmpty()) { got = 0.0; last = SystemClock.uptimeMillis() }; queue.add(id) } }
    fun fraction(ctx: Context, id: String): Float {
        if (has(ctx, id)) return 1f
        if (queue.firstOrNull() != id) return 0f
        val e = all(ctx).first { it.id == id }
        return (got / e.bytes.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)
    }
    fun mb(bytes: Long) = String.format("%.2f MB", bytes / 1048576.0)

    /** call from onDraw while something is queued */
    fun tick(ctx: Context) {
        val id = queue.firstOrNull() ?: return
        val now = SystemClock.uptimeMillis()
        got += (now - last).coerceAtMost(100L) / 1000.0 * SPEED
        last = now
        if (got >= all(ctx).first { it.id == id }.bytes) {
            done.add(id); queue.removeAt(0); got = 0.0
            ctx.getSharedPreferences("downloads", 0).edit().putStringSet("done", HashSet(done)).apply()
        }
    }
}

class DownloadCenterView(ctx: Context) : View(ctx) {
    var onClose: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hits = ArrayList<Pair<RectF, () -> Unit>>()
    private var scroll = 0f; private var max = 0f; private var downY = 0f; private var lastY = 0f; private var moved = false

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, al: Paint.Align = Paint.Align.LEFT) {
        p.typeface = Ui.FONT_BOLD; p.textSize = size; p.color = color; p.textAlign = al; c.drawText(s, x, y, p)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        Downloads.tick(context); hits.clear()
        c.drawColor(0xE605070C.toInt())
        val box = RectF(w * 0.14f, h * 0.06f, w * 0.86f, h * 0.94f)
        p.color = 0xFF17141F.toInt(); c.drawRect(box, p)
        val head = 44f * d
        text(c, "DOWNLOAD CENTER", box.left + 16f * d, box.top + 29f * d, 18f * d, Color.WHITE)
        val x = RectF(box.right - head, box.top, box.right, box.top + head)
        text(c, "X", x.centerX(), x.centerY() + 7f * d, 20f * d, Ui.GOLD, Paint.Align.CENTER)
        val all = Downloads.all(context)
        val foot = box.bottom - 48f * d
        val rowH = 50f * d
        val top = box.top + head
        max = (all.size * rowH - (foot - top)).coerceAtLeast(0f); scroll = scroll.coerceIn(0f, max)
        c.save(); c.clipRect(box.left, top, box.right, foot)
        for ((i, e) in all.withIndex()) {
            val y = top + i * rowH - scroll
            if (y + rowH < top || y > foot) continue
            p.color = 0xFF252130.toInt(); c.drawRect(box.left + 8f * d, y + 3f * d, box.right - 8f * d, y + rowH - 3f * d, p)
            val f = Downloads.fraction(context, e.id)
            text(c, e.name, box.left + 20f * d, y + 23f * d, 13f * d, Color.WHITE)
            val bl = box.left + 20f * d; val br = box.right - 150f * d
            p.color = 0xFF44404F.toInt(); c.drawRect(bl, y + 32f * d, br, y + 37f * d, p)
            p.color = Ui.GOLD; c.drawRect(bl, y + 32f * d, bl + (br - bl) * f, y + 37f * d, p)
            val state = if (f >= 1f) "DONE" else if (Downloads.queued(e.id)) "${(f * 100).toInt()}%" else "DOWNLOAD"
            text(c, state, box.right - 20f * d, y + 23f * d, 13f * d, Ui.GOLD, Paint.Align.RIGHT)
            text(c, Downloads.mb(e.bytes), box.right - 20f * d, y + 39f * d, 11f * d, Color.LTGRAY, Paint.Align.RIGHT)
            if (y >= top - rowH / 2 && y + rowH <= foot + rowH / 2) hits.add(RectF(box.right - 140f * d, maxOf(y, top), box.right, minOf(y + rowH, foot)) to { Downloads.add(context, e.id) })
        }
        c.restore()
        val left = all.filter { !Downloads.has(context, it.id) }
        val btn = RectF(box.right - 190f * d, foot + 6f * d, box.right - 10f * d, box.bottom - 6f * d)
        p.color = Ui.GOLD; c.drawRect(btn, p)
        text(c, if (left.isEmpty()) "ALL DOWNLOADED" else "DOWNLOAD ALL", btn.centerX(), btn.centerY() + 5f * d, 13f * d, Ui.INK, Paint.Align.CENTER)
        text(c, "LEFT: " + Downloads.mb(left.sumOf { it.bytes }), box.left + 16f * d, btn.centerY() + 5f * d, 13f * d, Color.WHITE)
        hits.add(btn to { left.forEach { Downloads.add(context, it.id) } })
        hits.add(x to { onClose?.invoke(); Unit })
        if (left.any { Downloads.queued(it.id) }) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downY = e.y; lastY = e.y; moved = false }
            MotionEvent.ACTION_MOVE -> if (moved || Math.abs(e.y - downY) > 8f * resources.displayMetrics.density) { moved = true; scroll = (scroll + lastY - e.y).coerceIn(0f, max); lastY = e.y; invalidate() }
            MotionEvent.ACTION_UP -> if (!moved) { hits.firstOrNull { it.first.contains(e.x, e.y) }?.second?.invoke(); invalidate() }
        }
        return true
    }
}
