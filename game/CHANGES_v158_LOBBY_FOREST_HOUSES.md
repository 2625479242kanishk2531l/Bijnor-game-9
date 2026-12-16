# v158 - lobby 3D background: map ke asli trees + houses

## Kya badla
- LobbyScene3D.kt: purane 48 low-poly pine trees HATA diye.
- TreeSystem.kt: naya `LobbyForest` - match map wale hi tree models (broad, oak, acacia, dense, autumn, pine, spruce, fir, dead + jhaadi/bush)
  instanced draw hote hain, character ke peeche (zyada tar piche wale half mein, baaki charo taraf). Door ke pine light copy (LOD) use karte hain. Hawa mein halka hilte hain.
- 11 realistic gaon ke ghar: laal tile wali dhalwan chhat, 2-manzila flat chhat + paani ki tanki, boundary wall wale ghar; darwaza, chaukhat wali khidkiyan,
  kuchh khidkiyan golden-hour mein roshan (garam glow). Har ghar ke neeche samtal zameen (pad) + mitti ka aangan, plinth.
- Sab kuch camera orbit (6.6 m) aur pedestal ke bahar (>= 15 m) hai, to 360 degree ghumane par kuch clip nahi hota.
- TreeSystem.kt refactor: TYPES / makeTex / meshVao top-level helper bane (game ke trees ka behaviour same).

## Dhyan do
- Yahan compile nahi hua (Android SDK nahi). Build GitHub Actions "Build Bijnor" se karo; error aaye to bhej do.
- Trees/houses ki jagah badalni ho: LobbyScene3D.kt -> `houses` list (angle, distance) aur `buildTreeSpots()`.

## Glossy UI bars (reference image jaisa)
- Naya GlossBar.kt: silver gol plate + dark groove + rangeen glossy fill + chamakta gol knob.
- Settings ke sabhi sliders (sensitivity x7, volume, lobby music volume): har slider alag rang (blue, green, red, magenta, orange), touch/drag pehle jaisa.
- Loading bar, profile XP bar, reload bar, big-map HP bar bhi isi style mein (HP: green -> orange -> red).
- Compile yahan nahi hua; GitHub Actions se build karke error ho to bhej do.

## Fast match loading
- Naya Preload.kt: lobby khulte hi background mein (kam priority) island map parse hota hai, aur uske baad trees (TreeSystem), saare gun models,
  plane / parachute model aur ground / gun textures ke JPEG decode CPU par taiyaar ho jaate hain. START dabane par sirf GPU upload bachta hai.
- MainActivity: START dabane par map ready hai to loading seedha aage badhti hai; agar abhi bhi ban raha ho to bar wait karke chalta hai.
- GameRenderer: trees / guns / plane / parachute / textures Preload se lete hain (na ho to purane tareeke se load, koi risk nahi).
- Loading screen ke chhote waits kam kiye (90 ms -> 30 ms, 350 ms -> 120 ms).
- Compile yahan nahi hua; GitHub Actions se build karke dekho, error aaye to bhej do.
