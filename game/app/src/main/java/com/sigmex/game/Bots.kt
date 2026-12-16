package com.sigmex.game

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class Bot(val name: String, val shirt: Int, var gun: Gun) {
    /** v152: the gun it was born with (a new round starts with it again) */
    val startGun: Gun = gun
    var x = 0f; var y = 0f; var z = 0f
    var hp = 200f; var alive = false
    var yaw = 0f; var walk = 0f; var speed = 0f
    var runW = 0f   // v49: 0 = walk clip, 1 = run clip (a bot runs only when it hurries: speed > 4.2 m/s = urgent / taking cover)
    var cooldown = 1f; var think = 0f; var strafe = 1f
    var visible = false; var deadAt = -100f; var barTime = 0f
    var wanderX = 0f; var wanderZ = 0f; var wanderT = 0f
    val avoid = Random.nextFloat() * 6.28f
    var grenades = 1; var nadeCd = 4f + Random.nextFloat() * 6f
    // air drop: 0 in plane, 1 freefall, 2 parachute, 3 on the ground (normal AI)
    var air = 3; var jumpAt = 0f; var tx = 0f; var tz = 0f
    var vx = 0f; var vy = 0f; var vz = 0f; var dive = true; var chuteT = 0f
    var reported = false   // kill-feed entry already written
    // smart cover AI
    var coverX = 0f; var coverZ = 0f; var coverT = 0f; var coverCd = 0f; var hurtT = 0f; var lastHp = 200f
    // bot-vs-bot fights
    var foe: Bot? = null; var kills = 0
    // v121: air visuals = the shared SkyPose of Skydive.kt (free fall / dive / canopy hang); breathing sway only after the first shot
    // (HTML: e._pr exists from the first shot on)
    val av = SkyPose(); var fired = false
    // pistol animation pack (PistolState): own animation state per bot + game clock of its last shot (drives the aim pose + recoil kick)
    val pa = PistolState(); var shotAt = -100f
    // v29 realism: hearing + memory (it follows a seen / heard sign of an enemy for a while), falling, footsteps
    var alertT = 0f; var lastX = 0f; var lastZ = 0f
    var fallAir = false; var fallVy = 0f; var fallTop = 0f
    var stepAcc = 0f; var diedBy = ""
    var deathStyle = 0; var deathDir = 1f
    // v150 SIT + FISTS: crouch amount 0..1 (drawn as the sit / sit-walk clip), the AI timer of the sit decision,
    // brawler = unarmed boxer, melee = an armed bot that put the gun away because the enemy is on top of it, punch state of the boxing combo (BoxAnim)
    var crouch = 0f; var wantSit = false; var sitT = 0f
    var brawler = false; var melee = false
    // v152 REAL-PLAYER BRAIN: the bot owns what it carries and uses it like a person: loot pick-up / drop, reload, gun change, scope on / off,
    // bandage / medkit / mushroom / armour plate, hiding when hurt without medicine, shooting a red drum next to the enemy.
    /** false = no gun in the hands (an unarmed boxer until it finds one) */
    var hasGun = true
    /** second gun (on the back); mag = rounds in the gun in the hands, mag2 = rounds in gun2 */
    var gun2: Gun? = null; var mag = 0; var mag2 = 0
    /** spare rounds per ammo type: 0 SMG / 1 SNIPER / 2 SG (AmmoInfo) */
    val pool = IntArray(3)
    var med = 0; var band = 0; var shroom = 0; var plates = 0; var scopeMag = 0
    /** aiming through the scope / ADS (slower, steadier, sees farther) */
    var scoped = false; var scopeCd = 0f; var swapCd = 0f
    /** what the bot is busy with: 0 free, 1 picking up loot, 2 healing, 3 reloading, 4 changing gun, 5 wearing an armour plate */
    var act = 0; var actT = 0f; var actDur = 1f; var actItem = 0
    /** progress 0..1 of the pick-up animation (PickupAnim) or -1 */
    var pickU = -1f; var pickDone = false; var pickL: Loot? = null
    var lootT: Loot? = null; var lootAge = 0f; var scanT = 0f
    val ignore = ArrayList<Loot>()
    /** lying low behind cover because it is badly hurt and has no medicine */
    var hiding = false; var hideT = 0f; var hideX = 0f; var hideZ = 0f; var hideCd = 0f
    /** shots left in the current burst */
    var burst = 0
    /** a red drum standing next to the enemy that the bot is shooting at */
    var drumT: BarrelSystem.Barrel? = null
    var punchT = 0f; var punchDur = 0.3f; var punchKind = 0; var punchPending = false; var comboKind = 0; var comboClock = -10f; var punchCd = 0f
    // v153 ARMOUR: vest level 0..4 + armour points 0..100 (an armour plate adds to them), helmet level 0 / 4 + helmet points (same rule as the player's hurtPlayer)
    var vestLvl = 0; var shield = 0f; var helmLvl = 0; var helmHp = 0f
    // v153 BLEEDING (HP per second, 0 = not bleeding) and MUSHROOM EP (turns into HP, 1 EP per second like the player's epRegen)
    var bleed = 0f; var ep = 0f; var epT = 0f
    /** v153: the gun that is put away during a gun change (drawn for the first part of the change) */
    var swapFrom: Gun? = null
    /** v153: the drum it shoots is a BLUE one (smoke screen for cover) */
    var drumBlue = false
    // v154 PRONE: 0..1 lying flat (crouch stays 1), wantProne = the AI wants to lie (hiding badly hurt / a sniper far from the enemy)
    var prone = 0f; var wantProne = false; var proneCd = 0f
    // v154 SCOPE: 0..1 how far the scope is up at the eye (smooth; drives the raise-the-gun animation + the scope model on the gun)
    var scopeU = 0f
    // v154 LEAN / PEEK: -1..1 (+ = to the bot's right), the wanted side, how long to hold it, cool-down of the next peek
    var lean = 0f; var leanWant = 0f; var leanT = 0f; var peekCd = 0f
    // v154 JUMP (strafe jump in a fight + window vault): own JumpAnimState (same clips as the player), vertical speed, flat direction + speed of the jump, cool-down
    val ja = JumpAnimState(); var jumping = false; var jvy = 0f; var jdx = 0f; var jdz = 0f; var jsp = 0f; var jumpCd = 0f
    var winD: MapData.Dyn? = null
    // v154 DOOR: the door it stands in front of and progress 0..1 of the door-open animation (-1 = none)
    var doorD: MapData.Dyn? = null; var doorU = -1f
    // v154 STAIRS: the stair it is on its way to / up, phase 0 = to the foot, 1 = up the ramp to the landing, direction, time spent
    var stairS: MapData.StairWay? = null; var stairPh = 0; var stairUp = true; var stairT = 0f
    // v154 BAG: carried kg (Burden), walk / jump factor from it, the wanted item that did not fit, the item it is putting down (act 7), cool-down
    var kg = 0f; var loadK = 1f; var loadJ = 1f; var fullWant: Loot? = null; var fullW = 0f
    var scanDoorT = 0f
    var dropType = -1; var dropSub = 0; var dropQty = 0; var dropCd = 0f
    /** where the eye is when leaning (the head moves sideways, Lean.DIST at full lean) and the centre of the hit-box (the torso moves about 70 % of that) */
    val eyeX: Float get() = x + cos(yaw) * Lean.DIST * lean
    val eyeZ: Float get() = z - sin(yaw) * Lean.DIST * lean
    val hx: Float get() = x + cos(yaw) * Lean.DIST * 0.7f * lean
    val hz: Float get() = z - sin(yaw) * Lean.DIST * 0.7f * lean
    /** eye height above the ground (lower when crouched / prone) */
    val eyeY: Float get() = y + BotSystem.EYE * (bodyH / BotSystem.BODY_H)
    /** v153: damage that really reaches the HP after the Lv4 helmet (22 %), Lv4 vest (40 %) and the armour points (65 %) - same order as GameRenderer.hurtPlayer */
    fun takeArmour(dmg: Float): Float {
        var d = dmg
        if (helmLvl >= 4 && helmHp > 0f) { val r = minOf(helmHp, d * 0.22f); helmHp -= r; d -= r }
        if (vestLvl >= 4 && shield > 0f) { val x = minOf(shield, d * 0.4f); shield -= x; d -= x }
        val absorb = minOf(shield, d * 0.65f); shield -= absorb; d -= absorb
        if (shield <= 0f && vestLvl > 0 && absorb > 0f) { vestLvl = 0; shield = 0f }
        return d
    }
    /** v153: a hit (bullet, punch, blast): armour first, the rest hurts, a hit that gets through can open a wound. Returns the HP lost. */
    fun hurt(dmg: Float): Float {
        val d = takeArmour(dmg)
        hp -= d
        if (d >= Realism.BLEED_MIN_HIT && Random.nextFloat() < Realism.bleedChance(d)) bleed = minOf(Realism.BLEED_MAX, bleed + Realism.bleedAdd(d))
        return d
    }
    /** v152: no rounds at all in either gun and none in the pockets */
    val noRounds: Boolean get() { val g2 = gun2; return mag <= 0 && pool[AmmoInfo.typeOf(gun)] <= 0 && (g2 == null || (mag2 <= 0 && pool[AmmoInfo.typeOf(g2)] <= 0)) }
    /** true while the bot fights with its fists (no gun yet, gun put away for close combat, or out of rounds) */
    val fists: Boolean get() = !hasGun || melee || noRounds
    /** hit-box height follows the crouch like the player's does (0.5 m lower when fully down) */
    val bodyH: Float get() = BotSystem.BODY_H * (1f - 0.28f * crouch - 0.25f * prone)   // v154: lying flat is lower still (0.47 of the standing height, like the player's playerH)
    val headY: Float get() = BotSystem.HEAD_Y * (1f - 0.28f * crouch - 0.25f * prone)
}

class Tracer(val x0: Float, val y0: Float, val z0: Float, val x1: Float, val y1: Float, val z1: Float, var life: Float)

/** v32: a flying bullet of a bot. target = the bot it was aimed at (bot-vs-bot fights) or null = it can only hit the player. */
class BotSlug(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val owner: Bot, val gun: Gun, val target: Bot?) {
    var trav = 0f; var age = 0f
    var dmgK = 1f; var walls = 0   // v36: share of the damage left after the walls it went through
    var whizzed = false            // v44: already reported as a near miss (only once per bullet)
}

/**
 * Port of botUpdate()/botShoot() from the HTML (normal difficulty): picks the player as target, sees 53 m with
 * line of sight, strafes inside 17 m and backs off inside 8 m, walks 3.65 m/s (2.1 when fighting), fires every
 * 0.45-0.9 s with spread 0.028 * gun factor for 9 damage.
 */
class BotSystem(private val map: MapData, private val rnd: Random, count: Int) {
    @Volatile var noDamage = false   // warm-up: nobody gets hurt
    companion object {
        val NAMES = listOf("KESTREL", "MICA", "ROOK", "SABLE", "FLINT", "NOVA", "DUNE", "COBALT", "WREN", "EMBER", "ASH", "ECHO", "SLATE", "HAZE", "QUILL")
        val SHIRTS = intArrayOf(0xFF7A2F2F.toInt(), 0xFF2F5A7A.toInt(), 0xFF5A7A2F.toInt(), 0xFF7A5A2F.toInt(), 0xFF5A2F7A.toInt(), 0xFF2F7A6A.toInt())
        const val HP = 200f
        const val DAMAGE = 9f
        const val EYE = 1.55f * MapData.PLAYER_K
        const val BODY_H = 1.78f * MapData.PLAYER_K   // v48: the hit-box is as tall as the model (1.78 m)
        const val HEAD_Y = 1.50f * MapData.PLAYER_K   // v48: head = top 28 cm
        /** v154: a bot's bag is full at this many kg (the player slows down from Burden.FREE_KG = 14 and is at full penalty at 32) */
        const val BAG_KG = 26f
    }

    val bots = ArrayList<Bot>()
    /** game clock of the current update() - shoot() stores it as the shot time of the bot even when no clock is passed in (drives the pistol-pack aim pose + recoil) */
    private var now = 0f
    val tracers = ArrayList<Tracer>()
    /** v32: bullets in flight (no more instant hits) */
    val slugs = ArrayList<BotSlug>()
    /** v32: player velocity (m/s, smoothed) so a bot can lead a moving target */
    private var lpx = 0f; private var lpz = 0f; private var pvx = 0f; private var pvz = 0f; private var lpInit = false
    /** called when a bot fires (for the shot sound) */
    var onShot: ((Bot) -> Unit)? = null
    /** v150: a boxing bot threw a punch (for the swish sound) */
    var onPunch: ((Bot) -> Unit)? = null
    /** v152: all items lying on the ground (the renderer's list): bots walk to what they need and pick it up like a player */
    var lootList: List<Loot>? = null
    /** v152: a bot puts a gun on the ground (replaced by a better one): bot, gun, rounds left in it */
    var onDropGun: ((Bot, Gun, Int) -> Loot?)? = null
    /** v154: a bot puts an item on the ground because its bag is full: bot, LootType, sub, rounds (ammo) -> the new ground item (the bot never picks it up again) */
    var onDropItem: ((Bot, Int, Int, Int) -> Loot?)? = null
    /** v154: a bot jumps through an intact window: the renderer breaks the pane (glass, noise) */
    var onBreakPane: ((MapData.Dyn) -> Unit)? = null
    /** v154: a bot jumps (sound) */
    var onJump: ((Bot) -> Unit)? = null
    /** v152: a sound a bot makes (reload, pick-up, heal ...): bot, sample name, range m, gain */
    var onSfx: ((Bot, String, Float, Float) -> Unit)? = null
    /** v152 RED DRUM: the drums of the map; the first drum a bot bullet touches (distance, or -1) and what to do with it */
    var drums: (() -> List<BarrelSystem.Barrel>)? = null
    var drumRay: ((Float, Float, Float, Float, Float, Float, Float) -> Float)? = null
    var onDrumHit: ((Bot) -> Unit)? = null
    /** v44 BULLET WHIZ: a bot bullet flew past the player without hitting: closest distance (m), x, y, z of the closest point, bullet speed (m/s) */
    var onWhiz: ((Float, Float, Float, Float, Float) -> Unit)? = null
    private val whizTmp = FloatArray(3)
    /** v36: a bot bullet hit a surface: x, y, z, material (Impact.*), surface normal x, y, z - the renderer shows the dust / splinters / splash */
    var onImpact: ((Float, Float, Float, Int, Float, Float, Float) -> Unit)? = null
    /** called when a bot kills another bot: (killer, victim, weapon name) - renderer writes the kill feed and drops loot */
    var onBotKill: ((Bot, Bot, String) -> Unit)? = null
    /** v29: a bot hit the ground after a fall: (bot, fall height m, damage) */
    var onBotLand: ((Bot, Float, Float) -> Unit)? = null
    /** v29: how far the player can be SEEN: 1 standing, 0.8 crouched, 0.6 prone (the renderer sets it every frame) */
    @Volatile var sightK = 1f
    /** v63: height of the player's hit-box (m): 1.78 standing, lower crouched, lowest prone (the renderer sets it every frame). Before, a crouching / prone player was still hit at full standing height. */
    @Volatile var playerH = MapData.PERSON_H * MapData.PLAYER_K   // v91: matches the scaled standing height (the renderer overwrites this every frame anyway)
    private val angles = floatArrayOf(0f, .5f, -.5f, 1f, -1f, 1.55f, -1.55f, 2.2f, -2.2f, 3.1416f)
    private val tmp = FloatArray(3)

    init {
        for (i in 0 until count) {
            val g = Weapons.ALL[rnd.nextInt(Weapons.ALL.size)]
            val nb = Bot(NAMES[i % NAMES.size] + (if (i >= NAMES.size) "${i / NAMES.size + 1}" else ""), SHIRTS[i % SHIRTS.size], g)
            nb.brawler = i % 5 == 2   // v150: every 5th bot is an unarmed boxer (jab / cross / hook / uppercut) until it picks up a gun (v152)
            loadout(nb)
            bots.add(nb)
        }
    }

    fun spawnAll(px: Float, pz: Float, clock: Float) { for (b in bots) respawn(b, px, pz, clock) }

    private fun respawn(b: Bot, px: Float, pz: Float, clock: Float) {
        var p: FloatArray? = null
        for (n in 0 until 40) { // spread over the whole 4561 m map, at least 70 m from the player
            val c = map.randomLandAny(rnd) ?: continue
            if (hypot(c[0] - px, c[2] - pz) > 70f) { p = c; break }
        }
        if (p == null) { b.alive = false; return }
        b.x = p[0]; b.y = p[1]; b.z = p[2]; b.hp = HP; b.alive = true; b.cooldown = 1f + rnd.nextFloat() * 1.5f
        b.think = 0f; b.visible = false; b.barTime = 0f; b.speed = 0f; b.runW = 0f; b.shotAt = -100f; b.pa.reset()
        b.alertT = 0f; b.fallAir = false; b.fallVy = 0f; b.diedBy = ""
        b.deathStyle = rnd.nextInt(3); b.deathDir = if (rnd.nextBoolean()) 1f else -1f
        b.crouch = 0f; b.wantSit = false; b.sitT = between(1f, 3f); b.melee = false; b.punchT = 0f; b.punchPending = false; b.punchCd = 0f; b.comboKind = 0
        loadout(b)
    }

    /** v152: what a bot carries at the start of a round (its own gun with a full magazine + 2 boxes of ammo, maybe a bandage / medkit / mushroom / plate) */
    private fun loadout(b: Bot) {
        b.gun = b.startGun; b.gun2 = null; b.hasGun = !b.brawler
        b.mag = b.gun.mag; b.mag2 = 0
        for (i in 0 until 3) b.pool[i] = 0
        val t = AmmoInfo.typeOf(b.gun); b.pool[t] = AmmoInfo.BOX[t] * 2
        b.band = rnd.nextInt(3); b.med = if (rnd.nextFloat() < 0.30f) 1 else 0
        b.shroom = if (rnd.nextFloat() < 0.20f) 1 else 0; b.plates = if (rnd.nextFloat() < 0.25f) 1 else 0
        b.scopeMag = if (rnd.nextFloat() < 0.25f) intArrayOf(2, 4, 8)[rnd.nextInt(3)] else 0
        b.scoped = false; b.scopeCd = between(0.5f, 2f); b.swapCd = 0f
        b.act = 0; b.actT = 0f; b.pickU = -1f; b.pickDone = false; b.pickL = null; b.lootT = null; b.lootAge = 0f; b.scanT = between(0.5f, 2f); b.ignore.clear()
        b.hiding = false; b.hideT = 0f; b.hideCd = 0f; b.burst = 0; b.drumT = null
        b.vestLvl = 0; b.shield = 0f; b.helmLvl = 0; b.helmHp = 0f; b.bleed = 0f; b.ep = 0f; b.epT = 0f; b.swapFrom = null; b.drumBlue = false   // v153
        b.prone = 0f; b.wantProne = false; b.proneCd = between(1f, 3f); b.scopeU = 0f; b.lean = 0f; b.leanWant = 0f; b.leanT = 0f; b.peekCd = between(1f, 3f)   // v154
        b.jumping = false; b.jvy = 0f; b.jumpCd = between(2f, 6f); b.ja.reset(); b.winD = null; b.doorD = null; b.doorU = -1f
        b.stairS = null; b.stairPh = 0; b.stairT = 0f; b.fullWant = null; b.dropType = -1; b.dropCd = between(4f, 8f); updateLoad(b)
    }

    /** v154 BAG: kg the bot carries (same weights as the player's Burden) and the slow-down / lower jump that come from it */
    private fun carryKg(b: Bot): Float {
        var k = 0f
        if (b.hasGun) k += Burden.gunKg(b.gun) + b.mag * Burden.ammoKg(AmmoInfo.typeOf(b.gun))
        val g2 = b.gun2; if (g2 != null) k += Burden.gunKg(g2) + b.mag2 * Burden.ammoKg(AmmoInfo.typeOf(g2))
        for (t in 0 until 3) k += b.pool[t] * Burden.ammoKg(t)
        k += b.med * Burden.MEDKIT + b.band * Burden.BANDAGE + b.shroom * Burden.SHROOM + b.grenades * Burden.GRENADE + b.plates * 0.5f + (if (b.scopeMag > 0) Burden.SCOPE else 0f)
        k += (if (b.shield > 0f) Burden.vestKg(b.vestLvl) else 0f) + (if (b.helmHp > 0f) Burden.helmKg(b.helmLvl) else 0f)
        return k
    }
    private fun updateLoad(b: Bot) { b.kg = carryKg(b); b.loadK = Burden.speedK(b.kg); b.loadJ = Burden.jumpK(b.kg) }

    private fun between(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)

    private fun free(b: Bot, x: Float, z: Float) = !map.terrainBlocked(x, z, 0.45f, b.y) && !map.boxBlocked(x, z, 0.45f, b.y) && !map.circleBlocked(x, z, 0.42f) &&
        (map.waterDepth(x, z) < 0.6f || map.waterDepth(b.x, b.z) >= 0.6f)   // bots do not wade into deep lake water (but are never trapped if they already stand in it)

    var smoked: ((Float, Float, Float, Float) -> Boolean)? = null   // v102: smoke from a blue drum hides the target
    var disguised: ((Float) -> Boolean)? = null   // v103: the player stands still inside an oil barrel (argument = distance in m)

    private fun hasLos(b: Bot, px: Float, py: Float, pz: Float): Boolean {
        val ox = b.eyeX; val oy = b.y + 1.4f * MapData.PLAYER_K * (b.bodyH / BODY_H); val oz = b.eyeZ   // v154: the eye is lower when crouched / prone and moves sideways when leaning
        var dx = px - ox; var dy = py + 0.73f * playerH - oy; var dz = pz - oz
        if (smoked?.invoke(ox, oz, px, pz) == true) return false
        if (disguised?.invoke(hypot(px - ox, pz - oz)) == true) return false
        val d = sqrt(dx * dx + dy * dy + dz * dz); if (d < 0.01f) return true
        dx /= d; dy /= d; dz /= d
        val t = map.rayWorld(ox, oy, oz, dx, dy, dz, d, true)
        return t < 0f || t > d - 0.5f
    }

    /** onHit(damage, botName) is called when a bot bullet hits the player. */
    fun update(dt: Float, clock: Float, px: Float, py: Float, pz: Float, playerAlive: Boolean, zone: Float, zx: Float, zz: Float, zoneDmg: Float, onHit: (Float, String) -> Unit, onThrow: (Bot, Float, Float, Float) -> Unit) {
        now = clock
        val it = tracers.iterator(); while (it.hasNext()) { val t = it.next(); t.life -= dt; if (t.life <= 0f) it.remove() }
        if (!lpInit || dt <= 1e-4f) { lpx = px; lpz = pz; lpInit = true }
        else {
            val k = minOf(1f, dt * 8f)
            val ivx = ((px - lpx) / dt).coerceIn(-12f, 12f); val ivz = ((pz - lpz) / dt).coerceIn(-12f, 12f)
            pvx += (ivx - pvx) * k; pvz += (ivz - pvz) * k
            lpx = px; lpz = pz
        }
        stepSlugs(dt, px, py, pz, playerAlive, onHit)
        for (b in bots) {
            try {
            if (!b.alive) continue
            if (b.air != 3) continue
            b.nadeCd -= dt; b.cooldown -= dt; b.think -= dt; b.barTime = max(0f, b.barTime - dt); b.wanderT -= dt
            b.coverCd -= dt; b.hurtT = max(0f, b.hurtT - dt); b.punchCd -= dt; b.sitT -= dt
            b.scanT -= dt; b.scopeCd -= dt; b.swapCd -= dt; b.hideCd -= dt
            b.jumpCd -= dt; b.peekCd -= dt; b.dropCd -= dt   // v154
            val dx0 = px - b.x; val dz0 = pz - b.z; val dist = hypot(dx0, dz0)
            val thought = b.think <= 0f
            if (thought) {
                b.think = between(.4f, .85f)
                updateLoad(b)   // v154: carried kg -> speed / jump
                val wasVis = b.visible
                val sightR = 53f * sightK * (if (b.scoped) 1.3f else 1f)   // v152: looking through a scope it sees farther
                b.visible = playerAlive && dist < sightR && hasLos(b, px, py, pz)
                if (b.visible && !wasVis) b.cooldown = max(b.cooldown, between(.3f, .85f))   // v152: a real player needs a moment to react to a new enemy
                // bot-vs-bot: nearest visible enemy bot (closer than the player if the player is visible too)
                b.foe = null
                run {
                    var fd = if (b.visible) dist else sightR   // v120: weather / dark limits bot-vs-bot sight too
                    for (o in bots) {
                        if (o === b || !o.alive || o.air != 3) continue
                        val dd = hypot(o.x - b.x, o.z - b.z)
                        if (dd < fd * (1f - 0.35f * o.prone - 0.15f * o.crouch) && hasLos(b, o.x, o.y, o.z)) { fd = dd; b.foe = o }   // v154: a bot lying flat is spotted from a shorter distance
                    }
                }
            }
            b.alertT = max(0f, b.alertT - dt)
            if (b.visible && playerAlive) { b.alertT = 9f; b.lastX = px; b.lastZ = pz }   // v29: it saw you - it remembers where you were for 9 s
            val rad = hypot(b.x - zx, b.z - zz); val urgent = rad > zone - 5f
            if (rad > zone && zoneDmg > 0f) { b.hp -= zoneDmg; if (b.hp <= 0f) { b.alive = false; b.deadAt = clock; continue } }
            // v29: no more wall-hack. A bot goes for you only while it SEES you; after that (or after it HEARD a shot / steps) it walks to the last known spot
            val chase = !urgent && playerAlive && b.visible
            val investigate = !urgent && !chase && b.alertT > 0f
            var foe = b.foe
            if (foe != null && (!foe.alive || foe.air != 3 || hypot(foe.x - b.x, foe.z - b.z) > 60f)) { b.foe = null; foe = null }
            if (b.hp < b.lastHp - 0.01f) {   // v152: a hit interrupts pick-up / bandage / armour plate and throws the scope aim off
                b.hurtT = 3f; b.scoped = false
                if (b.act == 1 || b.act == 2 || b.act == 5 || b.act == 7) cancelAct(b)
            }
            // v153 BLEEDING + MUSHROOM EP: a wound drains HP until a bandage / medkit; EP turns into HP 1 per second. Not counted as a hit (lastHp is set after).
            if (!noDamage) {
                if (b.bleed > 0f) b.hp -= b.bleed * dt
                b.epT += dt
                while (b.epT >= 1f) { b.epT -= 1f; if (b.ep > 0f && b.hp < HP) { b.ep -= 1f; b.hp += 1f } }
                if (b.hp <= 0f) { b.alive = false; b.deadAt = clock; b.diedBy = "bled out"; continue }
            }
            b.lastHp = b.hp
            run {
                if (b.coverT > 0f) b.coverT -= dt
                else if (chase && b.visible && b.hurtT > 0f && dist > 6f && b.coverCd <= 0f) { // smart cover: hurt -> run behind a wall, peek again later
                    val cv = findCover(b, px, py, pz)
                    if (cv != null) { b.coverX = cv[0]; b.coverZ = cv[1]; b.coverT = between(2.5f, 4.5f); b.coverCd = 9f } else b.coverCd = 2f
                }
            }
            val ex = if (foe != null) foe.x else px; val ez = if (foe != null) foe.z else pz
            val ey = if (foe != null) foe.y else py
            val edist = if (foe != null) hypot(foe.x - b.x, foe.z - b.z) else dist
            val engaged = foe != null || (chase && b.visible)
            // v150 FISTS: an armed bot puts the gun away only when the enemy is right on top of it (hands up, boxing), and takes it out again at 3.6 m
            if (b.hasGun) { if (engaged && edist < 2.2f) b.melee = true else if (!engaged || edist > 3.6f) b.melee = false }
            // v152 BRAIN: reload, heal, gun change, scope, hide, loot, red drum
            brain(b, dt, thought, engaged, urgent, edist, ex, ey, ez)
            val fist = b.fists
            val lt = b.lootT
            var gx: Float; var gz: Float
            var gy = b.y   // v154: height of the place it walks to (another floor = it takes a stair)
            if (urgent) { gx = zx; gz = zz }
            else if (b.coverT > 0f) { gx = b.coverX; gz = b.coverZ }
            else if (b.hiding) { gx = b.hideX; gz = b.hideZ }
            else if (foe != null) { gx = foe.x; gz = foe.z; gy = foe.y }
            else if (chase) { gx = px; gz = pz; gy = py }
            else if (lt != null && (b.hp < 120f || !investigate)) { gx = lt.x; gz = lt.z; gy = lt.y }   // v152: it walks to the item it wants (an investigating bot first checks the noise, unless it is hurt and needs medicine)
            else if (investigate) { gx = b.lastX; gz = b.lastZ }
            else {
                if (b.wanderT <= 0f) {
                    b.wanderT = between(6f, 11f)
                    val w = map.randomLand(rnd, b.x, b.z, 25f, 70f); if (w != null) { b.wanderX = w[0]; b.wanderZ = w[2] } else { b.wanderX = b.x; b.wanderZ = b.z }
                }
                gx = b.wanderX; gz = b.wanderZ
            }
            // v154 STAIRS: a goal on another floor (loot upstairs, an enemy on the roof) is reached over the stair of that house: first the foot, then up (or down) the ramp to the landing
            if (gy - b.y > 1.6f || gy - b.y < -1.6f || b.stairS != null) { if (navGoal(b, gx, gy, gz, dt)) { gx = wp[0]; gz = wp[1] } else if (lt != null && gy == lt.y) { b.ignore.add(lt); b.lootT = null } }
            var dx = gx - b.x; var dz = gz - b.z
            if (engaged && !urgent && !fist && edist < 17f && b.coverT <= 0f && !b.hiding) {
                val f = if (sin(clock * .65f + b.avoid) > 0) 1f else -1f
                val old = dx; dx = dz * f; dz = -old * f
                if (edist < 8f) { dx += (b.x - ex) * 1.5f; dz += (b.z - ez) * 1.5f }
            }
            val len = hypot(dx, dz)
            val hideStill = b.hiding && hypot(b.x - b.hideX, b.z - b.hideZ) < 1.3f
            if (b.jumping) {   // v154: in the air (strafe jump / window vault) it keeps flying in the direction it jumped
                val nx = b.x + b.jdx * b.jsp * dt; val nz = b.z + b.jdz * b.jsp * dt
                if (free(b, nx, b.z)) b.x = nx
                if (free(b, b.x, nz)) b.z = nz
                tmp[0] = b.x; tmp[1] = b.y; tmp[2] = b.z; map.resolve(tmp, 0.42f); b.x = tmp[0]; b.z = tmp[2]
                b.speed = b.jsp
            } else if (len > 0.5f) {
                dx /= len; dz /= len
                var best = -1e9f; var bx = 0f; var bz = 0f
                for (a in angles) {
                    val x = dx * cos(a) - dz * sin(a); val z = dx * sin(a) + dz * cos(a)
                    if (free(b, b.x + x * .75f, b.z + z * .75f)) {
                        val score = x * dx + z * dz - abs(a) * .035f
                        if (score > best) { best = score; bx = x; bz = z }
                    }
                }
                var sp = if (urgent || b.coverT > 0f) 4.7f else if (b.hiding) 4.4f else if (fist && engaged) (if (edist > 7f) 4.4f else 3.0f) else if (engaged && edist < 20f) 2.1f
                    else if (engaged && edist > 38f && !b.scoped) 4.6f   // v152: a long way off it runs up to the enemy
                    else if (lt != null && !investigate && hypot(lt.x - b.x, lt.z - b.z) > 14f) 4.6f   // v152: it runs to far loot
                    else 3.65f
                if (fist && engaged && b.coverT <= 0f && edist < 1.45f) sp = 0f   // inside punching range: stop and box
                if (b.scoped) sp *= 0.55f
                if (b.act == 1 || b.act == 2 || b.act == 5 || b.act >= 6 || hideStill) sp = 0f   // picking up, healing, wearing a plate, lying low, opening a door / putting an item down / winding up a window jump: it stands still
                else if (b.act == 3) sp *= 0.8f
                if (lt != null && !engaged && !b.hiding && hypot(lt.x - b.x, lt.z - b.z) < 1.0f) sp = 0f   // stands on the item
                sp *= 1f - 0.45f * b.crouch                                         // a crouched (sit-walking) bot creeps
                sp *= b.loadK                                                       // v154: a heavy bag slows it down (Burden, like the player)
                if (b.prone > 0.02f) sp = min(sp, if (b.prone > 0.6f) 1.1f else 0.4f)   // v154: crawling
                // v154 DOOR: a shut door in its way - it stops in front of it, reaches for the handle and only then the door swings open (no more doors that open by themselves from 2.2 m)
                b.scanDoorT -= dt
                if (b.act == 0 && sp > 0.5f && b.scanDoorT <= 0f) {   // scanned 6 times a second only (many doors / windows on the map)
                    b.scanDoorT = 0.16f
                    val dd = map.doorAhead(b.x, b.y, b.z, bx, bz, 1.5f)
                    if (dd != null) { startDoor(b, dd, engaged); sp = 0f }
                }
                // v154 WINDOW: the straight way to its goal is a wall with a window in it - sometimes it jumps through (glass breaks) instead of looking for the door
                if (b.act == 0 && sp > 0.5f && b.jumpCd <= 0f && b.crouch < 0.4f && b.prone < 0.05f && !b.hiding && hypot(gx - b.x, gz - b.z) > 4f && (urgent || engaged || lt != null || investigate)) {
                    val wd = map.windowAhead(b.x, b.y, b.z, dx, dz, 1.3f)
                    if (wd != null) {
                        b.jumpCd = between(3f, 6f)
                        if (rnd.nextFloat() < 0.65f && windowLandingOk(b, wd, dx, dz) && blockedLine(b.x, b.y + 0.9f * MapData.PLAYER_K, b.z, gx, b.y + 0.9f * MapData.PLAYER_K, gz)) { startWindow(b, wd, dx, dz); sp = 0f }
                    }
                }
                // v154 JUMP-STRAFE: in a fight at mid range a bot now and then jumps while it strafes (a worse shot in the air, see spreadK)
                if (b.act == 0 && sp > 1.8f && b.jumpCd <= 0f && engaged && !urgent && !fist && !b.scoped && b.crouch < 0.3f && b.prone < 0.05f && b.coverT <= 0f && !b.hiding &&
                    edist > 7f && edist < 38f && rnd.nextFloat() < dt * 0.25f) {
                    b.jumpCd = between(6f, 12f); launchJump(b, false, bx, bz, sp)
                }
                val nx = b.x + bx * sp * dt; val nz = b.z + bz * sp * dt
                if (free(b, nx, b.z)) b.x = nx
                if (free(b, b.x, nz)) b.z = nz
                tmp[0] = b.x; tmp[1] = b.y; tmp[2] = b.z; map.resolve(tmp, 0.42f); b.x = tmp[0]; b.z = tmp[2]
                b.speed = if (best > -1e8f) sp else 0f
            } else b.speed = 0f
            if (investigate && hypot(b.lastX - b.x, b.lastZ - b.z) < 3f) b.alertT = minOf(b.alertT, 1f)   // reached the sound: look around a moment, then give up
            val g = map.footY(b.x, b.z, b.y)
            if (!b.fallAir && !b.jumping && b.y - g > Realism.FALL_START) { b.fallAir = true; b.fallVy = 0f; b.fallTop = b.y }   // v29: stepping off a roof / balcony edge is a real fall
            if (b.fallAir) {
                b.fallVy -= 20f * dt; b.y += b.fallVy * dt
                if (b.y <= g) {
                    val h = b.fallTop - g; b.y = g; b.fallAir = false; b.fallVy = 0f
                    val wet = map.waterDepth(b.x, b.z)
                    var dmg = Realism.fallDamage(h); if (wet > 1.25f) dmg = 0f else if (wet > 0.45f) dmg *= 0.4f
                    if (dmg > 0f && !noDamage) {
                        b.hp -= dmg; b.barTime = 3f
                        if (b.hp <= 0f) { b.alive = false; b.deadAt = clock; b.diedBy = "died from a fall"; onBotLand?.invoke(b, h, dmg); continue }
                    }
                    onBotLand?.invoke(b, h, dmg)
                }
            } else if (b.jumping) {   // v154: the jump arc (same 6.2 m/s / 20 m/s2 as the player's)
                b.jvy -= 20f * dt; b.y += b.jvy * dt; if (b.y > b.fallTop) b.fallTop = b.y
                if (b.jvy < 0f && b.y - g > 1.4f) { b.jumping = false; b.fallAir = true; b.fallVy = b.jvy }   // jumped off an edge: a real fall (damage on landing)
                else if (b.jvy <= 0f && b.y <= g) { b.y = g; b.jumping = false; b.jvy = 0f }
            } else b.y += (g - b.y) * minOf(1f, dt * 14f)
            b.ja.update(dt, !(b.jumping || b.fallAir), if (b.jumping) b.jvy else b.fallVy, b.speed, b.prone < 0.05f && b.air == 3)   // v154: jump / landing clip of the player's JumpAnimState
            // v150 SIT: a fighting bot drops into the sit / sit-walk pose now and then (more often when it is hurt) and stands up again when calm, running for cover or the zone.
            // v152: it also sits to bandage / medkit, lies low behind cover, and now and then fights with its FISTS while sitting (like the player can).
            if (b.sitT <= 0f) {
                b.sitT = between(2.2f, 5.0f)
                b.wantSit = if (!fist) (!urgent && b.coverT <= 0f && engaged && edist > 6f && (b.hurtT > 0f || rnd.nextFloat() < 0.45f))
                            else (!urgent && b.coverT <= 0f && engaged && edist < 6f && rnd.nextFloat() < 0.28f)
            }
            if (urgent || b.coverT > 0f || b.act == 1 || (!engaged && !hideStill && b.act != 2)) b.wantSit = false
            if (hideStill || b.act == 2) b.wantSit = true
            // v154 PRONE: a badly hurt bot that hides lies flat behind its cover; a sniper far from the enemy lies down to shoot; it gets up when the enemy comes close, in the zone or when it runs for cover
            b.proneCd -= dt
            if (b.proneCd <= 0f && thought) {
                b.proneCd = between(1.5f, 3f)
                val sn = b.hasGun && (b.gun.cls == "sniper" || b.gun.cls == "amr" || b.gun.cls == "dmr")
                b.wantProne = when {
                    urgent || b.coverT > 0f || fist || b.jumping || b.act == 1 || b.act >= 5 -> false
                    hideStill && b.hp < HP * 0.45f && (!engaged || edist > 15f) -> true
                    sn && engaged && edist > 45f && b.hurtT <= 0f && (b.wantProne || rnd.nextFloat() < 0.35f) -> true
                    b.wantProne && engaged && edist > 14f && b.hurtT <= 0f -> true
                    b.wantProne && !engaged && b.hiding -> true
                    else -> false
                }
                if (map.waterDepth(b.x, b.z) > 0.3f) b.wantProne = false
            }
            if (urgent || fist || b.jumping || b.act == 1 || b.act >= 6 || b.coverT > 0f) b.wantProne = false
            val pt = if (b.wantProne) 1f else 0f
            b.prone = if (b.prone < pt) min(pt, b.prone + dt / 0.75f) else max(pt, b.prone - dt / 0.6f)
            if (b.wantProne || b.prone > 0.02f) b.wantSit = true
            b.scopeU += ((if (b.scoped) 1f else 0f) - b.scopeU) * minOf(1f, dt * (if (b.scoped) 6f else 9f))   // v154: scope up / down animation
            b.lean += (b.leanWant - b.lean) * minOf(1f, dt * Lean.RATE)   // v154: peek
            if (kotlin.math.abs(b.lean) < 0.01f && b.leanWant == 0f) b.lean = 0f
            b.crouch += ((if (b.wantSit) 1f else 0f) - b.crouch) * minOf(1f, dt * 6f)
            b.runW += ((if (b.speed > 4.2f && b.crouch < 0.3f) 1f else 0f) - b.runW) * minOf(1f, dt * 8f)
            b.walk += Gait.omega(b.speed, b.crouch > 0.5f, b.prone > 0.5f, b.runW) * dt
            b.yaw = if (foe != null && !urgent && edist < 55f) atan2(b.x - ex, b.z - ez) else if (chase && dist < 50f) atan2(b.x - px, b.z - pz) else if (b.alertT > 0f && b.speed < 0.4f && !b.jumping && b.act == 0) atan2(b.x - b.lastX, b.z - b.lastZ) else atan2(-dx, -dz)   // v154: standing still after a noise it turns towards it
            // v150 BOXING: the running punch lands when the fist arrives (BoxAnim.PEAK); a new punch of the combo starts when the enemy is in reach
            if (b.punchT > 0f) {
                b.punchT -= dt
                if (b.punchPending && 1f - b.punchT / b.punchDur >= BoxAnim.PEAK[b.punchKind]) { b.punchPending = false; landBotPunch(b, foe, px, py, pz, playerAlive, clock, onHit) }
            } else b.punchPending = false
            if (fist && engaged && edist < 1.9f && b.punchT <= 0f && b.punchCd <= 0f && b.act == 0) startBotPunch(b, clock)
            // v152 SHOOTING: bursts (a real player does not hold the trigger for ever), rounds from the magazine, scope = steadier + farther
            val maxR = if (b.scoped) 95f else 64f
            if (fist || b.act != 0 || (b.hiding && edist > 9f) || (b.prone > 0.12f && b.prone < 0.88f)) {
                // no shooting: fists in the hands, busy (picking up / healing / reloading / changing gun), or lying low
            } else if (b.drumT != null) {
                // v152 RED DRUM: the enemy stands near a red drum - shoot the drum first
                val dr = b.drumT
                if (dr != null && b.cooldown <= 0f && canFire(b)) { b.cooldown = gunCd(b); fireDrum(b, dr, clock) }
            } else if (foe != null) {
                if (b.grenades > 0 && b.nadeCd <= 0f && edist > 10f && edist < 28f) { b.grenades--; b.nadeCd = between(6f, 12f); onThrow(b, foe.x, foe.y, foe.z) }
                if (b.cooldown <= 0f && edist < maxR && canFire(b)) { b.cooldown = gunCd(b); shootBot(b, foe, clock, spreadK(b)) }
            } else if (playerAlive && b.visible) {
                if (b.grenades > 0 && b.nadeCd <= 0f && dist > 10f && dist < 28f) { b.grenades--; b.nadeCd = between(6f, 12f); onThrow(b, px, py, pz) }
                if (b.cooldown <= 0f && dist < maxR && canFire(b)) { b.cooldown = gunCd(b); shoot(b, px, py, pz, onHit, spreadK(b), clock) }
            } else if (playerAlive && !b.visible && b.alertT > 3f && b.grenades > 0 && b.nadeCd <= 0f && b.hurtT <= 0f && thought) {
                // v153 GRENADE vs COVER: the enemy ducked behind a wall; the bot throws at the spot where it last saw it (not at the real position: no wall-hack), now and then
                val gd = hypot(b.lastX - b.x, b.lastZ - b.z); val gy = map.footY(b.lastX, b.lastZ, b.y)
                if (gd > 9f && gd < 26f && blockedLine(b.x, b.y + EYE, b.z, b.lastX, gy + 1.2f, b.lastZ) && rnd.nextFloat() < 0.4f) { b.grenades--; b.nadeCd = between(8f, 14f); onThrow(b, b.lastX, gy, b.lastZ) }
            }
        } catch (e: Exception) {   // v154 safety net: one bot's mistake must never close the game - log it, reset the new v154 states of that bot and go on
                android.util.Log.e("Bots", "bot update failed: " + b.name, e)
                b.act = 0; b.pickU = -1f; b.doorU = -1f; b.doorD = null; b.winD = null; b.jumping = false; b.stairS = null; b.dropType = -1; b.leanWant = 0f; b.lean = 0f; b.wantProne = false
            }
        }
    }

    // ---------------------------------------------------------------- v152 real-player brain
    private fun cancelAct(b: Bot) { b.act = 0; b.pickU = -1f; b.pickDone = false; b.pickL = null; b.doorU = -1f; b.doorD = null; b.dropType = -1 }

    /** progress of what the bot is busy with; the result of it lands when the time is up */
    private fun stepAct(b: Bot, dt: Float) {
        if (b.act == 0) { b.pickU = -1f; return }
        b.actT -= dt
        if (b.act == 1) {
            b.pickU = (1f - b.actT / b.actDur).coerceIn(0f, 1f)
            if (!b.pickDone && b.pickU >= PickupAnim.COMMIT) { b.pickDone = true; commitPickup(b) }
        }
        if (b.act == 6) {   // v154 DOOR: the handle is turned at 55 % of the animation - the door starts to swing then
            val u = (1f - b.actT / b.actDur).coerceIn(0f, 1f); b.doorU = u
            if (!b.pickDone && u >= 0.55f) { b.pickDone = true; b.doorD?.botOk = 1.6f }
        }
        if (b.act == 7) b.pickU = (0.80f - 0.46f * (1f - b.actT / b.actDur)).coerceIn(0.30f, 0.80f)   // v154: the PickupAnim runs backwards: hand from the backpack down to the ground
        if (b.actT <= 0f) {
            when (b.act) {
                1 -> if (!b.pickDone) commitPickup(b)
                6 -> { if (!b.pickDone) b.doorD?.botOk = 1.6f; b.doorD = null; b.doorU = -1f }
                7 -> commitDrop(b)
                8 -> launchJump(b, true, b.jdx, b.jdz, 4.2f)
                2 -> finishHeal(b)
                3 -> finishReload(b)
                5 -> { if (b.plates > 0) { b.plates--; b.shield = minOf(100f, b.shield + 40f) } }   // v153: like the player's plate: +40 armour points, used up only when it is on
                4 -> b.swapFrom = null
            }
            b.act = 0; b.pickU = -1f; b.pickDone = false; b.pickL = null
        }
    }

    // ---------------------------------------------------------------- v154 door / window / jump / stairs / bag
    /** v154 DOOR: stop in front of the shut door and reach for the handle (the door opens at 55 % of the animation, see stepAct) */
    private fun startDoor(b: Bot, d: MapData.Dyn, engaged: Boolean) {
        b.act = 6; b.actDur = if (engaged) between(0.28f, 0.4f) else between(0.5f, 0.85f); b.actT = b.actDur
        b.doorD = d; b.doorU = 0f; b.pickDone = false; b.scoped = false
    }

    /** v154 WINDOW: the far side of the pane must be about as high as the bot's floor (no jump out of an upstairs window) and not deep water */
    private fun windowLandingOk(b: Bot, d: MapData.Dyn, dx: Float, dz: Float): Boolean {
        val bx = d.box
        val fx = (bx.minX + bx.maxX) * 0.5f + dx * 1.7f; val fz = (bx.minZ + bx.maxZ) * 0.5f + dz * 1.7f
        return map.footY(fx, fz, b.y) >= b.y - 0.5f && map.waterDepth(fx, fz) < 0.5f
    }

    /** v154 WINDOW: a short crouch / wind-up, then launchJump(vault = true) breaks the pane and goes through */
    private fun startWindow(b: Bot, d: MapData.Dyn, dx: Float, dz: Float) {
        b.act = 8; b.actDur = between(0.3f, 0.5f); b.actT = b.actDur; b.winD = d; b.jdx = dx; b.jdz = dz; b.scoped = false
    }

    /** v154 JUMP: vault = through the window b.winD (an intact pane breaks first, the vault clip plays); else a strafe jump. Same 6.2 m/s take-off as the player (lower with a heavy bag). */
    private fun launchJump(b: Bot, vault: Boolean, dx: Float, dz: Float, sp: Float) {
        if (b.jumping || b.fallAir || !b.alive) return
        if (vault) { val d = b.winD; if (d != null && !d.broken) { val cb = onBreakPane; if (cb != null) cb(d) else map.breakPane(d) }; b.winD = null }
        b.jumping = true; b.jvy = 6.2f * b.loadJ; b.jdx = dx; b.jdz = dz; b.jsp = sp; b.ja.vault = vault; b.fallTop = b.y
        onJump?.invoke(b)
    }

    private val wp = FloatArray(2)

    /**
     * v154 STAIRS: where the bot walks to reach (gx, gy, gz). Same floor = straight (wp = the goal). Another floor = over the stair of that house:
     * phase 0 walk to the foot, phase 1 up (or down) the ramp to the landing; when it stands on the landing the next stair of the chain is chosen.
     * false = no stair leads there (the caller gives the goal up).
     */
    private fun navGoal(b: Bot, gx: Float, gy: Float, gz: Float, dt: Float): Boolean {
        wp[0] = gx; wp[1] = gz
        val dy = gy - b.y
        if (dy > -1.6f && dy < 1.6f) { b.stairS = null; return true }
        var s = b.stairS
        if (s != null && b.stairUp != (dy > 0f)) { s = null; b.stairS = null }
        if (s == null) {
            s = map.stairChoose(b.x, b.y, b.z, gx, gy, gz) ?: return false
            b.stairS = s; b.stairPh = 0; b.stairT = 0f; b.stairUp = dy > 0f
        }
        b.stairT += dt
        val up = b.stairUp
        val ex = if (up) s.bx else s.ux; val ez = if (up) s.bz else s.uz       // foot of the way
        val fx = if (up) s.ux else s.bx; val fz = if (up) s.uz else s.bz       // landing at the end of the way
        val fy = if (up) s.topY else s.lowY
        if (b.stairPh == 0 && hypot(b.x - ex, b.z - ez) < 0.9f) b.stairPh = 1
        if (b.stairPh == 1 && hypot(b.x - fx, b.z - fz) < 0.9f && kotlin.math.abs(b.y - fy) < 0.6f) { b.stairS = null; return true }   // on the landing: the next call looks for the next stair
        if (b.stairT > 30f) { b.stairS = null; return false }
        if (b.stairPh == 0) { wp[0] = ex; wp[1] = ez } else { wp[0] = fx; wp[1] = fz }
        return true
    }

    private fun netKg(b: Bot, l: Loot): Float = when (l.type) {
        LootType.WEAPON -> {
            val g = Weapons.ALL[l.sub]; val g2 = b.gun2
            val full = Burden.gunKg(g) + (if (l.ammo in 0..g.mag) l.ammo else g.mag) * Burden.ammoKg(AmmoInfo.typeOf(g))
            if (b.hasGun && g2 != null) full - Burden.gunKg(if (gunScore(b.gun) <= gunScore(g2)) b.gun else g2) else full   // with both hands full the weaker gun goes down
        }
        LootType.AMMO -> { val t = l.sub; val have = if (l.qty > 0) l.qty else AmmoInfo.BOX[t]; max(0, min(have, AmmoInfo.CAP[t] - b.pool[t])) * Burden.ammoKg(t) }
        LootType.MEDKIT -> Burden.MEDKIT
        LootType.BANDAGE -> Burden.BANDAGE
        LootType.SHROOM -> Burden.SHROOM
        LootType.GRENADE -> Burden.GRENADE
        LootType.SCOPE -> if (b.scopeMag > 0) 0f else Burden.SCOPE
        LootType.VEST -> Burden.vestKg(l.sub) - (if (b.shield > 0f) Burden.vestKg(b.vestLvl) else 0f)
        LootType.VEST4 -> Burden.vestKg(4) - (if (b.shield > 0f) Burden.vestKg(b.vestLvl) else 0f)
        LootType.HELM4 -> Burden.helmKg(4) - (if (b.helmHp > 0f) Burden.helmKg(b.helmLvl) else 0f)
        LootType.ARMOR -> 0.5f
        else -> 0f
    }

    private fun setDrop(b: Bot, type: Int, sub: Int, qty: Int) {
        b.act = 7; b.actDur = 0.9f; b.actT = 0.9f; b.pickU = 0.80f; b.pickDone = false; b.scoped = false
        b.dropType = type; b.dropSub = sub; b.dropQty = qty; b.dropCd = between(5f, 9f)
    }

    /**
     * v154 BAG FULL: a thing it wants does not fit (or it carries too much): it puts the least useful thing on the ground - rounds of a type none of its guns shoots,
     * a second mushroom / grenade, rounds above 2.5 boxes, bandages above 3, a weak second gun - and bends down to do it (PickupAnim backwards).
     */
    private fun chooseDrop(b: Bot) {
        val g2 = b.gun2
        val t0 = if (b.hasGun) AmmoInfo.typeOf(b.gun) else -1; val t1 = if (g2 != null) AmmoInfo.typeOf(g2) else -1
        for (t in 0 until 3) if (t != t0 && t != t1 && b.pool[t] >= 4) { setDrop(b, LootType.AMMO, t, b.pool[t]); return }
        if (b.shroom > 1) { setDrop(b, LootType.SHROOM, 0, 1); return }
        if (b.grenades > 1) { setDrop(b, LootType.GRENADE, 0, 1); return }
        for (t in 0 until 3) if ((t == t0 || t == t1) && b.pool[t] > AmmoInfo.BOX[t] * 5 / 2) { setDrop(b, LootType.AMMO, t, AmmoInfo.BOX[t]); return }
        if (b.band > 3) { setDrop(b, LootType.BANDAGE, 0, 1); return }
        if (g2 != null && (gunScore(g2) < 0.8f * gunScore(b.gun) || b.kg > BAG_KG + 3f)) { setDrop(b, LootType.WEAPON, 0, 0); return }
        if (b.kg > BAG_KG + 3f) {
            var bt = -1; var bk = 0f
            for (t in 0 until 3) { val k = b.pool[t] * Burden.ammoKg(t); if (k > bk) { bk = k; bt = t } }
            if (bt >= 0 && b.pool[bt] >= 8) setDrop(b, LootType.AMMO, bt, b.pool[bt] / 2)
        }
    }

    /** the item leaves the bag and lies in front of the bot's feet (the bot ignores it from now on) */
    private fun commitDrop(b: Bot) {
        var l: Loot? = null
        when (b.dropType) {
            LootType.AMMO -> { val n = min(b.dropQty, b.pool[b.dropSub]); if (n > 0) { b.pool[b.dropSub] -= n; l = onDropItem?.invoke(b, LootType.AMMO, b.dropSub, n) } }
            LootType.SHROOM -> if (b.shroom > 0) { b.shroom--; l = onDropItem?.invoke(b, LootType.SHROOM, 0, 0) }
            LootType.GRENADE -> if (b.grenades > 0) { b.grenades--; l = onDropItem?.invoke(b, LootType.GRENADE, 0, 0) }
            LootType.BANDAGE -> if (b.band > 0) { b.band--; l = onDropItem?.invoke(b, LootType.BANDAGE, 0, 0) }
            LootType.WEAPON -> { val g2 = b.gun2; if (g2 != null) { l = onDropGun?.invoke(b, g2, b.mag2); b.gun2 = null; b.mag2 = 0 } }
        }
        if (l != null) { b.ignore.add(l); if (b.ignore.size > 12) b.ignore.removeAt(0) }
        b.dropType = -1; updateLoad(b)
        onSfx?.invoke(b, "bag", 18f, 0.7f)
    }

    /** v154 PEEK: the side (+1 right / -1 left of the bot, seen from the direction of the last known enemy place) from which a lean opens a line to it, or 0 */
    private fun pickPeekSide(b: Bot): Float {
        val yaw0 = atan2(b.x - b.lastX, b.z - b.lastZ)
        val gy = map.footY(b.lastX, b.lastZ, b.y) + 1.3f
        val oy = b.y + 1.4f * MapData.PLAYER_K * (b.bodyH / BODY_H)
        if (!blockedLine(b.x, oy, b.z, b.lastX, gy, b.lastZ)) return 0f   // it already sees the place: no need to lean
        val first = if (rnd.nextBoolean()) 1f else -1f
        for (k in 0 until 2) {
            val sd = if (k == 0) first else -first
            val ex = b.x + cos(yaw0) * Lean.DIST * sd; val ez = b.z - sin(yaw0) * Lean.DIST * sd
            if (map.boxBlocked(ex, ez, 0.12f, b.y + 1.0f)) continue   // the head would be in the wall
            if (!blockedLine(ex, oy, ez, b.lastX, gy, b.lastZ)) return sd
        }
        return 0f
    }

    private fun startHeal(b: Bot, item: Int) {
        b.act = 2; b.actItem = item; b.scoped = false
        b.actDur = if (item == 0) 2.2f else if (item == 1) Realism.BANDAGE_TIME else 1.4f
        b.actT = b.actDur
        onSfx?.invoke(b, if (item == 0) "medkit" else "heal", 24f, 0.8f)
    }

    private fun finishHeal(b: Bot) {
        when (b.actItem) {
            0 -> { if (b.med > 0) { b.med--; b.hp = minOf(HP, b.hp + 100f); b.bleed = 0f } }   // v153: a medkit stops bleeding
            1 -> { if (b.band > 0) { b.band--; b.hp = minOf(HP, b.hp + Realism.BANDAGE_HP); b.bleed = 0f } }   // v153: a bandage stops bleeding
            else -> { if (b.shroom > 0) { b.shroom--; b.ep = minOf(250f, b.ep + 60f) } }   // v153: +60 EP that heal 1 HP per second (was +45 HP at once)
        }
    }

    private fun startPlate(b: Bot) {
        b.act = 5; b.actDur = 1.6f; b.actT = 1.6f; b.scoped = false
        onSfx?.invoke(b, "bag", 20f, 0.7f)
    }

    private fun startPickup(b: Bot, l: Loot) {
        b.act = 1; b.actDur = 1.15f; b.actT = 1.15f; b.pickU = 0f; b.pickDone = false; b.pickL = l; b.scoped = false
    }

    private fun startReload(b: Bot) {
        if (b.act != 0 || !b.hasGun) return
        val g = b.gun; val t = AmmoInfo.typeOf(g)
        if (b.mag >= g.mag || b.pool[t] <= 0) return
        b.act = 3; b.actDur = g.reload * between(0.9f, 1.15f); b.actT = b.actDur; b.scoped = false; b.burst = 0
        onSfx?.invoke(b, "reload", 26f, 0.8f)
    }

    private fun finishReload(b: Bot) {
        val g = b.gun; val t = AmmoInfo.typeOf(g)
        val n = minOf(g.mag - b.mag, b.pool[t])
        if (n > 0) { b.mag += n; b.pool[t] -= n }
    }

    /** the other gun comes into the hands (quick change) */
    private fun swapGun(b: Bot) {
        val g2 = b.gun2 ?: return
        if (b.act != 0) return
        val g1 = b.gun; val m1 = b.mag
        b.gun = g2; b.mag = b.mag2
        b.gun2 = g1; b.mag2 = m1; b.swapFrom = g1   // v153: the old gun is drawn lowering
        b.act = 4; b.actDur = 0.45f; b.actT = 0.45f; b.scoped = false; b.burst = 0; b.swapCd = 6f
        onSfx?.invoke(b, "bag", 18f, 0.7f)
    }

    /** the magazine is empty: change to the other gun if it has rounds, else reload; no rounds at all = the bot fights with its fists (Bot.fists) */
    private fun outOfRounds(b: Bot) {
        if (b.act != 0 || !b.hasGun) return
        val g2 = b.gun2
        if (g2 != null && (b.mag2 > 0 || b.pool[AmmoInfo.typeOf(g2)] > 0) && b.pool[AmmoInfo.typeOf(b.gun)] <= 0) swapGun(b)
        else if (b.pool[AmmoInfo.typeOf(b.gun)] > 0) startReload(b)
        else if (g2 != null && b.mag2 > 0) swapGun(b)
    }

    /** true = a round can go now; false = clicked empty and the bot starts to reload / change gun */
    private fun canFire(b: Bot): Boolean {
        if (b.mag > 0) return true
        outOfRounds(b)
        return false
    }

    /** pause until the next trigger pull: bursts of 2-4 rounds for automatic guns, single shots (a little slower than the gun can) for semi-auto guns */
    private fun gunCd(b: Bot): Float {
        val g = b.gun
        if (g.semi) return between(g.delay + 0.15f, g.delay + 0.7f)
        if (b.burst <= 0) b.burst = 2 + rnd.nextInt(3)
        b.burst--
        return if (b.burst > 0) max(g.delay, 0.085f) else between(1.0f, 2.0f)
    }

    private fun spreadK(b: Bot): Float = (if (b.scoped) 0.5f else 1f) * (if (b.gun.semi) 1f else 1.2f) * (if (b.jumping) 1.9f else 1f) * (1f - 0.25f * b.prone)   // v154: a worse shot in the air, a steadier one lying down

    /** damage of one bot bullet relative to the 9 of the difficulty setting: heavy guns hit harder, automatic guns a little softer (they fire more often now) */
    private fun dmgScale(g: Gun): Float = if (g.semi) (g.damage / 17f).coerceIn(1f, 2.6f) else (g.damage / 17f).coerceIn(0.8f, 1.3f) * 0.85f

    private fun gunScore(g: Gun): Float = g.damage * (if (g.pellets > 1) 3f else 1f) / max(0.1f, g.delay + 0.25f) * (0.6f + g.eff / 250f)

    /** how well a gun fits a fight at distance d (m) - a shotgun up close, a sniper far away; an empty gun is worth little */
    private fun suit(g: Gun, d: Float, rounds: Int, pool: Int): Float {
        val base = when {
            g.cls == "shotgun" -> if (d < 14f) 3f else if (d < 25f) 1f else 0.3f
            g.cls == "sniper" || g.cls == "amr" -> if (d > 45f) 3f else if (d > 25f) 1.6f else 0.5f
            g.cls == "dmr" -> if (d > 35f) 2.6f else if (d > 18f) 2f else 0.8f
            g.pistol -> if (d < 12f) 1.4f else 0.6f
            else -> if (d < 40f) 2.4f else 1.3f
        }
        return if (rounds <= 0 && pool <= 0) 0.05f else if (rounds <= 0) base * 0.5f else base
    }

    /** how much the bot wants this ground item: 0 = leave it, higher = more important (the bot goes for the smallest distance / want) */
    private fun want(b: Bot, l: Loot): Float {
        val w = wantRaw(b, l)
        if (w <= 0f) return 0f
        if (b.kg + netKg(b, l) > BAG_KG) {   // v154: it does not fit in the bag - a wanted item makes the bot put something less useful down first (brain)
            if (w >= 1.2f && (b.fullWant == null || w > b.fullW)) { b.fullWant = l; b.fullW = w }
            return 0f
        }
        return w
    }

    private fun wantRaw(b: Bot, l: Loot): Float {
        val g2 = b.gun2
        return when (l.type) {
            LootType.WEAPON -> {
                val g = Weapons.ALL[l.sub]
                if (!b.hasGun) 3f
                else if (g.id == b.gun.id || (g2 != null && g.id == g2.id)) 0f
                else if (g2 == null) 1.6f
                else if (gunScore(g) > 1.3f * minOf(gunScore(b.gun), gunScore(g2))) 1.2f else 0f
            }
            LootType.AMMO -> {
                val t = l.sub
                val has = (b.hasGun && AmmoInfo.typeOf(b.gun) == t) || (g2 != null && AmmoInfo.typeOf(g2) == t)
                if (!has) 0f else if (b.pool[t] < AmmoInfo.BOX[t]) 2.5f else if (b.pool[t] < AmmoInfo.CAP[t] / 2) 1.3f else 0f
            }
            LootType.MEDKIT -> if (b.med < 2) (if (b.hp < 100f) 3f else 1.4f) else 0f
            LootType.BANDAGE -> if (b.band < 4) (if (b.hp < 130f && b.med == 0) 2.2f else 1.0f) else 0f
            LootType.SHROOM -> if (b.shroom < 2) 0.9f else 0f
            LootType.GRENADE -> if (b.grenades < 3) 1.0f else 0f
            LootType.VEST -> if (b.vestLvl < l.sub || (b.vestLvl == l.sub && b.shield < 50f)) 2.0f else 0f   // v153
            LootType.VEST4 -> if (b.vestLvl < 4 || b.shield < 50f) 3.0f else 0f
            LootType.HELM4 -> if (b.helmLvl < 4 || b.helmHp < 50f) 2.5f else 0f
            LootType.ARMOR -> if (b.plates < 2) 1.1f else 0f
            LootType.SCOPE -> if (b.hasGun && !b.gun.pistol && b.scopeMag < l.sub) 1.0f else 0f
            else -> 0f
        }
    }

    /** the best item within 32 m (same floor): smallest distance / want */
    private fun pickLoot(b: Bot): Loot? {
        val list = lootList ?: return null
        var best: Loot? = null; var bs = 1e9f
        val maxR = 32f
        b.fullWant = null; b.fullW = 0f   // v154
        try {
            val n = list.size
            var i = 0
            while (i < n) {
                val l = list[i]; i++
                if (!l.active || l.held) continue
                val dx = l.x - b.x; if (dx > maxR || dx < -maxR) continue
                val dz = l.z - b.z; if (dz > maxR || dz < -maxR) continue
                val c = l.crate; if (c != null && c.grow < 0.9f) continue
                val w = want(b, l); if (w <= 0f) continue
                val d = hypot(dx, dz); if (d > maxR) continue
                if (b.ignore.contains(l)) continue
                var extra = 0f
                if (abs(l.y - b.y) > 2.2f) { if (map.stairChoose(b.x, b.y, b.z, l.x, l.y, l.z) == null) continue; extra = 14f }   // v154: another floor only if a stair leads there (a bit less attractive than the same floor)
                val sc = (d + extra) / w
                if (sc < bs) { bs = sc; best = l }
            }
        } catch (e: IndexOutOfBoundsException) { /* the list changed under us: use what we have */ }
        return best
    }

    /** the item is in the hands: it goes into the pockets */
    private fun commitPickup(b: Bot) {
        val l = b.pickL ?: return
        if (!l.active || abs(l.x - b.x) > 2.6f || abs(l.z - b.z) > 2.6f) return
        var gone = true
        when (l.type) {
            LootType.WEAPON -> takeWeapon(b, l)
            LootType.AMMO -> {
                val t = l.sub; val have = if (l.qty > 0) l.qty else AmmoInfo.BOX[t]
                val n = minOf(have, AmmoInfo.CAP[t] - b.pool[t])
                if (n <= 0) gone = false else { b.pool[t] += n; if (n < have) { l.qty = have - n; gone = false } }
            }
            LootType.MEDKIT -> b.med++
            LootType.BANDAGE -> b.band++
            LootType.SHROOM -> b.shroom++
            LootType.GRENADE -> b.grenades++
            LootType.VEST -> { b.vestLvl = l.sub; b.shield = 100f }   // v153: worn at once, like the player
            LootType.VEST4 -> { b.vestLvl = 4; b.shield = 100f }
            LootType.HELM4 -> { b.helmLvl = 4; b.helmHp = 100f }
            LootType.ARMOR -> b.plates++
            LootType.SCOPE -> b.scopeMag = max(b.scopeMag, l.sub)
            else -> gone = false
        }
        if (gone) l.active = false else b.ignore.add(l)
        onSfx?.invoke(b, if (l.type == LootType.WEAPON) "lootG" else "loot", 22f, 0.9f)
    }

    private fun takeWeapon(b: Bot, l: Loot) {
        val g = Weapons.ALL[l.sub]
        val m = if (l.ammo in 0..g.mag) l.ammo else g.mag
        val g2 = b.gun2
        if (!b.hasGun) { b.gun = g; b.mag = m; b.hasGun = true; b.melee = false; b.burst = 0; return }
        if (g2 == null) { b.gun2 = g; b.mag2 = m; return }
        // both guns are taken: the weaker one is put on the ground (with the rounds still in it)
        if (gunScore(b.gun) <= gunScore(g2)) { onDropGun?.invoke(b, b.gun, b.mag)?.let { b.ignore.add(it) }; b.gun = g; b.mag = m; b.burst = 0 }   // v154: it never picks the dropped gun up again
        else { onDropGun?.invoke(b, g2, b.mag2)?.let { b.ignore.add(it) }; b.gun2 = g; b.mag2 = m }
    }

    /** reload / heal / gun change / scope / hide / loot / red-drum decisions of one bot (called every frame) */
    private fun brain(b: Bot, dt: Float, thought: Boolean, engaged: Boolean, urgent: Boolean, edist: Float, ex: Float, ey: Float, ez: Float) {
        stepAct(b, dt)
        val fist = b.fists
        val noHeal = b.med <= 0 && b.band <= 0 && b.shroom <= 0
        val tx = if (engaged) ex else b.lastX; val tz = if (engaged) ez else b.lastZ
        // a real player stops looting when an enemy shows up
        if ((b.act == 1 || b.act == 7) && engaged && edist < 30f) cancelAct(b)
        // ---- HIDE: badly hurt and nothing to heal with -> run behind cover, crouch there and wait
        if (b.hiding) {
            b.hideT -= dt
            val reached = hypot(b.x - b.hideX, b.z - b.hideZ) < 1.3f
            if (b.hideT <= 0f || b.hp >= HP * 0.5f || urgent || (engaged && edist < 8f && reached)) { b.hiding = false; b.hideCd = 4f }
            else if (reached && engaged && b.hurtT > 2.4f) { b.hiding = false; b.hideCd = 0f }   // found and shot at: look for another hiding place
        }
        if (!b.hiding && b.act == 0 && b.hideCd <= 0f && !urgent && b.hp < HP * 0.35f && noHeal && (engaged || b.hurtT > 0f || b.alertT > 0f)) {
            b.hideCd = 2f
            val cv = findCover(b, tx, ey, tz)
            if (cv != null) { b.hiding = true; b.hideX = cv[0]; b.hideZ = cv[1]; b.hideT = between(10f, 22f); b.coverT = 0f; b.scoped = false; b.lootT = null }
        }
        // ---- HEAL / ARMOUR PLATE: when no enemy is near and nothing has hit it for a second
        if (b.act == 0 && !(engaged && edist < 28f) && b.hurtT < 2f) {
            var item = -1
            if (b.bleed > 0f) item = if (b.band > 0) 1 else if (b.med > 0) 0 else -1   // v153: bleeding first
            if (item < 0 && b.hp < 130f) item = if (b.hp < 90f && b.med > 0) 0 else if (b.band > 0) 1 else if (b.shroom > 0 && b.ep < 40f) 2 else if (b.med > 0) 0 else -1
            if (item < 0 && b.shroom > 0 && b.ep < 20f && b.hp < 160f) item = 2   // v153: a mushroom heals slowly, so it is eaten earlier
            if (item >= 0) startHeal(b, item)
            else if (b.plates > 0 && b.shield < 60f) startPlate(b)   // v153: the plate is counted when it is worn (stepAct)
        }
        // ---- RELOAD (empty magazine at once, a half-empty one when it is calm)
        if (b.hasGun && b.act == 0) {
            if (b.mag <= 0) outOfRounds(b)
            else if (!engaged && b.mag < b.gun.mag / 2 && b.pool[AmmoInfo.typeOf(b.gun)] > 0) startReload(b)
        }
        // ---- CHANGE GUN: shotgun / SMG up close, sniper far away
        val g2 = b.gun2
        if (b.hasGun && g2 != null && b.act == 0 && b.swapCd <= 0f && engaged) {
            val s1 = suit(b.gun, edist, b.mag, b.pool[AmmoInfo.typeOf(b.gun)]); val s2 = suit(g2, edist, b.mag2, b.pool[AmmoInfo.typeOf(g2)])
            if (s2 > s1 * 1.6f) swapGun(b)
        }
        // ---- SCOPE on / off
        val cls = b.gun.cls
        val optic = b.hasGun && !b.gun.pistol && (b.scopeMag > 0 || cls == "sniper" || cls == "amr" || cls == "dmr")
        if (!optic || fist || b.act != 0 || b.hiding || (engaged && edist < 12f) || b.hurtT > 2.5f) b.scoped = false
        else if (b.scopeCd <= 0f) {
            b.scopeCd = between(0.8f, 1.8f)
            b.scoped = engaged && edist > (if (cls == "smg") 28f else 20f)
        }
        // ---- v154 BAG FULL: something it wants does not fit (or it is overloaded) -> put the least useful thing down
        if (b.act == 0 && b.dropCd <= 0f && thought && !engaged && !urgent && b.hurtT <= 0f && !b.hiding && b.coverT <= 0f) {
            val fw = b.fullWant
            if (b.kg > BAG_KG + 3f || (fw != null && fw.active)) { b.dropCd = between(2f, 4f); chooseDrop(b) }
        }
        // ---- v154 LEAN / PEEK: waiting behind cover after a noise / a lost enemy, it leans out to the side that opens a view on the last known spot, holds it a moment, and goes back
        b.leanT -= dt
        if (b.leanT <= 0f) b.leanWant = 0f
        val atCover = (b.coverT > 0f && hypot(b.x - b.coverX, b.z - b.coverZ) < 1.3f) || (b.hiding && hypot(b.x - b.hideX, b.z - b.hideZ) < 1.3f)
        if (b.hurtT > 1.5f || b.act != 0 || fist || b.jumping || b.prone > 0.3f || urgent) { b.leanWant = 0f; b.leanT = 0f }
        else if (b.leanWant == 0f && thought && b.peekCd <= 0f && atCover && !engaged && b.alertT > 0f && b.speed < 0.5f) {
            b.peekCd = between(2.5f, 5.5f)
            val side = pickPeekSide(b)
            if (side != 0f && rnd.nextFloat() < 0.75f) { b.leanWant = side; b.leanT = between(0.9f, 1.8f) }
        }
        // ---- LOOT: look around now and then, walk to the item, pick it up
        if (engaged || urgent || b.hiding || b.coverT > 0f) { if (b.act == 0) b.lootT = null }
        else if (b.act == 0 && b.scanT <= 0f) {
            b.scanT = between(1.0f, 2.2f)
            if (b.lootT == null) { b.lootT = pickLoot(b); b.lootAge = 0f }
        }
        val l1 = b.lootT
        if (l1 != null) {
            if (!l1.active) b.lootT = null
            else if (b.act == 0) {
                b.lootAge += dt
                if (b.lootAge > (if (b.stairS != null || abs(l1.y - b.y) > 2.2f) 45f else 22f)) { b.ignore.add(l1); if (b.ignore.size > 10) b.ignore.removeAt(0); b.lootT = null }   // cannot get there (wall / stairs): give up on it
                else if (hypot(l1.x - b.x, l1.z - b.z) < 1.2f && abs(l1.y - b.y) < 2.2f) startPickup(b, l1)
            }
        }
        // ---- RED DRUM: the enemy stands next to a red drum -> shoot the drum, then go on with the gun
        val dm = b.drumT
        if (dm != null && (!dm.alive || !engaged || b.mag <= 0 || (!b.drumBlue && hypot(dm.x - ex, dm.z - ez) > 7.5f))) {
            b.drumT = null
            // v153 SMOKE COVER: the blue drum burst - the bot now goes behind cover (and can bandage there)
            if (b.drumBlue && !dm.alive) { val cv = findCover(b, ex, ey, ez); if (cv != null) { b.coverX = cv[0]; b.coverZ = cv[1]; b.coverT = between(3f, 5f); b.coverCd = 6f } }
            b.drumBlue = false
        }
        if (thought && engaged && !fist && b.act == 0 && b.mag > 0 && !b.hiding && b.drumT == null && edist < 75f) b.drumT = findDrum(b, ex, ey, ez)
        // v153 SMOKE COVER: hurt and the enemy is far -> shoot a blue drum that stands between them (3 hits = smoke screen), then take cover
        if (thought && engaged && !fist && b.act == 0 && b.mag > 0 && !b.hiding && b.drumT == null && edist > 12f && (b.hp < 110f || b.hurtT > 0f) && rnd.nextFloat() < 0.5f) {
            val sd = findSmokeDrum(b, ex, ez); if (sd != null) { b.drumT = sd; b.drumBlue = true }
        }
    }

    /** a red drum that stands within 5 m of the target (its blast kills inside 6 m), 13-60 m from the bot and in its line of sight */
    private fun findDrum(b: Bot, tx: Float, ty: Float, tz: Float): BarrelSystem.Barrel? {
        val list = drums?.invoke() ?: return null
        var best: BarrelSystem.Barrel? = null; var bd = 1e9f
        val ox = b.x; val oy = b.y + EYE; val oz = b.z
        val maxD = if (b.scoped) 85f else 60f
        for (d in list) {
            if (!d.alive || !d.red) continue
            val ddx = d.x - tx; val ddz = d.z - tz
            if (ddx > 5.2f || ddx < -5.2f || ddz > 5.2f || ddz < -5.2f) continue
            val dt2 = hypot(ddx, ddz); if (dt2 > 5.2f || abs(d.y - ty) > 2.5f) continue
            val db = hypot(d.x - b.x, d.z - b.z); if (db < 13f || db > maxD) continue
            if (blockedLine(ox, oy, oz, d.x, d.y + 0.55f, d.z)) continue
            if (dt2 < bd) { bd = dt2; best = d }
        }
        return best
    }

    /** v153 SMOKE COVER: a BLUE drum 5-22 m from the bot, near the line to the enemy, nearer to the bot than to the enemy, in the bot's line of sight */
    private fun findSmokeDrum(b: Bot, tx: Float, tz: Float): BarrelSystem.Barrel? {
        val list = drums?.invoke() ?: return null
        val ex = tx - b.x; val ez = tz - b.z; val el = hypot(ex, ez); if (el < 12f) return null
        var best: BarrelSystem.Barrel? = null; var bd = 1e9f
        for (d in list) {
            if (!d.alive || d.red) continue
            val db = hypot(d.x - b.x, d.z - b.z); if (db < 5f || db > 22f || db > el * 0.7f) continue
            val along = ((d.x - b.x) * ex + (d.z - b.z) * ez) / el; if (along < 4f) continue
            val side = abs(-(d.x - b.x) * ez + (d.z - b.z) * ex) / el; if (side > 3.5f) continue
            if (abs(d.y - b.y) > 2f) continue
            if (blockedLine(b.x, b.y + EYE, b.z, d.x, d.y + 0.55f, d.z)) continue
            if (db < bd) { bd = db; best = d }
        }
        return best
    }

    /** one bullet at the middle of the drum (tight spread, holds over for the drop) */
    private fun fireDrum(b: Bot, d: BarrelSystem.Barrel, clock: Float) {
        b.mag = max(0, b.mag - 1); b.fired = true; b.shotAt = clock
        val spread = Prefs.botSpread() * max(.35f, b.gun.spread / .01f) * 0.4f * (if (b.scoped) .5f else 1f)
        val ox = b.eyeX; val oy = b.eyeY; val oz = b.eyeZ   // v154: from the eye (leaned / crouched / prone)
        var dx = d.x - ox; var dy = d.y + 0.55f - oy; var dz = d.z - oz
        val d0 = sqrt(dx * dx + dy * dy + dz * dz); if (d0 < 0.01f) return
        run { val tt = d0 / Ballistics.botSpeed(b.gun); dy += 0.5f * Ballistics.G * tt * tt }
        dx /= d0; dy /= d0; dz /= d0
        dx += between(-spread, spread); dy += between(-spread, spread); dz += between(-spread, spread)
        val dl = sqrt(dx * dx + dy * dy + dz * dz); dx /= dl; dy /= dl; dz /= dl
        muzzleSlug(b, ox, oy, oz, dx, dy, dz, Ballistics.botSpeed(b.gun), null)
        onShot?.invoke(b)
    }

    // ---------------------------------------------------------------- v150 boxing bots
    /** starts the next punch of the combo JAB -> CROSS -> HOOK -> UPPERCUT (restarts with a jab after 1.3 s without punching) */
    private fun startBotPunch(b: Bot, clock: Float) {
        if (clock - b.comboClock > 1.3f) b.comboKind = 0
        b.punchKind = b.comboKind; b.comboKind = (b.comboKind + 1) % 4; b.comboClock = clock
        b.punchDur = BoxAnim.DURATION[b.punchKind]; b.punchT = b.punchDur; b.punchPending = true
        b.punchCd = BoxAnim.COOLDOWN[b.punchKind] * between(1.15f, 1.7f)   // a bot is a bit slower than the player
        onPunch?.invoke(b)
    }

    /** the fist arrives: it hurts the enemy (player or a bot) only if it is still within reach and no wall is in between */
    private fun landBotPunch(b: Bot, foe: Bot?, px: Float, py: Float, pz: Float, playerAlive: Boolean, clock: Float, onHit: (Float, String) -> Unit) {
        val dmg = BoxAnim.DAMAGE[b.punchKind] * Prefs.botPunchK()
        if (foe != null && foe.alive && foe.air == 3) {
            if (hypot(foe.x - b.x, foe.z - b.z) > 2.3f || !hasLos(b, foe.x, foe.y, foe.z)) return
            if (!noDamage) foe.hurt(dmg)   // v153: armour + wounds
            foe.barTime = 3f
            if (foe.hp <= 0f && foe.alive) { foe.alive = false; foe.deadAt = clock; foe.reported = true; b.kills++; onBotKill?.invoke(b, foe, "FISTS") }
        } else if (playerAlive) {
            if (hypot(px - b.x, pz - b.z) > 2.3f || !hasLos(b, px, py, pz)) return
            onHit(dmg, b.name)
        }
    }

    // ---------------------------------------------------------------- hearing (v29)
    /**
     * A noise at (x, y, z) that carries `radius` m in the open air (footsteps, shots, grenades, landings). Every bot on the ground inside that range turns
     * toward it and walks to the spot. Solid walls / floors between cut the range by 40 % each, the closer the sure-er the bot is, and the place it
     * remembers is never exact (error grows with distance). The bot that made the noise does not hear itself.
     */
    fun hear(x: Float, y: Float, z: Float, loud: Float, src: Bot?) {
        val radius = minOf(loud, 50f)   // v120: bots hear no farther than the player does
        for (b in bots) {
            if (!b.alive || b.air != 3 || b === src) continue
            val dx = b.x - x; val dz = b.z - z
            if (dx > radius || dx < -radius || dz > radius || dz < -radius) continue
            val dy = b.y - y
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d > radius) continue
            val e = 1.2f * MapData.PLAYER_K
            val w = map.soundWalls(x, y + e, z, b.x, b.y + e, b.z)
            var eff = radius; for (i in 0 until w) eff *= 0.6f
            if (d > eff) continue
            if (rnd.nextFloat() > 1f - 0.6f * d / eff) continue   // a faint noise at the edge of hearing is often missed
            b.alertT = max(b.alertT, 8f)
            if (!b.visible) { val err = 1.5f + d * 0.12f; b.lastX = x + between(-err, err); b.lastZ = z + between(-err, err) }
            b.think = minOf(b.think, 0.15f)   // look for the source right away
        }
    }

    // ---------------------------------------------------------------- smart cover
    private fun blockedLine(ox: Float, oy: Float, oz: Float, tx: Float, ty: Float, tz: Float): Boolean {
        var dx = tx - ox; var dy = ty - oy; var dz = tz - oz
        val d = sqrt(dx * dx + dy * dy + dz * dz); if (d < 0.01f) return false
        dx /= d; dy /= d; dz /= d
        val t = map.rayWorld(ox, oy, oz, dx, dy, dz, d, true)
        return t >= 0f && t < d - 0.3f
    }

    /** A free spot 3-11 m away that the player cannot see (head and chest height both blocked), nearest first. */
    private fun findCover(b: Bot, px: Float, py: Float, pz: Float): FloatArray? {
        var best: FloatArray? = null; var bd = 1e9f
        for (n in 0 until 14) {
            val a = rnd.nextFloat() * 6.2831855f; val r = between(3f, 11f)
            val x = b.x + sin(a) * r; val z = b.z + cos(a) * r
            if (!free(b, x, z)) continue
            val y = map.footY(x, z, b.y)
            if (abs(y - b.y) > 1.2f) continue
            if (hypot(x - px, z - pz) < 5f) continue
            if (!blockedLine(px, py + 1.5f, pz, x, y + 1.4f, z)) continue
            if (!blockedLine(px, py + 1.5f, pz, x, y + 0.6f, z)) continue
            val d = hypot(x - b.x, z - b.z)
            if (d < bd) { bd = d; best = floatArrayOf(x, z) }
        }
        return best
    }

    /** v32: moves the bullets of the bots; same sub-step idea as the player's bullets. A bullet stops at the first wall (glass breaks), the player or its target bot. */
    private fun stepSlugs(dt: Float, px: Float, py: Float, pz: Float, playerAlive: Boolean, onHit: (Float, String) -> Unit) {
        if (slugs.isEmpty() || dt <= 0f) return
        val n = kotlin.math.ceil(dt / 0.01f).toInt().coerceIn(1, 10); val h = dt / n
        var i = slugs.size - 1
        while (i >= 0) {
            val s = slugs[i]; var dead = false; var k = 0
            while (k < n && !dead) {
                k++
                s.vy -= Ballistics.G * h
                val ex = s.vx * h; val ey = s.vy * h; val ez = s.vz * h
                val len = sqrt(ex * ex + ey * ey + ez * ez)
                if (len < 1e-4f) { dead = true; break }
                val dx = ex / len; val dy = ey / len; val dz = ez / len
                var rem = len   // v36: thin walls can be punched through (see Penetration.kt), so one sub-step may hold several pieces
                while (rem > 1e-3f && !dead) {
                    var tw = map.shootThrough(s.x, s.y, s.z, dx, dy, dz, rem)
                    val matHit = if (tw > 0f) map.impactMaterial(s.x + dx * tw, s.z + dz * tw) else Impact.CONCRETE
                    val nrm = if (tw > 0f) map.impactNormal(s.x + dx * tw, s.y + dy * tw, s.z + dz * tw, dx, dy, dz) else null
                    val nx = nrm?.get(0) ?: 0f; val ny = nrm?.get(1) ?: 1f; val nz = nrm?.get(2) ?: 0f
                    var water = false
                    val twWater = map.waterCross(s.x, s.y, s.z, dx, dy, dz, rem)
                    if (twWater > 0f && (tw < 0f || twWater < tw)) { tw = twWater; water = true }
                    val twBox = tw > 0f && !water && !map.lastHitTerrain
                    var tp = -1f
                    val o = s.target
                    if (o == null) {
                        if (playerAlive) tp = MapData.rayBody(s.x, s.y, s.z, dx, dy, dz, px, pz, 0.3f, 0.3f, py, py + playerH, rem)
                    } else if (o.alive) {
                        tp = MapData.rayBody(s.x, s.y, s.z, dx, dy, dz, o.hx, o.hz, .3f, .25f, o.y, o.y + o.bodyH, rem)   // v154: o.hx / o.hz = body centre when leaning
                    }
                    val hitsPlayer = tp >= 0f && (tw < 0f || tp < tw)
                    // v152: a bot bullet can hit a drum too (the red drum next to the enemy is shot on purpose, see fireDrum)
                    var td = -1f
                    val dRay = drumRay
                    if (dRay != null) td = dRay(s.x, s.y, s.z, dx, dy, dz, if (tw > 0f) tw + 0.2f else rem)
                    val hitsDrum = td >= 0f && !(hitsPlayer && tp < td) && (tw < 0f || td <= tw + 0.2f)
                    if (!hitsPlayer && !s.whizzed && o == null && playerAlive) {   // v44: a miss that passes close = crack + suppression
                        val seg = if (tw > 0f) minOf(tw, rem) else rem
                        val dd = Suppression.closest(s.x, s.y, s.z, dx, dy, dz, seg, px, py + 1.3f * MapData.PLAYER_K, pz, whizTmp)
                        if (dd < Suppression.NEAR) {
                            s.whizzed = true
                            onWhiz?.invoke(dd, whizTmp[0], whizTmp[1], whizTmp[2], sqrt(s.vx * s.vx + s.vy * s.vy + s.vz * s.vz))
                        }
                    }
                    if (hitsDrum) {
                        onDrumHit?.invoke(s.owner)
                        dead = true
                    } else if (hitsPlayer) {
                        val dmg = Prefs.botDamage() * s.dmgK
                        if (o == null) onHit(dmg, s.owner.name)
                        else {
                            if (!noDamage) o.hurt(dmg); o.barTime = 3f   // v153: armour + wounds
                            if (o.hp <= 0f && o.alive) { o.alive = false; o.deadAt = now; o.reported = true; s.owner.kills++; onBotKill?.invoke(s.owner, o, s.gun.name) }
                        }
                        dead = true
                    } else if (tw > 0f) {
                        if (water) onImpact?.invoke(s.x + dx * tw, s.y + dy * tw, s.z + dz * tw, Impact.WATER, 0f, 1f, 0f)
                        else onImpact?.invoke(s.x + dx * tw, s.y + dy * tw, s.z + dz * tw, matHit, nx, ny, nz)
                        val th = if (twBox && s.walls < Penetration.maxWalls(s.gun)) map.wallThickness(s.x, s.y, s.z, dx, dy, dz, tw, Penetration.limit(s.gun)) else -1f
                        if (th > 0f) {
                            val adv = tw + th + 0.03f
                            s.dmgK *= Penetration.damageKeep(s.gun, th); s.walls++
                            onImpact?.invoke(s.x + dx * (adv - 0.03f), s.y + dy * (adv - 0.03f), s.z + dz * (adv - 0.03f), matHit, dx, dy * 0.3f, dz)
                            val sk = Penetration.speedKeep(s.gun); s.vx *= sk; s.vy *= sk; s.vz *= sk
                            s.x += dx * adv; s.y += dy * adv; s.z += dz * adv; s.trav += adv
                            rem -= adv
                        } else dead = true
                    } else {
                        s.x += dx * rem; s.y += dy * rem; s.z += dz * rem; s.trav += rem
                        rem = 0f
                    }
                }
                if (!dead) {
                    s.age += h
                    if (s.trav > 120f || s.age > 3f || s.y < -80f) dead = true
                }
            }
            if (dead) slugs.removeAt(i)
            i--
        }
    }

    /** v63: the bullet starts 0.6 m in front of the bot. If a wall stands inside that 0.6 m (bot hugging a wall) the bullet used to start BEHIND the wall and fly through it untouched - now it starts at the bot and hits the wall. */
    private fun muzzleSlug(b: Bot, ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, sp: Float, target: Bot?) {
        val t = map.rayWorld(ox, oy, oz, dx, dy, dz, 0.7f, true)
        val k = if (t >= 0f) 0f else 0.6f
        slugs.add(BotSlug(ox + dx * k, oy - 0.1f, oz + dz * k, dx * sp, dy * sp, dz * sp, b, b.gun, target).also { it.dmgK = dmgScale(b.gun) })   // v152: heavy guns hit harder
    }

    /** Bot fires at another bot: same spread / damage as shoot(), blocked by walls, kill credit + loot via onBotKill. */
    private fun shootBot(b: Bot, o: Bot, clock: Float, spreadK: Float = 1f) {
        b.mag = max(0, b.mag - 1)   // v152: every shot costs a round
        b.fired = true; b.shotAt = clock
        val spread = Prefs.botSpread() * max(.35f, b.gun.spread / .01f) * spreadK
        val ox = b.eyeX; val oy = b.eyeY; val oz = b.eyeZ   // v154
        var dx = o.hx - ox; var dy = o.y + o.bodyH * 0.67f - oy; var dz = o.hz - oz   // v154: aims at the chest of a crouched / prone / leaning bot
        val d0 = sqrt(dx * dx + dy * dy + dz * dz); if (d0 < 0.01f) return
        run { val tt = d0 / Ballistics.botSpeed(b.gun); dy += 0.5f * Ballistics.G * tt * tt }   // hold over for the drop
        dx /= d0; dy /= d0; dz /= d0
        dx += between(-spread, spread); dy += between(-spread, spread); dz += between(-spread, spread)
        val dl = sqrt(dx * dx + dy * dy + dz * dz); dx /= dl; dy /= dl; dz /= dl
        val sp = Ballistics.botSpeed(b.gun)
        muzzleSlug(b, ox, oy, oz, dx, dy, dz, sp, o)
        onShot?.invoke(b)
    }

    private fun shoot(b: Bot, px: Float, py: Float, pz: Float, onHit: (Float, String) -> Unit, spreadK: Float = 1f, clock: Float = 0f) {
        b.mag = max(0, b.mag - 1)   // v152: every shot costs a round
        b.fired = true; b.shotAt = if (clock > 0f) clock else now
        val spread = Prefs.botSpread() * max(.35f, b.gun.spread / .01f) * spreadK
        val ox = b.eyeX; val oy = b.eyeY; val oz = b.eyeZ   // v154
        var dx = px - ox + 0f; var dy = py + 0.67f * playerH - oy; var dz = pz - oz
        val d0 = sqrt(dx * dx + dy * dy + dz * dz)
        run {   // v32: the bullet needs time to arrive - lead a moving player and hold over for the drop
            val tt = d0 / Ballistics.botSpeed(b.gun)
            dx += pvx * tt * 0.85f; dz += pvz * tt * 0.85f; dy += 0.5f * Ballistics.G * tt * tt
        }
        val d1 = sqrt(dx * dx + dy * dy + dz * dz); dx /= d1; dy /= d1; dz /= d1
        dx += between(-spread, spread); dy += between(-spread, spread); dz += between(-spread, spread)
        val dl = sqrt(dx * dx + dy * dy + dz * dz); dx /= dl; dy /= dl; dz /= dl
        val sp = Ballistics.botSpeed(b.gun)
        muzzleSlug(b, ox, oy, oz, dx, dy, dz, sp, null)
        onShot?.invoke(b)
    }
}
