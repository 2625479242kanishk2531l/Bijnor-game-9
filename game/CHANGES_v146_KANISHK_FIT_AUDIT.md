# v146 - Kanishk fit audit (NO game-code change in this version)

## Problem (video 47134.mp4)
Store clothes fit the Survivor perfectly, but not Kanishk (head items, tops, pants, shoes).

## What was done
- Offline renders (bind pose, front/side/back) of Survivor and Kanishk wearing the SAME store items (tops / pants / shoes / caps) - tools/kn_fit/v146_render/ (rk.py, rk2.py, rh.py, rh2.py).
- Measured torso / head sections of both characters (m2.py, m3.py).
- Result: with the v136 warp, in the BIND pose Kanishk's tops / pants / shoes line up with his body about as well as on the Survivor. Head: Kanishk's skull is the same size as the Survivor's but sits 0.09 m further back (z) - already corrected by the v135 dz offsets.
- Torso: Kanishk's shoulders are narrower than the Survivor's (his jacket is +-0.20-0.22 m wide at y 1.5-1.6 vs +-0.24-0.27 m): a width scale of ~0.9 at the shoulders would be needed, BUT sleeves are skinned to the arm bones, so scaling only the torso would tear the shoulder seam. Not applied.

## IMPORTANT - why it is not fixed yet
The Kanishk assets inside this zip do not match what the video shows: the video's Kanishk has voluminous dark hair under caps and a detailed blue-lightning "B" jacket, while kn_native / kanishk.bin here has a bald head, a plain grey kn_shirt.png and a flat cap (prim 15). The fit tables (KnFit) were measured from the zip's mesh, so they cannot be corrected for the model that is on screen in the video.
Needed: the Kanishk model that the video was recorded with (kn_native.bin / kn_native.json / kanishk.bin / kanishk.json + kn_*.png), or a screenshot of the failing item in the pose where it fails.

## Not compiled / not tested on a device.
