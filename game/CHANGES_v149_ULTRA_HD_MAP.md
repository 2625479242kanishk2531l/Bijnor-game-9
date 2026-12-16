# v149 - ULTRA HD map + ghar (ghar = sabse zyada focus)

## Ghar (houses) - GameRenderer.kt shader, mode 1
Pehle ghar sirf flat vertex-colour se dikhte the (houses.bin me UV / texture nahi hai). Ab shader me procedural HD material (150 m tak, paas aane par zyada detail):
- Bhura / retiyala (sandy) deewar = **eent (brick) + mortar joints**, har eent ka alag shade
- Bhuri chhat (slope) = **tile ki rows + joints**
- Flat chhat / slab = concrete grain + 0.5 m ke joints
- Baaki deewar (plaster / paint) = fine stucco grain + weathering patches + baarish ki dhaariyan
- Khidki / kaanch / darwaza (dark parts) = chamakdaar, aasmaan ka reflection (fresnel) + sun glint
- 45 m ke andar micro bump (plaster pores / eent ka ubhaar)

## Map / zameen
- `textures/ground_hd.jpg`: 4096 x 4096 ground (pehle 2048). Sirf ultra me load hota hai; file na mile ya memory kam ho to purana ground.jpg chalta hai.
- Terrain shader me teesri bahut barik detail layer (70 m ke andar) - mitti / ghaas ka grain.

## Poori screen
- `PostFx.kt`: ultra me edge-aware anti-aliasing (FXAA-lite) - ghar / ped / chhat ke tedhe kinaare smooth.

## Baaki
- `manifest.txt` me ground_hd.jpg jodi gayi (size match karta hai). versionCode 66, versionName 1.0.39.

## Test nahi hua
Android SDK / GL driver yahan nahi hai: shader / Kotlin ke bracket balance check hue, compile nahi. GitHub Actions se build karke phone par dekho. Agar shader error aaye to logcat me "Shader error" ki line bhejo.
Phone par dekhna: ghar ki eent / chhat ka size (GameRenderer.kt: `bs = vec2(0.24, 0.075)`, `vW.y * 5.0`), FPS (ghar bahut hon to `vD < 150.0` ko 100.0 kar do).
