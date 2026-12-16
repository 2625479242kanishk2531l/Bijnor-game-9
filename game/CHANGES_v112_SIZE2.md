# v112 - even smaller (nothing removed)

- Character .bin meshes (bin_05, kanishk, kn_native) are stored deflated + scrambled; Prot.kt inflates them after un-scrambling (tools/protect_character.py updated the same way).
- Character textures re-saved smaller at the same resolution (tex_05 stays 4096x2048, JPEG q80; kn_* / tex_06 PNGs optimised, some as lossless WebP data under the .png name - BitmapFactory reads them as usual).
- UI / HUD / intro / loading / lobby / butterfly / barrel / parachute images converted to WebP data under their old names (alpha images lossless). Grass textures untouched.
- store.json: the base64 blob moved to store/store.bin (Cloth.kt and Downloads.kt read it; store.json has "binSize"). tools/make_clothes.py writes the new layout.
- birds_jungle*.mp3 re-encoded 48 kbps mono. SFX WAV files left as they are.
- manifest.txt re-synced.
