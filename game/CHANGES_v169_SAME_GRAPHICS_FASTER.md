# v169 - same graphics as v166, more FPS (offline, NOT compiled, NOT run on a phone)
1. v168's graphics cuts are undone: default ULTRA + shadows + AO + bloom, original resolution / ranges (a v168 save is switched back once).
2. Broad-leaf trees (broad, oak, acacia, dense, autumn, dead) get a light LOD copy beyond 70 m (about 1000 triangles instead of about 8000,
   leaf cards bigger to keep the same crown). Pines already had it. Far-tree thinning (plane view) stays pine-only, so no tree disappears on the ground.
3. Shadow depth pass is redrawn every 2nd frame (about half of the shadow cost; same picture).
4. Kept from v168: the GL context is preserved on minimise (no 10 s black screen on return).
5. Kept from v167: straight trunks, no roots.
