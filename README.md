# Bolomap

A live web map for the private Fabric server, forked from
[squaremap](https://github.com/jpenilla/squaremap). squaremap is MIT licensed;
this fork is GPL-3.0-or-later. See [Licence](#licence).

Bolomap exists because upstream squaremap has no Minecraft 26.4 release and the
version-update request has been open since 16 December 2026 with no maintainer
reply. Rather than wait, this fork tracks current Fabric versions directly and
adds the features the server actually needs.

## Written with AI

Everything this fork adds to squaremap was written by Claude, Anthropic's
Claude Opus 5, working with me: the rebase onto Minecraft 26.4, the rebrand,
the clock and weather readout, the pin system, the icon tooling and the
documents in `docs/`. The commits say so, each with a `Co-Authored-By` line.

What that does and does not mean:

- **squaremap itself is not AI work.** It is Jason Penilla's and its
  contributors', and the twelve hundred or so commits before this fork are
  theirs. Only the commits on top are mine and Claude's.
- **It was tested, not just generated.** Each change was run on a throwaway
  server against a copy of the real world before it went anywhere near the
  live one. `docs/FORK.md` records what was checked and, just as importantly,
  what was not.
- **It is a personal fork for one server**, not a maintained product. Read it
  before you run it.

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
- Ground that predates the map draws itself as the server loads it, instead of
  needing a full render by hand, with `/bolomap redraw` to force a world.
- Pins: named places players put on the map themselves, with an icon from a
  library of twenty-seven, an owner, an optional label drawn on the map, and
  permission nodes for placing, removing and editing.
- Worlds a mod adds keep their place in the world list while unloaded.

Still to come, in order: markers that are areas and routes rather than points;
an isometric view; a written procedure for each new Minecraft release.
`docs/DESIGN.md` has the detail.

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
`docs/FORK.md` explains why. Build from a terminal, in the project's folder:

```
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\build-mod.ps1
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

## Licence

Bolomap is licensed under the GNU General Public License, version 3 or later.
The full text is in `LICENSE`.

squaremap, the project this forked from, is MIT licensed. MIT allows the code
to be redistributed under the GPL, on the condition that the original copyright
notice travels with it. That notice is kept word for word in
`LICENSE-squaremap`, and it still covers the upstream code in this repository.
Only the commits made in this fork are offered under the GPL.

Anyone who wants squaremap's code under its original permissive terms should
take it from [upstream](https://github.com/jpenilla/squaremap), not from here.

`NOTICE` lists the third-party components that ship inside the built mod, and
the licence each of them keeps.

One consequence is worth knowing before anyone sends a fix upstream: an MIT
project cannot take GPL code, so squaremap cannot merge anything from this fork
back in. A change meant for upstream has to be offered to them separately,
under MIT.
