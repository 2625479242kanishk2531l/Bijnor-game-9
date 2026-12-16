# v121 - SKYDIVE (new drop system from the reference video, old one removed)
Not compiled here (no Android SDK) - please build and send the error list if any.

- OLD removed: skate stance + skateboard + SKATE/DIVE button, AirVis, plane fly-in intro, old air camera, old landing.
- NEW Skydive.kt is now used by GameRenderer for the player; bots use the same SkyPose.
- Plane: chase camera behind/above, plane in the upper screen; DROP -> steps off the rear ramp.
- Free fall: upright exit (feet first, arms up) -> tips into belly-down spread-eagle in ~0.55 s; one big cloud to fall through;
  stick forward = head-first dive (fast), stick back = slower; body follows travel direction and banks. Camera 5 m behind, body centred.
- CHUTE button from 300 m (auto-opens in time near the ground). Pack opens: camera swings level, canopy inflates 0.6 s, body thrown back
  60 deg then swings under the canopy, always drifts forward, stick steers.
- Landing: flare (legs forward), then the player simply STANDS and controls at once. No hands-on-ground / get-up animation.
  The empty canopy sinks, flattens and shrinks away behind him.
