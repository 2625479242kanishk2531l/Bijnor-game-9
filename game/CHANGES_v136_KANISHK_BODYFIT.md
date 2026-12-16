# v136 - Kanishk: every store top / pants / shoes now fits his body (not only caps, hair, glasses)

## Problem (from video 44258.mp4, lobby + store preview)
- Every store item (store.json) has only ONE fit: "survivor". The clothes are cut to the Survivor's body.
- Kanishk reused them 1:1 (v84) and v135 corrected only the head items (cap / hair / glasses).
- Kanishk's body is different (measured in Survivor space, same TINV mapping as KnShowcase):
  - chest / shoulders sit further back (+z): +0.02 m at the belly up to +0.10 m at the collar -> tops stuck out in front, the neck hole sat in front of his neck
  - below the knee his legs are thicker (depth up to +30 %) and further back (up to 5 cm at the ankle); the thighs are about 1.5 cm further out
  - feet: 4.5 cm closer to the centre line, 4.6 cm further forward, 10 % longer and 9 % taller -> sneakers / boots sat behind and outside his feet (his ankles showed behind the shoe)
- Both Kanishk paths (lobby/store "knnative" 18-bone model and match "kanishk" 11-bone model) agree within 5 mm, so one correction serves both.

## Fix (Cloth.kt only)
- New `KnFit` tables + `ClothRenderer.knBodyFit()`: before skinning, every top / pants / shoes vertex is moved from the Survivor body onto Kanishk's body, weighted by its skin weights
  (body bone: height-dependent z shift; thigh/shin bones: centre + thickness of the leg per height; shoes: centre, length, height). Because it is done in bind pose it follows every animation.
- `ClothData` now reads `cat` from store.json (pants / shoes / cap / glasses / top). Head items keep the v135 offsets.
- Survivor is NOT touched (the correction runs only for "kanishk" / "knnative").
- Measuring scripts: tools/kn_fit/ (prot.py decrypts the character files, mk_tables.py rebuilds the tables, warp.py = same maths as the Kotlin code).

## Checked
- Offline software render of 7 tops, 6 pants, 4 shoes in Kanishk's bind pose, before/after: tops no longer stand in front of the neck, shoes cover his feet, pant hems meet the shoes.
- Not compiled / not tested on a device (no Android SDK here).

## Second pass (audit of what the first pass left open)
- Torso cloth was skinned to ONE bone of the lobby model (native bone 2), while Kanishk's own shirt is skinned over hips, spine, chest and neck (bones 0, 2, 3, 4). In the rifle pose the chest and arms turn more than bone 2 does, so tops lagged behind the arms (~1 cm, up to 3 cm at the collar).
  Fix: KnShowcase now has 15 cloth bones (12 = hips, 13 = chest, 14 = neck added, uBones[15]); Cloth.buildTop splits the body weight of every top / pants vertex over hips / spine / chest / neck by height
  (KnFit.SP_* tables measured from his shirt), keeping the 4 strongest influences. Bind pose is unchanged (identical TINV rows); Survivor and the match model (12 bones) are untouched.
  Test with simulated poses (spine yaw/pitch, neck turn): mean cloth error vs his own shirt 0.5-1.0 cm -> 0.3-0.4 cm.
- Re-checked and left as is: caps / beanie / hairstyles / glasses (offline render, sit correctly on his head), the bare-arm skin tubes under short sleeves (line up with his forearms), sleeves at the shoulder seam.
- Still NOT done / not possible here: no Kotlin compiler and no Android SDK in this environment -> not compiled, not run on a phone. Rifle-clip arm IK was not simulated (arm mapping was not changed).
