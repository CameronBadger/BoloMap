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
