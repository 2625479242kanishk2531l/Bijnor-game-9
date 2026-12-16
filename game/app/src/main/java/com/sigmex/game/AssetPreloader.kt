package com.sigmex.game

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Reads every packaged asset (maps, gun / character models, textures, store data) once so
 * the loading bar shows REAL progress and a missing / damaged file is reported with RETRY,
 * like window.__bijnorBootFail in the HTML.
 *
 * v130 FAST LOADING:
 *  - the check is remembered per installed build (install time): every later start skips the 45 MB read and the bar goes on at once
 *    (the files are packaged inside the APK, they can only change with a new install, which resets the memory)
 *  - the first start reads the files with 4 threads at once instead of one after the other
 */
class AssetPreloader(private val ctx: Context) {
    interface Listener { fun onProgress(p: Float); fun onDone(); fun onError(msg: String) }

    @Volatile private var cancelled = false
    fun cancel() { cancelled = true }

    private fun buildStamp(): String = try {
        @Suppress("DEPRECATION")
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        "${pi.lastUpdateTime}"
    } catch (e: Exception) { "" }

    fun start(l: Listener) {
        cancelled = false
        val main = Handler(Looper.getMainLooper())
        val prefs = ctx.getSharedPreferences("boot", Context.MODE_PRIVATE)
        val stamp = buildStamp()
        if (stamp.isNotEmpty() && prefs.getString("assets_ok", "") == stamp) {   // already checked for this build
            main.post { if (!cancelled) { l.onProgress(1f); l.onDone() } }
            return
        }
        Thread {
            try {
                val entries = ctx.assets.open("manifest.txt").bufferedReader().readLines()
                    .filter { it.contains('|') }
                    .map { it.substringBefore('|').trim() to it.substringAfter('|').trim().toLong() }
                val total = entries.sumOf { it.second }.coerceAtLeast(1)
                val done = AtomicLong(0L)
                val lastPost = AtomicLong(0L)
                val failMsg = java.util.concurrent.atomic.AtomicReference<String?>(null)
                val pool = Executors.newFixedThreadPool(4)
                for ((path, size) in entries) {
                    pool.execute {
                        if (cancelled || failMsg.get() != null) return@execute
                        try {
                            val buf = ByteArray(256 * 1024)
                            var read = 0L
                            ctx.assets.open(path).use { s ->
                                while (true) {
                                    val n = s.read(buf); if (n < 0) break
                                    read += n; val d = done.addAndGet(n.toLong())
                                    val now = System.nanoTime(); val lp = lastPost.get()
                                    if (now - lp > 40_000_000L && lastPost.compareAndSet(lp, now)) { val p = d.toFloat() / total; if (!cancelled) main.post { if (!cancelled) l.onProgress(p) } }
                                }
                            }
                            if (read != size) failMsg.compareAndSet(null, "Damaged file: $path")
                        } catch (e: Exception) { failMsg.compareAndSet(null, "Damaged file: $path") }
                    }
                }
                pool.shutdown()
                pool.awaitTermination(10, TimeUnit.MINUTES)
                if (cancelled) return@Thread
                val fm = failMsg.get()
                if (fm != null) { main.post { if (!cancelled) l.onError(fm) }; return@Thread }
                if (stamp.isNotEmpty()) prefs.edit().putString("assets_ok", stamp).apply()
                main.post { if (!cancelled) { l.onProgress(1f); l.onDone() } }
            } catch (e: Exception) {
                main.post { if (!cancelled) l.onError("Startup error: ${e.message ?: "unknown"}") }
            }
        }.start()
    }
}
