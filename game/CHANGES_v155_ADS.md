# v155 - ADS (AdMob) setup  [AdManager.kt NEW, LobbyView.kt, MainActivity.kt, manifest, gradle, privacy texts]

## Kya bana
1. **Lobby mein WATCH VIDEO button** (screenshot wali jagah: character ke bayen-neeche). Blue tile, film icon, hira +5, FREE DIAMONDS, laal AD corner.
   - Ad ready nahi = **grey + halka** (abhi ids khaali hain, isliye grey hi rahega).
   - Ad ready = **full colour**.
2. **Rewarded video**: poora dekhne par hi **+5 diamonds** (`AdConfig.REWARD_DIAMONDS`), account save, lobby mein "+5 DIAMONDS!". Beech mein band kiya to kuch nahi milta. Ad ke baad agla ad apne aap load hota hai (tab tak button grey).
3. **Full-screen ad**: START ke baad loading khatam hote hi, jab 30 s ka pre-match shuru hota hai. Sirf tab dikhta hai jab ad loaded ho - game ad ka intezaar kabhi nahi karta. (AdMob mein "full screen banner" = interstitial.)
4. Manifest: INTERNET + ACCESS_NETWORK_STATE, AdMob APP ID meta-data (abhi **Google ka sample id**). Gradle: `play-services-ads:23.6.0`.
5. Privacy policy (Legal.kt, PRIVACY_POLICY.md, docs/privacy-policy.html) ab ads batati hai; DATA_SAFETY_ANSWERS.md par "purana" note.

## Ads ID kahan daalni hai
- `AdManager.kt` ke upar `AdConfig`: `REWARDED_ID` aur `INTERSTITIAL_ID` ("ca-app-pub-.../..."). Khaali = wo ad band.
- `AndroidManifest.xml`: `com.google.android.gms.ads.APPLICATION_ID` ki value apni AdMob **App ID** ("ca-app-pub-...~...") se badalna.
- Test ke liye Google ke test unit ids: rewarded `ca-app-pub-3940256099942544/5224354917`, interstitial `ca-app-pub-3940256099942544/1033173712`.

## Test NAHI hua / dhyan do
- Compile nahi hua (yahan compiler + internet nahi): SDK ki classes (`RewardedAd`, `InterstitialAd`, `MobileAds`) 23.x ke hisaab se likhi hain. Build error aaye to bhejo.
- Button ka design / jagah phone par dekhni hai (size `h*0.15`, left `w*0.30`).
- Ad dikhte waqt game ka MainActivity pause hota hai (jaise Home dabane par). 30 s ka pre-match countdown ka kya hota hai, ye dekhna hai.
- Play Store se pehle: Data safety form + "Contains ads" declare, apni asli ids, UMP/consent (EEA/UK users ke liye Google ka consent form) jodna - abhi nahi joda.
- Abhi tak ids khaali: SDK start hi nahi hota, isliye ye build ads ke bina pehle jaisa chalta hai (sirf grey button).
