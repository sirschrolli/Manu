// Himmel: Tag, Nacht, Mond, Regen, freier Himmel. Bedrock meldet nur, wenn das Wetter umschlägt – was gerade ist, merkt sich diese Datei.
//
//   isNight(ort)      Nacht in der Oberwelt      isDay(ort)      heller Tag      fullMoon()
//   underSky(ort)     über dem Kopf ist nichts als Himmel      raining(ort) / thundering()      Regen (oder Schnee) fällt genau hier
// `ort` ist ein Wesen oder Spieler.
import { WeatherType, world } from "@minecraft/server";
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

export function underSky(entity) {
  const { x, y, z } = entity.location;
  try {
    return entity.dimension.getSkyLightLevel({ x, y: Math.floor(y) + 1, z }) >= 15;
  } catch {
    return false;
  }
}
export const thundering = () => weather.data.now === WeatherType.Thunder;
export const raining = entity => above(entity) && weather.data.now !== WeatherType.Clear && underSky(entity);
