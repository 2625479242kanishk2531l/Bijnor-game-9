# v172 - background / resume + lobby tree bases (offline, NOT compiled, NOT run on a phone)
1. Resume: Refresh.apply() rewrote the window attributes on EVERY resume (relayout / display-mode switch = black screen). Now only when the wanted mode changed.
2. Resume: the frame clock restarts (GameRenderer.resumeNow) so the first frame back is a normal frame; the GL context is kept (v168).
3. Save: settings + profile + account are written on pause, on stop and on low memory (TRIM_MEMORY_UI_HIDDEN).
4. Lobby trees: base sits on the lowest ground within 0.6 m round the trunk, so on slopes no gap / floating base; the models have no root flare (v166/v167).
5. Kept: v171 FPS tweaks, v170, v169, v168, v167.
