// Das Wetter der Oberwelt. Das Spiel sagt nur an, wenn es sich ändert – hier wird es gemerkt, auch über das Neuladen hinaus. Dazu der Schneefall
// des Winters: Bedrock kann in gemäßigten Landschaften nur regnen lassen, darum hält seasons.js den Regen an und lässt es selbst schneien; für
// alle Ereignisse zählt das hier als Regen (oder Gewitter) wie in der Java-Mod.
//
//   raining(), thundering()       regnet, stürmt, schneit es gerade irgendwo in der Oberwelt?
//   onWeather(fn)                 fn({ wet, thunder, was: { wet, thunder } }) nach jeder Änderung
import { world } from "@minecraft/server";
import { book } from "../core/store.js";
import { guard } from "../core/time.js";

/** real: Wetter des Spiels; snow: { left (Ticks), thunder } – der Schneefall des Winters */
const state = book("kaw:weather", () => ({ real: "Clear", snow: null }));
const watchers = [];
let was = { wet: false, thunder: false };

export const snowfall = () => state.data.snow;
export const raining = () => state.data.real !== "Clear" || !!state.data.snow;
export const thundering = () => state.data.real === "Thunder" || !!state.data.snow?.thunder;
export const realWeather = () => state.data.real;

export const onWeather = fn => void watchers.push(fn);

function changed() {
  state.touch();
  const now = { wet: raining(), thunder: thundering() };
  if (now.wet === was.wet && now.thunder === was.thunder) return;
  const before = was;
  was = now;
  for (const fn of watchers) guard("Wetter", fn)({ ...now, was: before });
}

/** Beginnt oder beendet (ohne Angabe) den Schneefall des Winters. */
export function setSnowfall(snow) {
  state.data.snow = snow ?? null;
  changed();
}

world.afterEvents.weatherChange.subscribe(guard("Wetter", event => {
  if (!event.dimension.endsWith("overworld")) return;
  state.data.real = event.newWeather;
  changed();
}));
world.afterEvents.worldLoad.subscribe(guard("Wetter", () => void (was = { wet: raining(), thunder: thundering() })));
