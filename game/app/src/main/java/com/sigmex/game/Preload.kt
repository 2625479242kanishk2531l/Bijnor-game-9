package com.sigmex.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.util.concurrent.ConcurrentHashMap

/**
 * v158 FAST MATCH LOADING: everything that is only CPU work (no GL) is prepared in background threads while the player is still in the lobby,
 * so pressing START only has to upload to the GPU:
 *  - TreeSystem (tree models + placement) - built once per map and reused by every match
 *  - gun models, plane model, parachute model - parsed once, immutable, reused
 *  - decoded ground / gun / parachute textures - taken (once) by GameRenderer instead of decoding the JPEGs on the GL thread
 * Every getter falls back to the old behaviour (load it right there) if the preload did not run or failed.
 */
object Preload {
    private val bmps = ConcurrentHashMap<String, Bitmap>()
    private val guns = ConcurrentHashMap<String, GunModel>()
    @Volatile private var plane: PlaneModel? = null
    @Volatile private var chute: ParachuteModel? = null
    @Volatile private var trees: TreeSystem? = null
    @Volatile private var treesMap: MapData? = null
    private val workers = ArrayList<Thread>()
    private val tids = java.util.concurrent.ConcurrentLinkedQueue<Int>()
    @Volatile private var startedFor: MapData? = null

    private fun spawn(name: String, body: () -> Unit) {
        val t = Thread {
            try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_LESS_FAVORABLE); tids.add(android.os.Process.myTid()) } catch (e: Throwable) { }
            try { body() } catch (e: Throwable) { android.util.Log.w("Preload", name + ": " + e) }
        }
        t.name = "preload-$name"
        synchronized(workers) { workers.add(t) }
        t.start()
    }

    /** start the background work for [map] (safe to call more than once) */
    fun start(ctx: Context, map: MapData) {
        val app = ctx.applicationContext
        synchronized(this) {
            if (startedFor === map) return
            startedFor = map
        }
        spawn("trees") {
            val ts = TreeSystem(map)
            trees = ts; treesMap = map
        }
        spawn("guns") {
            for (g in Weapons.ALL) {
                val m = try { gun(app, g.id) } catch (e: Throwable) { null } ?: continue
                if (m.textured) decode(app, "models/guns/${g.id}_tex.jpg")
            }
        }
        spawn("misc") {
            decode(app, if (Prefs.gfx == "ultra") "textures/ground_hd.jpg" else "textures/ground.jpg")
            decode(app, "models/parachute/parachute_tex.jpg")
            try { if (plane == null) plane = PlaneModel(app) } catch (e: Throwable) { }
            try { if (chute == null) chute = ParachuteModel(app) } catch (e: Throwable) { }
        }
    }

    /** v162: START was pressed - the player is waiting now, so the background work runs at normal priority */
    fun boost() { for (t in tids) try { android.os.Process.setThreadPriority(t, android.os.Process.THREAD_PRIORITY_DEFAULT) } catch (e: Throwable) { } }

    /** v162: a match screen takes the decoded textures (each is handed out once). Decode them again in the background so the NEXT match screen (the plane round after the 30 s pre-match) loads from memory too. */
    fun refill(ctx: Context) {
        val app = ctx.applicationContext
        spawn("refill") {
            decode(app, if (Prefs.gfx == "ultra") "textures/ground_hd.jpg" else "textures/ground.jpg")
            decode(app, "models/parachute/parachute_tex.jpg")
            for (g in Weapons.ALL) { val m = try { gun(app, g.id) } catch (e: Throwable) { null } ?: continue; if (m.textured) decode(app, "models/guns/${g.id}_tex.jpg") }
        }
    }

    /** wait (max [ms]) for the background threads that are still running */
    fun await(ms: Long = 20_000L) {
        val end = System.currentTimeMillis() + ms
        val list = synchronized(workers) { ArrayList(workers) }
        for (t in list) {
            val left = end - System.currentTimeMillis()
            if (left <= 0L) break
            if (t.isAlive && t !== Thread.currentThread()) try { t.join(left) } catch (e: InterruptedException) { }
        }
    }

    private fun decode(ctx: Context, path: String) {
        if (bmps.containsKey(path)) return
        try { ctx.assets.open(path).use { BitmapFactory.decodeStream(it) }?.let { bmps[path] = it } } catch (e: Throwable) { }
    }

    /** a decoded image is handed out ONCE (the caller recycles it after the GPU upload) */
    fun takeBitmap(path: String): Bitmap? {
        val b = bmps.remove(path)
        return if (b != null && !b.isRecycled) b else null
    }

    fun gun(ctx: Context, id: String): GunModel? {
        guns[id]?.let { return it }
        val m = GunModel(ctx.applicationContext, id)
        guns[id] = m
        return m
    }

    fun planeModel(ctx: Context): PlaneModel = plane ?: PlaneModel(ctx.applicationContext).also { plane = it }
    fun chuteModel(ctx: Context): ParachuteModel = chute ?: ParachuteModel(ctx.applicationContext).also { chute = it }

    /** the tree system of [map]: the preloaded one (after waiting for it if it is still being built) or a fresh one */
    fun treesFor(map: MapData): TreeSystem {
        if (treesMap !== map || trees == null) await()
        val t = trees
        return if (t != null && treesMap === map) t else TreeSystem(map).also { trees = it; treesMap = map }
    }
}
