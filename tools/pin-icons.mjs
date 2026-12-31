#!/usr/bin/env node
// Bolomap: the pin icon library - search Lucide, add an icon, draw them all.
//
//   node pin-icons.mjs <command>
//
// Needs @resvg/resvg-js, which 'npm install' in this folder provides. Lucide's own icons
// are fetched from the web when needed, so installing lucide-static as well is optional
// and only makes search and add work offline.
//
//   list                         what the library holds now
//   search <text>                Lucide icons whose name contains the text
//   add <name> <lucide> [colour] add one and redraw; colour is picked if omitted
//   remove <name>                take one out and redraw
//   build [--out <dir>]          redraw them all
//   sheet [file]                 write a labelled picture of the whole set
//
// add, remove and build write PNGs into web/public/images/pin, which the mod packs into
// its jar. With --out they go somewhere else instead - a running server's
// bolomap/web/images/pin, say, which the server reads on its next start and never prunes,
// so an icon can be added without rebuilding the mod.
//
// The icons themselves are Lucide (https://lucide.dev), ISC licensed; see lucide/LICENSE.
// Only the ones in use are kept in lucide/icons, so the mod builds without Node or Lucide.

import { readFileSync, writeFileSync, mkdirSync, readdirSync, existsSync, rmSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const HERE = dirname(fileURLToPath(import.meta.url));
const TABLE_FILE = join(HERE, "pin-icons.json");
const VENDOR = join(HERE, "lucide", "icons");
const DEFAULT_OUT = join(HERE, "..", "web", "public", "images", "pin");
const LUCIDE_PACKAGE = join(HERE, "node_modules", "lucide-static", "icons");

const SIZE = 48;          // pixels written; the map draws them at 20, so they stay sharp
const BORDER = "#1c2026";
const GLYPH = "#ffffff";

// Colours an icon is given when none is named. Muted enough to sit on terrain, and far
// enough apart that two pins near each other do not read as the same thing.
const PALETTE = [
    "#568ece", "#c6a04a", "#9696a0", "#965cc4", "#4ca060", "#8cb046",
    "#7d7268", "#d68c3c", "#60a0b0", "#c64848", "#ccaa40", "#be548c",
    "#3f7fa8", "#8a7f9c", "#7a9e5a", "#3f8a4f", "#7b8794", "#b05050",
    "#a08a6a", "#cf6a4a", "#c05a7a", "#4e8fa0", "#6f7fc0", "#4a9fb5",
];

function readTable() {
    return JSON.parse(readFileSync(TABLE_FILE, "utf8"));
}

function writeTable(table) {
    const names = Object.keys(table).sort();
    const body = names
        .map(n => `  "${n}": { "lucide": "${table[n].lucide}", "colour": "${table[n].colour}" }`)
        .join(",\n");
    writeFileSync(TABLE_FILE, "{\n" + body + "\n}\n");
}

// A colour that no icon in the library is using yet, chosen from the name so that the same
// name always lands on the same colour.
function pickColour(name, table) {
    const taken = new Set(Object.values(table).map(e => e.colour));
    let hash = 0;
    for (const ch of name) {
        hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
    }
    for (let i = 0; i < PALETTE.length; i++) {
        const colour = PALETTE[(hash + i) % PALETTE.length];
        if (!taken.has(colour)) {
            return colour;
        }
    }
    // Every colour in the palette is spoken for, so mix a fresh one in the same register:
    // mid saturation and mid lightness, which is what keeps the badges looking like a set.
    for (let i = 0; i < 360; i++) {
        const colour = hsl((hash + i * 7) % 360, 0.42, 0.52);
        if (!taken.has(colour)) {
            return colour;
        }
    }
    return hsl(hash % 360, 0.42, 0.52);
}

function hsl(hue, saturation, lightness) {
    const chroma = (1 - Math.abs(2 * lightness - 1)) * saturation;
    const second = chroma * (1 - Math.abs(((hue / 60) % 2) - 1));
    const base = lightness - chroma / 2;
    const sector = Math.floor(hue / 60) % 6;
    const rgb = [
        [chroma, second, 0], [second, chroma, 0], [0, chroma, second],
        [0, second, chroma], [second, 0, chroma], [chroma, 0, second],
    ][sector];
    return "#" + rgb
        .map(channel => Math.round((channel + base) * 255).toString(16).padStart(2, "0"))
        .join("");
}

// Everything inside Lucide's <svg> element. Its own stroke attributes live on that element,
// so dropping it lets the group below set colour and weight for the whole glyph.
function glyphOf(lucideName) {
    const file = join(VENDOR, lucideName + ".svg");
    if (!existsSync(file)) {
        throw new Error(`No vendored svg for '${lucideName}'. Run: node pin-icons.mjs add ...`);
    }
    const svg = readFileSync(file, "utf8");
    const tag = svg.indexOf("<svg");                       // the file opens with a comment
    const open = tag < 0 ? -1 : svg.indexOf(">", tag);
    const close = svg.lastIndexOf("</svg>");
    if (open < 0 || close < 0) {
        throw new Error("Not an svg: " + file);
    }
    return svg.slice(open + 1, close).trim();
}

// Lucide draws in a 24 unit box. The glyph sits at 62% inside the badge's face, and its
// stroke is thickened first so that shrinking it does not leave a hairline.
function compose(colour, glyph, size = SIZE) {
    const scale = 0.62;
    const offset = (24 - 24 * scale) / 2;
    return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="${size}" height="${size}">`
        + `<rect x="0" y="0" width="24" height="24" rx="6.2" fill="${BORDER}"/>`
        + `<rect x="1.7" y="1.7" width="20.6" height="20.6" rx="4.8" fill="${colour}"/>`
        + `<g transform="translate(${offset.toFixed(3)},${offset.toFixed(3)}) scale(${scale})"`
        + ` fill="none" stroke="${GLYPH}" stroke-width="2.9"`
        + ` stroke-linecap="round" stroke-linejoin="round">${glyph}</g>`
        + `</svg>`;
}

// resvg is loaded only when something is drawn, so list, search and remove still work
// before anything has been installed.
async function render(svg, width) {
    let Resvg;
    try {
        ({ Resvg } = await import("@resvg/resvg-js"));
    } catch (error) {
        throw new Error("Drawing icons needs @resvg/resvg-js. Run 'npm install' in the tools folder.");
    }
    return new Resvg(svg, {
        fitTo: { mode: "width", value: width },
        font: { loadSystemFonts: true },
    }).render().asPng();
}

// Lucide's icons come from the installed lucide-static when it is there, and otherwise are
// fetched one at a time from unpkg, so adding an icon needs no package install at all.
const LUCIDE_VERSION = "1.98.0";
const LUCIDE_CDN = `https://unpkg.com/lucide-static@${LUCIDE_VERSION}`;

function havePackage() {
    return existsSync(LUCIDE_PACKAGE);
}

async function lucideNames() {
    if (havePackage()) {
        return readdirSync(LUCIDE_PACKAGE).filter(f => f.endsWith(".svg")).map(f => f.slice(0, -4));
    }
    const response = await fetch(`${LUCIDE_CDN}/?meta`);
    if (!response.ok) {
        throw new Error(`Could not list Lucide's icons (${response.status}). Install lucide-static instead: npm install`);
    }
    const meta = await response.json();
    const icons = (meta.files ?? []).find(f => f.path === "/icons");
    return (icons?.files ?? [])
        .map(f => f.path.replace("/icons/", ""))
        .filter(n => n.endsWith(".svg"))
        .map(n => n.slice(0, -4));
}

async function lucideSvg(lucideName) {
    if (havePackage()) {
        const file = join(LUCIDE_PACKAGE, lucideName + ".svg");
        if (!existsSync(file)) {
            return null;
        }
        return readFileSync(file, "utf8");
    }
    const response = await fetch(`${LUCIDE_CDN}/icons/${lucideName}.svg`);
    if (response.status === 404) {
        return null;
    }
    if (!response.ok) {
        throw new Error(`Could not fetch '${lucideName}' from Lucide (${response.status})`);
    }
    return await response.text();
}

// ---- commands ----

function cmdList() {
    const table = readTable();
    const names = Object.keys(table).sort();
    for (const name of names) {
        console.log(`${name.padEnd(12)} ${table[name].lucide.padEnd(18)} ${table[name].colour}`);
    }
    console.log(`\n${names.length} icon(s)`);
}

async function cmdSearch(text) {
    if (!text) {
        throw new Error("usage: search <text>");
    }
    const needle = text.toLowerCase();
    const hits = (await lucideNames()).filter(n => n.includes(needle));
    if (hits.length === 0) {
        console.log(`No Lucide icon's name contains '${text}'.`);
        return;
    }
    console.log(hits.join("\n"));
    console.log(`\n${hits.length} match(es). Add one with: node pin-icons.mjs add <pin-name> <lucide-name>`);
}

async function cmdAdd(name, lucideName, colour, out) {
    if (!name || !lucideName) {
        throw new Error("usage: add <pin-name> <lucide-name> [colour]");
    }
    if (!/^[a-z0-9_-]+$/.test(name)) {
        throw new Error("A pin icon's name may hold only lower case letters, digits, - and _");
    }
    const table = readTable();
    const replacing = Boolean(table[name]);

    const svg = await lucideSvg(lucideName);
    if (svg === null) {
        throw new Error(`Lucide has no icon called '${lucideName}'. Try: node pin-icons.mjs search ${lucideName}`);
    }
    mkdirSync(VENDOR, { recursive: true });
    writeFileSync(join(VENDOR, lucideName + ".svg"), svg);

    table[name] = { lucide: lucideName, colour: colour ?? table[name]?.colour ?? pickColour(name, table) };
    writeTable(table);
    console.log(`${replacing ? "Replaced" : "Added"} '${name}' (${lucideName}, ${table[name].colour})`);
    await cmdBuild(out);
}

async function cmdRemove(name, out) {
    const table = readTable();
    if (!table[name]) {
        throw new Error(`The library has no icon called '${name}'`);
    }
    const lucideName = table[name].lucide;
    delete table[name];
    writeTable(table);

    const png = join(out ?? DEFAULT_OUT, name + ".png");
    if (existsSync(png)) {
        rmSync(png);
    }
    // Keep the svg only while something still draws it.
    if (!Object.values(table).some(e => e.lucide === lucideName)) {
        const svg = join(VENDOR, lucideName + ".svg");
        if (existsSync(svg)) {
            rmSync(svg);
        }
    }
    console.log(`Removed '${name}'. Pins already using it stay in pins.json and simply stop being drawn.`);
    await cmdBuild(out);
}

async function cmdBuild(out) {
    const table = readTable();
    const target = out ?? DEFAULT_OUT;
    mkdirSync(target, { recursive: true });
    for (const [name, entry] of Object.entries(table)) {
        writeFileSync(join(target, name + ".png"), await render(compose(entry.colour, glyphOf(entry.lucide)), SIZE));
    }
    console.log(`Drew ${Object.keys(table).length} icon(s) into ${target}`);
}

// A labelled picture of the whole set, for choosing one without starting a server.
async function cmdSheet(file) {
    const table = readTable();
    const names = Object.keys(table).sort();
    const cell = 48, gap = 14, label = 15, cols = 8;
    const rows = Math.ceil(names.length / cols);
    const width = cols * (cell + gap) + gap;
    const height = rows * (cell + gap + label) + gap;
    let svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}">`
        + `<rect width="${width}" height="${height}" fill="#f2f2f4"/>`;
    names.forEach((name, i) => {
        const x = gap + (i % cols) * (cell + gap);
        const y = gap + Math.floor(i / cols) * (cell + gap + label);
        const inner = compose(table[name].colour, glyphOf(table[name].lucide))
            .replace(/^<svg[^>]*>/, "")
            .replace(/<\/svg>$/, "");
        svg += `<g transform="translate(${x},${y}) scale(${cell / 24})">${inner}</g>`
            + `<text x="${x + cell / 2}" y="${y + cell + 11}" font-family="Segoe UI, Arial, sans-serif"`
            + ` font-size="10" fill="#222" text-anchor="middle">${name}</text>`;
    });
    svg += "</svg>";
    const target = file ?? join(HERE, "pin-icons-sheet.png");
    writeFileSync(target, await render(svg, width * 2));
    console.log(`Wrote ${target}`);
}

// ---- argument handling ----

const args = process.argv.slice(2);
let out = null;
const outAt = args.indexOf("--out");
if (outAt >= 0) {
    out = args[outAt + 1];
    if (!out) {
        console.error("--out needs a directory");
        process.exit(1);
    }
    args.splice(outAt, 2);
}

const [command, ...rest] = args;
try {
    switch (command) {
        case "list": cmdList(); break;
        case "search": await cmdSearch(rest[0]); break;
        case "add": await cmdAdd(rest[0], rest[1], rest[2], out); break;
        case "remove": await cmdRemove(rest[0], out); break;
        case "build": await cmdBuild(out); break;
        case "sheet": await cmdSheet(rest[0]); break;
        default:
            console.log(readFileSync(fileURLToPath(import.meta.url), "utf8")
                .split("\n").filter(l => l.startsWith("//")).map(l => l.slice(3)).join("\n"));
            process.exit(command ? 1 : 0);
    }
} catch (error) {
    console.error(String(error.message ?? error));
    process.exit(1);
}
