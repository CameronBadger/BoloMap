# Bolomap

A live web map for the private Fabric server, forked from
[squaremap](https://github.com/jpenilla/squaremap) (MIT).

Bolomap exists because upstream squaremap has no Minecraft 26.4 release and the
version-update request has been open since 16 December 2026 with no maintainer
reply. Rather than wait, this fork tracks current Fabric versions directly and
adds the features the server actually needs.

## Status

Running on the survival server since 30 December 2026, on Minecraft 26.4.

Done so far:

- The whole of squaremap, rebased onto a working Minecraft 26.4 Fabric port and
  rebranded. Existing map data carries over untouched; renaming the data
  directory is the entire migration.
- A declared Minecraft range rather than a single version, so one build serves
  the whole 26.4 line.
- No update check. It asked upstream about a commit that only exists here.
- The in-game clock and weather on the page, per world.

Still to come, in order: the marker and point-of-interest system with LuckPerms
permissions; an isometric view; a written procedure for each new Minecraft
release. `docs/DESIGN.md` has the detail.

## Layout

| Path | Contents |
|---|---|
| `api/` `common/` `fabric/` ... | The Gradle project, as forked from squaremap |
| `web/` | The Leaflet frontend, built by Gradle into the jar |
| `dist/` | Finished, server-ready builds |
| `docs/` | Design, fork maintenance and deployment |
| `tools/` | Build and test scripts |

## Build

Minecraft 26.x ships Java 25 bytecode, so JDK 25 is mandatory:
`C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`

Gradle cannot run from Claude's Bash tool, and cannot run on the share at all;
`docs/FORK.md` explains why. Build from a terminal:

```
powershell -NoProfile -ExecutionPolicy Bypass -File "\\10.64.10.30\shared\5 - PLAY\CLAUDE\Bolomap\tools\build-mod.ps1"
```

The script stages the project off the share, installs the frontend
dependencies with `bun`, builds, and copies the jars back. The one to put on a
server is the ~9 MB `bolomap-fabric-mc<version>-*.jar`; the ~1 MB jar beside it
holds Bolomap's own classes only and will not start.

## Deploying

`docs/DEPLOY.md` is the step-by-step runbook for the survival server, including
how to roll back.

## Upstream

See `docs/FORK.md` for the remote layout, the rebase procedure, and every local
change that will conflict when upstream is merged.
