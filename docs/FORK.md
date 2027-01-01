# Fork maintenance

## Remotes

Bolomap is a fork of squaremap and is expected to keep taking upstream changes.
The intended remote layout:

| Remote | Points at | Purpose |
|---|---|---|
| `origin` | This repository | Bolomap's own history |
| `upstream` | `jpenilla/squaremap` | The canonical project |
| `port` | `FireSquid6/squaremap` | The third-party 26.4.1 Fabric port |

Bolomap's own work lives on a branch kept separate from the imported upstream
history, so that upstream can be merged or rebased without untangling it from
local changes.

## The 26.4.1 port

The third-party port is based on upstream master at commit `878f88db`. Its
stated requirements are Java 25, Fabric Loader 0.20.1 and Fabric API
0.169.5+26.4.1, and it bundles Adventure Platform Fabric, the Fabric
Permissions API and the Cloud command libraries.

Its author reports a clean build, a passing test suite, a server that loads a
new world, working render commands, and tiles served correctly over the built-in
HTTP server. The author explicitly did *not* test authentication, client-side
behaviour, optional mods, or upgrading an existing world.

> Treat all of that as a useful starting point that still needs verifying here,
> not as a guarantee. In particular, upgrading an existing world is exactly what
> this server will be doing.

## Per-version procedure

For each new Minecraft release:

1. Check whether upstream has released support. If it has, prefer upstream.
2. Update the Minecraft, Fabric Loader, Fabric API and Loom versions.
3. Re-verify every Minecraft API name against the remapped jar with `javap`.
   Names change between versions and there are no Yarn mappings to lean on.
4. Build, then render a small radius on a scratch world before touching the
   live server.
5. Record what broke and how it was fixed, so the next version is cheaper.

## Local changes already made to upstream code

Keep this list short and keep it current � every entry here is a conflict
waiting to happen the next time upstream is merged.

| File | Change | Why |
|---|---|---|
| `build-logic/src/main/kotlin/ext.kt` | `lastCommitHash()` and `currentBranch()` fall back to the `commitHash` and `branchName` Gradle properties, then to a placeholder, instead of failing | The build runs from a staged copy with no `.git`, and upstream aborts the whole build when indra-git finds no repository |
| `gradle.properties` | Bolomap's own version and description | The fork versions independently of upstream |
| `fabric/build.gradle.kts` | Mod id `bolomap`, mod name `Bolomap`, jar named `bolomap-fabric` | The rebrand |
| `fabric/.../inject/module/FabricModule.java` | Data directory and mod-container lookup renamed to `bolomap` | Both were hardcoded strings, not derived from the mod id, so neither follows it automatically |
| `common/.../config/Config.java` | Default command label `bolomap` | The rebrand |
| `common/.../config/Messages.java` | The six user-visible strings that said squaremap | The rebrand |
| `web/index.html` | Page metadata | The rebrand |
| `common/.../SquaremapCommon.java`, `common/.../config/Config.java` | `updateCheck()` does nothing, and the default for `update-checker` is now off | The checker asked upstream's GitHub about a commit that exists only in this fork, so it could never answer usefully, and it announced the fork on every startup |
| `gradle/libs.versions.toml`, `fabric/build.gradle.kts` | A `minecraftDependency` range, `>=26.4 <26.5`, declared in place of the exact compile version | Upstream declares the exact version it compiled against, which makes Fabric refuse the jar on the 26.4 server this fork exists for |
| `common/.../web/PlayerDataPublisher.java`, `common/.../web/WebSettingsPublisher.java`, `common/.../config/Config.java`, `common/.../config/WorldConfig.java`, `common/.../config/Messages.java` | A `worlds` block in `players.json` carrying each world's time and weather, the settings and message to go with it | The clock and weather readout. New fields and one new method, so a merge should take both sides |
| `web/src/js/UIClock.js` | New file | The readout itself |
| `web/src/js/Squaremap.js`, `web/src/js/types.ts`, `web/src/css/styles.css` | The readout wired in: one import, one field, one line in `tick()`, one in `init()`, its types and its styles | Small insertions in files upstream also edits |
| `common/.../web/WebSettingsPublisher.java`, `common/.../config/Config.java` | A world the server has unloaded keeps its place in the web page's world list, unless `remember-unloaded-worlds` is off | Worlds that only load while somebody is in them otherwise appear and disappear from the map |
| `web/public/favicon.ico`, `tools/make-favicon.py` | A new address-bar icon, and the script that draws it | The old one was squaremap's |
| `common/.../world/DrawnChunks.java` | New file | The record of which chunks the map has drawn |
| `common/.../command/commands/RedrawCommand.java` | New file | The `redraw` command |
| `common/.../command/Commands.java`, `common/.../config/Messages.java` | `RedrawCommand` registered, and its three messages | Small insertions in files upstream also edits |
| `common/.../config/Config.java` | Config version 4: renames a stored `main-command-label` of `squaremap` | A config written before the rebrand keeps the old command name forever |
| `common/.../config/Messages.java` | `applyRebranding` rewrites the six renamed messages in a locale file that still holds upstream's wording | The locale file is never overwritten, so the rebrand never reached an existing install |
| `common/.../SquaremapCommon.java` | The reload reply says Bolomap | A hardcoded string the rebrand missed |
| `common/.../world/MapWorldInternal.java`, `common/.../render/RenderJob.java`, `common/.../render/RenderPlan.java`, `common/.../config/WorldConfig.java`, `fabric/.../listener/FabricMapUpdates.java` | A chunk the map has never drawn is queued the first time the server loads it, unless `draw-undrawn-chunks-on-load` is off | Terrain that predates the map otherwise needs a manual full or radius render |
| `LICENSE`, `LICENSE-squaremap`, `NOTICE`, `build-logic/.../squaremap.platform.gradle.kts`, `build-logic/.../squaremap.publishing.gradle.kts`, `fabric/build.gradle.kts`, `neoforge/build.gradle.kts`, `sponge/build.gradle.kts`, `README.md` | The fork is relicensed GPL-3.0-or-later; upstream's MIT notice moved to `LICENSE-squaremap` and still ships in the jar | See "Licence, and why the relicence is allowed" below |

## Why the build is staged, and not run in place

Two environment facts make a plain `gradlew build` on the share impossible, and
both produce misleading errors:

1. `gradlew.bat` runs through CMD.EXE, which does not support a UNC working
   directory. It prints `UNC paths are not supported. Defaulting to Windows
   directory.` and Gradle then reports `Directory 'C:\Windows' does not contain
   a Gradle build`, which looks like a broken checkout and is not.
2. Fabric Loom refuses to work in a directory whose path contains a space, and
   this share's path has one.

`tools/build-mod.ps1` therefore mirrors the project to a space-free local
folder, builds there, and copies the finished jars back. The mcMMO-Fabric mod
next door does the same thing for the same reasons.

## First verified build

A Minecraft 26.4.1 Fabric jar was built successfully on 29 December 2026 under
JDK 25, producing `squaremap-fabric-mc26.4.1-1.4.5-SNAPSHOT+<hash>.jar`.
Minecraft's sources decompiled and recompiled cleanly (7,537 source files) and
the test suite passed.

The first attempt skipped `:squaremap-common:buildFrontend`, which runs `bun`
to build the Leaflet web interface, because bun was not installed. Bun 1.5.0 was
then installed through winget and the full build succeeded: Vite transformed 22
modules and the finished jar carries 72 web files, including the Leaflet bundle,
the stylesheet and the icon images. Its manifest reads `squaremap-commit:
9c93c7e` and `squaremap-branch: bolomap`, which confirms the commit-hash
fallback above supplies real values rather than a placeholder.

One wrinkle worth knowing: the frontend task runs `bun run build` but never
installs dependencies first, and `node_modules` is deliberately not mirrored to
the staging folder because it is far too slow over SMB. `tools/build-mod.ps1`
therefore runs `bun install` in the staged `web` directory before Gradle starts.

## What the rebrand did and did not touch

Bolomap renames what a player or an administrator can see, and nothing else.

Renamed: the mod id and name, the data directory, the default command label, the
jar file name, the project version, the browser page title, the chat prefix and
the command help text.

Deliberately NOT renamed: the Java package `xyz.jpenilla.squaremap`, the class
names, the Gradle subproject names, the build-logic plugin ids, the mixin and
access-widener file names, and the three `squaremap-*` jar manifest attributes.

The reason is merge cost. Renaming the Java packages would change the path of
almost every file in the project, and every future merge from upstream would
then conflict on all of them. None of those names is visible to anyone using the
map, so the only thing a deep rename would buy is tidiness, at the price of
making upstream updates impractical. If that trade is ever worth making, it
should be a deliberate decision to stop tracking upstream.

> **Deploying over an existing squaremap install:** the data directory moved from
> `<server>/squaremap/` to `<server>/bolomap/`. Rename that folder and the
> existing tiles, config and markers carry over untouched. Nothing needs
> converting; Bolomap reads and writes exactly the same files in the same layout
> (`<data>/web/tiles/<world>/<zoom>/<x>_<z>.png`, with `settings.json` and
> `markers.json` beside them).

## First verified run

Proven on 29 December 2026 on a throwaway local server (Minecraft 26.4.1,
Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, JDK 25), started by
`tools/run-test-server.ps1`:

- The server reached `Done (1.738s)!` with no errors.
- Fabric listed `Mod 'Bolomap' (bolomap) 0.1.0-SNAPSHOT+7b3f68e`.
- The data directory was created as `bolomap`, not `squaremap`, which is what
  the rebrand needed to get right.
- Tile folders appeared for the overworld, the nether and the end, and the
  overworld rendered PNG tiles at four zoom levels.
- The internal web server came up on `0.0.0.0:8080` and served the index page,
  `tiles/settings.json` and a tile PNG, all with status 200.
- The map opened in a browser titled `Bolomap - minecraft:overworld`, with the
  rendered terrain, the zoom and layer controls and the coordinate readout.

Two notes from that run, neither fatal:

- Bolomap recommends the optional `moonrise` mod, which was not installed. It
  is a recommendation, not a dependency.
- The update checker contacts upstream's GitHub on startup and logs
  `Unknown commit '7b3f68e', cannot check for updates`. For a private fork this
  is pointless network traffic and it tells upstream that a fork exists, so it
  is worth switching off.

Still untested: upgrading a world that an older squaremap already rendered,
which is the one case the port this is based on never covered.

## Second verified run — against the real server's world

Proven on 30 December 2026, on a copy of the live survival server taken from
the Pterodactyl backup of 30 December 06:06, held on the storage box's
`backups` share. Extracted to a scratch folder off the share: the
world `PERPETUAL World - Experimental` (4.4 GB, 842 region files across five
dimensions) and the server's `squaremap` directory, renamed to `bolomap` and
otherwise untouched. Run on Minecraft 26.4.1 / Fabric Loader 0.20.1 /
Fabric API 0.170.1 with only Bolomap and Fabric API installed. The live
server's own mods were deliberately left out.

What the live install actually looks like, which matters for the deployment:

- The server runs **Minecraft 26.4**, and `mods/` has **no map mod at all**.
  The old `squaremap-fabric-mc26.3-1.4.0.jar` sits in `mods/26.3/`, the folder
  of mods left behind at the 26.3 → 26.4 jump. The map has been dark since.
- The existing map data is 960 tiles: 615 overworld, 199 end, 146 nether, plus
  `settings.json`, `markers.json` and `players.json`.
- The world holds five dimensions, not three: `overworld`, `the_nether`,
  `the_end`, **`plots`** and **`battle`**, all under
  `<world>/dimensions/minecraft/<name>/`. They come from the `worlds`
  (`mc-worlds`) mod, which was not installed for this test, so only the three
  vanilla dimensions loaded.

Results:

- The server reached `Done (0.593s)!` with the real world loaded, and Bolomap
  started with no errors.
- **No existing map data was lost or rewritten on startup.** All 960 tiles were
  still present and byte-for-byte unchanged after the first run, as were
  `settings.json` and `markers.json`.
- Bolomap read the existing `config.yml` from the renamed folder: the internal
  web server came up on the configured port 25567, not the default.
- `squaremap radiusrender minecraft:overworld 500` rendered 3,969 chunks over
  six regions in four seconds (~860 chunks/sec), rewriting 21 existing tiles in
  place and adding none.
- Running the same render a second time produced a byte-identical tile, so the
  renderer is deterministic on this world.
- The map served over HTTP and opened in a browser: the real island with its
  builds, the carried-over spawn marker, the world border and player layers,
  the coordinate readout, and the nether map from the old tiles.

Three things carry over from the old install and need a decision before
deployment:

- **The jar will not load on the live server as it stands.** Its
  `fabric.mod.json` declares `minecraft: "26.4.1"` exactly — upstream pins the
  exact version at `fabric/build.gradle.kts:68` — and the server runs 26.4.
  Either update the server to 26.4.1, or relax that line to a range and rebuild.
- **The rebrand is invisible on an upgrade.** The old `config.yml` keeps
  `main-command-label: squaremap`, so the command stays `/squaremap`, and the
  generated `locale/lang-en.yml` keeps the old page title, chat prefix, help
  title and update-checker strings. New defaults only apply to files that do
  not already exist; the old files win. Delete `locale/lang-en.yml` to have it
  regenerated, and edit the command label by hand.
- **The re-rendered tiles do not match the old ones pixel for pixel.** Of the
  16 tiles inside the rendered radius, every one changed size, the three
  outermost zoom levels by 10–65%. The second render proved the new output is
  stable, so the difference is between squaremap 1.4.0 on 26.3 and this build
  on 26.4.1, not instability. A full re-render will therefore slightly change
  how the whole map looks.

A full re-render of the three vanilla dimensions means 727 region files
(461 overworld, 186 end, 80 nether); at the rate measured above that is on the
order of fifteen minutes of rendering, not hours.

The update checker contacted upstream's GitHub again on this run, as it did on
the first.

## Third verified run — on Minecraft 26.4, the version the server actually runs

The live server's own log says `Loading Minecraft 26.4 with Fabric Loader
0.20.1`, so 26.4 is the target, not 26.4.1. Upstream declares the exact
compile version in the mod metadata, which would have made Fabric refuse the
jar. `gradle/libs.versions.toml` now carries a separate `minecraftDependency`
entry, `>=26.4 <26.5`, and `fabric/build.gradle.kts` declares that instead.
Fabric's own parser was checked against the three candidate versions before the
change: the space-separated form is an AND, it accepts 26.4 and 26.4.1 and
rejects 26.5.

The two libraries bundled inside the jar were checked for the same trap.
`adventure-platform-fabric` asks for `~26.4`, which is the same range, and
`fabric-permissions-api` asks for `>=26.1`. Neither blocks 26.4.

Proven on 30 December 2026 on a second throwaway server, this one Minecraft
**26.4** with Fabric Loader 0.20.1 and `fabric-api-0.169.4+26.4` — the exact
Fabric API build the live server runs — and a second, untouched extraction of
the same world and `squaremap` directory from the same backup:

- Fabric accepted the mod and the server reached `Done (0.501s)!` with no
  errors and no mixin failures, despite the jar being compiled against 26.4.1.
- The internal web server came up on the configured port 25567 and served the
  index page, `tiles/settings.json` and a tile, all 200.
- `squaremap radiusrender minecraft:overworld 500` rendered the same 3,969
  chunks in four seconds, about 990 chunks/sec.
- **All sixteen tiles it produced are byte-identical to the ones the 26.4.1 run
  produced from the same world.** One jar genuinely serves both versions.
- The map opened in a browser and showed the island exactly as the 26.4.1 run
  did. All 960 original tiles were still present.

The jar is still named `bolomap-fabric-mc26.4.1-…` because the name is built
from the compile version, which is a separate thing from the range it runs on.
Renaming it would need `productionJarName` to take the range instead, and the
name has no effect on loading.

## Update checking, switched off

Done on 30 December 2026. `SquaremapCommon#updateCheck` is now an empty method
and `Config.UPDATE_CHECKER` defaults to false. The config key is still read, so
an existing `config.yml` stays valid; it simply has no effect.

Verified on the 26.4 test server described above, whose carried-over `config.yml`
still says `update-checker: true`: the run's log contains no update-checker line
of any kind, where every previous run logged `Fetching version information...`
followed by `Unknown commit ..., cannot check for updates`. A render after
startup still completed normally.

## The clock and weather readout

Added 30 December 2026. The page shows the in-game time of day and the weather
for the world being looked at, in a small control beside the coordinates.

### How it reaches the page

No new request. The page already polls `tiles/players.json` once a second, so
each world's state rides along in a new `worlds` block of that same document:

```json
"worlds": {
  "minecraft_overworld": { "time": 17295, "day": 1276, "storm": false, "thunder": false }
}
```

`time` is the time of day in ticks, where 0 is dawn and a Minecraft hour is
1000 ticks; the page renders it as `HH:MM`. `day` is the day the game itself
counts. A field is simply absent when that world does not report it, and a
world with nothing to report is absent altogether, so the control hides rather
than showing a value that never moves.

### Which worlds report anything

Minecraft 26.4 replaced the old day-time field with a per-dimension clock
(`net.minecraft.world.clock`), and dimension types now declare whether they own
one. Bolomap follows that declaration rather than assuming:

| Dimension | Reports | Why |
|---|---|---|
| Overworld, and custom worlds like it | time and weather | Its clock runs and it has sky |
| The Nether | nothing | It declares no clock at all, and has no sky |
| The End | nothing | Its clock exists but is frozen, so the reading would never change |

Weather also needs sky, so a world with a running clock but no sky reports time
only. On top of that, each world has `time-and-weather.show-time` and
`show-weather` in its config section; both default to on, both take effect on
`reload`, and switching both off hides the control for that world.

The whole control can be moved or switched off under `settings.ui.clock`, and
its text comes from the `ui.clock` message, which takes `{icon}`, `{time}` and
`{day}`.

### Verified run, 30 December 2026

On the 26.4 throwaway server with a copy of the live world, using the jar built
from this change:

- Started clean, no errors beyond the known `mc-worlds` game-rule complaint
  that comes of leaving that mod out.
- `players.json` carried the overworld's time, day and weather, and nothing for
  the Nether or the End.
- The clock advanced 20 ticks a second, as the game does.
- `weather rain` and `weather thunder` reached the page; the thunder flag
  follows the game's own fade-in, so it turns true a few seconds after the
  command, not at once.
- All four icons drew correctly: sun, moon, rain, thunderstorm.
- Switching worlds in the page hid the control in the Nether and brought it
  back in the overworld.
- Switching `show-weather` off, then `show-time` as well, took effect on
  `reload` and removed first the weather and then the control.
- A 1,369-chunk radius render afterwards finished normally, so nothing in the
  renderer was disturbed.

### One thing to watch

`players.json` now changes every second on any server with a running clock,
where before it only changed when a player moved. That costs nothing with the
internal web server, which keeps the document in memory, but a server using an
external web server (`internal-webserver.enabled: false`, or
`flush-json-immediately: true`) writes the file to disk each time. Switching
the readout off for every world restores the old behaviour.

## Worlds that mods add, and worlds that come and go

Added 30 December 2026, after the survival server's `plots` and `battle` worlds
turned out to be missing from the map.

### What was actually wrong

Not what it looked like. The obvious theory was that squaremap only learns about
worlds from the platform's world-load event, which on Fabric fires for the worlds
that exist at startup, so a world created later by a mod would never be mapped.
That theory is wrong, and it was worth the half hour to find out: measured
against the Worlds mod (`mc-worlds` 2.3.8) on a throwaway 26.4 server, the
unchanged build of 30 December already picked up

- a world the mod loaded on demand, within a second of it loading, and
- a world created from scratch with `/worlds create` while the server ran,

and it dropped a world again when the mod unloaded it. The mod replaces the
server's level map with its own lazy one, but a level still enters that map
through the call Fabric API watches, so Fabric's events fire normally. A patch
that polled the server's level list once a second was written, measured against
this, found to change nothing, and deleted.

The real problem is simpler. The Worlds mod loads a world when a player enters
it and unloads it about a minute after the last player leaves, and `plots` and
`battle` had nobody in them. A world that is not loaded is not a world the
server has, so it was correctly absent - and so it would vanish from the map
the moment the last player left, which is not what anyone wants from a map.

### What changed

`settings.remember-unloaded-worlds`, on by default. A world that has been
published since the server started keeps its entry in the web page's world
list even after the server unloads it. Its tiles are files on disk and stay
browsable; its live parts, players and time and weather, simply stop, which is
honest, because nothing is happening in a world nobody is in. The list is held
in memory for the life of the server, so a world that has been deleted for real
disappears at the next restart, and a world that has never been visited since
the last restart is not listed at all.

### Getting a mod's world onto the map for good

Two steps, both on the server rather than in Bolomap:

1. Make the world load with the server, so it is always on the map and always
   live: stand in it and run `/worlds settings loadOnStartup true`, or from the
   console `execute in minecraft:plots run worlds settings loadOnStartup true`.
2. Draw it once: `/bolomap fullrender minecraft:plots`. A world that has never
   been rendered is listed but blank - it has no tiles yet.

### Verified run, 30 December 2026

On the 26.4 throwaway server, with `mc-worlds` 2.3.8 installed and a copy of
the live world that has all five dimensions:

- At boot with the worlds unloaded, the map listed three worlds, as the live
  server does today.
- Forcing `minecraft:plots` to load put it on the map within seconds, with its
  own clock, its own tile folder and its own settings.
- A 3,969-chunk radius render of it produced tiles that drew correctly in a
  browser.
- When the mod unloaded it again, it stayed in the list and its clock stopped.
- Switching `remember-unloaded-worlds` off and reloading dropped it from the
  list, as intended.
- With `loadOnStartup` set on both worlds and the server restarted, all five
  worlds were listed from boot and three of them reported live clocks.
- No errors in any of those runs, beyond the known `mc-worlds` game-rule
  complaint that comes of the test server having had the mod removed earlier.

## Terrain that predates the map

Upstream queues a chunk for the background render in two cases only: a block in
it changed, or the server has just generated it. A chunk that already existed
when the map was installed is in neither case, so it never reaches the map on
its own - the only way to draw it is a manual `fullrender` or `radiusrender`.
That is the restriction this change removes.

### How it works

Each world keeps a record, `bolomap/data/<world>/drawn_chunks.bin`, of the
chunks the map has actually drawn. It is one bit per chunk grouped by region,
so a fully drawn region costs 128 bytes: a 600-region world is about 80 KB.

- A render records a region's chunks as drawn once it has queued that region's
  image for saving. That covers full, radius and background renders alike.
- The Fabric chunk-load listener now reports every chunk the server loads, not
  only the ones it just generated. A chunk the record does not hold is queued
  for the background render exactly as an edited chunk is.
- The record is written at most once every thirty seconds while renders are
  running, and again when the world shuts down.

The existing background-render limits still apply, so the catch-up is paced
rather than a burst: `max-chunks-per-interval` chunks every `interval-seconds`.
Chunks outside a world's visibility limit are skipped, as they always were.

The switch is `map.render.background.draw-undrawn-chunks-on-load`, per world,
default on. With it off the record is not even loaded, and the map behaves as
upstream does.

### What to expect on a server that already has a map

The record starts empty, so the first time each chunk loads after the update
the map draws it once, even though a tile for it already exists. That is a
one-time cost spread over the background render, it only touches terrain that
players actually visit, and it leaves the map more current than it was. After
that the record holds those chunks and nothing is drawn twice.

If the server is killed rather than stopped, the record loses up to thirty
seconds of entries and those chunks are drawn once more. Nothing is lost
beyond the wasted work.

### Verified run, 31 December 2026

On the 26.4 throwaway server, with `mc-worlds` 2.3.8 and a copy of the live
world, using the jar built from this change. The plots world's tiles were
deleted first, so it had region files on disk and nothing drawn.

- Forcing 121 plots chunks to load drew 16 tiles with no render command given,
  and created the record.
- Restarting with the record in place redrew nothing: every tile kept its
  timestamp.
- Forcing a second, untouched area to load drew it too, and the record grew.
- Deleting the record and restarting, so the same 421 force-loaded chunks were
  read from disk rather than generated, redrew 26 tiles across twelve regions
  and rebuilt the record. Those chunks could only have come from disk, which is
  what the upstream listener ignores.
- Restarting once more drew nothing at all.
- With `draw-undrawn-chunks-on-load` off, chunks read from disk were ignored
  and the record was not written.
- No errors in any of those runs.

### The redraw command

`/bolomap redraw [world]` forgets the record for a world, so the whole world is
drawn again as the server loads it. It is the gradual counterpart of
`fullrender`:

| | `fullrender` | `redraw` |
|---|---|---|
| Work | one long job, every region on disk | spread over the background render |
| Scope | everything, whether anyone goes there or not | only what actually loads |
| Existing tiles | kept until overwritten | kept until overwritten |
| Blocks other renders | yes | no |

Chunks already loaded do not announce themselves again, so the command also
queues the chunks around each player in that world - view distance plus one,
loaded ones only - and those redraw within a background cycle rather than
waiting for somebody to walk away and back.

It refuses, with a message saying so, when
`draw-undrawn-chunks-on-load` is off for that world: there is no record to
forget, and nothing would happen. The permission node is
`squaremap.command.redraw`, and the world argument is optional for a player and
required from the console, as the other render commands are.

### Verified run, 31 December 2026

On the 26.4 throwaway server, with the plots world already fully drawn:

- The command appears in `/squaremap help` and clears the record to its
  12-byte header at once, rather than waiting for the periodic write.
- After a restart all 26 plots tiles were drawn again and the record was
  rebuilt to exactly its former size.
- With a Carpet fake player standing in the world, the command reported 361
  loaded chunks queued - nineteen squared, view distance 8 plus one - and 16
  tiles around it redrew within forty seconds, with no restart.
- From the console with no world: "You must specify the world when running this
  command from console". With an unknown world: "No such world".
- With `draw-undrawn-chunks-on-load` off: the refusal message, and the record
  left untouched.
- No errors in any of those runs.

## Renaming a server that was set up as squaremap

Neither of the two files that carry the old name is ever overwritten: the
stored value always wins over the new default, and the locale file is
extracted only when it is missing. So the rebrand, which changed defaults,
never reached the live server - its command stayed `/squaremap` and its browser
tab stayed `squaremap - <world>`.

Two mechanisms fix that on the next startup.

| File | Mechanism | Renames |
|---|---|---|
| `config.yml` | config version 3 to 4, the upgrade path upstream already has | `settings.commands.main-command-label` |
| `locale/lang-<x>.yml` | `Messages.applyRebranding`, run on the loaded node before the values are read | the six messages the rebrand changed |

Both act only where the file still holds upstream's **exact** string, so
anything edited on purpose is left alone, and both log every line they change.
Replacing a string cannot match it a second time, so neither runs twice.

The six messages are `command.message.help.help`, `command.prefix`,
`command.description.help`, `ui.page-title`,
`log.update-checker.behind-branch` and `log.update-checker.behind-releases`.

### What is deliberately not renamed

Permission nodes stay `squaremap.command.*`. Renaming them would silently
revoke whatever LuckPerms already grants, which is a far worse failure than a
node with the old name in it. The same reasoning as the shallow rebrand
generally: anything an administrator has already written down keeps working.

### Verified run, 31 December 2026

On the 26.4 throwaway server, with its `config.yml` put back to
`config-version: 3` and `main-command-label: squaremap`, and upstream's wording
planted in five of the six messages. The sixth,
`command.description.help`, was given a hand-edited value containing the word
squaremap, as a control.

- Startup logged all six renames, bumped the config to version 4 and wrote
  `main-command-label: bolomap`.
- The control was left exactly as written.
- `/bolomap` works and lists every subcommand; `/squaremap` is now unknown.
- The page title served in `settings.json` became `Bolomap - {world}`, and the
  reload reply became `Bolomap v<version> reloaded`.
- A second startup logged no renames at all and left the version at 4.
- No errors in either run.

## The page title on a server that already runs Bolomap

The locale file is extracted once and never overwritten, so a server installed
before a message changed keeps the old wording. That is why an updated server
still showed `squaremap - <world>` in the browser tab.

Deleting `bolomap/locale/lang-en.yml` and restarting regenerates it from the
current defaults. A `reload` is not enough: the message fields are static, the
old file has already been read into them, and the regenerated file is written
from those same fields.

## Pins

Phase 3's first half: the places players put on the map themselves. A pin is a
named point with an icon, placed where the player stands, drawn as its own
toggleable layer on the web page.

### The commands

| Command | Who | What it does |
|---|---|---|
| `pin add <icon> <name...>` | a player | pins where they stand |
| `pin remove <name...>` | a player | removes one in the world they are in |
| `pin remove in <world> <name...>` | anyone, console included | removes one anywhere |
| `pin list [world]` | anyone | lists a world's pins |
| `pin icons` | anyone | lists the icons available |

The name is a greedy argument, so a world cannot follow it. That is why
removing from the console has the `in` spelling rather than a trailing world.
A pin named starting with the word `in` can still be removed by the long form.

### Storage

`bolomap/data/<world>/pins.json`, a plain list, written as soon as a pin is
added or removed rather than only at shutdown, so a crash cannot lose a pin a
player has just been told was saved. A world with no pins has no file.

A pin's name is unique within a world with case ignored, which is what makes
it usable as the way to name one in a command. The record holds the name, the
icon, the block position, the owner's uuid and name, and when it was placed.

### The icon library

Every PNG in the web directory's `images/pin` folder is an icon, named after
its file. Twenty-six ship with the mod. The folder is refreshed from the jar on
startup like the rest of the web files, and any extra PNG dropped in there is
registered as well, so a server can extend the library without a code change.

A pin whose icon has gone from the library is skipped rather than drawn as a
broken image, and it stays in the file so putting the icon back restores it.

### Where the icons come from

Lucide (https://lucide.dev), under the ISC licence. The glyphs are Lucide's;
the coloured badge behind each one is this project's, and is what makes a small
icon readable over terrain where a thin outline alone would vanish.

| Thing | Where |
|---|---|
| Which Lucide icon and colour each pin icon uses | `tools/pin-icons.json` |
| The Lucide SVGs actually used | `tools/lucide/icons` |
| Lucide's licence | `tools/lucide/LICENSE`, and a comment in each SVG |
| The tool | `tools/pin-icons.mjs`, with `tools/README.md` |
| What it writes | `web/public/images/pin/*.png`, 48 pixels square |
| A labelled picture of the set | `tools/pin-icons-sheet.png` |

Only the icons the library uses are vendored, rather than Lucide's two and a
half thousand. The PNGs are committed, so a build needs neither Node nor
Lucide; regenerating them does, and the command is in the script's header.
Running the committed script against the committed sources reproduces the
committed PNGs byte for byte, which was checked.

They are written at 48 pixels and drawn at `pins.icon-size`, 20 by default, so
they stay sharp on a high density screen.

Adding one is a single command, which fetches the Lucide SVG, records it with
a colour nothing else is using, and redraws the set:

```
cd tools && npm install        # once
node pin-icons.mjs search light
node pin-icons.mjs add lighthouse lamp
```

`search`, `list`, `remove`, `build` and `sheet` go with it; `tools/README.md`
has the rest. Lucide's icons are fetched from unpkg when `lucide-static` is
not installed, so the only thing that must be installed is the renderer.
`build --out <dir>` writes somewhere else instead - a running server's
`bolomap/web/images/pin`, say, which the server reads on its next start and
never prunes, so an icon can be added without rebuilding the mod.

An icon's name in the table is its name in commands, and a pin stores that
name, so renaming or removing an icon leaves pins that use it undrawn until
it comes back. Prefer adding.

### The icons

anchor, arena, base, camp, castle, compass, danger, farm, fishing, flag,
forest, grave, mine, monument, mountain, pin, port, portal, rail, shop,
spawnpoint, temple, tower, town, treasure, warehouse, waypoint.

The twelve that existed before keep their names and colours, so pins already
placed were unaffected by the change of artwork.

### Ownership and permissions

A pin records who placed it. Removing someone else's needs
`bolomap.command.pin.remove.others`; without it a player may only remove their
own. The console owns nothing and may remove anything.

| Node | Allows |
|---|---|
| `bolomap.command.pin.add` | placing a pin |
| `bolomap.command.pin.remove` | removing one's own |
| `bolomap.command.pin.remove.others` | removing anyone's |
| `bolomap.command.pin.list` | `pin list` and `pin icons` |

### Why names are safe in both places

A pin name is player input that reaches two places. In chat it goes through
`Components.placeholder`, which is MiniMessage's *unparsed* placeholder, so a
name cannot be read as formatting. On the web page it is escaped by
`PinLayer`, which also escapes a name read from a hand-edited `pins.json`.
Only control characters are refused when a pin is made, so ordinary
punctuation - apostrophes above all - works in a place name.

### Permission nodes, renamed

Every command's node is now `bolomap.*`. squaremap's node for the same command
is accepted as well, through `SquaremapCommand#permission`, so a LuckPerms
setup written before the rename keeps working and nothing that was granted
stops working.

Cloud evaluates an `anyOf` permission by testing each node in turn and
allowing as soon as one passes - confirmed by reading
`CommandManager#testPermission`'s bytecode, not assumed - so the compound is
never handed to the permissions mod as a single nonsense node.

### Verified run, 31 December 2026

On the 26.4 throwaway server, with Carpet installed temporarily so a fake
player could stand in the world, and removed afterwards:

- Twelve icons registered at startup and written into the web directory.
- `pin add` placed pins; the icon, position and owner were right in chat, in
  `pins.json` and in the markers the page is served.
- The pins drew on the map with their own icons, in their own toggleable
  "Pins" layer, and clicking one showed its name, position and owner.
- An unknown icon, a duplicate name, a missing pin and an unknown world each
  gave their own message.
- `pin remove in <world> <name>` worked from the console; plain `pin remove`
  from the console says to name the world.
- Pins survived a restart.
- A name of `<img src=x onerror=alert(1)>` reached the page as escaped text,
  not as markup. Apostrophes, ampersands and quotes in names worked and were
  escaped.
- No errors in any run.

### What is not verified here

Whether a player who lacks a node is actually refused. The test server can
only be driven over RCON, which is always operator level, so every permission
check passes whatever LuckPerms says; installing LuckPerms did not change that,
because the check follows the command's source rather than the entity that
`execute as` substitutes. Proving it needs a real client connected as a
non-operator. The node names above are what to grant.

### Editing a pin, and labels

Three additions on 31 December 2026, after the first pass.

| Command | What it does |
|---|---|
| `pin addat <world> <x> <y> <z> <icon> <name...>` | places one at given coordinates; the console can use it |
| `pin move <name...>` | moves one to where the player stands |
| `pin icon <icon> <name...>` | changes which icon it draws |
| `pin rename <pin> <new name...>` | renames it, keeping its place in the list |
| `pin label <name...>` | shows or hides its name on the map itself |

Each of the editing commands also has an `in <world>` form, for the console
and for a player who is somewhere else.

**The grammar rule**: a pin's name is the last argument of every command and
is read greedily, so it may contain spaces without quoting, and everything
else comes before it. Renaming is the one command that needs two names, so
there the existing pin is a single quoted word and the new name is greedy.

Editing someone else's pin needs `bolomap.command.pin.edit.others`, the same
split as removing. The console owns nothing and may edit anything; a pin it
places records its owner as "the console".

### Labels: a name shown on the map

A labelled pin shows its name beside the icon all the time, which is what a
town wants and a waypoint does not. Leaflet can do that with a permanent
tooltip, but squaremap had no way to ask for one, so three small changes were
needed:

| File | Change |
|---|---|
| `api/.../marker/MarkerOptions.java` | a `hoverTooltipPermanent` option, with its builder setter |
| `common/.../web/MarkerJsonSerializer.java` | writes `tooltip_permanent` beside `tooltip` |
| `web/src/js/util/Markers.js`, `web/src/css/styles.css` | binds the tooltip with `permanent`, and a `marker-label` class that strips the bubble down to outlined white text |

`MarkerOptions` is public API, so this is the one change in this fork that
widens it. It is additive - a marker that does not ask for a permanent tooltip
behaves exactly as before - but a merge will conflict there, in the
constructor, the builder, `equals` and `hashCode`.

### Verified run, 31 December 2026

On the 26.4 throwaway server, with Carpet installed temporarily for a player
in world and removed afterwards:

- A `pins.json` written before the label field existed loaded unchanged, with
  the field defaulting to off.
- `addat` placed a pin from the console, recorded as owned by the console.
- `move`, `icon`, `rename` and `label` each worked and were written to disk;
  renaming kept the pin's position in the list.
- Labelled pins showed their names on the map as outlined white text, and
  unlabelled ones showed nothing until hovered.
- A rename onto a taken name, an unknown icon, an unknown pin, and `move` from
  the console each gave their own message.
- No errors in any run.

> The shipping jar differs from the one these runs used by one message string:
> the "only a player can run it" wording, which previously said "add one" even
> when the command was `move`. The release jar was booted and that message
> checked; nothing else changed.

### Not built yet

- Pins that are shapes or areas rather than points: a town boundary, a road,
  a border.
- A description on a pin, beyond its name.
- Removing or editing a pin from the map page rather than in game.

## Licence, and why the relicence is allowed

Bolomap is GPL-3.0-or-later. squaremap is MIT. That direction is allowed and
the reasoning is short:

- MIT grants the right to "use, copy, modify, merge, publish, distribute,
  sublicense" without restriction, subject to one condition: the copyright
  notice and the permission notice must be included in all copies or
  substantial portions. Sublicensing under stricter terms is therefore
  permitted, and the GPL is one of those terms. The Free Software Foundation
  lists the Expat (MIT) licence as GPL-compatible for exactly this reason.
- The condition is met by `LICENSE-squaremap`, which holds upstream's notice
  unaltered, and which the build copies into every jar as
  `META-INF/LICENSE_squaremap`. `LICENSE` holds the GPL-3.0 text and goes into
  the jar as `META-INF/LICENSE_bolomap`; `NOTICE` explains the arrangement and
  goes in as `META-INF/NOTICE_bolomap`. The suffixes are not cosmetic: several
  shaded dependencies already contribute a plain `META-INF/LICENSE` and
  `META-INF/NOTICE`, and Loom's jar nesting fails the build outright on a
  duplicate zip entry. The first attempt at this used the plain names and died
  with `java.util.zip.ZipException: duplicate entry: META-INF/LICENSE`.
- Nothing else in the project objects. Everything redistributed inside the
  built mod is MIT, Apache-2.0, BSD-2-Clause or ISC, all of which combine into
  a GPL-3.0 work. Apache-2.0 is the one that matters here: it is compatible
  with GPL version 3 but not with version 2, which is why the choice is 3 or
  later and never 2.
- Relicensing does not reach backwards. The upstream code is still available
  from upstream under MIT; this fork simply offers the combined program under
  the GPL.

The cost, which is real: an MIT project cannot take GPL code, so squaremap can
no longer merge anything from this fork. Contributions meant for upstream have
to be offered to them separately under MIT. Merging *from* upstream into this
fork is unaffected and still works exactly as the rebase procedure above
describes.

None of this is legal advice; it is a reading of the licence texts.
