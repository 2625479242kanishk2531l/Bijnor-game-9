# v113 - a little smaller again (nothing removed)

- Lobby music: lobby_on_and_on.mp3 (2.5 MB) -> lobby_on_and_on.ogg (Vorbis, ~64 kbps, 1.5 MB). LobbyMusic.kt points to the new name; "ogg" added to noCompress so openFd() works (the cache-copy fallback still exists).
- ui/char_card_survivor.png and char_card_kanishk.png: lossy WebP (quality 90, alpha kept) under the same names; BitmapFactory reads them as before.
- houses.bin left as it is: it is already deflated to ~2.7 MB and trimming its floats saved almost nothing.
- manifest.txt re-synced.
