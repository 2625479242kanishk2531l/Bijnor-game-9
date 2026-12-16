# v124 - real footstep sound from the reference videos (44174.mp4, 44175.mp4)
- The synthesised footstep recipes (step, step2, step3, stepH, stepH2, stepH3) and the old step WAVs are removed from the root of SoundFx.kt / assets.
- 10 new recordings were cut from the videos' own audio (one clean step each, 0.27 s, normalised to -6 dB, 22050 Hz mono): step..step6 (outside, from the quiet running steps) and stepH..stepH4 (hard / indoor, from the louder steps at 44175 9.6 - 11.6 s).
- One path for everyone: the player (walk / run / crouch / prone gain), every bot and every far / behind-wall / indoor variant (_far, _muf, _in are rebuilt from the new samples) use these recordings. A recording never repeats twice in a row.
- STEP_VOL (SoundFx.kt) = 0.6 loudness of footsteps (v119 had 0.05 with the old synth samples); pitch jitter 5 % (was 16 %). The 10 m = 50 %, 50 m = silent distance rule is unchanged.
- Wading (stepW) is kept, the videos have no water step. Not compiled here (no Android SDK).
