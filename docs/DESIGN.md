# Bolomap — Design

## Goal

A Dynmap-equivalent live web map for the private Fabric server, built as a fork
of squaremap rather than from scratch, tracking Minecraft 26.4 and later.

## Why fork squaremap

Four open-source maps were considered. All are permissively licensed, so a
private fork is legal in every case.

| Project | Licence | 26.4 Fabric | Isometric | Frontend |
|---|---|---|---|---|
| squaremap | MIT | Unofficial fork only | No | Leaflet, Vite + bun |
| Dynmap CE | Apache-2.0 | Yes | Yes | Legacy JS |
| BlueMap | MIT | Yes (5.31) | 3D, not isometric | three.js |
| Pl3xMap | MIT | Unmerged PR | No | Leaflet |

squaremap was chosen because:

- The server's existing map data is squaremap data, so it carries over with no
  conversion step and no migration risk.
- The frontend is current Leaflet built with Vite, which is maintainable;
  Dynmap's is not.
- A third-party Fabric-only port to 26.4.1 already exists and is reported to
  build and render, so the version jump is a rebase rather than a port.

The cost of this choice is that isometric rendering does not exist in squaremap
and has to be built. That is the single largest technical item in this project.

## Feature plan

### Already present upstream — inherited, needs configuration only

- Per-world map configuration.
- Live updates in an open browser, driven by chunk re-render plus polled
  player positions.
- Player markers showing player faces.
- World switching between overworld, nether, end, plots and battle.
- A built-in HTTP server with a configurable port.

### Small additions

- **Minecraft time on the map.** The server already publishes a periodic JSON
  document for the frontend; time of day becomes one more field in it plus a
  clock widget in the UI.
- **Minecraft weather on the map.** Same mechanism — a weather state field and
  an indicator in the UI.

Both are per-world values and must follow the active world selection.

### The marker system — the main product work

Requirements:

- Players can place markers in-game, not only through a config file.
- Markers draw from a shared icon library, matching the icon sets already used
  on existing maps (temples, monuments, and similar).
- Players can add points of interest with text labels: towns, transit points,
  and other named places.
- Every capability is gated by a permission node, administered through
  LuckPerms.

Design notes:

- squaremap already exposes a marker and layer API for drawing markers, shapes
  and icons, so Bolomap supplies the persistence, the commands and the
  permission checks rather than the rendering.
- On Fabric, squaremap uses the standard Fabric permissions interface, which
  LuckPerms implements. Permission gating therefore needs no bridging code —
  it needs node names and checks at each command.
- Marker ownership matters: a player should be able to edit and remove their
  own markers without being able to touch another player's, with a separate
  moderator node that can touch any.
- Marker storage must survive a server restart and must not live only in
  memory.

### Isometric view — the hard item

squaremap stores one colour per world column, which is enough for a top-down
map and not enough for an isometric one. An isometric view needs real block
shapes, directional shading, and correct handling of blocks hidden behind other
blocks.

Three approaches, in increasing cost:

1. Skew the existing flat render. Cheap, and looks wrong wherever terrain has
   overhangs or steep relief.
2. Render isometric tiles as a second, independent tile set with its own
   renderer, zoom pyramid and cache. Correct, and the largest piece of work in
   the project.
3. Abandon isometric and adopt a 3D view instead, which is a different product
   from what was asked for.

Approach 2 is the plan. It is deliberately sequenced last so that nothing else
depends on it, and so the flat map can ship and be in real use long before it
lands.

## Phasing

1. **Fork and rebase.** Fork squaremap, rebase onto the working 26.4.1 Fabric
   port, rename to Bolomap, confirm it builds and renders on the live server.
   *Done; live on the survival server since 30 December 2026.*
2. **Time and weather.** The two small UI additions. *Done 30 December 2026,
   built and verified on a throwaway server; not yet deployed.*
3. **Markers.** Commands, persistence, icon library, labels, LuckPerms nodes.
   *Pins done 31 December 2026: `/bolomap pin add|remove|list|icons`, per-world
   JSON storage, a twelve-icon library extendable by dropping in a PNG, owner
   tracking and `bolomap.command.pin.*` nodes; built and verified on a throwaway
   server, not yet deployed. Still to come: placing a pin at given coordinates,
   editing one, and markers that are shapes rather than points.*
4. **Isometric.** The second renderer and tile set.
5. **Version tracking.** A documented, repeatable procedure for each new
   Minecraft release.

Phase 1 is the one that ends the "stuck on an old version" problem, so it goes
first and should not be bundled with anything else.

## Build constraints

These are properties of the environment, not of this project, and each one has
already cost time on the mcMMO-Fabric mod:

- Minecraft 26.x ships Java 25 bytecode, so JDK 25 is mandatory. Earlier JDKs
  cannot even read the jars.
- Gradle cannot be run from Claude's Bash tool; the sandbox blocks the Gradle
  daemon's loopback connection. Builds run from a terminal.
- Yarn mappings do not exist for 26.x. Fabric uses Mojang's official names and
  intermediary is a placeholder, so every Minecraft class and method name must
  be verified with `javap` against Loom's remapped jar before being compiled
  against. Guessing a name costs a full build cycle.

## Open questions

- Which of the five live worlds should be published to the map. Answered in
  part on 30 December 2026 by reading a backup of the live server: the world
  holds `overworld`, `the_nether`, `the_end`, `plots` and `battle`, all as
  real dimensions under `<world>/dimensions/minecraft/`, created by the
  `worlds` (`mc-worlds`) mod. Bolomap can map any of them once that mod is
  loaded; what remains is a decision about which ones players should see.
- Where Bolomap is served from, and under which hostname, given that the
  reverse proxy already fronts the game-server panel.
- Whether existing map data should be carried over as-is or re-rendered from
  the world files as a clean start. Re-rendering is cheap insurance.
- Whether `bun` should be installed for frontend work, or the build switched to
  the Node toolchain already present.
