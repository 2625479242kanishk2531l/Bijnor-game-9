# v126 - loot pick-up sound (reference video 44181.mp4)
- assets/audio/sfx/loot.wav (0.35 s, magazine pick-up, video 2.87 s) and lootG.wav (0.44 s, gun pick-up, video 4.96 s), cut from the video's audio.
- GameRenderer.collect(): a gun uses lootG, everything else (ammo, armour, vest, grenade, scope, medkit, ...) uses loot; also the "bag full, rest stays on the ground" case. Menu / store / level-up still use the old "pickup" ding. Not compiled here (no Android SDK).
