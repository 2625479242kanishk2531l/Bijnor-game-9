# v111 - smaller size

- build.gradle.kts: noCompress now only jpg / png / mp3 (bin, json, txt, gun are deflated in the APK; about 20 MB smaller APK).
- lobby_on_and_on.mp3 re-encoded 128 -> 96 kbps; skydive_drop.ogg re-encoded (q3).
- loading_screen.jpg, lobby_bg.jpg, butterfly/atlas.jpg re-saved at quality 82; minimap.png optimized (lossless).
- Protected (encrypted) .bin / .png / .jpg assets and store.json were NOT touched.
- manifest.txt re-synced with tools/sync_manifest.py (game checks every asset size at start-up).
