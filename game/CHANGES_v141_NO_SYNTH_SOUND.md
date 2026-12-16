# v141 - Code se bani (synth) awaazein hata di - ab sirf asli sound files bajti hain

`SoundFx.kt` ke `renderAll()` me jitni awaazein oscillator / noise se code me banti thin, unme se jinki koi .wav / .ogg / .mp3 file nahi thi, sab hata di. Jinki file hai unke code-recipe (fallback) bhi hata diye - ab kuch bhi synthesize nahi hota. Jis naam ki file nahi, wo chup rehta hai (`play()` use ignore karta hai, crash nahi).

## Ab CHUP (file nahi hai)
| Naam | Kahan bajta tha |
|---|---|
| shot0 (+ _far/_muf/_in) | Rifle / AR (slot 0) ki goli |
| shot2 (+ variants) | Sniper (slot 2) ki goli |
| shotG (+ variants) | Shotgun ki goli |
| blast | Grenade / bomb ka dhamaka |
| splash | Paani me girna / ghusna |
| chute | Parachute khulna, airdrop aana |
| heal | Medkit / khana / healing |
| glass | Khidki ka sheesha tootna |
| door | Darwaza KHULNA (band hone ki awaaz doorc ki file hai) |
| win | Jeetne ki dhun |
| firework | Winner screen ke patakhe |
| wind | Freefall / parachute ki hawa (loop) |
| motor | Plane ka engine (loop) |
| reload | Naam bacha tha par use nahi hota (reload me magOut / magIn / bolt files bajti hain) |

## Ab bhi BAJTE hain (asli file se)
shot1 (pistol / SMG), shotS (VSS), whiz, whizS, jam, unjam, magOut, magIn, bolt, hit, hitStone / Wood / Dirt / Water, hurt, step (6) + stepH (4) + stepW, jump, land, swim, throw, bounce, doorc, pickup, alert, tap, bag, loot, loot2, lootG, lootG2, swapA, swapB, + music (lobby_on_and_on.ogg, skydive_drop.ogg) + birds (mp3).

## Saath me manifest theek kiya
`manifest.txt` me `audio/sfx/ready.wav` listed tha par file nahi thi (sync_manifest.py yahin ruk jata tha) - entry hata di; jump.wav / land.wav ke galat size aur kuch nayi step / swap files ke entries sync_manifest se theek ho gaye.

## Wapas laana ho
Us naam ka .wav `assets/audio/sfx/` me daalo aur `labSample` list (SoundFx.kt, "v99" wali for-loop) me naam jodo, phir `python3 tools/sync_manifest.py`.

## Test nahi hua
Yahan Android SDK nahi: compile / phone test nahi hua (brackets balance check hua).
