# v171 - more FPS (offline, NOT compiled, NOT run on a phone)
1. ULTRA render resolution 100 % -> 85 % (the sharpen filter stays). Biggest fill-rate saving. Revert: GameScreen.applyGfx, "ultra" -> 1f.
2. ULTRA shadow map 4096 -> 2048 (same 125 m area). 4x less depth memory / bandwidth.
3. ULTRA grass distance 96 m -> 64 m.
4. Auto performance: AO / bloom are shed when the frame time stays above 30 ms (was 44 ms) on ULTRA.
5. Kept: v170 (500 m range, side culling), v169, v168, v167.
