# v128 - gun-change, jump and landing sounds (reference video 44183.mp4)
- Old synthesised recipes for ready / jump / land and the old ready.wav removed; jump.wav and land.wav replaced.
- jump.wav (0.2 s, roof take-off, video 5.05 s), land.wav (0.24 s, landing hit, video 5.36 s) - _far / _muf / _in variants are rebuilt from them. Used for the jump button, falls, chute landing.
- Gun change: SoundFx.swap() = swapA (0.75 s, old gun away, video 1.70 s) then swapB (0.42 s, new gun up, video 3.20 s) 0.3 s later. Used in both gun-change paths (slot select + fists).
- The video contains NO reload: magOut / magIn / bolt (reload) are unchanged. The thud at 6.8 s (player drops flat) is not used.
- Not compiled here (no Android SDK).
