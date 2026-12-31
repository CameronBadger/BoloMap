# dist

Finished, server-ready Bolomap builds.

Each jar here is a complete mod: Bolomap plus the libraries it needs and the
built web interface, so it is the only file that goes into a server's `mods`
folder. The much smaller jars left behind in `fabric/build/libs` are *not*
usable on a server; they hold Bolomap's own classes and nothing else.

A build's name is `bolomap-fabric-mc<minecraft>-<version>+<commit>.jar`, where
`<commit>` is the short hash of the commit it was built from. The Minecraft
number in the name is the line the jar is *declared* to run on, which is also
what `fabric.mod.json` states — not necessarily the exact version it was
compiled against.

## Builds

| File | Minecraft | Built from | Status |
| --- | --- | --- | --- |
| `bolomap-fabric-mc26.4-0.1.0+3d435d2.jar` | `>=26.4 <26.5` | `3d435d2` | the `redraw` command, and the leftover squaremap names renaming themselves on startup; tested on a throwaway server, **not deployed** |
| `bolomap-fabric-mc26.4-0.1.0+baad28f.jar` | `>=26.4 <26.5` | `baad28f` | adds the `redraw` command; superseded by `3d435d2`, which contains it |
| `bolomap-fabric-mc26.4-0.1.0+e5cc384.jar` | `>=26.4 <26.5` | `e5cc384` | the Bolomap favicon, and terrain that predates the map drawing itself; running on the survival server since 2026-12-31 |
| `bolomap-fabric-mc26.4-0.1.0+832a0a8.jar` | `>=26.4 <26.5` | `832a0a8` | keeps an unloaded world in the map's world list; superseded by `e5cc384`, which contains it |
| `bolomap-fabric-mc26.4-0.1.0+76e78bb.jar` | `>=26.4 <26.5` | `76e78bb` | the clock and weather readout; ran on the survival server from 2026-12-30 until `e5cc384` replaced it |
| `bolomap-fabric-mc26.4-0.1.0+e62cac8.jar` | `>=26.4 <26.5` | `e62cac8` | the first build that ran on the survival server; kept to roll back to |

## How a build gets here

`tools/build-mod.ps1` produces the jar in `fabric/build/libs`, named with the
compile-time Minecraft version. Copy it here by hand, renamed to the declared
range, once it has actually been run somewhere.

The jars are deliberately left out of git (see `.gitignore`); this file is not.
