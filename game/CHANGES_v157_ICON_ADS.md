# v157 - naya icon + AdMob IDs (rewarded + banner)

## Icon
- Tera diya hua icon (57044.png) laga diya: res/mipmap-*/ic_launcher.png (square) + ic_launcher_round.png (gol),
  adaptive icon (Android 8+): foreground res/drawable-nodpi/ic_launcher_fg.png, background kaala (#000000).
- PLAY_STORE/assets/icon-512.png bhi isi icon se bana.
- Manifest mein android:icon / android:roundIcon wapas jodi.

## AdMob (apni IDs)
- App ID (manifest): ca-app-pub-3388533105115283~2208073236
- Rewarded (AdConfig.REWARDED_ID): ca-app-pub-3388533105115283/3792617642  -> lobby WATCH VIDEO = +5 diamonds
- Banner (AdConfig.BANNER_ID): ca-app-pub-3388533105115283/7667128520  -> lobby ke neeche beech mein 320x50 banner
- Interstitial (full-screen) ID abhi nahi di: AdConfig.INTERSTITIAL_ID khaali = wo ad band.

## Banner kaise chalta hai
- AdManager.attachBanner(): MainActivity mein lobby ke baad lagta hai; sirf lobby dikhne par dikhta hai
  (match, store, profile etc. ke upar/andar nahi). Pause/resume/destroy Activity ke saath.
- Privacy text (Legal.kt, PRIVACY_POLICY.md, docs/privacy-policy.html) ab "rewarded video + lobby banner" batata hai.

## Dhyan do
- Nayi ad unit ko 1 ghanta tak ads aane mein lag sakta hai; tab tak WATCH VIDEO grey aur banner khaali.
- Apne hi ads par click mat karna (AdMob account ban ho sakta hai). Testing ke liye Google test IDs ya test device use karo.
- Compile yahan nahi hua - build error aaye to bhej do.
