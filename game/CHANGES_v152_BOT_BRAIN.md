# v152 - Bots ab real player ki tarah khelte hain (BOT BRAIN)  [ADHA KAM - baaki list neeche]

## Kya ho gaya (Bots.kt + GameRenderer.kt)
- Har bot ke paas apna saman: gun + 2nd gun, magazine ke rounds, spare ammo, bandage / medkit / mushroom / armor plate / grenade / scope.
- LOOT: bot khali hone par apne aap 32 m ke andar zaroori item dhundta hai, chal/daud kar jata hai, jhuk kar uthata hai (player wali PickupAnim) aur awaaz aati hai. Dead bot ke crate se bhi uthata hai. Nahi pahunch paye to 22 s baad chhod deta hai.
- GUN UTHANA / BADALNA / DROP: nayi behtar gun mile to kamzor gun zameen par girata hai (usme bache rounds ke saath). Door ki ladai mein sniper, paas mein shotgun/SMG par badalta hai.
- RELOAD: magazine khali hote hi reload (gun ke reload time ke hisaab se), shant hone par aadha khali ho to bhi. Rounds khatam + pocket khali = mukka (fists).
- GOLI: ab burst mein chalti hai, har goli ka round kam hota hai, semi-auto gun ek-ek goli. Bhaari gun zyada damage, auto gun thoda kam (balance ke liye).
- SCOPE ON/OFF: door ke dushman par scope on (steady, door tak dikhta hai), paas aane par / hit hone par / reload mein off.
- MEDICATE: health kam hone par, dushman door ho to baith kar bandage / medkit / mushroom lagata hai; hit ho to beech mein ruk jata hai. Armor plate bhi pehanta hai.
- CHHUPNA: health bahut kam + koi dawai nahi -> cover ke peeche daud kar baithta hai, 10-22 s chhupa rehta hai; dhoondh liya jaye to nayi jagah.
- RED DRUM: dushman (player ya bot) red drum ke paas dikhe to bot pehle drum par goli chalata hai (13 m se door se, line of sight ho to); drum fate to dushman maro, na mare to gun se goli. Drum ka kill/damage bot ke naam jata hai.
- Baith kar mukka (sit fist fight), daudna (door ka loot / door ka dushman), naye dushman par reaction time.
- Boxer bots ab gun mil jaye to utha lete hain.
- Marne par crate mein wahi nikalta hai jo bot ke paas tha (guns + bache rounds, ammo, dawai, plate, grenade, scope).

## NOT tested
Compile nahi hua (yahan Kotlin compiler nahi), phone par test nahi. Sirf bracket balance + code padhkar check. GitHub Actions build fail ho to `e:` lines bhejna.

## Baaki kaam
1. Compile + phone test, tuning (burst pause, damage scale, loot radius 32 m).
2. Reload / gun-change / scope ka alag animation bots mein (abhi sirf awaaz + pose).
3. Vest / helmet (Lv1-4) bots pehanein; abhi sirf armor plate.
4. Bot ko prone (let kar) chhupna, aur bag full hone par item girana.
5. Bots darwaze kholna, khidki se kudna, seedhi chadhna (upar ki manzil ka loot abhi chhoda jata hai).
6. Bot ka lean/peek, jump-strafe, grenade se cover todna.
7. Bleeding ka bot mein hona; mushroom EP dheere-dheere (abhi turant +45).
8. Blue drum ka smoke cover ke liye istemal.
