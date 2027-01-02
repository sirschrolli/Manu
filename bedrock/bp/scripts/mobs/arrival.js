// Wenn ein Wesen von selbst erscheint: Passt es hierher? Wo und wie oft, sagen die Regeln in spawn_rules/ (tools/kaw/spawns.py). Was sie nicht fragen
// können – Mond, Lavasee, wie viele es ringsum schon gibt –, steht in data/spawns.js und wird hier nachgesehen; wer nicht passt, geht, bevor ihn
// jemand sieht. Dazu die Gestalt der Wesen, bei denen sie nicht schon im Verhalten steht (tools/kaw/minds): Räuber, Zentauren, Feen, Quallen.
//
//   onArrival("kingdomsatwar:mire_shambler", wesen => …)      läuft, wenn eins von selbst erschienen ist und bleiben darf
import { world } from "@minecraft/server";
import { CHECKS, LANDS } from "../data/spawns.js";
import { LOOKS } from "../data/looks.js";
import { look, short } from "../core/body.js";
import { ask } from "../core/bus.js";
import { kind } from "../core/kinds.js";
import { fullMoon } from "../core/sky.js";
import { guard, later } from "../core/time.js";
import { turnedAway } from "./lamplight.js";

const NATURAL = "kingdomsatwar:natural";
const WIDE = 256;
const greeters = new Map();
export function onArrival(id, fn) {
  if (!greeters.has(id)) greeters.set(id, []);
  greeters.get(id).push(fn);
}
/** Für Wesen, die ein Script anstelle der Natur gesetzt hat. */
export function arrived(entity) {
  for (const fn of greeters.get(entity.typeId) ?? []) guard("Ankunft", fn)(entity);
}

/** Wie viele wilde seiner Art sind im Umkreis (es selbst nicht mitgezählt)? Eine zahme Mimik an jemandes Seite hält keine wilde fern. */
const others = (entity, radius) => entity.dimension.getEntities({ type: entity.typeId, location: entity.location, maxDistance: radius }).filter(e => e.id !== entity.id && !e.hasComponent("minecraft:is_tamed")).length;

function blocks(entity, reach, from, to, test) {
  const { x, y, z } = entity.location;
  let count = 0;
  for (let dy = from; dy <= to; dy++) {
    for (let dx = -reach; dx <= reach; dx++) {
      for (let dz = -reach; dz <= reach; dz++) if (test(entity.dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz })?.typeId ?? "")) count++;
    }
  }
  return count;
}

/** Jede Prüfung sagt, ob das Wesen bleiben darf. */
const TESTS = {
  chance: (entity, share) => Math.random() < share,
  alone: (entity, radius) => others(entity, radius) < 1,
  wide: (entity, most) => others(entity, WIDE) < most,
  moon: (entity, share) => fullMoon() || Math.random() < share,
  lava: (entity, least) => blocks(entity, 4, 0, 0, id => id.includes("lava")) >= least,
  water: (entity, reach) => blocks(entity, reach, -1, 0, id => id.includes("water")) > 0,
  outer: entity => entity.dimension.id !== "minecraft:the_end" || Math.hypot(entity.location.x, entity.location.z) > 700,
};
export const fits = entity => Object.entries(CHECKS[entity.typeId] ?? {}).every(([name, value]) => TESTS[name](entity, value));

world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Ankunft", ({ entity }) => {
  if (!entity.isValid) return;
  later(1, () => {
    if (!entity.isValid) return;
    if (!fits(entity) || turnedAway(entity)) return void entity.remove();
    arrived(entity);
  }, "Ankunft");
}), { eventTypes: [NATURAL] });

// ------------------------------------------------------------------------------------------------ Gestalt
const biomeOf = entity => {
  try {
    const biome = entity.dimension.getBiome(entity.location);
    return { id: biome.id.split(":")[1], has: tag => biome.getTags().includes(tag) };
  } catch {
    return { id: "", has: () => false };
  }
};
/** Welche Gegend der eigenen Welten? */
const landOf = ({ dimension, location: at }) => ask("land", { dimension: dimension.id, x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) });
/** In unseren Welten sagt nur das Script, wer umgeht (realms.js, nach LANDS). Die Regel der Leuchttintenfische fragt aber nach keinem Biom: Sie kämen auch ins Wasser der
 *  Dungeons. (Von selbst erscheint niemand neben einem Spieler – wer dort auftaucht, kam aus einem Ei.) */
const SQUID = "minecraft:glow_squid";
kind(SQUID, {
  spawn(entity, cause) {
    if (cause !== "Spawned" || !entity.dimension.id.startsWith("kingdomsatwar:") || Object.values(LANDS[landOf(entity)] ?? {}).flat().some(([id]) => id === SQUID)) return;
    if (!entity.dimension.getPlayers({ location: entity.location, maxDistance: 20 }).length) entity.remove();
  },
});
/** Ein Rudel sieht gleich aus: Der Zufall hängt an der Gegend und der Minute, nicht am Tier. */
function herd(entity) {
  const { x, z } = entity.location, n = Math.sin(Math.floor(x / 16) * 127.1 + Math.floor(z / 16) * 311.7 + Math.floor(Date.now() / 60000) * 74.7) * 43758.5453;
  return n - Math.floor(n);
}
const weighted = (weights, roll = Math.random()) => {
  let left = roll * weights.reduce((a, b) => a + b, 0);
  return Math.max(0, weights.findIndex(w => (left -= w) < 0));
};
/** Art -> welche Gestalt (Nummer oder Name) sie hier hat, mit den Gewichten der Java-Mod. */
const SHAPES = {
  glow_jellyfish: (e, b) => weighted(b.has("warm") || b.has("lukewarm") ? [15, 50, 35] : b.has("cold") || b.has("frozen") ? [8, 2] : [6, 2, 2], herd(e)),
  bandit: () => weighted([1, 1, 1]),
  bandit_archer: () => weighted([1, 1, 1]),
  pirate: () => weighted([1, 1, 1]),
  centaur: () => weighted([1, 1, 1, 1, 1]),
  // Feen tragen die Farben ihrer Gegend
  fairy: e => weighted({ fae_meadows: [1, 0, 1, 0], glimmerwood: [1, 1, 0, 0], fae_mushroom_grove: [1, 0, 0, 3], moonlit_lakes: [0, 3, 0, 1] }[landOf(e)] ?? [1, 1, 1, 1]),
};
kind(Object.keys(SHAPES).filter(name => LOOKS[name]).map(name => `kingdomsatwar:${name}`), {
  spawn: guard("Gestalt", (entity, cause) => {
    // Junge haben die Gestalt ihrer Eltern, und was ein anderer schon gewählt hat, bleibt
    if (cause !== "Spawned" || entity.getProperty("kingdomsatwar:look")) return;
    look(entity, SHAPES[short(entity)](entity, biomeOf(entity)));
  }),
});
