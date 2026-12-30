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

Keep this list short and keep it current — every entry here is a conflict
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
