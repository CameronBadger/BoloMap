# Deploying Bolomap to the live survival server

Written 30 December 2026, from a copy of the live server taken out of the
Pterodactyl backup of that morning. Everything below was checked against that
copy or against a test server built from it; nothing here has been run on the
live server.

## What the live server looks like today

| Thing | Value |
|---|---|
| Panel / host | Pterodactyl Wings on VM 101, `10.64.10.21` |
| Minecraft | 26.4 (from the server's own log: `Loading Minecraft 26.4 with Fabric Loader 0.20.1`) |
| Fabric API | `fabric-api-0.169.4+26.4.jar` |
| Map mod installed | **none** |
| Old map mod | `mods/26.3/squaremap-fabric-mc26.3-1.4.0.jar`, parked and not loaded |
| Existing map data | `squaremap/`, 960 tiles plus `settings.json` and `markers.json` |
| Map web port | 25567, set in `squaremap/config.yml` |
| Public map address | `https://map.mc-survival.bolo-bois.com`, already proxied to `10.64.10.21:25567` |

Because the proxy entry and the configured port already match, **no reverse
proxy change is needed.** The public address starts working again the moment
the mod is running.

## The jar

`bolomap-fabric-mc26.4.1-0.1.0-SNAPSHOT+e62cac8.jar`, built from commit
`e62cac8` on the `bolomap` branch. It is in this repository under
`fabric/build/libs/`. The `mc26.4.1` in the name is the version it was compiled
against; it declares that it runs on `>=26.4 <26.5`, and it has been run on
both 26.4 and 26.4.1 against a copy of this very world.

## Steps

1. **Stop the server** from the panel. Wait for it to report offline.
2. **Rename the data directory**: in the server's root, `squaremap` becomes
   `bolomap`. Nothing inside it changes. This is the whole of the data
   migration — the tile layout is identical.
3. **Upload the jar** into `mods/`. Leave `mods/26.3/` alone; it is not loaded.
4. **Optional, for the new name to show** (skip and everything still works, it
   just still says squaremap):
   - Delete `bolomap/locale/lang-en.yml`. It is regenerated on the next start
     with the Bolomap wording.
   - In `bolomap/config.yml`, set `main-command-label: bolomap`. The `map`
     alias is already there and keeps working either way.
5. **Start the server.** In the log, expect:
   - `Mod 'Bolomap' (bolomap) 0.1.0-SNAPSHOT+e62cac8` in the mod list,
   - `Internal webserver running on 0.0.0.0:25567`,
   - **no** update-checker lines at all.
6. **Check the map** at `https://map.mc-survival.bolo-bois.com`. The existing
   tiles are served straight away; new chunks are drawn in the background as
   players move.

## Two things to expect

- **`plots` and `battle` will NOT appear on the map on their own.** This was
  written the other way round at first, and that was wrong. They are real
  dimensions in the save, but the Worlds mod only loads one while a player is
  in it, and a world the server has not loaded is not on the map. See
  "Putting the plots and battle worlds on the map" below for the two steps
  that fix it. Once they are on the map, to hide one add this to
  `bolomap/config.yml` and restart:

  ```yaml
  world-settings:
      "minecraft:plots":
          map:
              enabled: false
  ```

  The config key uses the `minecraft:name` form; only the tile folders use
  underscores.

- **A full redraw changes the look slightly.** Tiles drawn now do not match the
  26.3-era ones pixel for pixel. Redrawing is optional; if you want it,
  `/bolomap fullrender <world>` per world, roughly a quarter of an hour of
  server CPU for the three vanilla worlds, and more for `plots` and `battle`.

## Rolling back

Stop the server, delete the jar from `mods/`, rename `bolomap` back to
`squaremap`. That returns the server to exactly where it is now, which is to
say with no map at all. The tile data is untouched by Bolomap on startup —
verified — so nothing is lost either way.

## Deployed

2026-12-30. Cameron applied the steps above on the live survival server and
reports the map up and working, with squaremap's functionality intact. That is
his observation of the running server, not a check made from here; nothing in
this repository was able to reach the server to confirm it independently.

The jar that went on is in `dist/`, renamed to the Minecraft line it declares:

    dist/bolomap-fabric-mc26.4-0.1.0+e62cac8.jar
    sha256 d5840f1239cb927ede19d7ac7a753b814f551466b9bcb142ac52413d85f36181

It is byte-for-byte the jar `tools/build-mod.ps1` produced from commit
`e62cac8`, which `fabric/build/libs` still holds under its build-time name.

## Updating an installed Bolomap

Once Bolomap is on a server, a new build is a jar swap and nothing else:

1. Stop the server.
2. Delete the old `bolomap-fabric-*.jar` from `mods/` and upload the new one.
   Two of them in `mods/` at once will not load.
3. Start the server.

The data directory, the tiles and `config.yml` all stay as they are. New config
keys are added to `config.yml` with their defaults on the first start, so the
file never needs editing by hand; existing settings are left alone. The web
page is refreshed from inside the jar automatically, as long as
`web-directory.auto-update` is still on, which it is by default.

To roll back, put the previous jar from `dist/` back the same way.

## Putting the plots and battle worlds on the map

These two worlds belong to the Worlds mod (`mc-worlds`), which loads a world
when a player walks into it and unloads it about a minute after the last one
leaves. An unloaded world is not on the map at all, which is why neither has
ever appeared.

Two steps, both run on the server, neither needing a Bolomap change:

1. **Make them load with the server.** From the console, or from chat with the
   console's permissions:

       execute in minecraft:plots run worlds settings loadOnStartup true
       execute in minecraft:battle run worlds settings loadOnStartup true

   Standing in the world and running `/worlds settings loadOnStartup true` does
   the same thing. Check it with `/worlds list loaded` after the next restart.

2. **Draw them once.** A world that has never been rendered is listed but
   blank - the tile folder is created empty. Per world:

       /bolomap fullrender minecraft:plots
       /bolomap fullrender minecraft:battle

   `plots` is 71 region files and `battle` 44, against the overworld's 461, so
   both are quick by comparison. A bounded `radiusrender` works too if you only
   want the built-up part.

If you would rather not keep them loaded all the time, they will still appear
on the map whenever somebody is in one, and from Bolomap's build of
30 December they stay in the world list after the mod unloads them, until the
server restarts. That behaviour is `settings.remember-unloaded-worlds`, on by
default.

## The browser tab still saying squaremap

Two separate things sit behind that tab: the little icon and the words.

The icon comes from the web directory, which Bolomap re-extracts on every
startup. Updating the jar and restarting replaces it; a hard refresh in the
browser (Ctrl-Shift-R) is needed because the map's web server sends no
`Cache-Control` header.

The words come from `bolomap/locale/lang-en.yml`, and the command name from
`bolomap/config.yml`. Both files are written once and then left alone so that
edits to them survive updates, which is also why the rebrand never reached a
server set up while this was still squaremap.

From build `3d435d2` onward both rename themselves on the next startup. There
is nothing to edit and nothing to delete:

- `/squaremap` becomes `/bolomap`, through a normal config version upgrade.
- The tab words, the chat prefix and the help title become Bolomap's.
- Every change is named in the startup log.
- Anything you had edited yourself is left exactly as you wrote it, because a
  line is only replaced when it still holds upstream's exact wording.
- Restarting again changes nothing: it cannot run twice.

> **Warning:** Permission nodes keep the old name, `squaremap.command.*`.
> Renaming them would silently revoke whatever LuckPerms already grants, so
> that is left alone deliberately.

On an older build, the manual equivalent is to set
`settings.commands.main-command-label` to `bolomap` in `config.yml` and delete
`locale/lang-en.yml`, then restart. A `reload` will not do it: the old wording
has already been read into memory and is written straight back out.

## Drawing terrain that predates the map

Until now the map only drew a chunk when a block in it changed or when the
server generated it fresh. Anything that already existed when Bolomap was
installed had to be drawn by hand with `fullrender` or `radiusrender`.

From this build the map keeps a record of what it has drawn, and queues any
chunk it has never drawn the first time the server loads it. Nothing to turn
on: it is on by default, and paced by the existing background render limits.

> Expect a one-time catch-up after the update. The record starts empty, so each
> chunk is drawn once more the first time it loads, then never again.

To switch it off, set `draw-undrawn-chunks-on-load: false` under
`map.render.background` for the world, and reload.

## Redrawing a world without a full render

`/squaremap redraw [world]` tells the map to forget what it has drawn of a
world, so the whole thing is drawn again as the server loads it. Nothing is
deleted and the map stays usable throughout - each tile is replaced only when
its ground is reached.

Use it instead of `fullrender` when the map has gone stale and there is no
hurry; use `fullrender` when every corner must be current whether anyone goes
there or not.

- The world argument is required from the console, optional in game.
- It also queues the ground around anyone standing in that world, so they see
  it refresh within about a background cycle rather than having to walk away.
- It refuses if `draw-undrawn-chunks-on-load` is off for that world, and says
  so.

> **Warning:** On a large, well-travelled world this queues a great deal of
> work. It is paced by the background render rather than run all at once, but
> the server will be drawing tiles for a while.

## Pins

Players can now put named places on the map themselves. Nothing to set up: the
icons ship with the mod and the layer appears on its own.

```
/bolomap pin add town Riverside
/bolomap pin list
/bolomap pin icons
/bolomap pin remove Riverside
```

From the console, name the world: `/bolomap pin remove in minecraft:plots Riverside`.

Twenty-seven icons ship with it, drawn from the Lucide icon set: anchor, arena,
base, camp, castle, compass, danger, farm, fishing, flag, forest, grave, mine,
monument, mountain, pin, port, portal, rail, shop, spawnpoint, temple, tower,
town, treasure, warehouse, waypoint. `tools/pin-icons-sheet.png` shows them all.

Adding one is a single command; see `tools/README.md`. It can also write
straight into a running server's `bolomap/web/images/pin`, which survives a
restart, so a new icon needs no mod rebuild to try. To add your own by hand,
drop a PNG into
`bolomap/web/images/pin` and restart; the file's name becomes the icon's name.
About 48 pixels square works well, since the map draws them at 20.

### Permissions to grant in LuckPerms

| Node | Who should have it |
|---|---|
| `bolomap.command.pin.add` | anyone you trust to mark the map |
| `bolomap.command.pin.remove` | the same people; it only removes their own |
| `bolomap.command.pin.list` | everyone, including `pin icons` |
| `bolomap.command.pin.remove.others` | moderators only |

> **Warning:** Every node is now `bolomap.*` rather than `squaremap.*`. The old
> names still work, so nothing you have already granted breaks, but new grants
> should use the new names.

Pins are kept in `bolomap/data/<world>/pins.json` and written the moment one
changes, so they survive a restart or a crash.

### Editing pins, and names on the map

```
/bolomap pin move Riverside
```

```
/bolomap pin icon temple Riverside
```

```
/bolomap pin rename Riverside Riverside Town
```

```
/bolomap pin label Riverside
```

`label` switches the name between always visible on the map and visible only
when you point at it — a town wants a label, a waypoint usually does not.

From the console, or from another world, put `in <world>` after the command:
`/bolomap pin label in minecraft:plots Riverside`. To place one at exact
coordinates: `/bolomap pin addat minecraft:plots 120 64 -80 monument Obelisk`.

> **Note:** A pin's name is always the last thing you type and may contain
> spaces without quotes. Renaming is the exception, because it needs two
> names: quote the existing one if it has spaces.

| Extra node | Who |
|---|---|
| `bolomap.command.pin.edit` | anyone who may move, rename, re-icon or label their own pins |
| `bolomap.command.pin.edit.others` | moderators, to edit anyone's |
