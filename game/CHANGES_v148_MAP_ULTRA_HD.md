# v148 - MAP ULTRA HD
- Ground texture: 256 px -> 2048 px seamless tile (tools/make_ground_uhd.py, original kept in tools/orig/ground_orig_256.jpg).
- Terrain shader: second finer detail layer (less tiling, sharper close-up ground).
- Barrel texture 512 -> 1024, grass blades 384x1024 -> 768x2048, reeds 512 -> 1024 (Lanczos + light sharpen).
- ULTRA draw distance: houses 560 -> 800 m, trees 560 -> 800 m, grass 72 -> 96 m (butterflies follow 82 m).
- ULTRA shadow map 3072 -> 4096 (sharper shadows). Falls back to no shadows automatically if the GPU cannot make it.
- manifest.txt resynced. NOT compiled here (no Android SDK): run the GitHub Actions build once.
