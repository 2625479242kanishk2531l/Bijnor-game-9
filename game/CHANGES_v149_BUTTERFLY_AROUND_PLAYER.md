# v149 - Butterflies: flutter round the player, 2x population, higher quality
- When the player comes within 7 m of a butterfly (sitting) or 4 m (flying) it flies up and circles the character (0.9 - 2.7 m radius, 0.35 - 2 m high) for 8 - 16 s, then flies to a free perch and sits again. Max 14 butterflies circle at once; each one rests 12 - 22 s before it can be attracted again. Not in rain.
- Butterflies only ever sit on flowers, grass tips and tree / shrub leaves (the perch lists come only from those three).
- Population doubled: ULTRA 64 -> 128, HIGH 48 -> 96, MID 32 -> 64, LOW 18 -> 36.
- Quality: detailed 4513-vertex model now used out to 20 m (max 40 at once, was 7 m / 10), wing texture atlas 1536x1024 -> 3072x2048 (Lanczos + sharpen), butterfly fragment shader highp.
- manifest.txt resynced. NOT compiled here (no Android SDK): run the GitHub Actions build once.
