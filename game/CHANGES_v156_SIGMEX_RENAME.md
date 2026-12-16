# v156 - SIGMEX RENAME (naam + package + icon hata diya)

## Naya naam
- App name: **Sigmex Bijnor Battle Royal & Survival game**  (strings.xml `app_name`)
- Package (applicationId): **com.sigmex.bijnorbattleroyale**
- Kotlin package / namespace: **com.sigmex.game**  (folder app/src/main/java/com/sigmex/game)

## Kahan-kahan badla
- strings.xml, build.gradle.kts (namespace + applicationId), saari 85 .kt files ka `package` + folder
- Legal.kt (privacy / support / invite text), PRIVACY_POLICY.md, docs/*.html, credits.txt, CREDITS.md
- README, PLAY_STORE/*.md, tools/*.py (privacy-policy generator, Kotlin generators), GitHub workflow naam
- Lobby ka title plaque: "SIGMEX" / "BIJNOR"; Result screen: "SIGMEX BIJNOR"

## Icon hata diya
- res/mipmap-* (sab), res/drawable-nodpi/ic_launcher_*_art.png, PLAY_STORE/assets/icon-512.png delete
- AndroidManifest se `android:icon` aur `android:roundIcon` hata diye (warna build fail hota)
- Naya icon: res/mipmap-*/ic_launcher.png + ic_launcher_round.png daalo, phir `<application>` mein
  `android:icon="@mipmap/ic_launcher"` aur `android:roundIcon="@mipmap/ic_launcher_round"` wapas jodo.

## Jaan-boojh kar NAHI badla
- "Bijnor" shehar / map ka naam (bijnor.bin, map labels, houses, "DAYS IN BIJNOR")
- Photos ke andar "Bijnor" ke sign boards (lobby_bg, loading_screen)
- SharedPreferences keys (bijnor_account ...) aur BIJNOR_KEYSTORE_* secrets (GitHub secrets na toote)
- Compile yahan nahi hua - build error aaye to bhejna.
