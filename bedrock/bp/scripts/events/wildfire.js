// Waldbrände (wie ForestFires und WildfireBlock in der Java-Mod): Etwa jeder vierte Sommertag ist ein Hitzetag. Morgens ist die Luft heiß und
// trocken, am Nachmittag grollt Donner aus wolkenlosem Himmel, und trifft ein Blitz einen Baum, kann er einen Brand entfachen: Das Waldfeuer frisst
// sich durch Laub, Stämme und Unterholz, höchstens 28 Blöcke weit und sechs Minuten lang, nie in die Nähe von Gebautem. Regen und Wasser löschen es,
// ausschlagen kann man es auch. Danach liegt Brandboden da, auf dem Weidenröschen blühen, bis wieder Gras wächst.
import { BlockPermutation, BlockTypes, BlockVolume, world } from "@minecraft/server";
import { PACE } from "../blocks/growth.js";
import { emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { hurt } from "../core/combat.js";
import { block } from "../core/components.js";
import { particle } from "../core/fx.js";
import { book, playerBook } from "../core/store.js";
import { actionbar, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { chance, dist, rand, randInt } from "../core/vec.js";
import { seasonOf } from "./calendar.js";
import { day, heatRoll, time } from "./clock.js";
import { feat, once, overworldPlayers, tellAll } from "./frame.js";
import { biomeAt, blockAt, crown, idAt, isAir, isBuilt, isFirm, isLeaves, isLoaded, isLog, isPlant, isWater, openSky, overworld, wildLeaves } from "./land.js";
import { lightning } from "./signs.js";
import { raining } from "./weather.js";

const FIRE = "kingdomsatwar:wildfire", SOIL = "kingdomsatwar:burnt_soil", CHARRED = "kingdomsatwar:charred_log";
export const RADIUS = 28, DURATION = 7200;
const WARN = 1000, STORM_START = 8000, STORM_END = 9200, SPACING = 96, SHELTER = 4, HELD_WATCH = 20;
/** So viele Flammen zugleich verträgt auch ein kleiner Server. */
const MOST = 220;
export const odds = { strike: 1 / 8, ignite: 0.35 };

/** Die Brände: { x, y, z, start (Spielzeit) } */
const state = book("kaw:wildfire", () => ({ blazes: [], storm: 0 }));
export const blazes = () => state.data.blazes;
/** Alle Flammen, die gerade lodern: „x,y,z“ -> Ort */
const active = new Map();
export const flames = () => active.size;
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;
const put = (dimension, at, id, states) => dimension.setBlockPermutation(at, BlockPermutation.resolve(id, states));

// ------------------------------------------------------------------------------------------- Was brennt
const DIRS = [[0, 1, 0], [0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]];
const beside = ({ x, y, z }, [dx, dy, dz]) => ({ x: x + dx, y: y + dy, z: z + dz });
const EARTH = new Set(["minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:dirt_with_roots", "minecraft:podzol", "minecraft:moss_block"]);
/** Woran eine Flamme züngelt: Laub, Stämme, Unterholz. */
const burnable = b => !!b && (isLog(b.typeId) || isPlant(b.typeId) || (isLeaves(b.typeId) && wildLeaves(b)));
const weightOf = b => (isLeaves(b.typeId) ? 3 : isPlant(b.typeId) ? 2 : 1);

/** Gehört dieser Stamm zu einem gewachsenen Baum? Unter ihm liegt Erde, oder gleich daneben hängt Laub. */
function trunk(dimension, at) {
  for (let dy = 1; dy <= 16; dy++) {
    const id = idAt(dimension, { ...at, y: at.y - dy });
    if (isLog(id) || id === CHARRED) continue;
    if (EARTH.has(id) || id === SOIL) return true;
    break;
  }
  return DIRS.some(dir => {
    const b = blockAt(dimension, beside(at, dir));
    return b && isLeaves(b.typeId) && wildLeaves(b);
  });
}
/** Frisst das Feuer das hier? Nie in der Nähe von Gebautem. */
const fuel = (dimension, at, b) => burnable(b) && (!isLog(b.typeId) || trunk(dimension, at)) && !sheltered(dimension, at);

let built;
/** Würfel von vier Blöcken -> ist Gebautes in der Nähe? Wird jede halbe Minute vergessen. */
const shelters = new Map();
every(600, () => shelters.clear(), "Waldbrand: Gebautes");
export const forgetShelter = () => shelters.clear();
export function sheltered(dimension, at) {
  const cell = [at.x >> 2, at.y >> 2, at.z >> 2], key = cell.join();
  let found = shelters.get(key);
  if (found === undefined) {
    built ??= BlockTypes.getAll().map(type => type.id).filter(isBuilt);
    const low = { x: cell[0] * 4 - SHELTER, y: cell[1] * 4 - SHELTER, z: cell[2] * 4 - SHELTER };
    try {
      found = dimension.containsBlock(new BlockVolume(low, { x: low.x + 11, y: low.y + 11, z: low.z + 11 }), { includeTypes: built }, true);
    } catch {
      found = true;
    }
    shelters.set(key, found);
  }
  return found;
}

const spreading = blaze => gameTime() - blaze.start < DURATION;
const covers = (blaze, at) => (at.x - blaze.x) ** 2 + (at.z - blaze.z) ** 2 <= RADIUS * RADIUS && Math.abs(at.y - blaze.y) <= 40;
const covered = at => blazes().some(blaze => spreading(blaze) && covers(blaze, at));

// ------------------------------------------------------------------------------------------- Eine Flamme
/** Wie die Flamme hier aussieht – oder nichts, wenn sie hier nicht hält: am Boden oder an den Seiten, wo etwas brennt. */
function shapeAt(dimension, at, age) {
  const below = blockAt(dimension, { ...at, y: at.y - 1 });
  const states = { "kaw:age": Math.min(15, age), "kaw:north": false, "kaw:east": false, "kaw:south": false, "kaw:west": false, "kaw:up": false };
  if (isFirm(below) || burnable(below)) return states;
  let holds = false;
  for (const [name, dir] of [["north", [0, 0, -1]], ["east", [1, 0, 0]], ["south", [0, 0, 1]], ["west", [-1, 0, 0]], ["up", [0, 1, 0]]]) {
    if (burnable(blockAt(dimension, beside(at, dir)))) holds = states[`kaw:${name}`] = true;
  }
  return holds ? states : undefined;
}
function light(dimension, at, age) {
  const states = active.size < MOST || age === 0 ? shapeAt(dimension, at, age) : undefined;
  if (!states) return false;
  put(dimension, at, FIRE, states);
  active.set(keyOf(at), at);
  return true;
}
function out(dimension, at) {
  active.delete(keyOf(at));
  put(dimension, at, "minecraft:air");
}
/** Der Boden verbrennt: Gras, Erde und Moos unter offenem Himmel werden zu Brandboden. */
export function scorch(dimension, at) {
  if (!EARTH.has(idAt(dimension, at)) || sheltered(dimension, at)) return;
  const above = idAt(dimension, { ...at, y: at.y + 1 });
  if (isAir(above) || above === FIRE || isPlant(above)) put(dimension, at, SOIL);
}

/** Fällt der Regen hierher oder gleich daneben? */
const nearRain = (dimension, { x, y, z }) => raining() && [[0, 1.5, 0], [-1, 0.5, 0], [1, 0.5, 0], [0, 0.5, -1], [0, 0.5, 1]].some(([dx, dy, dz]) => openSky(dimension, { x: x + dx + 0.5, y: y + dy, z: z + dz + 0.5 }));
/** Ein Schritt des Feuers: Es altert, die Nachbarn brennen, es greift weiter – oder erlischt. */
export function step(dimension, at, b) {
  active.set(keyOf(at), at);
  const age = b.permutation.getState("kaw:age");
  if (!shapeAt(dimension, at, age)) return out(dimension, at);
  if (chance(0.3 + age * 0.03) && nearRain(dimension, at)) return out(dimension, at);
  const older = Math.min(15, age + (chance(1 / 3) ? 1 : 0));
  // die Nachbarn brennen
  let any = false;
  for (const dir of DIRS) {
    const n = beside(at, dir), neighbour = blockAt(dimension, n);
    if (!neighbour || !fuel(dimension, n, neighbour)) continue;
    any = true;
    const flame = () => (covered(n) && light(dimension, n, older + (chance(0.2) ? 1 : 0))) || put(dimension, n, "minecraft:air");
    if (isLeaves(neighbour.typeId)) {
      if (chance(1 / 3)) (chance(0.5) ? flame : () => put(dimension, n, "minecraft:air"))();
    } else if (isPlant(neighbour.typeId)) {
      if (chance(0.5)) flame();
    } else if (chance(1 / 9)) {
      const axis = neighbour.permutation.getState("pillar_axis");
      put(dimension, n, CHARRED, { "minecraft:block_face": axis === "x" ? "east" : axis === "z" ? "north" : "up" });
    }
  }
  const below = { ...at, y: at.y - 1 };
  if (chance(1 / 3)) scorch(dimension, below);
  if (idAt(dimension, at) !== FIRE) return;
  if ((!any && (!isFirm(blockAt(dimension, below)) || older > 3)) || (older === 15 && chance(0.25))) {
    scorch(dimension, below);
    return out(dimension, at);
  }
  if (older !== age) b.setPermutation(b.permutation.withState("kaw:age", older));
  spread(dimension, at, older);
}
/** Das Feuer greift in die Luft neben etwas, das brennt – nach oben schwerer, alt immer weniger. */
function spread(dimension, at, age) {
  if (!covered(at) || active.size >= MOST) return;
  for (let i = 0; i < 14; i++) {
    // (Java prüft alle 44 Stellen ringsum; hier eine Stichprobe, dafür mit dreifacher Aussicht)
    const target = { x: at.x + randInt(-1, 1), y: at.y + randInt(-1, 3), z: at.z + randInt(-1, 1) };
    if (!isAir(idAt(dimension, target))) continue;
    let weight = 0;
    for (const dir of DIRS) {
      const n = beside(target, dir), b = blockAt(dimension, n);
      if (b && fuel(dimension, n, b)) weight += weightOf(b);
    }
    if (!weight) continue;
    const share = Math.min(0.5, 0.07 * weight) * (target.y - at.y > 1 ? 0.45 : 1) * (1 - age / 30) * 3;
    // (wohin der Regen fällt, dorthin greift es nicht)
    if (chance(share) && covered(target) && !sheltered(dimension, target) && !(raining() && openSky(dimension, { x: target.x + 0.5, y: target.y + 0.5, z: target.z + 0.5 }))) light(dimension, target, age + (chance(0.2) ? 1 : 0));
  }
}

block(FIRE, {
  onTick: ({ block: b, dimension }) => step(dimension, b.location, b),
  onBreak({ block: b, dimension }) {
    active.delete(keyOf(b.location));
    // Wasser hat sie gelöscht: Das rechnet sich dem nächsten Spieler zu
    if (!isWater(b.typeId)) return;
    const nearest = dimension.getPlayers({ location: b.location, maxDistance: 12, closest: 1 })[0];
    if (nearest) doused(nearest);
  },
});
const watch = playerBook("kaw:firewatch", () => ({ doused: 0 }));
/** Ein Spieler hat eine Flamme gelöscht: Nach zwanzig hält er Brandwache. */
export function doused(player) {
  const own = watch.of(player);
  own.doused++;
  watch.touch(player);
  if (own.doused === HELD_WATCH) feat(player, "adventure/firefighter");
}
world.afterEvents.playerBreakBlock.subscribe(guard("Waldbrand", ({ player, brokenBlockPermutation, block: b }) => {
  if (brokenBlockPermutation.type.id !== FIRE) return;
  active.delete(keyOf(b.location));
  doused(player);
}));

// ------------------------------------------------------------------------------------------- Ein Brand beginnt
/** Entzündet hier einen Brand: Die Flamme setzt sich neben den getroffenen Block, am liebsten obendrauf. */
export function ignite(dimension, struck) {
  for (const dir of [[0, 1, 0], [0, 0, -1], [1, 0, 0], [0, 0, 1], [-1, 0, 0], [0, -1, 0]]) {
    const at = beside(struck, dir), there = idAt(dimension, at);
    if (!isAir(there) && !isPlant(there)) continue;
    if (!shapeAt(dimension, at, 0)) continue;
    if (!covered(at)) {
      blazes().push({ x: struck.x, y: struck.y, z: struck.z, start: gameTime() });
      state.touch();
      emit("wildfire", { phase: "start", at: struck, players: [] });
    }
    light(dimension, at, 0);
    for (const player of overworldPlayers()) if (dist(player.location, at) < 96) actionbar(player, "§6", t("message.kingdomsatwar.wildfire.fire"));
    return true;
  }
  return false;
}
/** Vergisst alle Brände; ihre Flammen brennen nur noch aus. */
export function forgetBlazes() {
  state.data.blazes = [];
  state.touch();
}

/** Ein Blitz des Hitzegewitters: Von ein paar Stellen sucht er sich die höchste – Wipfel ziehen ihn an. */
export function strike(dimension, near) {
  let best, score = -Infinity;
  for (let i = 0; i < 10; i++) {
    const angle = rand(0, Math.PI * 2), reach = rand(20, 72), x = Math.floor(near.x + Math.cos(angle) * reach), z = Math.floor(near.z + Math.sin(angle) * reach);
    if (!isLoaded(dimension, x, z)) continue;
    const top = crown(dimension, x, z);
    if (!top) continue;
    const worth = top.y + (burnable(top) && !isPlant(top.typeId) ? 16 : 0);
    if (worth > score) [best, score] = [top, worth];
  }
  if (!best) return undefined;
  const spark = chance(odds.ignite) && !blazes().some(blaze => Math.hypot(blaze.x - best.x, blaze.z - best.z) < SPACING);
  return strikeAt(dimension, best.location, spark);
}
/** Der Blitz fährt genau hier hinein; ist es ein Baum, brennt es (`spark`). */
export function strikeAt(dimension, top, spark = true) {
  lightning(dimension, { x: top.x + 0.5, y: top.y + 1, z: top.z + 0.5 }, { loud: 8 });
  const b = blockAt(dimension, top);
  if (spark && b && fuel(dimension, top, b)) ignite(dimension, top);
  return top;
}

/** Vom Spielleiter gerufen: Der Blitz fährt in einen Baum in der Nähe, und es brennt. Falsch, wo keiner steht, der brennen kann. */
export function callWildfire(near) {
  const dimension = overworld();
  for (let i = 0; i < 60; i++) {
    const angle = rand(0, Math.PI * 2), reach = rand(12, 48), top = crown(dimension, near.x + Math.cos(angle) * reach, near.z + Math.sin(angle) * reach);
    if (!top || isPlant(top.typeId) || !fuel(dimension, top.location, top)) continue;
    strikeAt(dimension, top.location);
    return true;
  }
  return false;
}

// ------------------------------------------------------------------------------------------- Hitzetage und Hitzegewitter
export const heatDay = d => seasonOf(d) === "summer" && heatRoll(d);
/** Ruft gleich ein Hitzegewitter herbei, eine Minute lang, zu jeder Jahreszeit. */
export function callHeatStorm() {
  state.data.storm = gameTime() + (STORM_END - STORM_START);
  state.touch();
  tellAll("§7", t("message.kingdomsatwar.wildfire.storm"));
}
export function storming() {
  if (gameTime() < state.data.storm) return true;
  const now = time();
  return !raining() && now >= STORM_START && now < STORM_END && heatDay(day());
}
every(20, () => {
  const dimension = overworld(), now = time(), d = day();
  if (!raining() && heatDay(d)) {
    if (now >= WARN && now < STORM_START && once("wildfire:heat", d)) {
      tellAll("§6", t("message.kingdomsatwar.wildfire.heat"));
      emit("heat", { phase: "start" });
    }
    if (now >= STORM_START && now < STORM_END && once("wildfire:storm", d)) tellAll("§7", t("message.kingdomsatwar.wildfire.storm"));
  }
  if (storming()) for (const player of overworldPlayers()) if (player.getGameMode() !== "Spectator" && chance(odds.strike)) strike(dimension, player.location);
}, "Hitzegewitter");

// ------------------------------------------------------------------------------------------- Rauch, Flucht, Verbrennungen
every(20, () => {
  if (!blazes().length && !active.size) return;
  const dimension = overworld();
  // abgebrannte Brände vergessen; Flammen, die niemand mehr sieht, aus der Liste nehmen
  const old = blazes().length;
  state.data.blazes = blazes().filter(blaze => gameTime() - blaze.start <= DURATION + 2400);
  if (blazes().length !== old) {
    state.touch();
    if (!blazes().length) emit("wildfire", { phase: "end" });
  }
  for (const [key, at] of active) if (idAt(dimension, at) !== FIRE) active.delete(key);
  for (const blaze of blazes()) {
    const burning = [...active.values()].filter(at => covers(blaze, at));
    if (!burning.length) continue;
    for (const player of overworldPlayers()) if (dist(player.location, blaze) < 64) feat(player, "adventure/wildfire");
    // die Tiere fliehen
    const danger = burning[burning.length - 1];
    for (const animal of dimension.getEntities({ location: danger, maxDistance: 20, families: ["animal"] })) {
      if (animal.getComponent("minecraft:leashable")?.isLeashed) continue;
      const dx = animal.location.x - danger.x, dz = animal.location.z - danger.z, far = Math.hypot(dx, dz) || 1;
      animal.applyKnockback({ x: dx / far * 0.5, z: dz / far * 0.5 }, 0.24);
      animal.addEffect("speed", 60, { amplifier: 1, showParticles: false });
    }
  }
}, "Waldbrand");
every(5, () => {
  if (!active.size) return;
  const dimension = overworld();
  for (const blaze of blazes()) {
    const burning = [...active.values()].filter(at => covers(blaze, at));
    if (!burning.length) continue;
    // die Rauchsäule: über der Mitte und über einzelnen Flammen, vom Wind ein wenig geneigt, immer über den Kronen
    const cx = burning.reduce((sum, at) => sum + at.x, 0) / burning.length + 0.5, cz = burning.reduce((sum, at) => sum + at.z, 0) / burning.length + 0.5;
    const lean = (blaze.x * 7 + blaze.z * 13) % 6.28;
    for (let i = Math.min(5, 1 + Math.floor(burning.length / 5)); i > 0; i--) {
      const at = i % 2 ? { x: cx + rand(-2.4, 2.4), z: cz + rand(-2.4, 2.4) } : burning[randInt(0, burning.length - 1)];
      const top = crown(dimension, at.x, at.z);
      if (top) particle(dimension, "campfire_signal_smoke", { x: at.x, y: Math.max(top.y + 1.2, at.y ?? 0), z: at.z }, { motion: { x: Math.cos(lean) * 0.012, y: rand(0.09, 0.15), z: Math.sin(lean) * 0.012 } });
    }
    const spark = burning[randInt(0, burning.length - 1)];
    particle(dimension, "lava", { x: spark.x + 0.5, y: spark.y + 0.5, z: spark.z + 0.5 });
  }
}, "Waldbrand: Rauch");
every(10, () => {
  if (!active.size) return;
  const dimension = overworld(), seen = new Set();
  for (const player of overworldPlayers()) {
    for (const entity of dimension.getEntities({ location: player.location, maxDistance: 24, excludeTypes: ["minecraft:item", "minecraft:xp_orb"] })) {
      const { x, y, z } = entity.location, key = `${Math.floor(x)},${Math.floor(y)},${Math.floor(z)}`;
      if (seen.has(entity.id) || !(active.has(key) || active.has(`${Math.floor(x)},${Math.floor(y) + 1},${Math.floor(z)}`)) || !entity.getComponent("minecraft:health")) continue;
      seen.add(entity.id);
      if (entity.getComponent("minecraft:fire_immune") || entity.getEffect?.("fire_resistance")) continue;
      hurt(entity, 1, undefined, "fire");
      entity.setOnFire(8, true);
    }
  }
}, "Waldbrand: Verbrennungen");

// ------------------------------------------------------------------------------------------- Brandboden
const SAPLINGS = [[/taiga/, "spruce"], [/^birch/, "birch"], [/jungle/, "jungle"], [/savanna/, "acacia"], [/cherry/, "cherry"]];
/** Selten wächst wieder Gras; vorher blüht oft das Weidenröschen darauf, ganz selten keimt ein Baum. */
export function regrow(dimension, at, roll = randInt(0, 39)) {
  const above = { ...at, y: at.y + 1 }, up = blockAt(dimension, above);
  if (!up || up.typeId === FIRE) return;
  if (roll === 0) {
    if (!isFirm(up)) put(dimension, at, "minecraft:grass_block");
  } else if (roll <= 2) {
    if (up.isAir) put(dimension, above, "kingdomsatwar:fireweed");
  } else if (roll === 3 && up.isAir && chance(0.1)) {
    const biome = biomeAt(dimension, at);
    put(dimension, above, `minecraft:${SAPLINGS.find(([test]) => test.test(biome))?.[1] ?? "oak"}_sapling`);
  }
}
// (Bedrock lost Blöcke seltener aus als Java: Darum sind es weniger Nieten)
block(SOIL, { onRandomTick: ({ block: b, dimension }) => regrow(dimension, b.location, randInt(0, Math.round(40 / PACE) - 1)) });
