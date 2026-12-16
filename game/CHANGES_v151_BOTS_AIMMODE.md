# v151 - Bots: baithna + mukka / boxing, aur AIM MODE (Auto Aim / Full Control)
(v150 ka fix - player ka baith kar mukka - is file mein saath hi hai.)

## Video 51306.mp4 se kya samjha (frame-by-frame, 63 s)
- Free Fire training ground. Player baith kar chalte (sit-walk) hue M4 chalata hai.
- Damage panel har hit ke baad: Effective Damage 33, 66, 99 ... 408 (har goli 33) aur **TORSO 1, 2, 3 ... 10; HEAD hamesha 0; LIMBS sirf 0-2**.
  Matlab goli sirf character ke BEECH (body ke center / torso) mein jaati hai, head ya haath-pair par nahi.
- Is liye AUTO AIM = crosshair body ke center par chipakta hai, goli center par jaati hai, head shot nahi.

## 1. AIM MODE (Settings > IN-MATCH > "AIM MODE")
- AUTO AIM (default): FIRE dabane ya aim (ADS) karne par crosshair dushman ke body-center ki taraf smoothly khinchta hai (cone: hip 8 deg, ADS 5.7 deg, scope 2.9 deg; kareeb ke dushman ke liye 0.9 m ka minimum). Har goli body-center par aim hoti hai (spread 35 %), head shot band (sab torso damage). Dushman aur aapke beech deewar ho to nahi chipakta. Mukka (punch) ka aim-assist cone bhi sirf AUTO mein.
- FULL CONTROL: kuch nahi chipakta. Crosshair kisi body par nahi chipakta, goli bilkul wahin jaati hai jahan aim hai (pehle jaisa), head shot possible, mukka ka assist cone bhi band.
- Prefs.aimMode ("auto" / "full") save hota hai; reset all par "auto".
- Code: GameRenderer.kt (autoTarget, autoAimPull, shoot, stepSlugs), Prefs.kt, SettingsView.kt.

## 2. Bots baithte hain (SIT / sit-walk)
- Ladte hue bot kabhi-kabhi (zakhmi hone par zyada) baith jata hai, sit-walk clip se (player wali hi), dheere chalta hai (-45 % speed), phir khada ho jata hai.
- Baithe bot ka hit-box bhi neeche (player ki tarah ~0.5 m) - isliye goli upar se nikal jaati hai.
- Cover le raha ho / zone ki taraf bhaag raha ho / mukka maar raha ho to khada rehta hai.

## 3. Bots mukka / boxing karte hain
- Har 5th bot (35 mein se 7) BOXER hai: bina gun, seedha dushman ki taraf daudta hai, guard stance mein aata hai aur JAB -> CROSS -> HOOK -> UPPERCUT combo marta hai (player wali hi BoxAnim animation).
- Hathiyar-wala bot bhi jab dushman 2.2 m ke andar aa jaye to gun hata kar boxing karta hai; 3.6 m se door jaye to gun wapas.
- Mukka ka damage = player ke punch damage x (easy 0.22 / normal 0.32 / hard 0.45). Mukka tabhi lagta hai jab haath pahunche (peak par), dushman 2.3 m ke andar ho aur beech mein deewar na ho. Bot-vs-bot mein bhi (kill feed: [FISTS]).
- Mukke ki awaaz (throw sound) door tak sunai deti hai.
- Code: Bots.kt (Bot fields, update, startBotPunch, landBotPunch), GameRenderer.kt (drawBot, onPunch).

## NOT tested
Compile nahi hua (yahan Kotlin compiler / Android SDK nahi), phone par test nahi. Sirf bracket balance + diff review. GitHub Actions build fail ho to `e:` lines bhejna.
Tuning numbers (cone, pull speed 9/s, spread 0.35, bot punch damage, 1 in 5 boxers) phone par khel kar badle ja sakte hain - sab upar ke code mein ek-ek jagah hain.
