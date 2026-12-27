# Changelog

## Unreleased: Pipes built on Create's own
- Needs the current Create for 26.1.2 (create-reforged); with older builds the game stops at startup. Existing worlds are fine:
  the blocks, their states and saved data are the same.
- The rusted pipes, sight-glass pipes, encased pipes and pumps are now part of the world's mesh, flanges, junction boxes and
  brackets included, instead of being drawn every frame. The pumps' turning parts use Flywheel.
- Taking a bracket off a rusted pipe connects it to the pipes beside it again.
- The schematicannon asks for a rusted pipe, not a copper one, for sight-glass and encased pipes.
- Wrenching a pipe with fluid moving in it into a sight glass gives Create's advancement for it.
- Pipes no longer count as solid blocks and encased pipes no longer carry redstone, as Create's don't.
- The pumps' items show their stress in the tooltip.
- Slagworks is no longer supported.
- The tar drum's bucket-of-tar recipe takes Tarbound's tar again.

## 3.6.2.10-beta+mc26.1.2: Structures and the pallet recipe
- Bracing, purlins and fluorescent battens turn and mirror correctly when a structure or schematic holding them is placed
  turned or mirrored; diagonals and open sides used to end up the wrong way round.
- Wooden Pallet: 2 planks on top and 3 slabs along the bottom (it was the other way up), so it no longer clashes with
  Thaumaturge's wooden table. Still makes 2.

## 3.6.2.8-beta+mc26.1.2: Minecraft 26.1.2
- The version now ends in the Minecraft version it's for (`+mc26.1.2`), in the jar's name and in the mod list.
- Ported from Minecraft 1.21.1 to 26.1.2 (NeoForge 26.1.2.130, Java 25). Every block and item is there under the same id.
- The optional pipes, pumps and encased shafts and cogwheels work with **Create** for 26.1.2 (Creating Minimalism, 6.0.11 or
  later) and with **Slagworks**, from the same jar. The tar drum's bucket-of-tar recipe takes Slagworks' tar, as Tarbound is part of it.
- Gone for now: salvaged steel as a water wheel material. Neither mod's water wheels take other planks on 26.1.2 yet.
  Salvaged steel is in `create:water_wheel_planks`, ready for when Create's do.
- Rivets and other parts that reach out of their block now show their own texture; they used to pick up slivers of
  whichever texture lay next to theirs.
- New headless game tests (`./gradlew runGameTestServer`).

## 3.6.2.3-beta: Guardrail posts
- The Rusted Guardrail now has posts at the block edges only, no longer a third post in the middle. The Rusted Plating
  Guardrail is unchanged and still has it.
- The jar's version now counts up by itself: `<mod_version_base>.<build number><mod_version_suffix>`, with the number
  kept in `build_number.txt` and bumped after every jar build (see the README, "Building").

## 3.6.2.1-beta: Hotfix (3.6.2 hotfix)
- Fixed the Rusted Inline Pump turning into a missing-model cube when rotated with the Supplementaries wrench (it sets
  only the flow direction, which could put the shaft along the pipe, a state placing never makes). The pump now puts
  the shaft back at a right angle when that happens, and any such state that gets past that draws, connects and
  rotates like the normal pump it folds onto.

## 3.6.2-beta: Guardrails
- New **Rusted Guardrail** and **Rusted Plating Guardrail**: the water towers' deck railing (hair-thin posts every half block,
  two thin rails) as placeable blocks, one in the towers' girder steel so it matches them and one in plating colours to
  sit with the Rusted Railing. Both take paint like the original, drop with their paint, and cut from Rusted Plating in
  the stonecutter (2 each). The towers' own railing is half a block tall; the blocks are a full block so they stop a
  player, with the rails moved up in proportion. The original Rusted Railing is unchanged.
- Fixed a crash at startup ("uncaught parallel processing error", NullPointerException in the Rusted Inline Pump's
  shape). The pump's state definition holds every flow x shaft pair, including six that are never placed, and Minecraft
  builds a shape for every state when the registry freezes; those six built an incomplete shape and threw. They now fold
  onto a real shaft axis. **This fix is required going forward and has regressed before; see "Developer notes" in the
  README before touching `RustedInlinePumpBlock.makeShape`.**

## 3.6.1-beta: Copycats
- Rusted Casing and the shipping container walls and doors now join up with Create copycats that are copying them
  (and with each other through copycats). The connected frame asks a neighbour what it *shows* toward the block
  (NeoForge's `getAppearance`, which Create's copycats answer with their material) instead of what it *is*, so a
  copycat holding a casing no longer leaves a frame drawn along every shared edge. Other blocks are unaffected.

## 3.1.2-beta: Water wheels, done properly
- Salvaged Steel Planks are out of vanilla's `minecraft:planks` tag again (no more axe mining, and other mods won't
  treat them as wood). Instead one small optional mixin lets Create 6.0.10's water wheels also take blocks in
  `create:water_wheel_planks`, the tag Create's next versions use. It does nothing without Create, and switches
  itself off once Create checks that tag on its own.

## 3.1.1-beta: Fix
- Salvaged Steel Planks now work on Create's water wheels. Create 6.0.10 picks water wheel materials by vanilla's
  `minecraft:planks` block tag (the `create:water_wheel_planks` tag the mod used only arrives in a later Create), so
  the planks are now in both. Axes now also count as a right tool for them, as with wooden planks.

## 3.1.0-beta: Pallets
- **Wooden Pallet** reworked: new plank texture (one plank per board, flat and low-contrast like the rest of the
  mod) in three woods, pine, grey and stained, picked by position. Pallets now lie flat in either direction or
  stand on edge leaning on a wall, facing any way, boards up or across (sneak-place); flat ones stack up, standing
  ones lean one in front of another, four to a block. They need solid ground and drop if it goes. Pallets placed
  with 3.0 load as flat stacks.

## 3.0.0-beta
Rolls up everything since 2.7.1 (see the 2.8 to 2.15 entries below), with these changes on top:
- **Breeze Screen Block** rebuilt: the openings are now cut right through a block of concrete, with walls you can
  see into, instead of a thin cutout shell. It now faces the way it's placed (openings toward you).
- **Removed: Old Tyres and Scrap Pile.** Any already placed in a world disappear when it loads with 3.0.0 (the game
  logs them as missing blocks); their items vanish from inventories.

## 2.15.3-beta: Server and multiplayer fixes
- Piles dropped only one item when broken: Gas Cylinders, Old Tyres, Wooden Pallets and Scrap Pile now drop one
  per item in the pile.
- Rusted Hatch had the same recipe as Rusted Plating Wall (six plating), so one of them could never be crafted. The
  hatch now takes a rusted rebar in the middle of the top row.
- Oil drums and raised tanks now send their contents to clients (on chunk load, and when the fluid changes kind,
  empties, fills or moves by a bucket), so Jade and client-side fluid lookups show the right contents on a server.
- Tanks no longer tell comparators about every millibucket a pipe moves: only when the comparator level changes.
  Big towers fed by pipes were sending hundreds of neighbour updates a tick.
- A tank's blocks no longer force-load the chunk of its controller block when something asks them for fluid
  (a tank built across a chunk border at the edge of loaded terrain).
- The Rusted Steel Door is no longer in Create's wrench-pickup tag: wrenching one half of a door dropped nothing
  and took the other half with it.

## 2.15.2-beta: Fix
- Held and inventory blocks with big textures still showed the whole texture: the item renderer also swaps in the
  wrapped model when it applies the hand/GUI transform. Both hand-offs now keep the big-texture (and frame) wrapper.

## 2.15.1-beta: Fix
- Blocks with the big 8x8 textures (plating, concrete, tread plate, brick, container walls...) showed the whole
  texture squeezed onto each face when held or in the inventory. Items now show one block's worth, like the
  placed block, and Rusted Casing and container items show their frame. (NeoForge's model wrapper hands items the
  wrapped model directly, skipping ours; the bug went back to the first big-texture release.)

## 2.15.0-beta: Props
- **Gas Cylinders** (1-3 per block), **Old Tyres** (1-4), **Wooden Pallet** (1-4), **Scrap Pile** (8 layers): place
  more of the same on them to add to the pile.
- **Oil Puddle**: a flat, walk-through slick, randomly turned.
- **High Voltage**, **Flammable**, **No Entry** and **Danger** signs for any face.
- **Crane Hook** and **Pulley Block** hanging from the block above.

## 2.14.0-beta: Lighting
- **Sodium Floodlight**: yoke-hung amber floodlight for walls, masts and girders (light 15). Rusted plating, glowstone
  and rebar (2).
- **Fluorescent Batten**: tube light that joins into strips (light 14); a wrench sets it flickering. Plating and
  glass panes (6).
- **Amber Beacon**: rotating amber warning light, standing or hanging (light 10). Glowstone dust, orange dye,
  glass and rebar.

## 2.13.0-beta: Surfaces
- **Red Oxide Plating**, **Olive Drab Plating**, **Industrial Blue Plating** (+ stairs, slab, wall): painted plating
  flaking to rust. Eight rusted plating round a red, green or blue dye (8).
- **Rust-Through Plating**: holed, see-through plating. Rusted plating in the stonecutter.
- **Sooty Brick** and **Firebrick** (+ stairs, slab, wall): four bricks blocks and coal, or four and sand (4).
- **Breeze Block** (+ stairs, slab, wall): gravel and grey concrete (4). **Breeze Screen Block**: a breeze block
  in the stonecutter.
- All with stonecutter recipes for their stairs, slabs and walls.

## 2.12.0-beta: Crates & Containers
- **Weathered Wooden Crate** and **Rotting Wooden Crate**: slatted crates with 3D damage chosen per face by the
  crate's position (missing, snapped and sprung slats, straw showing through), the rotting one far worse. Burnable,
  mined with an axe. Planks and sticks (2); a weathered crate and dirt makes a rotting one.
- **Rusted Steel Crate**: dented, rusted-through and patched panels. Rebar and rusted plating (2).
- **Wire Mesh Crate**: a cage crate on a pallet deck, mesh torn here and there. Rebar and chain-link fence (2).
- **Container Wall** and **Container Doors** in Rust-Red, Faded Blue, Faded Green and Stripped: build shipping
  containers any size; rails, corner posts and corner castings draw themselves where the box ends; random rust
  holes and patch plates; doors with 3D locking rods, handles at the bottom. Eight corrugated rusted metal round a
  dye (8; the stonecutter for Stripped); two walls and a rebar make two doors.

## 2.11.0-beta: Burning Barrel
- **Burning Barrel**: an open-topped drum with a fire inside: light 15, crackle, smoke, sparks, glowing air holes,
  animated embers. Hurts what stands on it (not when sneaking). Lit by flint and steel, fire charges and burning
  arrows; doused with a shovel. An oil drum, coal or charcoal and a log.

## 2.10.0-beta: Steel Framing
- **Girder Base Plate**: concrete plinth, bolted base plate and the start of the girder; follows the turn of an
  upright girder placed on it (or a wrench). Two iron nuggets, rusted plating and three weathered concrete (3).
- **Rusted Bracing**: angle-iron X bracing with gussets, or single diagonals (wrench to switch), standing in the
  girders' web plane or laid flat. Five rusted plating in an X (6), or the stonecutter (2).
- **Rusted Purlin**: C-channel roof purlin, top- or bottom-flush, open either way (wrench). Five rusted plating in a
  C (6), or the stonecutter (2).

## 2.9.0-beta: Doors & Hatches
- **Rusted Steel Door**: riveted, painted steel with a wired vision panel, hinge straps, a kick plate and a 3D lever
  handle on both sides. Opens by hand as well as by redstone. Four rusted plating and a rebar mesh (2).
- **Rusted Hatch**: a steel trapdoor with hinge straps and a 3D lifting handle. Six rusted plating (2).
- **Rusted Grate Hatch**: a see-through grate trapdoor. Six rusted grates (2).
- **Manhole Cover**: a round cast-iron lid in its frame, opens like a trapdoor. Four iron ingots round rusted plating (2).
- All four are in the vanilla door/trapdoor tags, so mob pathing treats them as doors.

## 2.8.0-beta: Windows & Floors
- **Steel Factory Window**: steel-framed panes of grimy glass that join like glass panes. Four small panes per block,
  dark-painted glazing bars flaking to rust, dirt settled at the bottom of each pane, the odd cracked, painted-over
  or plate-patched pane. One big texture across a whole run of windows. Recipe: glass panes and rusted rebar (4).
- **Broken Factory Window**: many panes gone, shards left in the corners. A factory window and a flint.
- **Tread Plate** (+ stairs, slab): diamond plate, worn bright along walking paths, rust in the recesses. One big
  texture across a floor. Two rusted plating and two iron nuggets (2), or rusted plating in the stonecutter.
