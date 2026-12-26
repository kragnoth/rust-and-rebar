# CurseForge release sheet: 3.6.2.8-beta+mc26.1.2

| Field | Value |
|---|---|
| File | `build/libs/rustandrebar-3.6.2.8-beta+mc26.1.2.jar` |
| Display name | Rust & Rebar 3.6.2.8-beta (NeoForge 26.1.2) |
| Release type | Beta |
| Game version | 26.1.2 only |
| Mod loader | NeoForge |
| Java | 25 |
| Environment | Client and server |
| License | MIT |
| Relations | None required. Create and Slagworks: see the note below |

**Relations:** the pipes and pumps are built against Creating Minimalism (mod id `create`) and Slagworks. Don't link the
official Create project as a dependency: this build hasn't been tested against an official Create for 26.1.2.

## Summary

Rusted industrial building blocks: plating, girders, catwalks, rebar concrete, crates, containers, oil drums and tanks.

## Description

Rust & Rebar adds rusted industrial blocks for factories, refineries, shipyards and ruins.

- **Steel and concrete:** rusted, riveted, painted and corrugated plating, tread plate, grates, catwalks, railings, sooty
  brick, breeze block, weathered concrete and concrete broken open to the rebar.
- **Structure:** girders, beams, purlins, bracing, trusses and lattice masts. Girders and beams frame into each other.
- **Large seamless textures:** plating, concrete and brick use textures that run across 8x8 blocks, with no other mod needed.
- **Props:** shipping containers, crates, pallets, gas cylinders, warning signs, chain-link fence, barbed wire, burning barrels.
- **Lights:** work lamps, floodlights, fluorescent battens and rotating amber beacons.
- **Paint:** a paintbrush for worn paint or a roller for a clean coat, in 16 industrial colours.
- **Working fluid storage:** 8-bucket oil drums you can carry, and ground tanks and water towers built from them.

**Install it on both the server and every client, at the same version.** Requires NeoForge for Minecraft 26.1.2.

**Beta:** back up your world before updating.

### Optional pipes and pumps
With Creating Minimalism (Kragnoth's Create port for 26.1.2, 6.0.11 or later) or Slagworks installed, the mod also adds
rusted fluid pipes, sight-glass pipes, encased pipes and two pumps, and Rusted Casing can encase shafts and cogwheels.
Everything else works without them.

## File changelog

- The version now ends in the Minecraft version it's for.
- Ported from Minecraft 1.21.1 to 26.1.2 (NeoForge, Java 25). Every block and item keeps its id.
- The optional pipes, pumps and encased parts work with Creating Minimalism and with Slagworks, from the same jar.
- Rivets and other parts that reach out of their block now show their own texture.
- Gone for now: salvaged steel as a water wheel material.
