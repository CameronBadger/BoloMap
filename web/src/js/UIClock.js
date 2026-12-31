import { S } from "./Squaremap.js";
import L from "leaflet";
/** @import { Settings_UI_Clock, WorldState } from "./types.ts" */

/*
 * Bolomap: the in-game clock and weather readout.
 *
 * The server publishes a world's time and weather in players.json, which the page already
 * polls once a second, so this control costs no extra request. A world only appears there
 * if its clock actually runs and the config allows it, so a world with nothing to report
 * hides the control rather than showing a frozen noon.
 */

const POSITIONS = ["topleft", "topright", "bottomleft", "bottomright"];

// Inline so no image has to load; they inherit the surrounding text colour.
const ICONS = {
    day: `<svg viewBox="0 0 16 16" aria-hidden="true"><circle cx="8" cy="8" r="3.25" fill="currentColor"/><g stroke="currentColor" stroke-width="1.4" stroke-linecap="round"><path d="M8 1v1.9M8 13.1V15M1 8h1.9M13.1 8H15M3.05 3.05l1.35 1.35M11.6 11.6l1.35 1.35M12.95 3.05L11.6 4.4M4.4 11.6l-1.35 1.35"/></g></svg>`,
    night: `<svg viewBox="0 0 16 16" aria-hidden="true"><path fill="currentColor" d="M6.5 2A6 6 0 1 0 14 9.5 6.5 6.5 0 0 1 6.5 2z"/></svg>`,
    rain: `<svg viewBox="0 0 16 16" aria-hidden="true"><path fill="currentColor" d="M4.6 9.6a3 3 0 0 1 .3-6 4.2 4.2 0 0 1 7.7 1.3 2.4 2.4 0 0 1-.4 4.7H4.6z"/><g stroke="currentColor" stroke-width="1.3" stroke-linecap="round"><path d="M5.4 11.3l-.8 2.4M8 11.3l-.8 2.4M10.6 11.3l-.8 2.4"/></g></svg>`,
    thunder: `<svg viewBox="0 0 16 16" aria-hidden="true"><path fill="currentColor" d="M4.6 9.3a3 3 0 0 1 .3-6 4.2 4.2 0 0 1 7.7 1.3 2.4 2.4 0 0 1-.4 4.7H4.6z"/><path fill="currentColor" d="M9.3 9.9 6.1 13.8H8l-.6 2.1 3.1-4H8.7z"/></svg>`,
};

const LABELS = {
    day: "Clear",
    night: "Clear",
    rain: "Raining",
    thunder: "Thunderstorm",
};

/**
 * The time of day as HH:MM. Tick 0 is dawn, which the game shows as 06:00, and a
 * Minecraft hour is 1000 ticks.
 *
 * @param {number} ticks time of day, 0 to 23999
 * @returns {string}
 */
function formatTime(ticks) {
    const hours = Math.floor(ticks / 1000 + 6) % 24;
    const minutes = Math.floor(((ticks % 1000) * 60) / 1000);
    return `${String(hours).padStart(2, "0")}:${String(minutes).padStart(2, "0")}`;
}

/**
 * Which icon suits a world's state: weather wins over the sun and moon, because a
 * storm is the more useful thing to know.
 *
 * @param {WorldState} state
 * @returns {string | null} a key of ICONS, or null when there is nothing to draw
 */
function iconFor(state) {
    if (state.thunder === true) {
        return "thunder";
    }
    if (state.storm === true) {
        return "rain";
    }
    if (state.time == null) {
        // weather is being reported, and it is neither raining nor storming
        return state.storm === false ? "day" : null;
    }
    // night runs from dusk to dawn, matching when the sky actually darkens
    return state.time >= 13000 && state.time < 23000 ? "night" : "day";
}

class UIClock {
    /**
     * @param {Settings_UI_Clock | undefined} json
     */
    constructor(json) {
        this.enabled = json != null && json.enabled !== false;
        this.html = json?.html == null ? "{icon} {time}" : json.html;
        const position = POSITIONS.includes(json?.position) ? json.position : "bottomleft";

        const Clock = L.Control.extend({
            options: { position: position },
            onAdd: function () {
                const clock = L.DomUtil.create("div", "leaflet-control-layers clock");
                this._clock = clock;
                this._clock.style.display = "none";
                return clock;
            },
            /**
             * @param {string | null} html the readout, or null to hide the control
             */
            render: function (html) {
                if (html == null) {
                    this._clock.style.display = "none";
                    return;
                }
                if (this._clock.innerHTML !== html) {
                    this._clock.innerHTML = html;
                }
                this._clock.style.display = "";
            },
        });

        this.clock = new Clock();
        if (this.enabled) {
            S.map.addControl(this.clock);
        }
    }

    /**
     * @param {Record<string, WorldState> | undefined} worlds the worlds block of players.json
     */
    update(worlds) {
        if (!this.enabled) {
            return;
        }
        const world = S.worldList?.curWorld;
        const state = world == null || worlds == null ? null : worlds[world.name];
        const icon = state == null ? null : iconFor(state);
        if (state == null || (state.time == null && icon == null)) {
            this.clock.render(null);
            return;
        }

        const time = state.time == null ? "" : formatTime(state.time);
        const glyph =
            icon == null ? "" : `<span class="clock-icon" title="${LABELS[icon]}">${ICONS[icon]}</span>`;
        const html = this.html
            .replace(/{icon}/g, glyph)
            .replace(/{time}/g, time)
            .replace(/{day}/g, state.day == null ? "" : String(state.day));
        this.clock.render(html.trim());
    }
}

export { UIClock };
