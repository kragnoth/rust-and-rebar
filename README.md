# Rust & Rebar

A small NeoForge decoration mod for Minecraft 26.1.2, by Kragnoth: rusted industrial blocks. Everything is decorative except the oil drums, which are working fluid tanks.

**Status: beta.**

With Create or Slagworks installed, every block here except the steel door can be picked up with that mod's wrench (sneak-right-click; tags `create:wrench_pickup` and `slagworks:wrench_pickup`).

**Installing:** Rust & Rebar adds blocks and items, so it goes on both the server and every client, at the same version. The pipes and pumps only exist when Create or Slagworks is installed, so a client and server must agree on having it (both mods need that anyway).

| Block | Notes |
|---|---|
| Rusted Plating (+ stairs, slab, wall) | Rust-eaten sheet iron. |
| Riveted Rusted Plating (+ stairs, slab, wall) | With rivets. |
| Red Oxide / Olive Drab / Industrial Blue Plating (+ stairs, slab, wall) | The plating painted: red-oxide primer, olive drab or machinery blue, flaking back to rusty steel along the same plate seams. |
| Rust-Through Plating | Plating eaten into ragged holes with crumbling rims; see-through. |
| Corrugated Rusted Metal (+ stairs, slab) | Ridged sheet, rust streaks. |
| Corrugated Sheet | A real wavy corrugated sheet (2 px deep, two ridges per block) that sits on any face of the block you click; ridges stand upright on walls. |
| Tread Plate (+ stairs, slab) | Diamond (checker) plate: raised lentils in alternating diagonals, worn bright where boots have polished it, rust and grime in the recesses, welded plate seams. One big sheet, so a floor reads as one plate. |
| Rusted Grate (+ stairs, slab) | See-through grid in a frame; the stairs make see-through catwalk steps. |
| Rusted Catwalk | A 2-pixel see-through walkway plate; spans gaps (unlike a carpet). |
| Rusted Railing | Posts and two rails along one edge of the block (the edge you're facing when you place it). Paintable. |
| Rusted Guardrail | The railing off the water towers, as a block: hair-thin posts every half block and two thin rails, along one edge, in the towers' own girder steel so it matches them. Paintable. |
| Rusted Plating Guardrail | The same thin guardrail in plating colours, to sit alongside the Rusted Railing and the plating blocks. Paintable. |
| Rusted Bars | Connect like iron bars. |
| Steel Factory Window | A steel sash of grimy glass that joins like a glass pane: four small panes per block in dark-painted glazing bars flaking to rust, dirt settled at the bottom of each pane, the odd cracked, painted-over or plate-patched pane. The glass is one big sheet, so a long run of windows reads as one glazed wall. |
| Broken Factory Window | The same window after years of stones: many panes gone, jagged shards left in the corners. |
| Rebar Mesh | Rebar grid that connects like iron bars. |
| Rebar Cage | See-through cube of rebar. |
| Rebar Floor | A 2-pixel rebar grid plate. |
| Rebar Bundle | Pillar of tied rods (rotates like a log). |
| Rebar-Cracked Concrete (+ stairs, slab, wall) | Weathered concrete. Blocks break open on a random 0-3 faces (a hole three pixels deep with rusty rods across it). Slabs, straight stairs and walls break the same way, and their tops can end in snapped-off rebar: stubs out of slab tops, stair treads, wall posts and wall tops. |
| Rusted Girder | A riveted I-beam (12-wide flanges, slim web) that places like a log: upright it's a column, laid flat the flanges sit top and bottom like a beam carrying a floor. Runs of girders share one seamless texture. Right-click a face with a wrench (Create's, Slagworks', or anything tagged `c:tools/wrench`) to turn it a quarter turn about that face: click its end to roll it (web upright or flat), a side to swing it onto another axis. A lying girder frames into what its ends meet: another girder's web (both flanges cut back, bolted clip plates), an upright girder column's web (slides in between its flanges) or a column's flange (bolted end plate). |
| Rusted Beam | A smaller I-beam (6-wide flanges, 10 deep) for floor beams and joists. Lying down it's top-flush like a girder (placed against the lower half of a block, or a wrench click, makes it bottom-flush). Where its end meets the web of a girder, an upright column or another beam running across, it reaches in to the web, its flanges cut back clear of the other piece's, held on with bolted clip plates. |
| Girder Base Plate | The foot of a girder column: a chamfered concrete plinth, a steel base plate held down by four anchor bolts (washer, nut, thread end) and the girder rising out of it, carrying straight on into an upright girder above. It turns to match a girder set on top; a wrench turns it too. |
| Rusted Bracing | Angle-iron bracing in the middle plane of the block, where girder webs are: an X of two angles back to back on a bolted centre gusset, with gusset plates in the corners, or a single diagonal either way. Placed facing you (look steeply up or down to lay it flat as roof or floor bracing); a wrench steps it through cross, rising and falling, so a run of crosses makes lattice bracing and four singles make one big X across a 2x2 bay. |
| Rusted Purlin | A rolled C-channel that runs across the beams of a roof and carries the corrugated sheet. Top-flush, so a sheet laid on the block above sits right on it; placed on top of a block it drops bottom-flush to rest on what's below. A wrench on its end flips which way the channel opens, on its side moves it high or low. |
| Rusted Pipe | A 6 px pipe that joins pipes, valves and drums around it, flanged at every joint. Placed, it runs into the block you clicked (and straight on through). Breaking a pipe leaves its neighbours with open, broken ends. A wrench on a face adds or removes the arm on that side. |
| Rusted Pipe Valve | A pipe with a hand wheel, turned toward you (onto a side the pipe doesn't use). |
| Rusted Oil Drum | A working 8-bucket fluid tank, portable like Mekanism's. As an item, sneak-right-click the air to switch **Place** mode (places as a block, fluid and all) and **Bucket** mode (scoops up source blocks and pours fluid a bucket at a time). A fill bar and tooltip show what's inside; other mods' tanks and machines can fill and drain it. As a block it keeps its fluid, drops with it when broken, works with buckets and other mods' pipes, gives a comparator signal and shows its contents in Jade. Upright, or lying if placed against a block's side. |
| Boilermaker's Wrench | Raises big tanks. Main hand, sneak-right-click the ground with **oil drums in the offhand** for a **2x2x2 ground tank** (8 drums, 64 buckets), or with **girders in the offhand** for a **water tower** (a 3x3x3 tank on a railed deck and four girder legs, 4 high, with a climbable ladder from the ground to the roof; 27 drums + 4 girders, 216 buckets), or with **lattice masts in the offhand** for a **large water tower** (a 3x3x6 tank, Slagworks' 54-block size, on a 5x5 walkway deck carried by four lattice legs, 9 high, with a full-size ladder from the ground up the deck edge and the tank to the roof; 54 drums + 12 masts, 432 buckets). Drums come from anywhere in your inventory, empty ones first, then ones of one fluid (poured into the tank). Also works as a wrench on girders, beams and pipes. |
| Tanks | Work like one big drum through any of their blocks (pipes, buckets, Jade, comparators). An ordinary break is refused with a warning; sneak-break to take the tank down: its fluid is lost and every drum, girder and mast it was built from drops where you broke it. Explosions and pistons can't take pieces out. |
| Burning Barrel | A burn barrel: an oil drum with the lid cut out, scorched to bare rusty steel, a fire going inside on a bed of animated embers. Light 15; crackles, smokes (now and then a tall campfire plume) and throws sparks; air holes round the bottom glow. Burns whatever stands on it unless it sneaks. Flint and steel, a fire charge or a burning arrow light it; a shovel puts it out (cold ash). |
| Tar-Leaking Oil Drum | The same drum with tar running down its front, pooled on the lid and on the ground. |
| Rusted Lattice Mast | A stackable radio-mast section: corner posts and X-bracing. Only the posts are solid: step inside and climb it. |
| Mast Warning Lamp | The mast's top: a spike on a ceramic insulator under a glowing red aircraft-warning lamp (light 10). |
| Rusted Steel Door | A riveted steel door in faded blue-grey paint flaking to rust: a wired vision panel you can see through, hinge straps, stiffening ribs, a scuffed kick plate and a 3D lever handle on both sides. Opens by hand or redstone (unlike vanilla's iron door). |
| Rusted Hatch | A steel trapdoor: painted plate in an angle frame, hinge straps along the hinge edge, a 3D lifting handle by the free edge. Opens by hand or redstone. |
| Rusted Grate Hatch | A see-through trapdoor of rusted grate, for catwalk access and drains. |
| Manhole Cover | A round cast-iron lid with a raised grid in its square frame; a trapdoor, so it lifts open over a shaft or a ladder. |
| Weathered Wooden Crate | A slatted crate of silvered pine in a nailed frame, packing straw showing through the gaps. Each face is drawn from its own list of looks, picked by where the crate sits (like the rebar concrete's breaks): mostly sound, now and then a slat missing, one snapped and hanging from its last nail, or one sprung loose out of the face. A stack never shows the same crate twice; lids lie either way. Burns. |
| Rotting Wooden Crate | The same crate gone black and mossy, far more of it broken away. |
| Rusted Steel Crate | Faded olive sheet steel in an angle-iron frame: faces dented in, rusted through (a peeled-out flap of rust over the hole), or patched with a riveted plate. |
| Wire Mesh Crate | A cage crate of galvanised mesh on an angle frame, standing on a wooden pallet deck; some faces torn open or missing their mesh. See-through. |
| Container Wall (Rust-Red, Faded Blue, Faded Green, Stripped) | Shipping container sides in trapezoid-corrugated steel, the paint sun-faded and flaking, rust run down the ribs, forklift scrapes, a worn stencilled box number. Build a container any size: the top and bottom rails, corner posts and corner castings appear by themselves along every edge where the box ends (connected like Rusted Casing, per finish, so stacked containers of different colours stay separate). Faces here and there are rusted through or patched. One big texture per finish. |
| Container Doors (four finishes) | A door leaf a block wide with two 3D locking rods and guide brackets. Stack and line them up for the container's end; the lowest door blocks get the rod handles and cam keepers, the highest the top keepers. Faces the player who places them. |
| Gas Cylinders | One to three cylinders (maroon, black, grey) standing together; place more on the block to add them. |
| Wooden Pallet | Up to four pallets to a block. Click the floor to lay one flat (deck boards the way you face) and stack more on top; click the side of a block to stand one on edge leaning on it, and lean more in front (sneak-place to stand it with the boards across). A pallet always needs solid ground under it. Each one is pine, grey or stained wood, picked by where it sits. Burns. |
| Oil Puddle | A slick of spilt oil with a rainbow sheen, flat on the ground; walk straight through it. Placed in a random turn. |
| High Voltage / Flammable / No Entry / Danger Sign | Chipped enamel warning plates for any face. |
| Crane Hook | A forged hook in faded safety yellow on a swivel and chain, hanging from the block above. Hang vanilla chain above it for a longer drop. |
| Pulley Block | A block-and-tackle sheave in yellow cheek plates on a shackle, hanging from the block above. |
| Rusted Rung Ladder / Caged Rusted Ladder | 3D rung ladders that climb like vanilla's. The caged one has safety hoops you climb inside (in and out at top and bottom). |
| Sooty Brick (+ stairs, slab, wall) | Boiler-house brick in stretcher bond, each brick its own tone, streaked black with soot, salt bloom under the joints. |
| Firebrick (+ stairs, slab, wall) | Pale refractory brick for furnaces and chimneys, scorched dark in patches. |
| Breeze Block (+ stairs, slab, wall) | Coarse grey concrete masonry units, staggered, with grime run from the joints. |
| Breeze Screen Block | A cast concrete grille: four quatrefoil openings cut right through the block, front to back, with grimy walls inside them. See-through along the way it was placed (toward you), solid from its ends. |
| Weathered Concrete (+ stairs, slab, wall) | Plain board-formed concrete: pour lines, tie holes with grime run down from them, hairline cracks. No rebar showing. |
| Bund Wall | The low, thick concrete kerb round a tank farm that holds a spill in: 12 px thick with a coping on top, oil tide marks and staining. Joins like a wall; low enough to climb over. |
| Hazard Plating (+ stairs, slab) | Steel painted in faded yellow and black diagonal stripes, flaking to rust. The stripes run on unbroken across a wall. |
| Hazard Plate | A one-pixel plate of the same stripes, stuck on any face: edge a walkway, a drop or a doorway. |
| Chain-Link Fence | A real chain-link run: weathered galvanised diamond mesh, a steel top rail and bottom tension wire, and round posts where a run ends, turns or branches (straight runs stay clean). Joins like a pane, and onto chain-link gates. |
| Chain-Link Gate | Two mesh leaves on steel frames between posts; opens like a fence gate (by hand or redstone) and the fence joins onto it. |
| Coiled Barbed Wire | Concertina coils. Anything pushing through is slowed right down and scratched while it moves. |
| Barbed Wire Topper | The prison-style fence top: an arm leaning out at 45 degrees (away from you as you place it) carrying three barbed strands that run unbroken along the fence. Arms go on every other block by themselves; a wrench adds or removes one. Cuts anything that reaches into it. |
| Caged Work Lamp | A bulb in a wire cage on a base plate, on any face (floor, wall, ceiling). Light 14; right-click to switch it off and on. |
| Hanging Bulb | A caged bulb hanging on a cord from the block above. Light 12; right-click to switch. |
| Sodium Floodlight | A finned floodlight hung in a yoke on a wall plate, tipped down at its work, a deep amber lens. Light 15. Fixes to any face: walls, mast and girder sides, floors, ceilings. Right-click to switch. |
| Fluorescent Batten | An enamelled channel with a bare tube under it, on a ceiling, wall or floor; a row of them reads as one long strip. Light 14; right-click to switch. A wrench makes it flicker like a tube with a dying starter: stutters dark, now and then a long dead spell. |
| Amber Beacon | A rotating amber warning light under a wire guard: the beam sweeps round the dome. Light 10. Stands on a block or hangs under one; right-click to switch. |
| Rusted Truss | See-through braced frame. |
| Salvaged Steel Planks | Strips of mismatched scrap plate riveted together: rusted steel, faded olive drum paint, a scrap of hazard stripe, galvanised grey. |
| Salvaged Steel Block | A welded box-section post (places like a log). |
| Rusted Casing | Riveted plating in a flush, riveted angle-iron frame with connected textures like Create's casings: the frame only runs along edges with no casing beyond them, so a wall or a block of casings reads as one big framed panel over the seamless riveted sheet. A building block in its own right; with Create or Slagworks installed it is also a casing (see below). |

## Paint
These take paint: rusted and riveted plating (blocks, stairs, slabs, walls), corrugated rusted metal (block, stairs, slab) and the corrugated sheet, tread plate (block, stairs, slab), the rusted grate (block, stairs, slab) and catwalk, rusted casing (the plate is painted; its angle-iron frame stays bare steel), the rusted railing and both guardrails, and the framing and pipework: girders, beams, purlins, bracing, the girder base plate (its steel; the concrete plinth stays bare), rusted pipes and pipe valves. Real plants paint columns safety yellow where forklifts run and colour-code pipes by what's in them (in the US: green water, yellow flammable gas, red fire water, blue compressed air, orange toxic, brown combustible), so there's plenty to copy. On tread plate the tops of the raised lentils stay bare, worn back to bright steel by boots. Make a **Paintbrush** (a brush and a stick), craft it with any dye to load it, and right-click one of those blocks to paint it. The paint goes on over the steel, already old: sun-faded in patches, chipped back to red-oxide primer round the edges of every rust patch, with rust run down over it in streaks, and where the steel has rusted through, the rust still shows. A clean brush (a new one, or one rinsed by crafting it with a water bucket, which gives the bucket back) scrubs the paint off again.

For a clean job, use a **Paint Roller** instead: it rolls on a fresh, full coat with no rust showing through at all (the steel's seams, rivets and ribs still show under it). It's loaded, rinsed and used just like the brush; painting over a block with the other tool swaps the finish, and the item's tooltip says which a dropped block has. 

**Anything that comes in the 16 dye colours** can be repainted with a loaded brush too, in the world: wool, carpet, concrete and concrete powder, terracotta and glazed terracotta, stained glass and panes, candles, beds, banners, shulker boxes, and other mods' dyed blocks named the same way (`<colour>_<name>` or `<name>_<colour>`, in families that come in all 16 colours, so flowers and mushrooms are left alone). The block keeps everything else: which way it faces, lit candles and how many, a bed's both halves, a banner's patterns, a shulker box's contents. (The clean brush only scrubs Rust & Rebar's own paint: there's no telling what a dyed block was before it was dyed.) The brush never runs dry. A painted block keeps its paint when you break it and put it down again; the item's tooltip says which colour.

The colours are industrial paints rather than wool colours: safety yellow and orange, signal red, machinery blue and green, off-white and so on, a little muted to suit the weathered look.

**Big seamless textures:** plating (plain, riveted, painted, rusted-through), corrugated metal, tread plate, grates, factory windows, brick, breeze block, container walls and concrete each use one large
texture that covers 8x8 blocks (like OptiFine/Continuity "repeat" connected textures, but built into the mod, no
other mod needed). Each face shows the piece of it that matches its place in the world, so a big wall reads as one
weathered surface: plate seams, rust patches, drips and cracks run across block edges. Stairs, slabs, walls and the
corrugated sheet line up with full blocks too. Purely visual.

## With Create or Slagworks: rusted fluid pipes and pump
The same jar works with either mod: **Create** for 26.1.2 (Creating Minimalism, Kragnoth's port, 6.0.11 or later) or
**Slagworks**, Kragnoth's industry mod based on Create's code. Names, ids and looks are the same with both, and the same as
on 1.21.1. With both installed the blocks are Create's. Below, "Slagworks" means whichever of the two you have.

With one of them installed, Rust & Rebar adds five more blocks, and Rusted Casing works as a casing. They are real Slagworks fluid blocks (Slagworks' own
pipe and pump code and block entities underneath), so they carry fluid, join Slagworks' copper pipes, tanks, drains and
machines, show up on the goggles and take stress like Slagworks'; only the look is Rust & Rebar's. Without Slagworks they
simply don't exist.

| Block | What it does |
|---|---|
| Rusted Fluid Pipe | Slagworks' fluid pipe in rolled, weld-seamed rusty steel. Joints between pipes get a collar; open ends and machine connections get a bolted flange, tank connections a drain collar, and junctions of three or more a riveted junction box. Takes Slagworks' brackets. |
| Rusted Sight-Glass Pipe | Wrench a straight rusted pipe to swap the middle for a worn, grimy glass window (you can watch the fluid through it, faded); wrench it again to turn it back. |
| Concrete-Encased Fluid Pipe | Right-click a rusted pipe (or its sight-glass) with **Weathered Concrete** to bury it in a block of concrete, with a flanged mouth on every side the pipe leaves by. The concrete flows with the 8x8 concrete texture around it. Wrench to break the concrete away. Breaks into a rusted pipe. |
| Rusted Mechanical Pump | Slagworks' mechanical pump between rusted, bolted end plates (Slagworks' own turning cog sits between them). Pumps the way it faces, 4 stress units like Slagworks'. |
| Rusted Inline Pump | A drill-style hose pump: a round cast-iron housing with bolt lugs, hose barbs out of two sides and a plain drive shaft straight through the middle, square to the flow. Driven by a shaft (or any shafted block) on either end, not by cogs. Pumps like Slagworks' pump (4 stress units); painted arrows on the housing show the flow. Placed against a shaft it lines up with it; otherwise the shaft points at you. Wrench a barb end to swing the shaft to the other side, anywhere else to reverse the flow. |

**Rusted Casing as a Slagworks casing:** right-click Slagworks' shaft, cogwheel or large cogwheel with Rusted Casing to encase
it, as you would with andesite casing (Slagworks' own encased blocks underneath: cogs still mesh through the casing's
side band, shafts and the shaft ends on cogs work the same, and a wrench takes the casing off again). Rusted pipes and
sight-glass pipes take it too, as an alternative to weathered concrete. Encased blocks join the casing frame of the
casings around them.

Recipes: rusted plating in the stonecutter makes 4 rusted fluid pipes; a cogwheel plus a rusted fluid pipe makes
the pump; a shaft, a rusted fluid pipe and rusted plating make the inline pump.

Colours are muted and dark (weathered grey steel, brown rust, worn concrete) to sit well next to packs like Excalibur.

## Recipes
- **Rusted Rebar** (item) x4: three iron nuggets in a diagonal line.
- **Rusted Plating** x2: four iron nuggets in a square.
- **Stonecutter, from Rusted Plating:** riveted plating, corrugated metal, corrugated sheet (4), grate, catwalk (2), railing (2), guardrail (2), plating guardrail (2), bars (2), girder, beam (2), truss, pipe (4), oil drum, rung ladder (4), caged ladder (2), stairs, slabs (2), wall.
  Riveted plating, corrugated metal, grate and rebar concrete also cut into their stairs/slabs (and walls where they have one); corrugated metal into sheets (4).
- **From Rusted Rebar:** mesh (2 rows of 3 -> 16), cage (ring of 8 -> 4), floor (`R R / RRR / R R` -> 6), bundle (3x3 -> 1),
  rebar concrete (8 gray concrete around 1 rebar -> 8).
- Normal stairs (6 -> 4), slab (3 -> 6) and wall (6 -> 6) recipes too.

- **Salvaged Steel Planks** x4: rusted plating and corrugated sheets in a checker (`PC / CP`); or 1 from rusted plating in the stonecutter. **Salvaged Steel Block** x2: rusted rebar, salvaged steel planks, rusted rebar (stacked).
- **Rusted Casing** x2: rusted rebar over riveted rusted plating; or 1 from riveted plating in the stonecutter.
- **Weathered Concrete** x4: 4 gray concrete in a square. Stonecutter: stairs, slab (2), wall, bund wall. **Bund Wall** x6: weathered concrete `X X / XXX`.
- **Hazard Plating** x4: 4 rusted plating + yellow dye + black dye. Stonecutter: stairs, slab (2), hazard plate (4).
- **Chain-Link Fence** x8: iron nuggets in a diamond. **Chain-Link Gate:** `RFR / RFR` (rusted rebar, chain-link fence). **Coiled Barbed Wire** x4: nuggets in an X round a rusted rebar. **Barbed Wire Topper** x3: three coiled barbed wire over a rusted rebar.
- **Caged Work Lamp** x2: rebar round glowstone over an iron nugget. **Hanging Bulb:** chain + glowstone dust + rusted rebar.
- **Paint Roller:** wool, wool / wool, iron nugget / stick in the corner (`WW `, `WI `, `  S`). Loaded with a dye and rinsed with a water bucket like the brush.
- **Paintbrush:** a brush and a stick (shapeless). Then the paintbrush and any dye (shapeless) loads it with that colour; the paintbrush and a water bucket rinses it clean.
- **Boilermaker's Wrench:** two iron ingots over two rusted rebar (`I I / R / R`).
- **Pipe Valve:** pipe + iron nugget. **Lattice Mast** x2: rusted rebar in an X. **Mast Warning Lamp:** mast + glowstone dust + red dye.
- **Tar-Leaking Oil Drum:** oil drum + ink sac + coal; with Slagworks installed, also oil drum + bucket of tar (you keep the bucket).

All need a pickaxe.

## Building
Needs Java 25 (Gradle fetches it). `./gradlew build` works from this repo alone, but the pipes, pumps and encased shafts
compile against Create (create-reforged), which isn't on any Maven: build its jar and set `create_jar` in `gradle.properties` to
it, or to the folder it's in (the newest Create jar there is used). For one build: `-Pcreate_jar=<path>`. The jar is never
shipped. **Without it, the build warns and leaves the pipes, pumps and encased shafts out**, so check for that warning
before releasing. It needs a Create whose `PipeAttachmentModel` has `addParts`.

Slagworks' blocks are left out unless you build with `-Pindustry=slagworks` (and `-Pslagworks_jar=<path>`). They no longer compile
against Slagworks 0.1.0, which has none of the pipe model classes the blocks now build on.

Only `compat/slagworks` is written by hand. The build makes `compat/create` from it by swapping the package and names
(`createCompat` in `build.gradle`), so fix things in `compat/slagworks`.

The pipes are Create's own classes with our blocks filled in: a pipe names its glass form (`getGlassPipe`), a glass pipe its
plain form (`getRegularPipe`), and the encased forms are registered in `EncasingRegistry`. Placement, wrench, brackets,
encasing, item costs and flow are all Create's. The rusted flanges, drain collars and junction boxes are added to the block
model by `client.RustedPipeModel`; nothing about a pipe is drawn per frame but the fluid in a sight glass.

`./gradlew runGameTestServer` runs the tests in `src/gametest` on a headless server: recipes and loot load, tanks go up and
come down, drums keep their fluid, painting, and the pipes and pump. Run it as it is (with Create) and with `-Pindustry=none`. It can't see models:
`tools/visual_test.sh` photographs the pipes, pumps and encased parts in a hidden client, beside Create's own, then again after
quitting and opening the world again.

### Version numbers
`./gradlew build` names the jar `rustandrebar-<mod_version_base>.<n><mod_version_suffix>+mc<minecraft_version>.jar` (for example
`rustandrebar-3.6.2.8-beta+mc26.1.2.jar`) and writes the same version into `neoforge.mods.toml`. `n` is read from
`build_number.txt` (the number of the last jar built, plus one), and after the jar is made the file is updated, so every
build gets the next number. Commit `build_number.txt` with the code. For a new release, raise `mod_version_base` in
`gradle.properties` and put `0` in `build_number.txt`. A build that fails before the jar is made doesn't use up a number.

## Building the assets
Textures are drawn from scratch by `dev/make_textures.py` (seeded, so reruns match). Blockstates, models, loot,
recipes, tags and lang come from `dev/make_data.py`; edit and rerun to change them (set `MC_ASSETS` to the
`assets/minecraft` folder of an unpacked 26.1.2 client jar). It writes them in 26.1.2's formats through `dev/format_26.py`. Paint layers (`<texture>_paint.png`,
from the steel texture under them) and the paintbrush icon come from `dev/make_paint_layers.py`; run it after
`make_textures.py` and before `make_data.py`. To make another block paintable: add its texture to `LAYERS` there and
to `PAINTED_TEXTURES` in `make_data.py`, call `make_paintable(name)` for it, give the block `Paint.PROPERTY` (the
`Paintable*Block` classes) and add it to `RustAndRebar.PAINTABLE`. `dev/preview.py` renders rough
cubes of the full-block textures.

## Developer notes: do not undo the inline pump shape fix
`RustedInlinePumpBlock.makeShape` **must keep folding the shaft onto a valid axis with `shaftFor(flow, shaft)`.**
This fix has been lost and re-added before, and every time it goes missing the game crashes at startup with
"An uncaught parallel processing error has occurred" and a `NullPointerException: Cannot load from double array because
the return value of "java.util.Map.get(Object)" is null` at `RustedInlinePumpBlock.box`.

Why it keeps coming back: the state definition holds every `FACING` x `SHAFT` pair, 18 states, six of which have the
shaft along the flow. Placement never produces those, so in-game testing looks fine, but Minecraft builds the shape
cache of *every* state when the block registry freezes, on a loading worker thread. Without the fold, those six states
build a shape map that is missing one axis and `box` throws. It has nothing to do with the Slagworks version.

The same six states can also be reached in-game: Supplementaries' wrench sets only FACING on any block that has one, so
`updateShape` folds the shaft back, and the blockstate JSON covers all 18
FACING x SHAFT pairs (`dev/make_data.py`, `inline_pump()`) and every reader of `SHAFT` goes through `shaftOf`.

Rules for any change near it: keep `getShape`/`makeShape` total over every state in the definition (never assume
placement-valid properties), and after touching it do a cold start of the game, not just placing the pump. Same goes
for any other block that builds its shape from more than one property.

MIT licensed.
