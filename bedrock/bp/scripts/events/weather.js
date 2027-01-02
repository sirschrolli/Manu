// Das Wetter der Oberwelt (was das Spiel gerade macht, merkt sich core/sky.js) und dazu der Schneefall
// des Winters: Bedrock kann in gemäßigten Landschaften nur regnen lassen, darum hält seasons.js den Regen an und lässt es selbst schneien; für
// alle Ereignisse zählt das hier als Regen (oder Gewitter) wie in der Java-Mod.
//
//   raining(), thundering()       regnet, stürmt, schneit es gerade irgendwo in der Oberwelt?
//   onWeather(fn)                 fn({ wet, thunder, was: { wet, thunder } }) nach jeder Änderung
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { weatherNow } from "../core/sky.js";
import { book } from "../core/store.js";
import { guard } from "../core/time.js";

/** snow: { left (Ticks), thunder } – der Schneefall des Winters; das Wetter des Spiels merkt sich core/sky.js */
const state = book("kaw:snowfall", () => ({ snow: null }));
const watchers = [];
let was = { wet: false, thunder: false };

export const snowfall = () => state.data.snow;
export const realWeather = weatherNow;
export const raining = () => weatherNow() !== "Clear" || !!state.data.snow;
export const thundering = () => weatherNow() === "Thunder" || !!state.data.snow?.thunder;
answer("snowfall", () => state.data.snow ?? undefined);

export const onWeather = fn => void watchers.push(fn);

function changed() {
  const now = { wet: raining(), thunder: thundering() };
  if (now.wet === was.wet && now.thunder === was.thunder) return;
  const before = was;
  was = now;
  for (const fn of watchers) guard("Wetter", fn)({ ...now, was: before });
}

/** Beginnt oder beendet (ohne Angabe) den Schneefall des Winters. */
export function setSnowfall(snow) {
  state.data.snow = snow ?? null;
  state.touch();
  changed();
}

/** Es schneit weiter: so viele Ticks weniger, bis es aufhört. (Aufgeschrieben wird auch das: Sonst begänne der Schneefall nach jedem Neustart von vorn.) */
export function snowOn(ticks) {
  const { snow } = state.data;
  snow.left -= ticks;
  if (snow.left <= 0) setSnowfall();
  else state.touch();
}

world.afterEvents.weatherChange.subscribe(guard("Wetter", event => {
  if (event.dimension.endsWith("overworld")) changed();
}));
world.afterEvents.worldLoad.subscribe(guard("Wetter", () => void (was = { wet: raining(), thunder: thundering() })));
