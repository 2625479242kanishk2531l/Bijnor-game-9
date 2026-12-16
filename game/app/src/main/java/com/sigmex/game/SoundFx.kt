package com.sigmex.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Sound engine. The HTML builds every effect with WebAudio oscillators + filtered noise (audio.event()).
 * Here the very same recipes (frequency sweeps, noise cut-offs, gains, delays from audio.event) are rendered once
 * into PCM, written as small WAV files in the cache and played with SoundPool (low latency, stereo pan, distance gain).
 * Loops: wind (freefall / parachute) and the aircraft motor.
 */
class SoundFx(private val ctx: Context) {
    // v143: blast, splash, chute, chute2, medkit, heal, glass, door, win, firework(2,3), wind, motor, shot_<gun> (14 guns) are REAL recordings again (assets/audio/sfx).
    // v141: sounds that were SYNTHESISED by code (no .wav / .ogg / .mp3 file) are removed: reload, splash, chute, win, firework, heal, glass, door, shot0 (rifle), shot2 (sniper), shotG (shotgun), blast, wind, motor.
    // ALL code recipes are gone, even the fallbacks of sounds that have a file: only real recordings play now. A name without a file is silent (play() ignores it).
    val drop = DropMusic(ctx)   // v98: skydive music (jump from the plane -> landing)
    private val SR = 22050
    private val STEP_VOL = 0.6f   // v124: loudness of the real footstep recordings (1.0 = as loud as a gun)
    private var pool: SoundPool? = null
    private val ids = ConcurrentHashMap<String, Int>()
    private val loaded = ConcurrentHashMap<Int, Boolean>()
    private var windStream = 0
    private var motorStream = 0
    private val main = Handler(Looper.getMainLooper())   // v29: sound that travels far arrives late (speed of sound)

    // v45 REAL LOADING: the loading screen waits until every sound is synthesised AND loaded into the SoundPool
    @Volatile private var built = false
    @Volatile private var total = 0
    @Volatile private var builtAt = 0L
    val ready: Boolean get() = built && (loaded.size >= total || System.nanoTime() - builtAt > 4_000_000_000L)
    val progress: Float get() = if (ready) 1f else if (built && total > 0) (loaded.size.toFloat() / total).coerceAtMost(0.98f) else 0f

    init {
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val sp = SoundPool.Builder().setMaxStreams(16).setAudioAttributes(attrs).build()
        pool = sp
        sp.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded[id] = true }
        Thread {
            try {
                val dir = File(ctx.cacheDir, "sfx"); dir.mkdirs()
                val all = renderAll(); total = all.size
                for ((name, pcm) in all) {
                    val f = File(dir, "$name.wav"); writeWav(f, pcm)
                    ids[name] = sp.load(f.absolutePath, 1)
                }
            } catch (e: Throwable) { /* no sound is better than a crash */ }
            finally { if (total == 0 || ids.size < total) total = ids.size; builtAt = System.nanoTime(); built = true }
        }.start()
    }

    /** v124: EVERY footstep (player, bots, indoors, outdoors) is one of the real recordings cut from the reference videos (assets/audio/sfx/step*.wav, stepH*.wav).
     *  It never plays the same recording twice in a row, so walking never sounds like one sample on repeat. */
    private var lastStep = -1
    private fun pick(n: String, indoor: Boolean = false): String {
        // v164: a footstep is ALWAYS the open-ground (grass) recording, in a house too; the house recordings (stepH*) are now the JUMP sound everywhere on the map
        if (n == "jump") return "jump" + "ABCD"[Random.nextInt(4)]   // jumpA..D = the four house-footstep recordings (made in renderAll)
        if (n != "step") return n
        val cnt = 6
        var k = Random.nextInt(cnt)
        if (k == lastStep) k = (k + 1 + Random.nextInt(cnt - 1)) % cnt
        lastStep = k
        return "step" + (if (k == 0) "" else (k + 1).toString())
    }

    // ------------------------------------------------------------------ playback
    private fun idOf(name: String): Int { val id = ids[name] ?: return 0; return if (loaded[id] == true) id else 0 }

    fun play(name0: String, gain: Float = 1f, pan: Float = 0f, att: Float = 1f) {
        val name = pick(name0)
        if (!Prefs.sfx) return
        val id = idOf(name); if (id == 0) return
        // v124: footsteps use STEP_VOL (the recordings are normalised to -6 dB); att (distance) is applied after the clamp so 10 m really is half
        val v = (if (name.startsWith("step")) Prefs.vol / 100f * STEP_VOL * gain.coerceIn(0f, 1f) else (Prefs.vol / 100f * gain * 1.6f).coerceIn(0f, 1f)) * att
        if (v < 0.004f) return
        val l = v * (if (pan > 0f) 1f - pan else 1f); val r = v * (if (pan < 0f) 1f + pan else 1f)
        val tonal = name.startsWith("win") || name.startsWith("alert") || name.startsWith("pickup") || name.startsWith("heal") || name.startsWith("medkit") || name.startsWith("tap")
        val jit = if (tonal) 0f else if (name.startsWith("step")) 0.05f else if (name.startsWith("shot")) 0.05f else 0.08f   // v98: pitch varies a little on every play, like real life
        val st = pool?.play(id, l, r, 1, 0, 1f + (Random.nextFloat() - 0.5f) * jit) ?: 0
        if (name == "medkit") medStream = st
    }

    private var medStream = 0
    /** v143: healing was cancelled -> stop the medkit sound */
    fun stopMedkit() { if (medStream != 0) { pool?.stop(medStream); medStream = 0 } }

    /** v119 one distance rule for every world sound: 0 m = 100 %, 10 m = 50 %, 50 m and beyond = silent */
    fun fall(d: Float): Float = if (d <= 10f) 1f - 0.05f * d else (0.5f * (50f - d) / 40f).coerceAtLeast(0f)

    /** Same distance gain / pan as audio.position(): gain 1/(1+d*.12), silent beyond 95 m. */
    fun playAt(name: String, x: Float, z: Float, lx: Float, lz: Float, yaw: Float, gain: Float = 1f) {
        val dx = x - lx; val dz = z - lz; val d = hypot(dx, dz)
        if (d >= 50f) return
        val pan = ((dx * cos(yaw) + dz * sin(yaw)) / max(4f, d)).coerceIn(-0.9f, 0.9f)
        play(name, gain, pan, fall(d))
    }

    /** v29: sound made by the player himself: inside a house it rings with a short room reverb. */
    fun playOwn(name0: String, indoor: Boolean, gain: Float = 1f) {
        val name = pick(name0, indoor)
        play(if (indoor && !name.startsWith("step") && ids.containsKey(name + "_in")) name + "_in" else name, gain)
    }

    /**
     * v29 REAL 3-D sound. dist = metres from the ears, walls = solid partitions in between (0..3), srcIn / lisIn = source / listener are under a roof,
     * range = how far this sound carries in the open air.
     *  - volume falls with distance and reaches zero at `range` (each wall cuts the range by 38 % and the volume by 40 %)
     *  - far sounds lose their highs and get an echo tail (name_far), sounds behind a wall are dull and thick (name_muf),
     *    sounds with both of you inside a house ring with a room reverb (name_in)
     *  - a sound that travels farther than 25 m arrives late: 343 m/s
     */
    fun playWorld(name0: String, dist: Float, pan: Float, walls: Int, srcIn: Boolean, lisIn: Boolean, range: Float, gain: Float = 1f) {
        val name = pick(name0, srcIn)
        if (!Prefs.sfx) return
        var r = minOf(range, 50f)
        for (i in 0 until walls) r *= 0.62f
        if (dist >= r) return
        var g = fall(dist)
        for (i in 0 until walls) g *= 0.6f
        var v = name
        if (walls > 0) v = name + "_muf"
        else if (dist > 17f) v = name + "_far"
        else if (srcIn && lisIn && !name.startsWith("step")) v = name + "_in"
        if (!ids.containsKey(v)) v = name
        val p = pan * (if (walls > 0) 0.6f else 1f)
        val delay = if (dist > 25f) ((dist - 25f) / 343f * 1000f).toLong() else 0L
        if (delay <= 0L) play(v, gain, p, g) else main.postDelayed({ play(v, gain, p, g) }, delay)
    }

    /** level 0..1 for the freefall / parachute wind loop and the aircraft motor loop. */
    fun ambience(wind: Float, motor: Float) {
        val sp = pool ?: return
        loop("wind", wind, true, sp); loop("motor", motor, false, sp)
    }

    private fun loop(name: String, level: Float, wind: Boolean, sp: SoundPool) {
        val stream = if (wind) windStream else motorStream
        val v = if (Prefs.sfx) (level * Prefs.vol / 100f * 3f).coerceIn(0f, 1f) else 0f
        if (v < 0.003f) { if (stream != 0) { sp.stop(stream); if (wind) windStream = 0 else motorStream = 0 }; return }
        if (stream == 0) {
            val id = idOf(name); if (id == 0) return
            val s = sp.play(id, v, v, 1, -1, 1f); if (wind) windStream = s else motorStream = s
        } else sp.setVolume(stream, v, v)
    }

    // ------------------------------------------------------------------ v95 jungle birds (assets/audio/birds_jungle.mp3 + birds_jungle_indoor.mp3)
    // Two seamless-loop tracks (open air with soft reverb / inside a house, dull) are decoded once and looped with AudioTrack (no gap at the loop point).
    // Level 0..1 comes from the renderer (jungle density, water bonus). It fades in / out slowly and is kept at ~5-8 % of the loudness of a gunshot.
    private val BIRD_GAIN = 0.065f      // about 6 % of a gunshot at any volume slider position. Raise / lower to make the birds louder / softer (0.05 = very faint, 0.09 = still soft)
    private val BIRD_INDOOR = 0.7f      // inside a house the birds are a bit softer again
    @Volatile private var birdsReady = false
    private var birdsLoading = false
    private var bOut: AudioTrack? = null
    private var bIn: AudioTrack? = null
    private var bRun = false
    private var bCur = 0f
    private var bMix = 0f
    private var bLast = 0L

    /** call every frame. level 0..1 = how much jungle there is around the player (0 = no birds at all), indoor = player is under a roof. */
    fun birds(level: Float, indoor: Boolean) {
        val now = System.nanoTime()
        val dt = if (bLast == 0L) 0.016f else ((now - bLast) / 1e9f).coerceIn(0f, 0.25f)
        bLast = now
        val target = if (Prefs.sfx) level.coerceIn(0f, 1f) else 0f
        if (!birdsReady) { if (target > 0.01f && !birdsLoading) loadBirds(); return }
        val a = bOut ?: return; val b = bIn ?: return
        val rate = if (target > bCur) dt / 4f else dt / 3f        // slow fade in (4 s) and fade out (3 s)
        bCur += (target - bCur).coerceIn(-rate, rate)
        val ti = if (indoor) 1f else 0f
        bMix += (ti - bMix).coerceIn(-dt / 1.2f, dt / 1.2f)       // walking through a door: 1.2 s cross-fade open air <-> room
        try {
            if (bCur < 0.003f) { if (bRun) { a.pause(); b.pause(); bRun = false }; return }
            if (!bRun) { a.setVolume(0f); b.setVolume(0f); a.play(); b.play(); bRun = true }
            val base = (Prefs.vol / 100f * 1.6f).coerceAtMost(1f) * BIRD_GAIN * bCur   // same slider curve and clamp as play(), so the ratio to a gunshot stays the same
            a.setVolume((base * (1f - bMix)).coerceIn(0f, 1f))
            b.setVolume((base * BIRD_INDOOR * bMix).coerceIn(0f, 1f))
        } catch (e: Throwable) { /* no birds is better than a crash */ }
    }

    private fun loadBirds() {
        birdsLoading = true
        Thread {
            try {
                val o = decodeAsset("audio/birds_jungle.mp3"); val i = decodeAsset("audio/birds_jungle_indoor.mp3")
                if (o != null && i != null) { val t1 = loopTrack(o.first, o.second); val t2 = try { loopTrack(i.first, i.second) } catch (e: Throwable) { t1.release(); throw e }; bOut = t1; bIn = t2 }
                birdsReady = bOut != null && bIn != null
            } catch (e: Throwable) { birdsReady = false }
        }.start()
    }

    private fun loopTrack(pcm: ShortArray, sr: Int): AudioTrack {
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val fmt = AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val t = AudioTrack(attrs, fmt, pcm.size * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE)
        t.write(pcm, 0, pcm.size)
        t.setLoopPoints(0, pcm.size, -1)
        t.setVolume(0f)
        return t
    }

    /** mp3 asset -> mono 16-bit PCM (MediaExtractor + MediaCodec). 30 ms fades at both ends hide the mp3 encoder padding at the loop seam. */
    private fun decodeAsset(path: String): Pair<ShortArray, Int>? {
        val f = File(ctx.cacheDir, "birds_" + path.substringAfterLast('/'))
        ctx.assets.open(path).use { ins -> FileOutputStream(f).use { ins.copyTo(it) } }
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(f.absolutePath)
            var track = -1; var mime = ""
            for (k in 0 until ex.trackCount) { val m = ex.getTrackFormat(k).getString(MediaFormat.KEY_MIME) ?: ""; if (m.startsWith("audio/")) { track = k; mime = m; break } }
            if (track < 0) return null
            ex.selectTrack(track)
            val fmt0 = ex.getTrackFormat(track)
            var sr = fmt0.getInteger(MediaFormat.KEY_SAMPLE_RATE); var ch = fmt0.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val c = MediaCodec.createDecoderByType(mime); codec = c
            c.configure(fmt0, null, null, 0); c.start()
            val info = MediaCodec.BufferInfo()
            var buf = ShortArray(sr * 60); var n = 0
            var inDone = false; var outDone = false
            val t0 = System.nanoTime()
            while (!outDone && System.nanoTime() - t0 < 20_000_000_000L) {
                if (!inDone) {
                    val ii = c.dequeueInputBuffer(5000)
                    if (ii >= 0) {
                        val ib = c.getInputBuffer(ii)!!
                        val sz = ex.readSampleData(ib, 0)
                        if (sz < 0) { c.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { c.queueInputBuffer(ii, 0, sz, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val oi = c.dequeueOutputBuffer(info, 5000)
                if (oi >= 0) {
                    val ob = c.getOutputBuffer(oi)!!
                    ob.position(info.offset); ob.limit(info.offset + info.size)
                    val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val cnt = sb.remaining()
                    if (n + cnt > buf.size) buf = buf.copyOf(max(buf.size * 2, n + cnt))
                    sb.get(buf, n, cnt); n += cnt
                    c.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val nf = c.outputFormat
                    sr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
            }
            if (n < sr) return null
            val frames = n / max(1, ch)
            val mono = ShortArray(frames)
            for (k in 0 until frames) { var a = 0; for (q in 0 until ch) a += buf[k * ch + q].toInt(); mono[k] = (a / ch).toShort() }
            val fade = (sr * 0.03f).toInt().coerceAtMost(frames / 4)
            for (k in 0 until fade) { val g = k / fade.toFloat(); mono[k] = (mono[k] * g).toInt().toShort(); mono[frames - 1 - k] = (mono[frames - 1 - k] * g).toInt().toShort() }
            return Pair(mono, sr)
        } catch (e: Throwable) {
            return null
        } finally {
            try { codec?.stop() } catch (e: Throwable) {}
            try { codec?.release() } catch (e: Throwable) {}
            try { ex.release() } catch (e: Throwable) {}
        }
    }

    private fun stopBirds() {
        try { bOut?.pause(); bIn?.pause() } catch (e: Throwable) {}
        bRun = false; bCur = 0f; bMix = 0f; bLast = 0L
    }

    // v164: a reload is ONE recording now (the old jump sound, assets/audio/sfx/reload.wav), played when the reload starts
    private val reloadJobs = java.util.concurrent.CopyOnWriteArrayList<Runnable>()
    fun reloadSeq(total: Float) {
        cancelReload()
        play("reload", 1f)
    }
    /** v128: gun change = the real recording from the reference video: put the old gun away (swapA), the new one comes up 0.3 s later (swapB) */
    fun swap() {
        cancelReload()
        play("swapA", 0.9f)
        val r = Runnable { play("swapB", 0.9f) }
        reloadJobs.add(r); main.postDelayed(r, 300L)
    }
    fun cancelReload() { for (r in reloadJobs) main.removeCallbacks(r); reloadJobs.clear() }

    fun stopAll() {
        drop.silence(); cancelReload()
        val sp = pool ?: return
        if (windStream != 0) sp.stop(windStream); if (motorStream != 0) sp.stop(motorStream); windStream = 0; motorStream = 0
        stopBirds()
    }

    fun release() {
        drop.release()
        main.removeCallbacksAndMessages(null); stopAll(); pool?.release(); pool = null
        try { bOut?.release(); bIn?.release() } catch (e: Throwable) {}
        bOut = null; bIn = null; birdsReady = false
    }

    // ------------------------------------------------------------------ synthesis (audio.tone / audio.hiss / audio.voice)
    private class Buf(val sr: Int, seconds: Float, seed: Int) {
        val d = FloatArray((seconds * sr).toInt())
        private val rnd = Random(seed)
        /** voice(): 5 ms exponential attack to `g`, then exponential decay to 0.0001 at `dur`. */
        private fun env(t: Float, dur: Float, g: Float): Float {
            val a = 0.005f; val g0 = max(g, 0.0002f)
            return if (t < a) 0.0001f * (g0 / 0.0001f).pow(t / a) else g0 * (0.0001f / g0).pow(((t - a) / (dur - a)).coerceIn(0f, 1f))
        }
        /** type: 0 sine, 1 triangle, 2 square, 3 sawtooth. Exponential frequency ramp f0 -> f1. */
        fun tone(f0: Float, f1: Float, dur: Float, g: Float, type: Int = 0, delay: Float = 0f) {
            val s0 = (delay * sr).toInt(); val n = (dur * sr).toInt(); var ph = 0.0
            val fe = max(15f, f1)
            for (i in 0 until n) {
                val idx = s0 + i; if (idx >= d.size) break
                val t = i.toFloat() / sr
                val f = f0 * (fe / f0).pow(t / dur)
                ph += f.toDouble() / sr
                val x = (ph - floor(ph)).toFloat()
                val w = when (type) { 0 -> sin(2.0 * PI * x).toFloat(); 1 -> 4f * abs(x - 0.5f) - 1f; 2 -> if (x < 0.5f) 1f else -1f; else -> 2f * x - 1f }
                d[idx] += w * env(t, dur, g)
            }
        }
        /** v98: noise whose brightness falls while it fades (bright crack -> dark rumble) - how real blasts and gunshots die away. */
        fun sweep(dur: Float, g: Float, c0: Float, c1: Float, delay: Float = 0f) {
            val s0 = (delay * sr).toInt(); val n = (dur * sr).toInt()
            var y1 = 0f; var y2 = 0f
            for (i in 0 until n) {
                val idx = s0 + i; if (idx >= d.size) break
                val t = i.toFloat() / sr
                val c = c0 * (c1 / c0).pow(t / dur)
                val a = (1.0 - exp(-2.0 * PI * c / sr)).toFloat()
                y1 += a * ((rnd.nextFloat() * 2f - 1f) - y1); y2 += a * (y1 - y2)
                d[idx] += y2 * 2f * env(t, dur, g)
            }
        }
        /** v97: band-pass noise (resonant filter) around `center` Hz: gun cracks, clicks, cloth, metal, gravel. */
        fun bp(dur: Float, g: Float, center: Float, q: Float = 1.5f, delay: Float = 0f) {
            val s0 = (delay * sr).toInt(); val n = (dur * sr).toInt()
            val f = (2.0 * sin(PI * center.coerceAtMost(sr / 6.5f) / sr)).toFloat(); val k = 1f / q
            var lo = 0f; var bd = 0f
            for (i in 0 until n) {
                val idx = s0 + i; if (idx >= d.size) break
                val t = i.toFloat() / sr
                val hi = (rnd.nextFloat() * 2f - 1f) - lo - k * bd; bd += f * hi; lo += f * bd
                d[idx] += bd * 1.6f * env(t, dur, g)
            }
        }
        /** white noise through a 2-pole low-pass at `cutoff` Hz. */
        fun hiss(dur: Float, g: Float, cutoff: Float, delay: Float = 0f) {
            val s0 = (delay * sr).toInt(); val n = (dur * sr).toInt()
            val a = (1.0 - exp(-2.0 * PI * cutoff / sr)).toFloat()
            var y1 = 0f; var y2 = 0f
            for (i in 0 until n) {
                val idx = s0 + i; if (idx >= d.size) break
                val t = i.toFloat() / sr
                y1 += a * ((rnd.nextFloat() * 2f - 1f) - y1); y2 += a * (y1 - y2)
                d[idx] += y2 * 2.2f * env(t, dur, g)
            }
        }
    }

    private fun ev(seconds: Float, seed: Int = 1, f: (Buf) -> Unit): ShortArray {
        val b = Buf(SR, seconds, seed); f(b)
        return ShortArray(b.d.size) { (b.d[it].coerceIn(-1f, 1f) * 32000f).toInt().toShort() }
    }

    private fun renderAll(): Map<String, ShortArray> {
        val m = LinkedHashMap<String, ShortArray>()
        // v145: fast full-auto guns get a short open-air tail (many shots overlap). Local on purpose: renderAll runs on a thread started in init, before class properties below are set.
        val RAPID = setOf("shot1", "shot_ump", "shot_mp40", "shot_vector", "shot_bizon", "shot_p90", "shot_g18")
        // shot index = weapon slot: 0 long gun, 1 short gun, 2 sniper
        // ===== v97 SOUND UPGRADE: layered recipes (sharp crack + body + boom + tail) replace the thin v1 effects =====

        // ===== v98 REAL SOUND: noise that darkens as it fades (how real blasts / gunshots die away), per-material bullet impacts, hard-floor + wading steps, 3-part reload =====
        // v99: Sound Lab (offline refresh) samples replace the synthesised recipe of the same name. Number = mix level (1.0 = exactly as in the lab).
        // Done before the variant loop below, so _far / _muf / _in are made from the new samples too. A missing file keeps the old recipe.
        for ((name, level) in listOf("shot1" to 1.0f, "shotS" to 1.0f, "whiz" to 1.0f, "whizS" to 0.7f, "jam" to 0.7f, "unjam" to 0.7f, "reload" to 1.0f, "magOut" to 0.7f, "magIn" to 0.7f, "bolt" to 0.7f, "hitStone" to 1.0f, "hitWood" to 1.0f, "hitDirt" to 1.0f, "hitWater" to 1.0f, "hit" to 1.0f, "hurt" to 1.0f, "step" to 1.0f, "step2" to 1.0f, "step3" to 1.0f, "step4" to 1.0f, "step5" to 1.0f, "step6" to 1.0f, "stepH" to 1.0f, "stepH2" to 1.0f, "stepH3" to 1.0f, "stepH4" to 1.0f, "stepW" to 0.4f, "jump" to 1.0f, "land" to 1.0f, "swim" to 0.45f, "throw" to 0.7f, "bounce" to 0.7f, "doorc" to 0.7f, "pickup" to 0.7f, "alert" to 1.0f, "tap" to 0.45f, "bag" to 1.0f, "loot" to 1.0f, "lootG" to 1.0f, "loot2" to 1.0f, "lootG2" to 1.0f, "swapA" to 1.0f, "swapB" to 1.0f,
            // v143: real recordings cut from the reference videos
            "blast" to 1.0f, "splash" to 1.0f, "chute" to 0.7f, "chute2" to 0.7f, "medkit" to 0.7f, "heal" to 0.6f, "glass" to 0.9f, "door" to 0.8f,
            // v144: win fanfare, firework bursts (3 variants), wind loop, plane motor loop (made by tools/make_sfx_v144.py, stored as normal .wav files)
            "win" to 1.0f, "firework" to 0.9f, "firework2" to 0.9f, "firework3" to 0.9f, "wind" to 1.0f, "motor" to 1.0f,
            // v145: one shot per gun (tools/make_guns_v145.py). MP5 = real shot1, VSS = real shotS. Loudness is inside each file.
            "shot_ump" to 1.0f, "shot_mp40" to 1.0f, "shot_vector" to 1.0f, "shot_bizon" to 1.0f, "shot_p90" to 1.0f, "shot_m590" to 1.0f, "shot_vsk94" to 1.0f, "shot_kar98k" to 1.0f, "shot_m24" to 1.0f, "shot_awm" to 1.0f, "shot_m82" to 1.0f, "shot_m1911" to 1.0f, "shot_g18" to 1.0f, "shot_deagle" to 1.0f)) {
            labSample(name, level)?.let { m[name] = it }
        }
        // v164: the four house-footstep recordings ARE the jump sound now (player and bots, everywhere on the map); own names so they keep the normal (not the footstep) loudness
        for ((i, sn) in listOf("stepH", "stepH2", "stepH3", "stepH4").withIndex()) m[sn]?.let { m["jump" + "ABCD"[i]] = it }
        // v29 real acoustics: every important sound also exists as _far (distance: dull + echo tail), _muf (behind a wall: very dull) and _in (room reverb)
        for (base in listOf("shot0", "shot1", "shot2", "shotS", "shotG", "shot_ump", "shot_mp40", "shot_vector", "shot_bizon", "shot_p90", "shot_m590", "shot_vsk94", "shot_kar98k", "shot_m24", "shot_awm", "shot_m82", "shot_m1911", "shot_g18", "shot_deagle", "blast", "land", "step", "step2", "step3", "step4", "step5", "step6", "stepH", "stepH2", "stepH3", "stepH4", "jumpA", "jumpB", "jumpC", "jumpD", "bounce", "hitStone", "hitWood", "hitDirt")) {
            val src = m[base] ?: continue
            val heavy = base.startsWith("shot") || base == "blast"
            m[base + "_muf"] = lowPass(lowPass(src, 380f), 380f)
            m[base + "_far"] = if (heavy) verb(lowPass(src, 1500f), 1.5f, 1.6f, 0.6f, 1.0f)   // far shot: dull thump + the long tail bouncing back from hills and walls
                               else if (base == "land") echo(lowPass(src, 1400f), floatArrayOf(0.17f, 0.36f), floatArrayOf(0.35f, 0.18f))
                               else lowPass(src, 1400f)
            m[base + "_in"] = if (heavy) verb(lowPass(src, 7000f), 0.45f, 0.7f, 0.25f, 1.1f)   // inside a house: dense short room reverb
                              else echo(src, floatArrayOf(0.03f, 0.06f), floatArrayOf(0.22f, 0.12f))
            if (heavy) m[base] = verb(src, if (base in RAPID) 0.25f else 0.65f, 1.2f, 0.55f, 0.5f)   // open air: even close shots keep a natural tail
        }
        // v141: wind + aircraft-motor loops REMOVED (they were made by code, there is no sound file for them)
        return m
    }

    /** v99: assets/audio/sfx/<name>.wav (22050 Hz, mono, 16-bit, plain 44-byte header) -> PCM scaled by `level` */
    private fun labSample(name: String, level: Float): ShortArray? = try {
        val bytes = ctx.assets.open("audio/sfx/$name.wav").use { it.readBytes() }
        val sb = java.nio.ByteBuffer.wrap(bytes, 44, bytes.size - 44).slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        ShortArray(sb.remaining()) { (sb.get(it) * level).toInt().toShort() }
    } catch (e: Throwable) { null }

    /** two 1-pole low-passes in a row are made by calling this twice */
    /** v98: smooth room / open-air reverb (8 damped comb filters + 4 all-pass): a real diffuse tail instead of a few separate echoes. rt = decay seconds, size = room scale. */
    private fun verb(a: ShortArray, rt: Float, size: Float, damp: Float, wet: Float): ShortArray {
        val n = a.size + (rt * SR).toInt()
        val x = FloatArray(n); for (i in a.indices) x[i] = a[i] / 32768f
        val acc = FloatArray(n)
        for (d0 in intArrayOf(558, 594, 638, 678, 711, 745, 778, 808)) {
            val d = maxOf(8, (d0 * size).toInt()); val fb = Math.pow(10.0, -3.0 * d / (rt * SR)).toFloat()
            val buf = FloatArray(d); var p = 0; var lp = 0f
            for (i in 0 until n) { val o = buf[p]; lp = o * (1f - damp) + lp * damp; buf[p] = x[i] + lp * fb; p++; if (p == d) p = 0; acc[i] += o }
        }
        for (d0 in intArrayOf(278, 220, 170, 112)) {
            val d = maxOf(4, (d0 * size).toInt()); val buf = FloatArray(d); var p = 0
            for (i in 0 until n) { val b = buf[p]; val xi = acc[i]; acc[i] = b - xi; buf[p] = xi + b * 0.5f; p++; if (p == d) p = 0 }
        }
        return ShortArray(n) { ((x[it] + acc[it] * wet * 0.12f) * 32000f).coerceIn(-32000f, 32000f).toInt().toShort() }
    }

    private fun lowPass(a: ShortArray, cutoff: Float): ShortArray {
        val k = (1.0 - exp(-2.0 * PI * cutoff / SR)).toFloat()
        val o = ShortArray(a.size); var y = 0f
        for (i in a.indices) { y += k * (a[i].toFloat() - y); o[i] = y.toInt().toShort() }
        return o
    }

    /** adds delayed, quieter copies (room reflections / far echoes) behind the sound */
    private fun echo(a: ShortArray, delays: FloatArray, gains: FloatArray): ShortArray {
        var extra = 0; for (d in delays) extra = max(extra, (d * SR).toInt())
        val o = FloatArray(a.size + extra)
        for (i in a.indices) o[i] += a[i].toFloat()
        for (q in delays.indices) { val s0 = (delays[q] * SR).toInt(); for (i in a.indices) o[i + s0] += a[i].toFloat() * gains[q] }
        return ShortArray(o.size) { o[it].coerceIn(-32000f, 32000f).toInt().toShort() }
    }

    private fun writeWav(f: File, pcm: ShortArray) {
        FileOutputStream(f).use { o ->
            val dataLen = pcm.size * 2
            fun i32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
            fun i16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
            o.write("RIFF".toByteArray()); o.write(i32(36 + dataLen)); o.write("WAVE".toByteArray()); o.write("fmt ".toByteArray())
            o.write(i32(16)); o.write(i16(1)); o.write(i16(1)); o.write(i32(SR)); o.write(i32(SR * 2)); o.write(i16(2)); o.write(i16(16))
            o.write("data".toByteArray()); o.write(i32(dataLen))
            val b = ByteArray(dataLen); for (i in pcm.indices) { b[i * 2] = pcm[i].toInt().toByte(); b[i * 2 + 1] = (pcm[i].toInt() shr 8).toByte() }
            o.write(b)
        }
    }
}
