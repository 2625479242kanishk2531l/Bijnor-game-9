# v150 - baith kar (SIT) mukka / fist chalana

## Pehle se is file mein tha (v87-v140, kuch nahi badla)
- WALK, RUN, SIT (idle sit) + SIT-WALK (baith kar chalna), JUMP, WINDOW VAULT, PRONE / CRAWL, SWIM - HTML (Wong) ke real-human clips se (Locomotion.kt, JumpAnim.kt, ProneAnim.kt)
- FISTS: 4-punch combo JAB -> CROSS -> HOOK -> UPPERCUT (BoxAnim in CharacterModel.kt)

## Asli kami jo mili
Boxing wala block `cw < 0.01f` (khade hone) par hi chalta tha. Baithne ke baad FISTS + PUNCH dabane par damage to lagta tha,
par haath mein na guard dikhta tha na mukka - haath chalne wale swing mein hilte rehte the.

## Fix (CharacterModel.kt, skinOld, BOXING block)
- Ab boxing block baithe hue (sit / sit-walk) bhi chalta hai. Prone mein pehle jaisa band.
- Pair: sit / sit-walk clip hi rehte hain (stance sirf khade hone par, weight = 1 - cw).
- Haath: guard + jab / cross / hook / uppercut, sit ke aage jhuke dhad (lean) ko haathon se cancel kiya (rifle wali same trick), taaki mukka zameen ki taraf na jaye.
- Baithe hue guard mein halka saans (breathing) sway.
- Khade hokar ka boxing bilkul pehle jaisa (stand = 1 par formula wahi).

## Ads
Is game mein koi ad SDK / ad ID nahi hai (build.gradle mein sirf core-ktx + appcompat, manifest mein INTERNET permission nahi, Legal.kt: "shows no ads").
Code mein "ADS" ka matlab Aim Down Sights hai.

## NOT tested
Compile nahi hua (is machine par Kotlin compiler / Android SDK nahi), phone par test nahi. Sirf bracket balance + code padhkar check. GitHub Actions build fail ho to `e:` lines bhejna.
