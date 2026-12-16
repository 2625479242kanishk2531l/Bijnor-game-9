package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.view.MotionEvent

/** v117 BACKPACK screen. Layout units are those of the reference video (523 x 239). */
class BagPanel(private val ctx: Context, private val r: GameRenderer) {
    private class Hit(val rc: RectF, val kind: Int, val sub: Int, val slot: Int = -1)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hits = ArrayList<Hit>()
    private var u = 1f; private var w = 0f; private var h = 0f
    private var scroll = 0f; private var maxScroll = 0f
    private var sel: Hit? = null; private var down: Hit? = null
    private var pid = -1; private var dx = 0f; private var dy = 0f; private var x = 0f; private var y = 0f
    private var drag = false; private var scrolling = false
    private val gold = 0xFFFFC81E.toInt()

    private fun rc(l: Float, t: Float, rr: Float, b: Float) = RectF(l * u, t * u, rr * u, b * u)
    private fun box(c: Canvas, q: RectF, col: Int, line: Int = 0) {
        p.style = Paint.Style.FILL; p.color = col; c.drawRect(q, p)
        if (line != 0) { p.style = Paint.Style.STROKE; p.strokeWidth = u; p.color = line; c.drawRect(q, p); p.style = Paint.Style.FILL }
    }
    private fun text(c: Canvas, s: String, tx: Float, ty: Float, size: Float, col: Int = Color.WHITE, al: Paint.Align = Paint.Align.LEFT) {
        p.style = Paint.Style.FILL; p.typeface = Ui.FONT_BOLD; p.textSize = size * u; p.color = col; p.textAlign = al; c.drawText(s, tx * u, ty * u, p)
    }
    private fun name(kind: Int, sub: Int) = when (kind) {
        BagKind.AMMO -> AmmoInfo.NAMES[sub] + " Ammo"; BagKind.MEDKIT -> "Med Kit"; BagKind.BANDAGE -> "Bandage"; BagKind.SHROOM -> "Mushroom"
        BagKind.GRENADE -> "Grenade"; BagKind.SCOPE, BagKind.ATTACHED -> "Scope"; BagKind.VEST -> "Vest"; BagKind.HELM -> "Helmet"; BagKind.BARREL -> "Oil Barrel"
        else -> "Weapon"
    }
    private fun info(kind: Int) = when (kind) {
        BagKind.AMMO -> "Ammo for guns of this type"; BagKind.MEDKIT -> "Restores HP"; BagKind.BANDAGE -> "Stops bleeding and heals"
        BagKind.SHROOM -> "Restores EP"; BagKind.GRENADE -> "Throwable explosive"; BagKind.SCOPE, BagKind.ATTACHED -> "Drag onto a gun. One scope per gun"
        BagKind.BARREL -> "Wearable oil barrel"; else -> "Drag to the right to drop"
    }
    private val pics = HashMap<String, Bitmap?>()
    /** side view of the real 3D gun model (z = length, y = up), made once per gun */
    private fun gunPic(id: String): Bitmap? = if (pics.containsKey(id)) pics[id] else {
        val made = try {
            val m = GunModel(ctx, id); val v = m.verts; val st = MapData.STRIDE
            var z0 = 1e9f; var z1 = -1e9f; var y0 = 1e9f; var y1 = -1e9f
            for (i in v.indices step st) { y0 = minOf(y0, v[i + 1]); y1 = maxOf(y1, v[i + 1]); z0 = minOf(z0, v[i + 2]); z1 = maxOf(z1, v[i + 2]) }
            val k = 320f / maxOf(z1 - z0, 0.001f)
            val bm = Bitmap.createBitmap(322, ((y1 - y0) * k).toInt().coerceIn(1, 320) + 2, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bm); val q = Paint(); q.style = Paint.Style.FILL_AND_STROKE; q.strokeWidth = 0.7f; val path = Path()
            val order = (0 until m.indices.size / 3).sortedBy { t -> v[m.indices[t * 3] * st] }   // far side first
            for (t in order) {
                path.rewind()
                for (j in 0..2) { val o = m.indices[t * 3 + j] * st; val px = (v[o + 2] - z0) * k + 1; val py = (y1 - v[o + 1]) * k + 1; if (j == 0) path.moveTo(px, py) else path.lineTo(px, py) }
                path.close()
                val n = m.indices[t * 3] * st; val g = (120 + 90 * Math.abs(v[n + 3]) + 40 * maxOf(0f, v[n + 4])).toInt().coerceIn(0, 255)
                q.color = Color.rgb(g, g, g); cv.drawPath(path, q)
            }
            bm
        } catch (_: Throwable) { null }
        pics[id] = made; made
    }
    private fun gunArt(c: Canvas, id: String, area: RectF) {
        val bm = gunPic(id)
        if (bm == null) { HudIcons.draw(c, ctx, "fire", area.centerX(), area.centerY(), area.height()); return }
        val k = minOf(area.width() / bm.width, area.height() / bm.height)
        val hw = bm.width * k / 2; val hh = bm.height * k / 2
        p.color = Color.WHITE; p.isFilterBitmap = true
        c.drawBitmap(bm, null, RectF(area.centerX() - hw, area.centerY() - hh, area.centerX() + hw, area.centerY() + hh), p)
    }
    private fun icon(c: Canvas, kind: Int, cx: Float, cy: Float, s: Float, sub: Int = 0) {
        val n = when (kind) { BagKind.MEDKIT -> "medkit"; BagKind.BANDAGE -> "pill"; BagKind.SHROOM -> "heal"; BagKind.GRENADE -> "grenade"; else -> null }
        if (n != null) { HudIcons.draw(c, ctx, n, cx * u, cy * u, s * u); return }
        val k = s / 20f
        fun q(l: Float, t: Float, rr: Float, b: Float, col: Int, round: Float = 1f) { p.style = Paint.Style.FILL; p.color = col; c.drawRoundRect(rc(cx + l * k, cy + t * k, cx + rr * k, cy + b * k), round * k * u, round * k * u, p) }
        when (kind) {
            BagKind.AMMO -> { val col = intArrayOf(0xFFE0A83A.toInt(), 0xFF35B5C8.toInt(), 0xFFD9483B.toInt())[sub.coerceIn(0, 2)]
                for (i in -1..1) { val l = i * 6f - 2f; q(l, -9f, l + 4f, -1f, 0xFFD8D8D8.toInt(), 2f); q(l, -3f, l + 4f, 9f, col) } }
            BagKind.SCOPE, BagKind.ATTACHED -> { val col = 0xFFD0D4DA.toInt(); q(-10f, -5f, -4f, 4f, col); q(-5f, -3f, 6f, 2f, col); q(5f, -6f, 11f, 5f, col); q(-2f, -7f, 2f, -3f, col); q(-3f, 2f, 3f, 7f, col) }
            BagKind.VEST -> { val col = 0xFF8D9A6B.toInt(); q(-8f, -9f, -3f, 0f, col); q(3f, -9f, 8f, 0f, col); q(-8f, -3f, 8f, 10f, col, 2f) }
            BagKind.HELM -> { val col = 0xFF8D9A6B.toInt(); q(-9f, -8f, 9f, 6f, col, 8f); q(-10f, 2f, 10f, 5f, 0xFF5E6847.toInt()) }
            BagKind.BARREL -> { q(-7f, -10f, 7f, 10f, 0xFFC0392B.toInt(), 3f); q(-8f, -5f, 8f, -3f, 0xFF7E241B.toInt()); q(-8f, 3f, 8f, 5f, 0xFF7E241B.toInt()) }
        }
    }

    private fun gunSlot(c: Canvas, slot: Int, q: RectF, label: String) {
        val g = r.bagGun(slot); val l = q.left / u; val t = q.top / u; val rr = q.right / u; val b = q.bottom / u
        if (g == null) return
        val aim = down?.kind == BagKind.SCOPE && drag && g != null && !g.gun.pistol
        box(c, q, if (g.equipped) 0xCC7A6210.toInt() else 0xAA15171A.toInt(), if (aim || (sel?.kind == BagKind.GUN && sel?.sub == slot)) gold else 0x44FFFFFF)
        text(c, g.gun.name, l + 3, t + 8, 6.5f); text(c, "${g.inMag}/${g.reserve}", rr - 3, t + 8, 6f, Color.WHITE, Paint.Align.RIGHT)
        if (g.scope > 0) { val s = rc(l + 2, b - 13, l + 24, b - 2); box(c, s, 0xCC30243F.toInt(), gold); text(c, "${g.scope}X", l + 13, b - 5, 6f, gold, Paint.Align.CENTER); hits.add(Hit(s, BagKind.ATTACHED, slot, slot)) }
        gunArt(c, g.gun.id, rc(l + 6, t + 10, rr - 6, b - 4))
        hits.add(Hit(q, BagKind.GUN, slot, slot))
    }
    private fun small(c: Canvas, q: RectF, kind: Int, on: Boolean, label: String) {
        if (!on) return
        box(c, q, 0xAA15171A.toInt(), 0x44FFFFFF)
        if (on) { icon(c, kind, q.centerX() / u, q.centerY() / u - 2, 17f); hits.add(Hit(q, kind, 0)) }
        text(c, label, q.centerX() / u, q.bottom / u - 3, 5f, Color.WHITE, Paint.Align.CENTER)
    }

    fun draw(c: Canvas, width: Float, height: Float) {
        w = width; h = height; u = minOf(h / 239f, w / 523f); hits.clear()
        box(c, rc(0f, 0f, 36f, 239f), 0x66000000); box(c, rc(36f, 0f, 328f, 239f), 0xB30D0E10.toInt())   // see-through: the game stays visible
        text(c, "◀", 26f, 122f, 11f)
        text(c, "EQUIPMENT", 120f, 10f, 7f, Color.WHITE, Paint.Align.CENTER)
        small(c, rc(43f, 15f, 86f, 45f), BagKind.VEST, r.vestLvl > 0, if (r.vestLvl > 0) "VEST ${r.vestLvl}" else "VEST")
        small(c, rc(43f, 47f, 86f, 77f), BagKind.HELM, r.helmLvl > 0, "HELMET")
        small(c, rc(43f, 79f, 86f, 109f), BagKind.BARREL, r.barrelOn, "BARREL")
        gunSlot(c, 0, rc(89f, 15f, 200f, 55f), "LONG GUN"); gunSlot(c, 1, rc(89f, 57f, 200f, 96f), "SHORT GUN"); gunSlot(c, 2, rc(89f, 98f, 200f, 138f), "SNIPER")
        small(c, rc(43f, 141f, 86f, 170f), BagKind.GRENADE, r.bagCount(BagKind.GRENADE, 0) > 0, "x${r.bagCount(BagKind.GRENADE, 0)}")
        gunSlot(c, 3, rc(89f, 141f, 143f, 170f), "PISTOL")
        val f = rc(146f, 141f, 200f, 170f)
        if ((0..3).any { r.bagGun(it) != null }) { box(c, f, if (r.bagFists) 0xCC7A6210.toInt() else 0xAA15171A.toInt(), 0x44FFFFFF); HudIcons.draw(c, ctx, "fist", f.centerX(), f.centerY(), 20f * u); hits.add(Hit(f, 0, 4, 4)) }

        text(c, "ITEM", 208f, 10f, 7f); text(c, "%.1f kg".format(r.bagLoadKg), 326f, 10f, 6.5f, Color.WHITE, Paint.Align.RIGHT)
        val items = ArrayList<Pair<Int, Int>>()
        run {
            for (t in 0..2) items.add(BagKind.AMMO to t)
            items.add(BagKind.MEDKIT to 0); items.add(BagKind.BANDAGE to 0); items.add(BagKind.SHROOM to 0); items.add(BagKind.GRENADE to 0)
            for (m in intArrayOf(1, 2, 4, 8)) items.add(BagKind.SCOPE to m)
            items.removeAll { r.bagCount(it.first, it.second) <= 0 }
        }
        maxScroll = maxOf(0f, (items.size + 1) / 2 * 40f - 220f); scroll = scroll.coerceIn(0f, maxScroll)
        if (items.isEmpty()) text(c, "No item here", 267f, 80f, 7f, 0x99FFFFFF.toInt(), Paint.Align.CENTER)
        c.save(); c.clipRect(rc(206f, 15f, 328f, 235f))
        items.forEachIndexed { i, (k, s) ->
            val l = 207f + (i % 2) * 61f; val t = 15f + (i / 2) * 40f - scroll
            val q = rc(l, t, l + 59f, t + 38f); val chosen = sel?.kind == k && sel?.sub == s; val bad = r.bagUseless(k, s)
            box(c, q, 0xAA15171A.toInt(), if (chosen) gold else if (bad) 0xFFE0453A.toInt() else 0x33FFFFFF)
            icon(c, k, l + 30, t + 17, 18f, s); text(c, "${r.bagCount(k, s)}", l + 3, t + 8, 6.5f)
            val use = chosen && (k == BagKind.MEDKIT || k == BagKind.BANDAGE || k == BagKind.SHROOM)
            box(c, rc(l, t + 29, l + 59, t + 38), if (use) gold else 0x66000000)
            text(c, if (use) "USE" else if (k == BagKind.SCOPE) "${s}X Scope" else name(k, s), l + 30, t + 36, 5.5f, if (use) Color.BLACK else if (bad) 0xFFFF6B5E.toInt() else Color.WHITE, Paint.Align.CENTER)
            if (q.top >= 14f * u && q.top < 220f * u) hits.add(Hit(q, k, s))
        }
        c.restore()

        sel?.let { if (it.kind in BagKind.AMMO..BagKind.SCOPE && count(it) <= 0) sel = null }
        sel?.let { s ->
            val g = if (s.kind == BagKind.GUN) r.bagGun(s.sub) else null
            box(c, rc(41f, 178f, 43f, 188f), gold)
            if (g != null) {
                text(c, "${g.gun.name}  [${g.gun.cls.uppercase()}]", 46f, 186f, 7f)
                val bars = listOf("Damage" to g.gun.damage * g.gun.pellets / 220f, "Rate of Fire" to 0.06f / g.gun.delay, "Range" to g.gun.eff / 270f, "Accuracy" to 1f - g.gun.spread * 15f)
                bars.forEachIndexed { i, (n, v) -> val t = 196f + i * 10f; text(c, n, 90f, t, 6f); box(c, rc(90f, t + 2, 196f, t + 3.5f), 0x55FFFFFF); box(c, rc(90f, t + 2, 90f + 106f * v.coerceIn(0.05f, 1f), t + 3.5f), Color.WHITE) }
            } else if (s.kind != BagKind.GUN) { text(c, name(s.kind, s.sub).uppercase(), 46f, 186f, 7f); text(c, info(s.kind), 41f, 198f, 6f, 0xFFDDDDDD.toInt()) }
        }

        val dn = down
        if (drag && dn != null) {
            val n = count(dn)
            if (x > 328f * u) {
                box(c, rc(330f, 0f, w / u, 239f), 0x77D02030)
                if (n > 1) { box(c, rc(442f, 0f, w / u, 239f), 0x55FF8080); text(c, "DROP PART: ${part(n)}", 386f, 205f, 7f, Color.WHITE, Paint.Align.CENTER) }
                text(c, "DROP ALL", if (n > 1) 482f else 420f, 205f, 7f, Color.WHITE, Paint.Align.CENTER)
            }
            val held = if (dn.kind == BagKind.GUN) r.bagGun(dn.sub) else null
            if (held != null) gunArt(c, held.gun.id, RectF(x - 40 * u, y - 14 * u, x + 40 * u, y + 14 * u)) else icon(c, dn.kind, x / u, y / u, 24f, dn.sub)
        } else if (r.bagUselessCount() > 0) {
            p.color = Color.WHITE; c.drawCircle(340f * u, 195f * u, 11f * u, p); text(c, "✕", 340f, 199f, 11f, Color.BLACK, Paint.Align.CENTER)
            text(c, "DROP USELESS", 354f, 198f, 7f)
        }
    }

    private fun count(q: Hit) = if (q.kind in BagKind.AMMO..BagKind.SCOPE) r.bagCount(q.kind, q.sub) else 1
    /** DROP PART amount: finger near the top = almost all, near the bottom = 1 */
    private fun part(n: Int) = (1 + ((1f - y / h) * (n - 1)).toInt()).coerceIn(1, n)

    /** returns true when the backpack must close */
    fun touch(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> if (pid < 0) {
                pid = e.getPointerId(i); dx = e.getX(i); dy = e.getY(i); x = dx; y = dy; drag = false; scrolling = false
                down = hits.firstOrNull { it.rc.contains(x, y) }
            }
            MotionEvent.ACTION_MOVE -> {
                val j = e.findPointerIndex(pid); if (j < 0) return false
                val oy = y; x = e.getX(j); y = e.getY(j)
                val mx = Math.abs(x - dx); val my = Math.abs(y - dy)
                if (!drag && !scrolling && maxOf(mx, my) > 7f * u) {
                    if (dx > 206f * u && dx < 328f * u && my > mx) scrolling = true else drag = (down?.kind ?: 0) != 0
                }
                if (scrolling) scroll += (oy - y) / u
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(i) == pid) {
                pid = -1; x = e.getX(i); y = e.getY(i)
                val q = down; val wasDrag = drag; down = null; drag = false
                if (scrolling) return false
                if (wasDrag && q != null) release(q) else return tap(q)
            }
            MotionEvent.ACTION_CANCEL -> { pid = -1; down = null; drag = false }
        }
        return false
    }
    private fun release(q: Hit) {
        val target = hits.firstOrNull { it.slot in 0..3 && it.rc.contains(x, y) }
        val n = count(q)
        when {
            x > 328f * u -> { r.bagDrop(q.kind, q.sub, if (n > 1 && x < 442f * u) part(n) else n); sel = null }
            q.kind == BagKind.SCOPE && target != null -> r.bagAttach(q.sub, target.slot)
            q.kind == BagKind.ATTACHED && x > 206f * u -> r.bagDetach(q.sub)
        }
    }
    private fun tap(q: Hit?): Boolean {
        val ux = x / u; val uy = y / u
        if (ux in 328f..420f && uy in 180f..210f && r.bagUselessCount() > 0) { r.bagDropUseless(); sel = null; return false }
        if (q == null) return ux < 36f || ux > 328f
        if (q.slot == 4) { r.bagEquip(4); sel = null; return false }
        if (q.kind == BagKind.GUN) r.bagEquip(q.sub)
        val s = sel
        if (s != null && s.kind == q.kind && s.sub == q.sub && (q.kind == BagKind.MEDKIT || q.kind == BagKind.BANDAGE || q.kind == BagKind.SHROOM)) { r.bagUse(q.kind); sel = null; return true }
        sel = q
        return false
    }
}
