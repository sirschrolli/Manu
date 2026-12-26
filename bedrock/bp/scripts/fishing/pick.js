// Was beißt: Gewichte, Legenden, Größe, Köder und Ruten – dieselben Zahlen wie in der Java-Mod (FishSpecies.pick, Bait, RodType, Fishing).
import { clamp } from "../core/vec.js";
import { ofBiome, species, waterIn, wide } from "./kinds.js";

export const WEIGHTS = [100, 42, 13, 10, 0.9];
const LEGEND = 0.01;
/** Lebensräume, in denen die Arten zu Hause sind (nicht bloß Allerweltsfische). */
const COMMON_HOME = new Set(["fresh", "salt", "lava", "end", "void", "fae", "shadow", "abyss"]);

/** 0: lebt hier nicht, 1: Allerweltsfisch, 2: hier zu Hause. */
export function home(fish, spot) {
  if (fish.biome) return fish.biome === waterIn(spot.biome) && fish.media.includes(spot.medium) ? 2 : 0;
  return fish.habitats.reduce((best, habitat) => (spot.habitats.includes(habitat) ? Math.max(best, COMMON_HOME.has(habitat) ? 1 : 2) : best), 0);
}
const lava = fish => (fish.biome ? fish.media.includes("L") : fish.habitats.some(h => h.startsWith("lava")));
export const likesWorm = fish => fish.rarity <= 1 && (fish.biome ? fish.chapter === "rivers" && fish.media.includes("W") : fish.habitats.includes("fresh"));
export const likesGlow = fish => fish.time === "night" || lava(fish) || fish.chapter === "deep" || fish.chapter === "caves" || ["deep", "cave", "sculk"].some(h => fish.habitats.includes(h));

export const BAITS = {
  "kingdomsatwar:bait_worm": { haste: 0.25, factor: fish => (likesWorm(fish) ? 1.6 : 1) },
  "kingdomsatwar:bait_glow": { haste: 0.25, factor: fish => (likesGlow(fish) ? 2.2 : 1) },
};
const plainBait = { haste: 0, factor: () => 1 };

/** Gewicht einer Art an diesem Ort (keine Legende). `sky`: { day, fixed (keine Tageszeit), rain, thunder } */
export function weight(fish, spot, sky, luck, bait = plainBait) {
  const at = home(fish, spot);
  if (!at) return 0;
  let w = WEIGHTS[fish.rarity] * (at === 2 ? 1.8 : 1);
  if (!sky.fixed && fish.time !== "any" && (fish.time === "day") !== sky.day) w *= 0.12;
  if (fish.weather === "rain") w *= sky.rain ? 2.4 : 0.5;
  else if (fish.weather === "rain_only") w *= sky.rain ? 6 : 0;
  else if (fish.weather === "thunder_only") w *= sky.thunder ? 10 : 0;
  if (fish.rarity >= 2) w *= 1 + 0.35 * Math.max(0, luck);
  return w * bait.factor(fish);
}
/** Eigene feste Chance einer Legende. */
export function legendChance(fish, spot, sky, luck, bait = plainBait) {
  if (fish.rarity !== 4 || !home(fish, spot)) return 0;
  let chance = LEGEND;
  if (!sky.fixed && fish.time !== "any" && (fish.time === "day") !== sky.day) chance *= 0.12;
  if (fish.weather === "rain") chance *= sky.rain ? 1.5 : 0.75;
  else if (fish.weather === "rain_only") chance *= sky.rain ? 2.5 : 0;
  else if (fish.weather === "thunder_only") chance *= sky.thunder ? 4 : 0;
  return Math.min(0.25, chance * (1 + 0.35 * Math.max(0, luck)) * bait.factor(fish));
}

/** Alle Arten, die an diesem Ort beißen könnten. */
export const candidates = spot => [...wide(), ...ofBiome(spot.biome)].map(species).filter(fish => home(fish, spot));

/** Würfelt eine Art aus – `undefined`, wenn hier nichts lebt. */
export function pickFish(spot, sky, luck, baitId, random = Math.random) {
  const bait = BAITS[baitId], all = candidates(spot);
  for (const fish of all) if (random() < legendChance(fish, spot, sky, luck, bait)) return fish;
  const rest = all.filter(fish => fish.rarity < 4).map(fish => [fish, weight(fish, spot, sky, luck, bait)]);
  let roll = random() * rest.reduce((sum, [, w]) => sum + w, 0);
  if (roll <= 0) return undefined;
  for (const [fish, w] of rest) if ((roll -= w) < 0) return fish;
  return rest.at(-1)?.[0];
}

/** Länge in Zentimetern; ein perfekter Fang ist größer. */
export function rollSize(fish, perfect, random = Math.random) {
  let k = random() ** 1.7;
  if (perfect) k = Math.min(1, k + 0.12 + random() * 0.1);
  return clamp(Math.round(fish.low + (fish.high - fish.low) * k), fish.low, fish.high);
}

// ------------------------------------------------------------------------------------------- Ruten
/** Was eine Rute an einem Ort bringt: kürzere Wartezeit, größere Fangzone, Glück. `at`: { medium, dark, end, sea } */
const RODS = {
  iron: () => ({ zone: 0.1 }), gold: () => ({ luck: 2 }), dragon: () => ({ haste: 0.3, zone: 0.15, luck: 1 }),
  shadow: at => (at.dark ? { haste: 0.4, zone: 0.1, luck: 2 } : {}), glut: at => (at.medium === "L" ? { haste: 0.5, zone: 0.25, luck: 1 } : {}),
  star: at => ({ luck: 1, ...(at.end ? { haste: 0.5, zone: 0.25 } : {}) }),
  kraken: at => (at.medium === "W" ? { haste: at.sea ? 0.5 : 0.35, zone: at.sea ? 0.3 : 0.2, luck: at.sea ? 3 : 2 } : { haste: 0.2, zone: 0.1, luck: 2 }),
};
export function rodPower(id, at) {
  const name = /^kingdomsatwar:(\w+)_fishing_rod$/.exec(id)?.[1];
  return { haste: 0, zone: 0, luck: 0, ...(RODS[name]?.(at) ?? {}) };
}
/** Um wie viel größer die Fangzone im Drill ist (nie mehr als 60 %). */
export const zoneBonus = (luck, angler, rod, talent) => Math.min(0.6, Math.min(0.2, 0.05 * luck) + 0.1 * angler + rod + talent);
/** Köder, Rute, Verzauberung „Köder“ und Angelkunst: Jede kürzt, was die vorige übrig lässt. */
export const haste = (...parts) => 1 - parts.reduce((left, part) => left * (1 - part), 1);
