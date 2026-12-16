# v117 - BACKPACK rebuild (WORK IN PROGRESS - only the engine part is done)

Goal: backpack screen like the Free Fire video (equipment slots, item grid, drag to DROP, DROP USELESS, scope on gun, game visible behind).

## Done (GameRenderer.kt + Loot.kt)
- Scopes now belong to a GUN, one scope per gun (gunScope[]); extra scopes lie loose in the backpack (scopeBag[]).
  A looted scope goes straight onto the gun in the hand if that gun has no scope yet (not pistols), otherwise into the backpack.
  The SCOPE chip switches the fitted scope on / off (iron sights). A dropped / replaced gun gives its scope back to the backpack.
- Backpack API for the new screen: bagGun, bagCount, bagUseless, bagUselessCount, bagDrop, bagEquip, bagUse, bagAttach, bagDetach, bagDropUseless
  (changes are queued and run on the GL thread in bagStep()).
- USELESS = ammo for a gun type you do not carry, scope when you carry no gun that can take one. bagDropUseless() drops them.
- Dropped items lie around the player and are NOT auto-picked up again (Loot.noAuto); ammo piles keep their amount (Loot.qty).

## NOT done yet
- The new backpack SCREEN (BagPanel.kt) and its touch handling in GameScreen.kt. The BAG button still opens the OLD backpack list.
  So drag / drop, DROP USELESS and "attach scope" cannot be used from the screen yet - only the engine side exists.
NOT compiled here (no Android SDK).

## v117 screen (added)
- BagPanel.kt + GameScreen.kt hookup done. Not compiled (no Android SDK).
- Only owned things are drawn; DEVICE tab removed; gun pictures from the 3D models; item drawings.
