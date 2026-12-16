# v143 - 7 asli sound files wapas (reference videos se kaat kar)

| Naam | Video | Kitna hissa | Kahan bajta hai |
|---|---|---|---|
| blast | 44301 (grenade) | 8.15-9.10 s (tick tick ke baad ka dhamaka) | Grenade, laal drum ka dhamaka |
| splash | 44308 | 1.84-3.90 s | Paani me girna / ghusna / dive |
| chute | 44313 | 2.48-3.90 s | Player ka parachute khulna (+ neela drum) |
| chute2 | 44312 | 2.42-3.50 s | Airdrop aana |
| medkit | 44314 | 1.33-3.38 s (2.05 s) | Medkit lagana shuru hote hi (cancel / hit par ruk jata hai) |
| heal | 44314 | 5.79-6.78 s (health badhne ki dhun) | Healing poori hone par, mushroom khane par |
| glass | 44315 | 2.49-5.00 s | Khidki ka sheesha tootna |

Har clip: 40 Hz high-pass, shuru/ant me fade, peak 0.88 tak normalize, 22050 Hz mono 16-bit.
Code: `labSample` list me 7 naam jude, `medkit` shuru par bajta hai aur `stopMedkit()` se ruk jata hai, airdrop me `chute2`.

## Test nahi hua (Android SDK nahi). Brackets balance check hua.

## + door (gate / darwaza KHULNA)
Video 44316 (Wooden Gates), sabse pehli awaaz: 1.04-2.42 s (creak + thud). `door` naam se, darwaza/gate khulne par bajta hai. Band hone par pehle jaisa `doorc`. (Video ki baaki awaazein, jaise 2.55 s ka latch click, abhi nahi li.)

## v144: win, firework, wind, motor
| Naam | Kaise bana | Kahan bajta hai |
|---|---|---|
| win | Khud compose + render kiya (`tools/make_sfx_v144.py`): timpani, brass fanfare (da-da-da DAAA, phir ek step upar), run-up, bada final chord, cymbal, ghanti ki chamak, reverb. 5.35 s | Match jeetne par |
| firework, firework2, firework3 | Khud render kiye: thump + boom + tez crack + chamak + chhote crackle pops (3 alag variants, 1.7 s). `GameScreen` har patakhe par random ek bajata hai | Winner screen ke patakhe |
| wind | Khud render kiya: gehri hawa + rushing + seeti, gusts ke saath. Circular banaya hai, isliye 8 s loop me jod bilkul nahi sunega | Freefall / parachute / plane me hawa |
| motor | Video 44320: engine ki awaaz do baar aati hai; dusre repeat ka steady beech ka hissa (8.5 s) liya, aakhri 1.5 s ko shuru ke saath equal-power crossfade, to loop ka jod nahi pata chalta | Plane ka engine (lobby plane aur udaan) |


## v145: har gun ki apni goli ki awaaz
`Realism.shotSound` ab har gun ko apni file deta hai: `shot_<gun id>`. MP5 = asli recording (shot1.wav), VSS = asli suppressed recording (shotS.wav), baaki 14 gun `tools/make_guns_v145.py` se bani:
crack (tez snap) + muzzle blast (3 band) + boom (girti pitch ka thump) + tail (andhera hota echo) + slap-back (deewar / pahad se laut ke) + action clack (bolt / slide) + dhatu ki ring (bade pistol).

| Gun | Awaaz ka swabhav |
|---|---|
| UMP (.45 SMG) | gehra, dum wala thump |
| MP40 | dhatu ka khatakna, bolt rattle |
| VECTOR | chhota, tez, buzzy |
| BIZON | patla, halka |
| P90 | oonchi, patli, nukili crack |
| M590 shotgun | bahut bada boom, lamba echo |
| VSK-94 | dabi hui thump + action clack (asli VSS se alag) |
| Kar98k | tez crack, lamba echo |
| M24 | crack + boom, thoda chhota echo |
| AWM | gehra, muzzle brake jaisa bada dhamaka |
| M82 (.50) | sabse bhari boom, sabse lamba echo |
| M1911 (.45 pistol) | punchy thump + slide clack + halki ring |
| G18 | bahut tez, chhota, patla |
| DEAGLE (.50) | bada boom + dhatu ki ring + echo |

Tez chalne wali SMG / pistol ki khuli-hawa wali tail chhoti (0.25 s) rakhi hai, taaki lagatar firing me awaazein na ulajhein. `_far`, `_muf`, `_in` (door / deewar / ghar) version har gun ke code khud banata hai.
Ab game me koi awaaz chup nahi.
