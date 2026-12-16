# v147 - Kanishk fit (shoulders of tops + pants waist). Small, measured change.

## What the video really shows
- Seconds 0-38 of 47134.mp4: this is the **Survivor** (own curly hair, blue-lightning "B" jacket, blue sneakers); the account name is "kanishk".
- From ~40 s: the real **Kanishk** (grey shirt + vest, pinstripe trousers, flat cap, rifle pose). It is the same model as in the zip (kn_native / kanishk). So the zip IS the right model (the v146 doubt was wrong).

## Method (tools/kn_fit/v147/)
- lib.py: loads the encrypted assets straight from the project, poses both rigs (bind, arms down, arms up, arms forward), renders offline.
- metrics.py: signed distance of each cloth vertex to the character's own clothing/skull (bind pose). Survivor = reference ease; Kanishk must match it.
- Result of v146 fit (median ease, Survivor vs Kanishk): head items within 0.5 cm, shoes within 0.6-0.9 cm, pants within 1 cm (except the waist), tops within 1 cm at chest/hem. So most items were already close.

## Differences found and fixed (Cloth.kt, KnFit + knBodyFit, in bind pose before skinning; both paths share the code)
1. **Tops - shoulders**: Kanishk's shoulder joints are 0.0545 m closer to the centre than the Survivor's. Torso cloth is moved inward by that amount, faded in by |x| and height (1.3-1.7 m), weighted by body-bone weight. Mean ease error at y 1.5-1.8 m: 1.01 cm -> 0.79 cm (at y 1.6: 2.14 -> 0.63 cm). Render: renders/tops_poses_v146_vs_v147.png (rows: arms down / up / forward; columns: Survivor | v146 | v147). The shoulder bulge at the sleeve tips in the arms-down pose is gone.
2. **Pants - waistband**: Kanishk's hips are wider than the Survivor's. x and z grow up to 7 % between y 0.90 and 1.08. Waist ease on jeans / cargo: -0.7 cm -> +0.9..1.3 cm (Survivor: +1.0..1.3 cm).

## Not changed (measured, no real gap)
Caps, hairstyles, glasses (v135 offsets), shoes (v136), pants legs (v136), store.json, Survivor rendering.

## NOT tested / honest limits
- Not compiled (no Kotlin compiler / Android SDK here), not run on a phone. The Kotlin maths is a line-by-line copy of the Python port in metrics.py.
- Renders are offline, bind + 3 synthetic arm poses, not the real KnAnim rifle / idle clips.
- Match model ("kanishk", 11 bones): same code is applied, but its body was not measured separately.
- Sleeve looseness (~1-2 cm), sweater/plaid arms, collar height (y 1.8, ~1.3 cm) are not changed: the body reference there is his fitted shirt vs the Survivor's puffy jacket, so the metric is not reliable.
- A "black collar from his own mesh" was not reproduced: his head/neck vertices use skin colours and prims 8/9/10 are hidden when a top is worn. If you still see it, send a screenshot.
- Pants waist: no render made, only the metric.
