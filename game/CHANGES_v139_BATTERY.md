# v139 - "Battery" (cooling tower) + pylons + concrete wall + mossy rock slopes (video se)

## Kya add hua (video ke hisaab se)
- **Battery tower**: 42 m ooncha slate-grey cooling tower (hyperbola shape, upar khula, neeche kaale inlet), chaaron taraf concrete apron.
  Jagah: x -25, z -520 (spawn se ~520 m), flat hill-top. Solid hai - andar se ya upar se nahi guzar sakte (16 collision strips). Satellite map / minimap par building ki tarah dikhta hai.
- **2 pylon** (30 m lattice high-tension tower) tower ke dono taraf, paon (legs) solid.
- **Concrete deewar** (40 m, 3.4 m ooncha, upar railing) L-shape me tower ke south-east me.
- **Zameen (land area)**: dhalwaan jagah par ab mossy grey-green patthar ki sateh (lichen / moss ke dhabbe), samtal jagah par ghaas jaisi hi. GameRenderer.kt shader (uMode==6) me.
  Pahadiyan (highlands / hills) pehle se map me thi (v92/v104) - woh nahi badli.

## Kaise banaya
- `tools/add_battery_v139.py` - houses.bin (naye BJH1 blocks + 3 BJI1 templates + instances) aur roofs.bin (har naye block ka raster) me jodta hai. Backup copy nahi rakhi (zip 3 MB chhota); script dobara chalane par khud ruk jata hai.
  Kotlin loader me koi badlaav nahi (wahi instanced-building path).
- Jagah badalni ho: script me `TX, TZ` (tower) aur pylon / wall ke `add(...)` calls.
- `manifest.txt` me houses.bin / roofs.bin ke size update kiye.

## Test nahi hua
Yahan Android SDK nahi: phone / emulator par nahi chalaya, Kotlin compile nahi hua (sirf ek GLSL block badla). houses.bin / roofs.bin dobara parse karke check kiye (indices, NaN, count 1142 = 1142).
GitHub Actions se build karke dekho. Dikhe nahi to: tower ~(-25, -520) par hai, Graphics "low" par 230 m se door nahi dikhta (tower ka cull radius 75 m extra).
Note: `tools/sync_manifest.py` pehle se `audio/sfx/ready.wav` (manifest me, file nahi) par ruk jata hai - yeh v138 se hi tha.
