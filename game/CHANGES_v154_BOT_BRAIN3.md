# v154 - Bot brain 3 (v153 ka "Baaki kaam")  [Bots.kt + GameRenderer.kt + MapData.kt]

## Kya ho gaya (code likha, COMPILE / PHONE TEST NAHI HUA - neeche dekho)
1. **Scope on/off animation**: `Bot.scopeU` (0..1) smooth badhta/ghatta hai (on 6/s, off 9/s). Gun cheek tak upar aati hai aur wapas jaati hai; jis bot ke paas scope item hai (`scopeMag`) uski gun par 3D scope model dikhta hai (mount, tube - 2x/4x/8x ke hisaab se lamba, front bell, eyepiece, lens jo use mein chamakta hai). Sniper/DMR ka apna optic alag model nahi banaya.
2. **Prone**: `Bot.prone`. Bahut zakhmi + chhupa hua bot cover par leta rehta hai; sniper/DMR/AMR dushman se 45 m+ door leta hai. Dushman 14 m se paas aaye, zone, cover-run, hit (sniper), to uthta hai. Leta hua: crawl 1.1 m/s, hit-box 0.47 height, dusre bots use kam door se dekhte hain, spread 25 % kam, leta/uthta waqt goli nahi chalti. Player wali prone animation (`cpose.prone`).
3. **Bag full / Burden**: bot ka weight `Burden` se (gun, mag, ammo, medicine, nade, scope, vest, helmet). Chalne ki speed aur jump `Burden.speedK / jumpK` se. Bag-limit 26 kg (`BAG_KG`). Jo chahiye wo na aaye to (ya 29 kg+) bot shaant hone par sabse kam kaam ki cheez neeche rakhta hai: jis ammo type ki gun nahi, 2nd mushroom/grenade, 2.5 box se zyada ammo, 3 se zyada bandage, kamzor dusri gun. Animation: PickupAnim ulta (jhukkar haath bag se zameen tak). Girayi cheez bot dobara nahi uthata (`ignore`). Gun-swap mein girayi gun bhi ab ignore hoti hai (v153 mein dobara utha sakta tha).
4. **Darwaza**: bot ab darwaze se 2.2 m par apne aap nahi khulwata. Band darwaze ke saamne ruk-ta hai (0.5-0.85 s, ladai mein 0.3 s), daaya haath handle tak badhata hai (`MapData.doorAhead`, `Dyn.botOk`), 55 % par darwaza khulta hai. Safety: bot 0.9 m ke andar ho to darwaza khul jaata hai (atkega nahi). Player ke band kiye (pm=2) darwaze pehle jaise bot nahi kholta.
5. **Khidki se kudna**: seedha rasta deewar hai aur usme khidki (`map.windowAhead`) hai, bot ka goal 4 m+ door, 65 % chance + 3-6 s cooldown: 0.3-0.5 s rukta hai, sheesha toot-ta hai (`breakGlass`), `JumpAnimState` ka vault clip. Upar ki manzil ki khidki se nahi kudta (door ki zameen ka check).
6. **Seedhi**: `MapData.buildStairs / stairChoose` (ramp surface, flag 1, rise >= 0.9 m, upar flat floor se milta, pitched roof nahi). Bot ka goal doosri manzil par ho (upar ka loot, chhat par dushman) to pehle seedhi ke paas, phir upar/neeche landing par, phir agli seedhi (chain). `pickLoot` ab doosri manzil ka loot bhi leta hai agar seedhi mile. Asli houses.bin par Python mirror se jaancha: 1893 ramp mein se 1651 seedhi, **2660/2660** upar wale loot points ground se seedhi-chain se pahunch mein.
7. **Lean/peek**: cover par intezaar karta bot, shor/khoya dushman ke baad, us side ko jhukta hai jahan se aakhri jagah dikhe (0.9-1.8 s), wapas aata hai. Eye, goli ka origin, LOS aur hit-box (`hx/hz`) jhuke hue sir/dhad ke saath chalte hain, player ki goli bhi jhuke bot par sahi lagti hai. `CharPose.leanRoll`.
8. **Jump-strafe**: ladai mein 7-38 m par strafe karte hue kabhi-kabhi kood-ta hai (6-12 s cooldown), hawa mein spread 1.9x. Kinare se kooda to asli giravat (damage).
9. Bot jhuka/leta ho to goli aankh ki asli unchai se (`eyeY`), chest par nishana `bodyH * 0.67`.

## NOT tested / baaki
- **Kotlin compile NAHI hua** (yahan sirf java runtime, kotlinc/gradle/network nahi). Sirf bracket delta (Bots +71/-71 `{}`, GameRenderer +7/-7, MapData +15/-15) aur code padha. Build fail ho to `e:` lines bhejo.
- **Phone par kuch bhi nahi dekha.** Andaaze wale hisse: scope model ki jagah (gun ka `my`/`zmin`/`len`), gun ka cheek tak uthna, darwaze wala haath (`pickTx/Ty/Tz` = 0.28, 1.0, 0.62), vest/helmet leta hua bot par neeche nahi aate, lean ka body-roll pivot.
- Seedhi: sirf data par check hua; asli chalna (rails/blockers se atakna, `free()` ke saath) phone par dekhna hai. Atak jaaye to 22/45 s baad bot cheez chhod deta hai.
- Khidki: vault ke dauraan 4.2 m/s se deewar paar hoti hai; sill ke `blocked()` ke saath kaam karegi ya nahi, test chahiye. Na hui to bot wapas usi taraf utarta hai (cooldown ke baad dobara koshish).
- Lean mein player jaisa "sir deewar mein na jaaye" ratio nahi; sirf `boxBlocked` check se side chuni jaati hai.
- Seedhi sirf loot / dushman ke goal ke liye; investigate (shor) ka goal abhi sirf usi manzil par.
- Tuning baaki: prone/peek/jump chance, BAG_KG, darwaze ka waqt.
- Player ka gameplay (scope, sit, fists, drums, loot crate) nahi chheda; sirf bot-hit-box ki 5 jagah `d.x, d.z` -> `d.hx, d.hz` (lean na ho to wahi value).

## v154 FIX (loading ke baad crash)
- **Bug**: `MapData.stairs` list `init{}` block ke BAAD declare thi, lekin `init` ke andar `loadHouses -> buildStairs()` use karta hai -> NullPointerException. `try/catch` ne use pakda aur `houses.clear()` kar diya, par groups/blockers aadhe add ho chuke the, doors/instances load nahi hue -> map adha toota hua, game loading ke baad band.
- **Fix**: `val stairs` ab `val houses` ke saath `init` se pehle declare hai. Bots.kt mein same jaal check kiya (BotSystem `init` sirf `loadout -> updateLoad` chalata hai, usme baad mein declare hui property nahi use hoti).
- Ye fix bhi compile/phone par test nahi hua (compiler nahi). Phir bhi crash ho to `adb logcat` ya Android Studio ka `FATAL EXCEPTION` wala hissa bhejo.

## v154c - extra safety (crash-hunt)
- `BotSystem.update`: har bot ka update `try/catch` mein; galti hone par Logcat tag `Bots` mein `bot update failed: <naam>` + stack trace, us bot ke naye v154 states reset, game chalta rehta hai.
- `drawBot` bhi `try/catch` mein (Logcat tag `GameRenderer`).
- Darwaza scan 1 frame mein har bot ke liye nahi, 0.16 s mein ek baar (map par hazaaron door/window boxes hain).
- Dobara jaanche gaye (koi aur init-order jaal nahi mila): `BotSystem.init` sirf `loadout -> updateLoad` chalata hai; `Bot` ki sab nayi properties constructor/field-initializer se hi bani hain; MapData mein `buildStairs` ab `try` ke andar aur `stairs` upar declare.
- Ye sab abhi bhi compile / phone par test nahi hua. Agar Logcat mein `Bots` ya `GameRenderer` ki error line aaye to bhejo: seedha wahi jagah theek hogi.
