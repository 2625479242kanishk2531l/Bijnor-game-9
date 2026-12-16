# v122 - SKYDIVE pass 2 (checked frame by frame against the reference video)
Skydive.kt was compiled on its own with the Kotlin 2.0 compiler and the whole drop (exit -> free fall -> chute -> touch-down) was simulated; the rest of the app was NOT built here (no Android SDK) - please build and send the error list if any.

Changed to match the video:
- Chute opening: the camera CUTS to the level view and the body is UPRIGHT under the canopy with both arms up for ~0.08 s, then the snatch whips it back to ~70 deg in 0.16 s (video 28.73 -> 29.2 s).
- Canopy inflates in 0.22 s (was 0.6 s): flat "pancake" at head height -> full canopy; it pivots round the riser point (the hands), leans forward with the body trail. Same for bots.
- Body trail under the canopy now follows the horizontal speed (fast = ~70 deg and it stays ~2 s while the dive speed is bled off, slow = ~23 deg). Before it was only 6 - 12 deg.
- Dive speed is bled off over ~1.5 - 3 s instead of in one jerk (fall + horizontal), sink speed 6.5 m/s, forward 10 m/s (19 with the stick forward).
- Landing flare swings the body upright and the legs forward, the player touches down on his FEET and has control at once. No hands-on-ground / lying / get-up animation (the video's lying-then-jump-up part is NOT used).
- Free fall: stick sideways now turns the body clearly (22 m/s sideways, video 17 s and 24 - 28 s fly side-on).
- Cloud is drawn only for the first 4.5 s (video: white-out 0.45 s - 3 s).
- Removed the last leftovers of the old system: HUD layout id 102 "SKATE" (button, label, icon, default position) and the stale skateboard / AirVis comments.
