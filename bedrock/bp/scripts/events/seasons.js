// Die Jahreszeiten (wie Seasons in der Java-Mod): je acht Tage, von Vollmond zu Vollmond. Im Winter schneit es in gemäßigten Landschaften statt zu
// regnen, Seen und Flüsse frieren zu, und draußen wächst nur halb so viel; im Frühling taut es, und die Felder sprießen etwas schneller.
//
// Bedrock lässt es in einer Landschaft entweder regnen oder schneien. Darum hält der Winter den Regen des Spiels an und bringt seinen eigenen
// Schneefall: Flocken um jeden Spieler, dazu Schnee und Eis, die nach und nach liegen bleiben. Für alle Ereignisse zählt er als Regen (weather.js).
// Auch die Farbe des Laubs kann ein Addon zur Laufzeit nicht ändern – dafür fallen im Herbst rote, orange und goldene Blätter von den Bäumen, im
// Frühling Blüten.
import { BlockPermutation, BlockTypes, BlockVolume, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { particle } from "../core/fx.js";
import { playerBook } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, job, later } from "../core/time.js";
import { chance, rand, randInt } from "../core/vec.js";
import { DAYS, dayInSeason, season, SEASON_COLOR, seasonOf, SEASONS } from "./calendar.js";
import { DAY, day, time, wind } from "./clock.js";
import { cropIds, growth, setGrowth } from "./crops.js";
import { feat, memory, overworldPlayers, remember, titleAll } from "./frame.js";
import { biomeAt, crown, FROSTY, idAt, isAir, isFirm, isLeaves, isLoaded, isWater, openness, openSky, overworld, seasonal, temperatureAt } from "./land.js";
import { raining, realWeather, setSnowfall, snowfall } from "./weather.js";
import { fog } from "./veil.js";

/** Um so viel ändert sich die Temperatur gemäßigter Landschaften (unter 0,15 schneit es). */
const SHIFT = { spring: 0, summer: 0.1, autumn: -0.15, winter: -0.7 };
/** So lange schneit es zu Winterbeginn. */
export const FIRST_SNOW = 24000;
const own = () => memory("season", { last: "" });
const nameOf = name => t(`season.kingdomsatwar.${name}`);

/** Temperatur an dieser Stelle – mit der Jahreszeit. */
export const temperature = (biome, y, now = season()) => temperatureAt(biome, y) + (seasonal(biome) ? SHIFT[now] : 0);
const freezes = (biome, y, now) => temperature(biome, y, now) < FROSTY;

// ------------------------------------------------------------------------------------------- Der Lauf des Jahres
const seen = playerBook("kaw:seasons", () => ({ seen: [] }));
every(20, () => {
  const now = season();
  if (own().last !== now) {
    const first = !own().last;
    own().last = now;
    remember();
    if (!first) begin(now);
  }
  for (const player of overworldPlayers()) {
    const { seen: list } = seen.of(player);
    if (list.includes(now)) continue;
    list.push(now);
    seen.touch(player);
    if (list.length === SEASONS.length) feat(player, "adventure/four_seasons");
  }
}, "Jahreszeiten");

function begin(name) {
  titleAll([SEASON_COLOR[name], nameOf(name)], ["§7", t(`title.kingdomsatwar.season.${name}`)], { fadeIn: 20, stay: 60, fadeOut: 30 });
  emit("season", { phase: "start", season: name });
  if (name === "winter") {
    if (!snowfall()) startSnow(FIRST_SNOW, false);
  } else if (snowfall()) {
    // Tauwetter: Aus dem Schnee wird Regen
    const { left, thunder } = snowfall();
    setSnowfall();
    overworld().setWeather(thunder ? "Thunder" : "Rain", Math.max(200, left));
  }
}
/** „Herbst – Tag 3 von 8“ */
export const todayLine = (d = day()) => t("message.kingdomsatwar.season.day", nameOf(seasonOf(d)), dayInSeason(d) + 1, DAYS);
world.afterEvents.playerSpawn.subscribe(guard("Jahreszeiten", ({ player, initialSpawn }) => {
  if (initialSpawn) later(60, () => player.isValid && actionbar(player, SEASON_COLOR[season()], todayLine()), "Jahreszeit");
}));
/** Springt zum ersten Tag der nächsten solchen Jahreszeit; die Tageszeit bleibt. */
export function jumpTo(name) {
  let d = Math.floor(day() / DAYS) * DAYS;
  do d += DAYS; while (seasonOf(d) !== name);
  world.setAbsoluteTime(d * DAY + time());
  return d;
}

// ------------------------------------------------------------------------------------------- Schnee statt Regen
export function startSnow(ticks, thunder = false) {
  if (realWeather() !== "Clear") overworld().setWeather("Clear", ticks);
  setSnowfall({ left: ticks, thunder });
}
world.beforeEvents.weatherChange.subscribe(guard("Winterwetter", event => {
  if (season() !== "winter" || event.newWeather === "Clear") return;
  event.cancel = true;
  const ticks = event.duration > 0 ? event.duration : randInt(6000, 18000), thunder = event.newWeather === "Thunder";
  later(1, () => setSnowfall({ left: ticks, thunder }), "Winterwetter");
}));
every(20, () => {
  const snow = snowfall();
  if (!snow) {
    // Regen, der schon vor dem Winter begann
    if (season() === "winter" && realWeather() !== "Clear") startSnow(randInt(6000, 12000), realWeather() === "Thunder");
    return;
  }
  snow.left -= 20;
  if (snow.left <= 0) setSnowfall();
}, "Schneefall");

/** Flocken um jeden Spieler, der im Freien ist und wo es kalt genug ist. */
const snowy = new Set();
every(10, () => {
  const falling = !!snowfall();
  if (!falling && !snowy.size) return;
  for (const player of overworldPlayers()) {
    const eye = player.getHeadLocation(), biome = biomeAt(player.dimension, eye);
    const cold = falling && freezes(biome, eye.y), open = cold ? openness(player) : 0;
    if (!cold || open < 0.12) {
      if (snowy.delete(player.id)) fog(player, "snowfall");
      continue;
    }
    snowy.add(player.id);
    fog(player, "snowfall", open > 0.4 ? "snowfall" : undefined, 8);
    const angle = wind(), breeze = snowfall().thunder ? 0.09 : 0.025;
    particle(player, "kingdomsatwar:snowfall", { x: eye.x - Math.cos(angle) * 2, y: eye.y + 7, z: eye.z - Math.sin(angle) * 2 }, { count: Math.round(26 + 24 * open), motion: { x: Math.cos(angle) * breeze, y: -0.14, z: Math.sin(angle) * breeze } });
  }
}, "Schneefall: Flocken");
world.afterEvents.playerLeave.subscribe(({ playerId }) => snowy.delete(playerId));

/** Hier liegt kein Schnee: Halbes, Schmales, Eis, Felder. */
const BARE = /_slab|stairs|_fence|_wall|farmland|grass_path|glass|door|chest|bed$|lantern|anvil|campfire|ice$|cactus|hopper|cauldron|composter|lectern|skull|head$|_pot|^kingdomsatwar:/;
const OWN = new Set(["kingdomsatwar:frozen_soil", "kingdomsatwar:rime_stone", "kingdomsatwar:burnt_soil", "kingdomsatwar:peat"]);
/** Brennt hier in der Nähe ein Licht, an dem Schnee schmilzt? (Am Tag verrät das Spiel das Licht der Fackeln nicht, darum nach den Blöcken.) */
const WARM = /torch$|lantern$|campfire$|glowstone|shroomlight|^minecraft:lit_|lava$|:fire$|soul_fire$|beacon$|end_rod$|froglight$|:magma$|jack_o|brazier|_lamp$/;
let lights;
function warm(dimension, { x, y, z }) {
  lights ??= BlockTypes.getAll().map(type => type.id).filter(id => WARM.test(id));
  try {
    return dimension.containsBlock(new BlockVolume({ x: x - 3, y: y - 2, z: z - 3 }, { x: x + 3, y: y + 3, z: z + 3 }), { includeTypes: lights }, true);
  } catch {
    return true;
  }
}
let layer;
/** Eine Stelle im Winter: Schnee bleibt liegen (`fall`: es schneit gerade), Wasser gefriert. Gibt zurück, was geschah. */
export function settle(dimension, x, z, { fall = true, now = season(), biome } = {}) {
  const top = crown(dimension, x, z);
  if (!top) return undefined;
  const at = { x: top.x, y: top.y + 1, z: top.z }, place = biome ?? biomeAt(dimension, at);
  if (!seasonal(place) || !freezes(place, at.y, now)) return undefined;
  if (isWater(top.typeId)) {
    if (top.permutation.getState("liquid_depth") !== 0 || warm(dimension, at)) return undefined;
    dimension.setBlockType(top.location, "minecraft:ice");
    return "ice";
  }
  const { typeId } = top;
  if (!fall || !(isLeaves(typeId) || (isFirm(top) && (!BARE.test(typeId) || OWN.has(typeId)))) || !isAir(idAt(dimension, at)) || warm(dimension, at)) return undefined;
  layer ??= BlockPermutation.resolve("minecraft:snow_layer", { height: 0 });
  dimension.setBlockPermutation(at, layer);
  return "snow";
}
/** Tauwetter an dieser Stelle: Schnee schmilzt Schicht um Schicht, Eis wird wieder Wasser. */
export function thaw(dimension, x, z, { now = season(), biome } = {}) {
  const top = crown(dimension, x, z);
  if (!top) return undefined;
  const snow = top.typeId === "minecraft:snow_layer", ice = top.typeId === "minecraft:ice";
  if (!snow && !ice) return undefined;
  const place = biome ?? biomeAt(dimension, top.location);
  if (!seasonal(place) || freezes(place, top.y, now)) return undefined;
  if (ice) dimension.setBlockType(top.location, "minecraft:water");
  else {
    const height = top.permutation.getState("height") ?? 0;
    if (height > 0) top.setPermutation(top.permutation.withState("height", height - 1));
    else dimension.setBlockType(top.location, "minecraft:air");
  }
  return snow ? "snow" : "ice";
}
const around = (player, reach) => [Math.floor(player.location.x) + randInt(-reach, reach), Math.floor(player.location.z) + randInt(-reach, reach)];
every(2, () => {
  const now = season(), winter = now === "winter", fall = raining();
  if (!winter && !(fall && now === "autumn")) return;
  const dimension = overworld();
  for (const player of overworldPlayers()) {
    // nah beim Spieler etwas dichter: Dort sieht man es liegen bleiben
    for (const reach of [72, 72, 72, 20]) {
      const [x, z] = around(player, reach);
      if (isLoaded(dimension, x, z)) settle(dimension, x, z, { fall, now });
    }
  }
}, "Schnee und Eis");
every(10, () => {
  const now = season();
  if (now === "winter") return;
  const dimension = overworld();
  for (const player of overworldPlayers()) {
    if (player.getGameMode() === "Spectator") continue;
    for (let i = 0; i < 8; i++) {
      const [x, z] = around(player, 80);
      if (isLoaded(dimension, x, z)) thaw(dimension, x, z, { now });
    }
  }
}, "Tauwetter");

// ------------------------------------------------------------------------------------------- Die Felder
/** Reife beim letzten Nachsehen: „x,y,z“ -> Stufe */
let ripeness = new Map();
/** Im Winter wächst draußen nur die Hälfte (jeder zweite Schritt wird zurückgenommen), im Frühling ab und zu ein Schritt mehr. */
export function* tend(dimension, places, now) {
  const next = new Map(), done = new Set();
  for (const { x, y, z } of places) {
    for (let cx = Math.floor((x - 40) / 16); cx <= Math.floor((x + 40) / 16); cx++) {
      for (let cz = Math.floor((z - 40) / 16); cz <= Math.floor((z + 40) / 16); cz++) {
        const chunk = `${cx},${cz},${Math.floor(y / 24)}`;
        if (done.has(chunk) || !isLoaded(dimension, cx * 16, cz * 16)) continue;
        done.add(chunk);
        yield;
        const low = Math.max(dimension.heightRange.min, Math.floor(y) - 16), high = Math.min(dimension.heightRange.max - 1, Math.floor(y) + 24);
        for (const block of cropsIn(dimension, { x: cx * 16, y: low, z: cz * 16 }, { x: cx * 16 + 15, y: high, z: cz * 16 + 15 })) {
          const at = block.location, key = `${at.x},${at.y},${at.z}`;
          let stage = growth(block);
          const before = ripeness.get(key);
          if (seasonal(biomeAt(dimension, at))) {
            if (now === "winter" && before !== undefined && stage > before && chance(0.5) && openSky(dimension, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 })) {
              if (setGrowth(block, stage - 1)) stage--;
            } else if (now === "spring" && chance(0.006) && setGrowth(block, stage + 1)) stage++;
          }
          next.set(key, stage);
        }
      }
    }
  }
  ripeness = next;
}
function cropsIn(dimension, from, to) {
  try {
    const found = dimension.getBlocks(new BlockVolume(from, to), { includeTypes: cropIds() }, true);
    return [...found.getBlockLocationIterator()].map(at => dimension.getBlock(at)).filter(Boolean);
  } catch {
    return [];
  }
}
every(600, () => {
  const now = season();
  if (now === "winter" || now === "spring") job(tend(overworld(), overworldPlayers().map(player => player.location), now), "Felder");
  else ripeness.clear();
}, "Felder");

// ------------------------------------------------------------------------------------------- Laub und Blüten
/** Herbstlaub: je Landschaft rot, orange oder golden; Birken immer golden. */
const AUTUMN = [0xd8401e, 0xeb7f1f, 0xe5b12a], BIRCH = 0xf0c030;
const hue = biome => [...biome].reduce((sum, c) => (sum * 31 + c.charCodeAt(0)) | 0, 7);
every(8, () => {
  const now = season(), turn = dayInSeason(day());
  if (now === "summer" || (now === "winter" && turn > 2) || raining()) return;
  const dimension = overworld();
  for (const player of overworldPlayers()) {
    if (openness(player) < 0.3) continue;
    const look = player.getViewDirection();
    for (let i = 0; i < 3; i++) {
      const x = Math.floor(player.location.x + look.x * 7 + rand(-9, 9)), z = Math.floor(player.location.z + look.z * 7 + rand(-9, 9));
      const top = crown(dimension, x, z);
      if (!top || !isLeaves(top.typeId) || /spruce|jungle|mangrove|_cherry|cherry_/.test(top.typeId) || !seasonal(biomeAt(dimension, top.location))) continue;
      // unter die Krone
      let y = top.y;
      while (y > top.y - 6 && isLeaves(idAt(dimension, { x, y: y - 1, z }))) y--;
      if (now === "spring") {
        if (chance(0.35)) particle(player, "cherry_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) });
      } else particle(player, "tinted_leaves", { x: x + rand(0, 1), y: y - 0.1, z: z + rand(0, 1) },
        { count: now === "autumn" ? 2 : 1, spread: 0.3, color: now === "winter" ? 0x8a6a48 : /birch/.test(top.typeId) ? BIRCH : AUTUMN[Math.abs(hue(biomeAt(dimension, top.location))) % 3] });
    }
  }
}, "Laub");
