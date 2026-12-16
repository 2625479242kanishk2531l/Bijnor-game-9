package com.sigmex.game

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Phase 28 - state holders for the things the Phase 27 audit still listed as missing against the HTML:
 *   (the old AirVis skate-stance / skateboard air pose was removed in v121 - the drop now lives in Skydive.kt)
 *   LootCrate the wooden loot box that pops out of a dead bot (dxMakeCrate)
 *   MagDrop   the magazine that falls out of the gun on reload (dropMag of the reference pack)
 *   Sway      the breathing / hand drift numbers of the reference pack
 * No GL in here - plain math only, the renderer draws it.
 */

/** One wooden loot box (dxMakeCrate). The items are inside; they can be taken only while you are near and the box has popped up. */
class LootCrate(val x: Float, val y: Float, val z: Float, val yaw: Float) {
    val items = ArrayList<Loot>()
    var t = 0f            // seconds since the bot died
    var empty = 0f        // seconds since the last item was taken
    var scale = 0.001f    // pop-in / pop-out scale of the whole box
    var grow = 0f         // 0..1 after the 0.8 s delay; items can be taken above 0.9
    var open = false      // you are near + the box is grown + it still holds items
    var fx = false        // ring + light beam visible
    var hinted = false    // the "LOOT BOX" hint was shown once
}

/** A magazine that falls out on reload: 0.03 x 0.13 x 0.07 m box, tumbles, bounces, rests, then shrinks away (5 s). */
class MagDrop(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float,
              var wx: Float, var wy: Float, var wz: Float, var rx: Float, var ry: Float, var rz: Float) {
    var life = 5f
    var rest = false
}

/** Breathing / hand drift of the reference pack. out = [breath, driftX, driftY]; aimF = 0.4 while aiming, otherwise 1. */
object Sway {
    fun calc(t: Float, id: Float, aimF: Float, out: FloatArray) {
        out[0] = sin(t * 1.7f + id) * 0.0045f * aimF
        out[1] = (sin(t * 0.9f) * 0.0035f + sin(t * 2.3f) * 0.0016f) * aimF
        out[2] = sin(t * 1.3f + 1.7f) * 0.002f * aimF
    }
}
