package com.sigmex.game

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * Anti-extraction for the licensed survivor character (CGTrader "Royalty Free License (no AI)":
 * the model may be used in a game only if the end user cannot get the model files out of the app).
 *
 * Everything under models/character/ is stored scrambled (tools/protect_character.py: same file names;
 * the .bin meshes are deflated before they are scrambled) and un-scrambled in memory here, so unzipping the APK gives no usable mesh / texture.
 * The scrambling MUST stay identical to tools/protect_character.py (xorshift32 keystream, FNV-1a seed of the path).
 */
object Prot {
    private const val SALT = 0x5D17E3A9

    fun open(ctx: Context, path: String): InputStream {
        val raw = ctx.assets.open(path).use { it.readBytes() }
        var plain = descramble(path, raw)
        // v112: the mesh .bin files are stored deflated (zlib) and then scrambled -> about 45% smaller in the APK
        if (path.endsWith(".bin")) plain = java.util.zip.InflaterInputStream(ByteArrayInputStream(plain)).use { it.readBytes() }
        return ByteArrayInputStream(plain)
    }

    fun descramble(path: String, b: ByteArray): ByteArray {
        var h = 0x811C9DC5.toInt()
        for (c in path) h = (h xor c.code) * 16777619
        var s = h xor SALT
        if (s == 0) s = 1
        for (i in b.indices) {
            s = s xor (s shl 13); s = s xor (s ushr 17); s = s xor (s shl 5)
            b[i] = (b[i].toInt() xor (s ushr 24)).toByte()
        }
        return b
    }
}
