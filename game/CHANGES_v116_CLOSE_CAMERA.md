# v116 - camera closer to the character (Free Fire size)

Problem: in the match the character looked small next to the crosshair (about 41 % of the screen height). In Free Fire it is about 60-68 %.
Fix (GameRenderer.kt, third-person camera only):
- boom (distance behind the character) 3.1 m -> 2.0 m.
- camera height: was 0.30 m above the head point, now 0.40 m below it (chest height, like Free Fire), so the head sits ~27 % from the top and the feet near the bottom of the screen.
- Sideways offset (0.55 m, character slightly left of the crosshair) unchanged.
- While aiming (ADS) the values are exactly the old ones (1.9 m, +0.30 m, 0.72 m), and the change blends smoothly in / out of aiming.
- Walls / terrain still pull the camera in. Shooting, FOV, lobby, plane, freefall, winner camera: unchanged.
Tune: in GameRenderer.kt search "v116: camera MUCH closer" - `boom` (smaller = bigger character) and `camUp` (higher = character lower on screen).
NOT compiled here (no Android SDK): build with GitHub Actions "Build Bijnor" and check in a match.
