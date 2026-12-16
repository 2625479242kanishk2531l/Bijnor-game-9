package com.sigmex.game

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import java.io.File

/** v160: saves the reason of the last crash and shows it on the next start. */
object CrashLog {
    private fun file(c: Context) = File(c.filesDir, "last_crash.txt")

    fun install(a: Activity) {
        val app = a.applicationContext
        val old = Thread.getDefaultUncaughtExceptionHandler()
        if (old !is Handler) Thread.setDefaultUncaughtExceptionHandler(Handler(app, old))
        try { show(a) } catch (e: Throwable) { }
    }

    private class Handler(val app: Context, val old: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            try { file(app).writeText("Thread: ${t.name}\nPhone: ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n" + e.stackTraceToString().take(6000)) } catch (x: Throwable) { }
            old?.uncaughtException(t, e)
        }
    }

    /** Java crash from our file; native crash / low memory kill from Android 11+ exit history */
    private fun show(a: Activity) {
        val p = a.getSharedPreferences("crashlog", Context.MODE_PRIVATE)
        var text = if (file(a).exists()) file(a).readText() else ""
        if (Build.VERSION.SDK_INT >= 30) {
            val am = a.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val x = am.getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()
            if (x != null && x.timestamp != p.getLong("seen", 0L)) {
                p.edit().putLong("seen", x.timestamp).apply()
                // 3 = low memory, 4 = Java crash, 5 = native crash, 6 = ANR
                if (x.reason in 3..6) text = "Exit reason: ${x.reason}, status: ${x.status}, ${x.description}\nRSS: ${x.rss / 1024} MB\n" + text
            }
        }
        if (text.isEmpty()) return
        file(a).delete()
        AlertDialog.Builder(a).setTitle("Last crash").setMessage(text)
            .setPositiveButton("COPY") { _, _ -> (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", text)) }
            .setNegativeButton("CLOSE", null).show()
    }
}
