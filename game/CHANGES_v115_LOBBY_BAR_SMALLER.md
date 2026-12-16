# v115 - lobby top bar smaller (character head no longer hidden)

The profile + coin / diamond / "+" bar was ~51 % of the screen width and covered the head of the 3D character in the lobby.
ProfileBar.draw() got a new optional parameter maxFrac (default 0.80 = unchanged for STORE / CHARACTER screens).
LobbyView passes maxFrac = 0.40, so in the lobby the whole bar (height, text, coin, diamond, "+") is scaled down to at most 40 % of the screen width.
Touch areas scale with the bar. NOT compiled here (no Android SDK): build with GitHub Actions "Build Bijnor" and check the lobby.
