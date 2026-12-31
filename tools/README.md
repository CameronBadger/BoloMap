# tools

Scripts that make Bolomap's assets and builds. None of this runs during a
normal Gradle build, and none of it ships in the jar.

| File | What it does |
| --- | --- |
| `build-mod.ps1` | builds the mod off the share, which Gradle cannot do in place |
| `run-test-server.ps1` | starts a throwaway server to try a build on |
| `pin-icons.mjs` | the pin icon library: search Lucide, add an icon, draw them all |
| `pin-icons.json` | which Lucide icon and colour each pin icon uses |
| `pin-icons-sheet.png` | a labelled picture of the whole set, for choosing one |
| `lucide/` | the Lucide SVGs in use, and Lucide's licence |
| `make-favicon.py` | draws the address-bar icon |

## Adding a pin icon

Once, to install the renderer:

```
cd tools
npm install
```

Then one command adds an icon, in the same style as the rest:

```
node pin-icons.mjs search light        # find a Lucide icon
node pin-icons.mjs add lighthouse lamp # name it, and draw everything again
```

That copies the Lucide SVG into `lucide/icons`, records it in
`pin-icons.json` with a colour no other icon is using, and redraws every PNG
into `web/public/images/pin`. Commit the three changes and rebuild the mod.

Name a colour yourself if you want one: `add lighthouse lamp "#d8b24a"`.

Other commands:

```
node pin-icons.mjs list            # what the library holds
node pin-icons.mjs remove camp     # take one out
node pin-icons.mjs build           # redraw everything
node pin-icons.mjs sheet           # refresh pin-icons-sheet.png
```

## Adding one to a running server without rebuilding

The server copies the web files out of the jar on startup but never deletes
anything extra, so a PNG put in its web folder stays there:

```
node pin-icons.mjs build --out "<server>/bolomap/web/images/pin"
```

Restart the server and the new icon is registered. Put it in the mod as well
before the next update, or the next jar will not have it.

## Icon names are permanent

A pin stores its icon by name. Renaming or removing an icon leaves any pin
using it undrawn, though the pin itself stays in `pins.json` and comes back if
the icon does. Prefer adding over renaming.
