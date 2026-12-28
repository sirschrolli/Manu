// Vulkanausbrüche (wie Volcanoes in der Java-Mod): Ein Vulkan bricht im Schnitt jeden fünften Tag aus, zu einer Stunde, die Samen, Ort und Tag
// bestimmen – aber nur, wenn jemand in der Nähe ist. Zwei Minuten lang: Erst grollt der Berg und die Erde bebt, dann speit er Feuer, Lavabomben
// fliegen in hohem Bogen, Asche fällt; am Ende verstummt er, und unter der Asche blüht das Land.
import { system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { t, tell } from "../core/text.js";
import { every } from "../core/time.js";
import { chance, dist, rand, randInt } from "../core/vec.js";
import { sprinkle } from "./ash.js";
import { day, eruptionTime, time } from "./clock.js";
import { launch } from "./flight.js";
import { feat, narrate, once, overworldPlayers, titleFor } from "./frame.js";
import { idAt, isAir, isGround, isLoaded, isWater, overworld, surface } from "./land.js";
import { near } from "./places.js";
import { fog, shake, veil } from "./veil.js";

export const RUMBLE = 400, ERUPT = 1600, CALM = 400, DURATION = RUMBLE + ERUPT + CALM;
const BOMB_MIN = 10, BOMB_MAX = 40, ASH_RADIUS = 60, HEARD = 160, SHAKE = 96;
/** Der Kraterboden liegt so hoch über dem Fuß des Bergs. */
const CRATER = 23;

/** Die Krater in der Nähe der Spieler: „x,y,z“ -> { x, y, z } */
const known = new Map();
/** Was gerade geschieht: Schlüssel -> { phase, witnesses } */
const active = new Map();
let forced;
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;

every(200, () => {
  known.clear();
  for (const player of overworldPlayers()) {
    for (const place of near(player.dimension, player.location, HEARD, "volcano")) known.set(keyOf({ x: place.x, y: place.y + CRATER, z: place.z }), { x: place.x, y: place.y + CRATER, z: place.z });
  }
}, "Vulkane suchen");

/** Lässt den Vulkan mit diesem Krater jetzt ausbrechen (`phase`: gleich bei diesem Schritt). */
export function callEruption(crater, phase = 0) {
  forced = { crater, key: keyOf(crater), from: system.currentTick - phase };
}
/** Der nächste Krater, den man hier kennt. */
export const nearestCrater = at => [...known.values()].sort((a, b) => dist(a, at) - dist(b, at))[0];
export const eruptions = () => [...active.keys()];

/** Wie weit der Ausbruch ist (Ticks seit Beginn) – oder −1. */
function phaseOf(crater, key) {
  if (forced?.key === key) {
    const age = system.currentTick - forced.from;
    if (age < DURATION) return age;
    forced = undefined;
  }
  const start = eruptionTime(crater, day()), now = time();
  return start >= 0 && now >= start && now < start + DURATION ? now - start : -1;
}

every(2, () => {
  const craters = forced ? [...known.values(), forced.crater] : known.values();
  for (const crater of craters) {
    const key = keyOf(crater), phase = phaseOf(crater, key), running = active.get(key);
    if (phase < 0) {
      if (running) finish(crater, key, running);
      continue;
    }
    // steht die Uhr, steht auch der Ausbruch
    if (running?.phase === phase) continue;
    const state = running ?? { witnesses: new Set(), told: "", smoky: new Set() };
    state.phase = phase;
    active.set(key, state);
    erupt(crater, phase, state);
  }
  // Ist niemand mehr in der Nähe, sieht auch niemand mehr nach dem Berg: Wer in seiner Asche stand, wird sie trotzdem los
  for (const [key, state] of active) if (state.smoky.size && !known.has(key) && forced?.key !== key) clear(state);
}, "Vulkane");

const say = (state, what, at) => state.told !== what && (state.told = what) && once(`volcano:${what}:${keyOf(at)}`, forced ? forced.from : day());

function quake(players, top, strength) {
  for (const player of players) {
    const far = dist(player.location, top);
    if (far < SHAKE) shake(player, strength * (1 - far / SHAKE), 1.2);
  }
}
/** Rauch, der als Säule aufsteigt. */
function plume(dimension, top, count, spread, rise) {
  for (let i = 0; i < count; i++) {
    particle(dimension, "campfire_signal_smoke", { x: top.x + rand(-spread, spread), y: top.y + rand(0, 1), z: top.z + rand(-spread, spread) }, { motion: { x: rand(-0.01, 0.01), y: rise * rand(0.8, 1.2), z: rand(-0.01, 0.01) } });
  }
}

export function erupt(crater, phase, state) {
  const dimension = overworld(), top = { x: crater.x + 0.5, y: crater.y + 1.5, z: crater.z + 0.5 };
  const players = overworldPlayers().filter(player => dist(player.location, top) < HEARD);
  if (!players.length) return clear(state);
  if (phase < RUMBLE) {
    if (say(state, "rumble", crater)) {
      for (const player of players) tell(player, "§6", t("message.kingdomsatwar.volcano.rumble"));
      narrate(players, "eruption");                                                   // „… Lauf!“: solange noch Zeit dazu ist
      emit("eruption", { phase: "rumble", crater, players });
    }
    if (phase % 40 < 2) {
      sound(dimension, "AMBIENT_BASALT_DELTAS_MOOD", top, { volume: 6, pitch: 0.5 });
      quake(players, top, 0.35);
    }
    if (phase % 4 < 2) particle(dimension, "large_smoke", top, { count: 6, spread: { x: 1.8, y: 0.6, z: 1.8 }, speed: 0.04 });
    if (phase % 4 < 2) plume(dimension, top, 1, 1.5, 0.06);
    return;
  }
  if (phase < RUMBLE + ERUPT) {
    if (say(state, "erupt", crater)) {
      for (const player of players) titleFor(player, ["§c§l", t("title.kingdomsatwar.volcano")], ["§6", t("title.kingdomsatwar.volcano.subtitle")], { fadeIn: 10, stay: 60, fadeOut: 30 });
      sound(dimension, "GENERIC_EXPLODE", top, { volume: 10, pitch: 0.45 });
      quake(players, top, 1);
      emit("eruption", { phase: "start", crater, players: [] });
    }
    for (const player of players) state.witnesses.add(player.id);
    const peak = 1 - Math.abs((phase - RUMBLE) / ERUPT - 0.4) * 1.4;
    // die Fontäne und die Rauchsäule
    if (phase % 4 < 2) {
      particle(dimension, "lava", { ...top, y: top.y + 0.5 }, { count: 10, spread: { x: 1.6, y: 1.2, z: 1.6 } });
      for (let i = 0; i < 4; i++) particle(dimension, "flame", { x: top.x + rand(-1.2, 1.2), y: top.y + 0.3, z: top.z + rand(-1.2, 1.2) }, { count: 3, spread: 0.3, motion: { x: rand(-0.06, 0.06), y: rand(0.35, 0.6), z: rand(-0.06, 0.06) } });
      particle(dimension, "large_smoke", { ...top, y: top.y + 2 }, { count: 10, spread: { x: 2.2, y: 1.5, z: 2.2 }, speed: 0.12 });
      plume(dimension, top, 3, 2.2, 0.13);
      for (let i = 0; i < 5; i++) ash(dimension, crater);
      const deep = player => player.dimension.id === dimension.id && Math.hypot(player.location.x - top.x, player.location.z - top.z) < ASH_RADIUS + 16;
      clear(state, deep);
      for (const player of players.filter(deep)) {
        fog(player, "volcano", "ash", 35);
        veil(player, "volcano", "asche", 15);
        state.smoky.add(player.id);
        const { x, y, z } = player.location;
        particle(player, "ash", { x, y: y + 5, z }, { mere: true, count: 26, spread: { x: 9, y: 4, z: 9 } });
        particle(player, "white_ash", { x, y: y + 4, z }, { mere: true, count: 10, spread: { x: 8, y: 4, z: 8 } });
      }
    }
    if (phase % 40 < 2) {
      sound(dimension, "AMBIENT_BASALT_DELTAS_ADDITIONS", top, { volume: 6, pitch: 0.6 });
      sound(dimension, "LAVA_AMBIENT", top, { volume: 6, pitch: 0.5 });
      quake(players, top, 0.5 + 0.3 * Math.max(0, peak));
    }
    // jede halbe Sekunde eine Lavabombe, auf dem Höhepunkt zwei
    if (phase % 10 < 2) for (let i = peak > 0.6 && chance(0.5) ? 2 : 1; i > 0; i--) bomb(dimension, crater);
    return;
  }
  clear(state);
  if (phase % 4 < 2) {
    particle(dimension, "large_smoke", { ...top, y: top.y + 1 }, { count: 4, spread: { x: 1.6, y: 1, z: 1.6 }, speed: 0.06 });
    plume(dimension, top, 1, 1.8, 0.08);
  }
}

/** Nimmt jedem die Asche, der in ihr stand – mit `still` nur denen, für die das nicht mehr gilt. Auch wer inzwischen starb, weit fort oder in einer anderen Welt ist, wird sie los. */
function clear(state, still) {
  for (const player of state.smoky.size ? everyone() : []) {
    if (!state.smoky.has(player.id) || still?.(player)) continue;
    state.smoky.delete(player.id);
    fog(player, "volcano");
    veil(player, "volcano");
  }
  if (!still) state.smoky.clear();
}
function finish(crater, key, state) {
  active.delete(key);
  clear(state);
  if (state.phase < RUMBLE) return;
  const players = overworldPlayers().filter(player => dist(player.location, crater) < HEARD);
  for (const player of players) {
    tell(player, "§a", t("message.kingdomsatwar.volcano.calm"));
    if (state.witnesses.has(player.id) && alive(player)) feat(player, "adventure/eruption");
  }
  emit("eruption", { phase: "end", crater, players });
}

/** Ein Hauch Asche irgendwo um den Berg. */
function ash(dimension, crater) {
  const angle = rand(0, Math.PI * 2), far = 8 + Math.sqrt(Math.random()) * (ASH_RADIUS - 8);
  const x = Math.floor(crater.x + 0.5 + Math.cos(angle) * far), z = Math.floor(crater.z + 0.5 + Math.sin(angle) * far);
  if (isLoaded(dimension, x, z)) sprinkle(dimension, x, z);
}

/** Eine Lavabombe aus dem Krater auf einen Fleck zehn bis vierzig Blöcke entfernt. */
export function bomb(dimension, crater, target) {
  if (!target) {
    const angle = rand(0, Math.PI * 2), far = rand(BOMB_MIN, BOMB_MAX);
    const x = Math.floor(crater.x + 0.5 + Math.cos(angle) * far), z = Math.floor(crater.z + 0.5 + Math.sin(angle) * far);
    const land = isLoaded(dimension, x, z) ? surface(dimension, x, z) : undefined;
    if (!land) return undefined;
    target = { x, y: land.y, z };
  }
  const from = { x: crater.x + 0.5, y: crater.y + 2, z: crater.z + 0.5 }, to = { x: target.x + 0.5, y: target.y, z: target.z + 0.5 };
  const far = Math.hypot(to.x - from.x, to.z - from.z), apex = 14 + far * 0.45 + rand(0, 6), ticks = 34 + Math.floor(far * 0.9) + randInt(0, 7);
  const at = age => {
    const f = Math.min(1, age / ticks);
    return { x: from.x + (to.x - from.x) * f, y: from.y + (to.y - from.y) * f + 4 * apex * f * (1 - f), z: from.z + (to.z - from.z) * f };
  };
  let rock;
  try {
    rock = dimension.spawnEntity("kingdomsatwar:lava_bomb", from);
  } catch {
    return undefined;
  }
  if (chance(0.33)) sound(dimension, "FIRECHARGE_USE", from, { volume: 4, pitch: 0.5 });
  launch(rock, {
    ticks, at,
    trail(here, age) {
      particle(dimension, "flame", { ...here, y: here.y + 0.45 }, { count: 3, spread: 0.2 });
      if (age % 3 === 0) particle(dimension, "large_smoke", { ...here, y: here.y + 0.45 }, { count: 2, spread: 0.15, speed: 0.01 });
      if (age % 6 === 0) particle(dimension, "lava", { ...here, y: here.y + 0.45 });
    },
    land() {
      if (rock.isValid) rock.remove();
      crash(dimension, target);
    },
  });
  return ticks;
}

const BARE = new Set(["kingdomsatwar:ash_block", "kingdomsatwar:cinder_soil", "kingdomsatwar:volcanic_rock", "kingdomsatwar:cobbled_volcanic_rock", "minecraft:basalt", "minecraft:blackstone"]);
/** Der Aufschlag: Im Wasser zischt sie nur; sonst birst sie, der Boden glüht nach, und auf kahlem Gestein brennt es kurz. */
export function crash(dimension, target) {
  const at = { x: target.x + 0.5, y: target.y, z: target.z + 0.5 };
  if (isWater(idAt(dimension, target)) || isWater(idAt(dimension, { ...target, y: target.y - 1 }))) {
    sound(dimension, "LAVA_EXTINGUISH", at, { volume: 2, pitch: 0.8 });
    particle(dimension, "cloud", { ...at, y: at.y + 0.5 }, { count: 16, spread: { x: 0.6, y: 0.4, z: 0.6 }, speed: 0.02 });
    return;
  }
  try {
    dimension.createExplosion({ ...at, y: at.y + 0.3 }, 1.6, { breaksBlocks: false, causesFire: false });
  } catch {
    return;
  }
  sound(dimension, "LAVA_POP", at, { volume: 2, pitch: 0.7 });
  particle(dimension, "lava", { ...at, y: at.y + 0.4 }, { count: 14, spread: { x: 0.6, y: 0.3, z: 0.6 } });
  particle(dimension, "flame", { ...at, y: at.y + 0.4 }, { count: 18, spread: { x: 0.8, y: 0.4, z: 0.8 }, speed: 0.04 });
  particle(dimension, "large_smoke", { ...at, y: at.y + 0.6 }, { count: 10, spread: { x: 0.7, y: 0.4, z: 0.7 }, speed: 0.02 });
  const ground = { ...target, y: target.y - 1 }, id = idAt(dimension, ground);
  if (isGround(id) && !/ash_layer|fresh_ash|snow_layer/.test(id)) dimension.setBlockType(ground, chance(0.25) ? "minecraft:magma" : "kingdomsatwar:glowing_volcanic_rock");
  for (let i = 0; i < 7; i++) {
    const spot = { x: target.x + randInt(-2, 2), y: target.y + randInt(-1, 1), z: target.z + randInt(-2, 2) };
    if (chance(0.55) && isAir(idAt(dimension, spot)) && BARE.has(idAt(dimension, { ...spot, y: spot.y - 1 }))) dimension.setBlockType(spot, "minecraft:fire");
  }
}
kind("kingdomsatwar:lava_bomb", { load: rock => rock.remove() });
