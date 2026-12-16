# v168 - FPS + instant resume (offline, NOT compiled, NOT run on a phone)
1. Default graphics were ULTRA (4096 shadow map, 800 m trees, AO, bloom, full resolution) = 8-10 FPS on many phones.
   Now: LOW, shadows / bloom / AO OFF. One-time reset of old saves (perfVer 168); everything can be raised again in Settings.
2. LOW: render resolution 55 % (was 60), trees 160 m, grass 20 m, buildings 160 m. MID: 80 %.
3. Minimise / return: GLSurfaceView now keeps its GL context (setPreserveEGLContextOnPause). Before, the context was destroyed and
   every texture / tree / shader reloaded = 10-12 s black screen. Now the game comes back at once from the same spot.
