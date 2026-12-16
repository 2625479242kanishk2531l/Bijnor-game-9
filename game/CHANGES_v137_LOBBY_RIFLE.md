# v137 - Kanishk keeps the rifle in his hands in the lobby (like the store preview)
- Before: lobby = he stood 10 s without the gun, played the rifle clip once, stood 10 s again. Only the store preview held the gun all the time.
- Now: LobbyAvatarView.knRifle() always returns true -> the rifle clip loops in the lobby, store and character select, he turns to face the camera like in the store. Survivor is unchanged.
- Includes everything of v136 / v136b (Kanishk body fit for tops, pants, shoes + spine skinning).
- Not compiled / not tested on device (no Android SDK here).
