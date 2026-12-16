package com.sigmex.game

import android.app.Activity
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder

/**
 * v130: HIGH REFRESH RATE (90 / 120 / 144 Hz). Before this the game never asked for it, so most phones ran the game at 60 Hz.
 * apply(activity): asks the window for the fastest display mode with the SAME resolution (no resolution switch, no black flash).
 * applySurface(surface): tells Android 11+ that the 3D surface wants that frame rate, so adaptive-refresh phones do not drop to 60.
 * hz = the refresh rate asked for. hudMs = how often the HUD (Canvas) is redrawn: on a 90 Hz+ screen it is limited to about 72 per second
 * (the 3D picture still runs at the full rate), on a 60 Hz screen it redraws on every frame as before.
 */
object Refresh {
    @Volatile var hz = 60f
    val hudMs: Long get() = if (hz > 90f) 10L else 0L

    @Suppress("DEPRECATION")
    fun apply(a: Activity) {
        try {
            val d = a.windowManager.defaultDisplay
            val cur = d.mode
            var best = cur
            for (m in d.supportedModes) {
                if (m.physicalWidth == cur.physicalWidth && m.physicalHeight == cur.physicalHeight && m.refreshRate > best.refreshRate + 0.5f) best = m
            }
            hz = best.refreshRate
            val lp = a.window.attributes
            // v172: touch the window only when the wanted mode really changed (the old code rewrote it on every resume = relayout / mode switch = black screen)
            if (lp.preferredDisplayModeId != best.modeId || lp.preferredRefreshRate != best.refreshRate) {
                lp.preferredDisplayModeId = best.modeId
                lp.preferredRefreshRate = best.refreshRate
                a.window.attributes = lp
            }
        } catch (_: Throwable) { }
    }

    fun applySurface(s: Surface?) {
        if (Build.VERSION.SDK_INT >= 30 && s != null && s.isValid) {
            try { s.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) } catch (_: Throwable) { }
        }
    }

    /** add to any GLSurfaceView holder: sets the frame rate every time the surface is (re)created */
    val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(h: SurfaceHolder) { applySurface(h.surface) }
        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { applySurface(h.surface) }
        override fun surfaceDestroyed(h: SurfaceHolder) { }
    }
}
