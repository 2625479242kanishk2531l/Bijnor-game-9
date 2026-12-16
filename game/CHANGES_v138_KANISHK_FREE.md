# v138 - Kanishk is free
- Characters.kt: KANISHK price 599 -> 0. Every ownership check uses `price <= 0` (Account.ownsChar, Store.fixProfile, StoreView.charOwned, CharacterSelectView.isOwned), so he shows OWNED in STORE > PRESET and can be selected without buying. Existing saves keep working.
- Includes v136 / v136b (body fit) and v137 (rifle always in hand in the lobby).
- Not compiled / not tested on device (no Android SDK here).
