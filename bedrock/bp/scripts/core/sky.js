// Himmel: Tag, Nacht, Mond, Regen, freier Himmel. Bedrock meldet nur, wenn das Wetter umschlägt – was gerade ist, merkt sich diese Datei.
//
//   isNight(ort)      Nacht in der Oberwelt      isDay(ort)      heller Tag      fullMoon()
//   underSky(ort)     über dem Kopf ist nichts als Himmel      raining(ort) / thundering()      Regen (oder Schnee) fällt genau hier
// `ort` ist ein Wesen oder Spieler oder { dimension, location } (der Schwimmer einer Angel); openSky(dimension, { x, y, z }) dasselbe für eine Stelle;
// weatherNow() das Wetter des Spiels („Clear“, „Rain“, „Thunder“).
import { WeatherType, world } from "@minecraft/server";
import { ask } from "./bus.js";
import { book } from "./store.js";
import { guard } from "./time.js";

const OVERWORLD = "minecraft:overworld";
const weather = book("kaw:weather", () => ({ now: WeatherType.Clear }));
world.afterEvents.weatherChange.subscribe(guard("Wetter", ({ dimension, newWeather }) => {
  if (dimension !== OVERWORLD && dimension !== "overworld") return;
  weather.data.now = newWeather;
  weather.touch();
}));

const above = entity => entity.dimension.id === OVERWORLD;
export const isNight = entity => above(entity) && world.getTimeOfDay() >= 13000 && world.getTimeOfDay() < 23000;
export const isDay = entity => above(entity) && (world.getTimeOfDay() < 12500 || world.getTimeOfDay() >= 23500);
export const fullMoon = () => world.getMoonPhase() === 0;

/** Liegt über dieser Stelle nur Himmel (oder Glas)? Das Himmelslicht taugt dafür nicht: Es wird nachts und bei Regen schwächer (gemessen: 4 um Mitternacht). */
export function openSky(dimension, at) {
  let from = at;
  try {
    for (let i = 0; i < 8; i++) {
      const block = dimension.getBlockAbove(from, { includeLiquidBlocks: true, includePassableBlocks: false, maxSteps: 400 });
      if (!block) return true;
      if (!block.typeId.includes("glass")) return false;
      from = { x: at.x, y: block.y + 1, z: at.z };
    }
  } catch {
    // nicht geladen
  }
  return false;
}
export const underSky = place => openSky(place.dimension, place.getHeadLocation?.() ?? place.location);
export const weatherNow = () => weather.data.now;
// Im Winter hält das Thema „Jahreszeiten“ den Regen an und lässt es selbst schneien; das zählt hier wie Regen
export const thundering = () => weatherNow() === WeatherType.Thunder || !!ask("snowfall")?.thunder;
export const raining = entity => above(entity) && (weatherNow() !== WeatherType.Clear || !!ask("snowfall")) && underSky(entity);
