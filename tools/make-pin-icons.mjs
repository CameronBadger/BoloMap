// Bolomap: draws the pin icon library from Lucide's SVGs (ISC, see lucide/LICENSE).
//
// Each icon is a rounded badge in its own colour with a white Lucide glyph on it. The badge
// is what makes a small icon readable over terrain; Lucide's thin outline alone would vanish.
//
// From the project root, with @resvg/resvg-js available:
//
//   npm i @resvg/resvg-js
//   node tools/make-pin-icons.mjs
//
// Rerun it after changing the table below, and commit the PNGs it writes. The Lucide
// sources live in tools/lucide/icons and only the icons named below are kept.

import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { Resvg } from "@resvg/resvg-js";

const here = dirname(fileURLToPath(import.meta.url));
const ICONS = process.argv[2] ?? join(here, "lucide", "icons");
const OUT = process.argv[3] ?? join(here, "..", "web", "public", "images", "pin");

const SIZE = 48;          // pixels written; the page scales it down, so it stays sharp
const BORDER = "#1c2026";
const GLYPH = "#ffffff";

// pin icon name -> [lucide icon, badge colour]
const ICON_TABLE = {
    town: ["building-2", "#568ece"],
    temple: ["landmark", "#c6a04a"],
    monument: ["pyramid", "#9696a0"],
    portal: ["door-open", "#965cc4"],
    base: ["house", "#4ca060"],
    farm: ["wheat", "#8cb046"],
    mine: ["pickaxe", "#7d7268"],
    shop: ["store", "#d68c3c"],
    rail: ["train-track", "#60a0b0"],
    danger: ["triangle-alert", "#c64848"],
    treasure: ["gem", "#ccaa40"],
    pin: ["map-pin", "#be548c"],
    anchor: ["anchor", "#3f7fa8"],
    castle: ["castle", "#8a7f9c"],
    camp: ["tent", "#7a9e5a"],
    forest: ["trees", "#3f8a4f"],
    mountain: ["mountain", "#7b8794"],
    arena: ["swords", "#b05050"],
    warehouse: ["warehouse", "#a08a6a"],
    flag: ["flag", "#cf6a4a"],
    spawnpoint: ["bed", "#c05a7a"],
    compass: ["compass", "#4e8fa0"],
    waypoint: ["waypoints", "#6f7fc0"],
    fishing: ["fish", "#4a9fb5"],
    port: ["ship", "#3f6fa0"],
    grave: ["skull", "#6e6e74"],
};

// Everything inside Lucide's <svg> element. Its own stroke attributes are on that element,
// so dropping it lets the group below set colour and weight for the whole glyph.
function glyphOf(lucideName) {
    const file = join(ICONS, lucideName + ".svg");
    const svg = readFileSync(file, "utf8");
    // The file opens with a licence comment, so look for the svg element itself.
    const tag = svg.indexOf("<svg");
    const open = tag < 0 ? -1 : svg.indexOf(">", tag);
    const close = svg.lastIndexOf("</svg>");
    if (open < 0 || close < 0) {
        throw new Error("Not an svg: " + file);
    }
    return svg.slice(open + 1, close).trim();
}

// Lucide draws in a 24 unit box. The glyph sits at 62% inside the badge's face, and its
// stroke is thickened first so that shrinking it does not leave a hairline.
function compose(colour, glyph) {
    const scale = 0.62;
    const offset = (24 - 24 * scale) / 2;
    return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="${SIZE}" height="${SIZE}">`
        + `<rect x="0" y="0" width="24" height="24" rx="6.2" fill="${BORDER}"/>`
        + `<rect x="1.7" y="1.7" width="20.6" height="20.6" rx="4.8" fill="${colour}"/>`
        + `<g transform="translate(${offset.toFixed(3)},${offset.toFixed(3)}) scale(${scale})"`
        + ` fill="none" stroke="${GLYPH}" stroke-width="2.9"`
        + ` stroke-linecap="round" stroke-linejoin="round">${glyph}</g>`
        + `</svg>`;
}

mkdirSync(OUT, { recursive: true });
let count = 0;
for (const [name, [lucideName, colour]] of Object.entries(ICON_TABLE)) {
    const svg = compose(colour, glyphOf(lucideName));
    const png = new Resvg(svg, { fitTo: { mode: "width", value: SIZE } }).render().asPng();
    writeFileSync(join(OUT, name + ".png"), png);
    count++;
}
console.log(`wrote ${count} pin icons to ${OUT}`);
