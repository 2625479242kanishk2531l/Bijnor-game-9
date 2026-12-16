# v153 - Bot brain 2 (ADHA KAM - jitna hua utna andar, baaki neeche)  [Bots.kt + GameRenderer.kt]

## Kya ho gaya
1. **Vest / helmet bots mein**: Bot ke paas vestLvl (0-4) + shield (0-100) + helmLvl/helmHp. Damage ka rule player jaisa (GameRenderer.hurtPlayer): Lv4 helmet 22 %, Lv4 vest 40 %, phir shield 65 % absorb. Bot ke saare damage raste (bot goli, bot mukka, player goli, player mukka, red drum, grenade) ab `Bot.hurt()` se guzarte hain.
   - Bot ground par VEST (Lv1-3), VEST4, HELM4 dekhkar uthata aur pehanta hai (pickup animation ke saath). Armor plate ab player jaisa: +40 shield, aur plate sirf pehanne ke baad ginti se kam hoti hai (v152 bug: beech mein hit hone par plate waste ho jati thi - theek kiya).
   - Bot par vest (rangeen block, chest par) aur Lv4 helmet (sone ka cap) dikhta hai. Marne par crate mein vest/helmet bhi nikalta hai.
2. **Bleeding bots mein**: Jo goli/mukka/blast armor ke baad >= BLEED_MIN_HIT HP kaatta hai wo player jaisi chance se zakhm kholta hai. HP har second girta hai; bandage ya medkit rok deta hai. Bleeding hone par bot pehle bandage/medkit lagata hai. Bleeding se marne par feed mein "bled out".
3. **Mushroom EP dheere-dheere**: +60 EP (max 250), 1 EP = 1 HP har second (player jaisa). Pehle turant +45 HP tha. Bot mushroom jaldi kha leta hai kyunki heal dheere hota hai.
4. **Reload animation bots mein**: bot ka PistolState ab bot ki asli reload duration se chalta hai (left hand magazine nikalti/daalti hai, nikli hui magazine ka block dikhta hai, `setGun` ke saath). Pehle `-1f` tha, yani sirf awaaz.
5. **Gun change animation**: purani gun pehle hisse mein neeche jaati hai, phir nayi upar aati hai (PickupAnim.swapDrop, player wali).
6. **Grenade se cover todna**: Dushman (player) ko dekha, wo deewar ke peeche chala gaya (alertT > 3 s), bot uski *aakhri dekhi hui jagah* par (asli position par nahi - wall-hack nahi) kabhi-kabhi grenade phenkta hai (9-26 m, 40 % chance, cooldown 8-14 s).
7. **Blue drum smoke cover ke liye**: Bot zakhmi (HP < 110 ya abhi hit hua) ho aur dushman 12 m+ door ho to dono ke beech ka blue drum (5-22 m, line ke paas, LOS clear) 3 goli maarkar fodta hai, phir cover mein jaata hai (wahan bandage laga sakta hai). Smoke bot ki hasLos pehle se rokta tha.
8. **v152 ke bug**: (a) hata hua crate ka item ab inactive hota hai, bot 22 s ghost item ke peeche nahi bhagta; (b) interrupted armor plate (upar).

## NOT tested
- **Kotlin compile nahi hua** (yahan compiler nahi, network band). Sirf bracket balance ({} aur () barabar) aur code padhkar check. Build fail ho to GitHub Actions ke `e:` lines bhejna.
- Phone par test nahi. Vest/helmet ki jagah/size sirf andaaza hai (chest = bodyH*0.62, head = bodyH*0.90; baithne par hi neeche aata hai, jhukne/prone par nahi). Reload/gun-change animation bhi screen par nahi dekhi.
- Tuning baaki: bleeding drain, grenade chance, smoke trigger.
- Vest Lv1-3 map par zameen par spawn hi nahi hote (sirf airdrop Lv4 vest + Lv4 helmet, player ke giraye vest, aur dead bot ke crate). Helmet ka game mein sirf Lv4 hai. To bot ke paas Lv1-3 kam hi milega.

## Baaki kaam (kiya NAHI)
1. Scope on/off ka alag animation (abhi sirf purana aim-up pose; scope model gun par nahi).
2. Bot ka prone hokar chhupna.
3. Bag full hone par item girana (Burden weight limit ke saath).
4. Darwaza kholne ka animation/ruk-na (abhi darwaze pehle ki tarah apne aap khulte hain), khidki se kudna (map.windowAhead + JumpAnimState se ho sakta hai), seedhi chadhna.
   - Seedhi ke liye maine houses.bin parse karke jaancha: 6505 ghar-loot points mein 2660 upar ki manzil par hain, aur sab ek seedhi-chain (ramp surface, MapData.House.surf, flag bit 1, rise >= 0.9 m) se neeche se pahunch mein hain. Plan: `MapData.stairWays(...)` jo seedhi ke neeche aur upar ka point de, bot pehle neeche, phir upar waypoint par chale. Code abhi likha nahi.
5. Lean/peek, jump-strafe (plan: fallAir system se jump + JumpAnimState; CharPose.leanRoll).
6. Compile + phone test.
