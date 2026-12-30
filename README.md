# Bolomap

A live web map for the private Fabric server, forked from
[squaremap](https://github.com/jpenilla/squaremap) (MIT).

Bolomap exists because upstream squaremap has no Minecraft 26.4 release and the
version-update request has been open since 16 December 2026 with no maintainer
reply. Rather than wait, this fork tracks current Fabric versions directly and
adds the features the server actually needs.

## Status

Scaffolding only. No code has been forked in yet.

## Layout

| Path | Contents |
|---|---|
| `mod/` | The Gradle project (the fork of squaremap) |
| `docs/` | Design and fork-maintenance documentation |
| `tools/` | Build and release scripts |

## Build

Minecraft 26.x ships Java 25 bytecode, so JDK 25 is mandatory:
`C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`

Gradle cannot run from Claude's Bash tool (the sandbox blocks the Gradle
daemon's loopback connection). Build from a terminal:

```
powershell -ExecutionPolicy Bypass -File "\\10.64.10.30\shared\5 - PLAY\CLAUDE\Bolomap\tools\build-mod.ps1" -Task clean,build
```

The web frontend is built by Gradle and bundled into the jar. Upstream uses
`bun` for the frontend; `bun` is not currently installed on the workstation.

## Upstream

See `docs/FORK.md` for the remote layout and the rebase procedure.
