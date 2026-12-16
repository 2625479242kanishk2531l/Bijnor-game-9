# v173 - solid stairs (offline, NOT compiled, NOT run on a phone)
Video 57967: the body walked into the brick mass UNDER / beside a staircase (Y stayed 2.4, camera inside the stair). houses.bin only has the walkable ramp of a stair,
not the solid block below it, so nothing stopped the body.
1. MapData.stairSurf = ramp surfaces of all stairs; MapData.stairSolid(x, z, y) = the point (centre + 4 points 0.3 m round it) is under a stair surface that is > 0.5 m above the feet.
2. GameRenderer walk step: a move that would end inside that solid is refused per axis (so the body slides along the stair side). Walking onto a stair from its low end and climbing it stays free.
   The feet height follows the stair per 0.2 m sub-step (also fixes slow frames). A body already inside can still walk out.
3. Unchanged (already solid since v63/v64): tree trunks, boulders, shrub cores, house wall / door / window boxes (4 passes, 0.2 m steps). Doors that are open stay passable.
4. Kept: v172, v171 ... v167.
