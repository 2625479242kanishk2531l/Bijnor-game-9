# v129 - purana ghana jungle hata diya, video jaise naye pine ped

## Pehle kya galat tha
v107 ka jungle: 55 ghane jungle + 500 akele pine (~9000 ped), har ped 10-15 m ooncha, 1.2 m se patte shuru, ped 5.5 m ke faasle par,
patte bade tez hare "teer" jaise. Camera patton ke andar chala jata tha, kuch dikhta nahi tha.

## Ab kya hai (sirf TreeSystem.kt)
- Purana jungle (step 5 `place()`) POORA hata diya.
- Naye pine (video 44188 jaise): olive / golden-hare rang, ek ped rust-orange (type 10), saaf nanga tana ~3.5 m tak (neeche se dikhta hai, chal sakte ho),
  upar 12 tier ki naram jhukti daaliyan, nukila top. Ooncha ~10-14 m.
- Naya patta texture: gol-matol naram needle gucchha (tez nukile tukde nahi).
- Naye groves: 40 chhote jungle (radius 45-100 m), ped kam se kam 9 m door-door, + 260 akele pine. Kul ~1500 ped (pehle ~9000) = phone par halka.
- Door wale ped ka halka copy (LOD) bhi naye shape ka.
- Purane ped (broad / oak / acacia / dense / bush / rock) aur unki jagah waisi hi hai. Chidiya ki jungle-awaaz waisi hi kaam karti hai.

## Kam / zyada karna ho to (TreeSystem.place(), step 5)
`GROVE_COUNT = 40`, `GROVE_DENSITY = 0.0018f` (ghanapan), `LONE_PINES = 260`, `MIN_GAP = 9f` (ped ka faasla).

## Abhi bhi nahi hua
Phone par dekha nahi (yahan Android SDK nahi). Kotlin ka syntax / type check hua, naya error nahi aaya. GitHub Actions build karke dekho; error aaye to `e:` wali lines bhejo.

## Camera (GameRenderer.kt)
Third-person camera ab ped ke tane / patthar / jhaadi ke andar nahi jata: agar andar ho to player ki taraf kheench leta hai (max 6 qadam). Tree collider `map.circleBlocked` se.
