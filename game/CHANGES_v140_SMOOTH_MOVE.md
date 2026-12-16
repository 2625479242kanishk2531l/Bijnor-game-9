# v140 - Smooth movement: run + jump + fist ek saath, fast gun switch (video se)

Video (72a33348-44290.mp4, 40 s) frame-by-frame dekhi: stick pakde hue sprint chalti rehti hai, beech me jump dabate hain, saath me fist button dabate hain - teeno ek saath chalte hain, sprint kahin nahi rukti. Gun switch bhi daudte hue hota hai aur ~0.3 s me khatam.

## Pehle kya rok raha tha (v139 code)
1. `punch()` har mukke par `run = false` karta tha -> fist dabate hi daud band.
2. Jump sirf us frame par chalta tha jab `onGround` ho; landing se zara pehle dabaya hua jump kho jata tha.
3. Jump ke dauran jump-clip ke haath mukke ke haathon ko mita dete the (hawa me punch dikhta nahi tha).
4. Gun switch 0.60 s lagta tha aur uske baad 0.6 s tak fire nahi.

## Ab
- `GameRenderer.punch()`: sprint band nahi hoti. Run -> jump -> fist teeno ek saath. (Bandook se FIRE dabane par sprint rukna waise hi hai - pehle jaisa.)
- JUMP BUFFER 0.14 s: landing se pehle dabaya jump landing par turant chalta hai. COYOTE 0.10 s: kinare se utarte hi thodi der tak jump ho sakta hai.
- `CharacterModel`: BOX mode me mukka chalte waqt jump-clip sirf 12 % haath badalta hai -> hawa me bhi punch dikhta hai (pair / dhad jump clip ke hi rehte hain).
- Gun switch: `PickupAnim.SWAP_DUR` 0.60 -> 0.36 s, switch ke baad fire cooldown 0.6 -> 0.28 s (fists 0.12 s). Switch se daud nahi rukti (pehle bhi nahi rukti thi).

## Dekhne wali jagah
GameRenderer.kt: `jumpBuf` / `coyoteT`, `punch()`, `stepWeapon()` (switch), `doEquip()`. Tune: 0.14 / 0.10 (buffer / coyote), SWAP_DUR, cooldown 0.28.

## Test nahi hua
Yahan Android SDK nahi: phone par nahi chalaya, Kotlin compile nahi hua (brackets balance check). GitHub Actions se build karke dekho; `e:` lines aayein to bhej do.
