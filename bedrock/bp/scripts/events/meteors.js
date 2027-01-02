// Sternschnuppen und Meteoriten (wie Meteorites in der Java-Mod): In manchen klaren Nächten ziehen Sternschnuppen über den Himmel – im Sommer in
// fast jeder dritten Nacht, im Winter kaum, nie unter dem Blutmond. Dann fällt manchmal ein Meteorit in der Nähe eines Spielers vom Himmel
// (höchstens zwei je Spieler und Nacht): auf freiem, natürlichem Land, nie in Wasser, Wald oder Gebautes. Er schlägt einen Krater, und in der Mitte
// liegt Meteoritgestein.
import { BlockPermutation } from "@minecraft/server";
import { kind } from "../core/kinds.js";
import { particle, sound } from "../core/fx.js";
import { t, tell } from "../core/text.js";
import { every, job } from "../core/time.js";
import { chance, dist, mul, norm, pick, rand, randInt, sub } from "../core/vec.js";
import { isBloodMoon } from "./bloodmoon.js";
import { bloodMoonDay, day, meteorRoll, time } from "./clock.js";
import { launch } from "./flight.js";
import { defineEvent, feat, memory, overworldPlayers, remember, running, tellAll } from "./frame.js";
import { idAt, isAir, isGround, isLoaded, isNatural, isWater, surface, whereTo } from "./land.js";
import { seasonOf } from "./calendar.js";
import { showAt } from "./sky.js";
import { raining } from "./weather.js";

const START = 13000, END = 22800, FIRST_DAY = 3, MAX_IMPACTS = 2, FALL_TICKS = 70, CRATER = 4, HEARD = 260;
/** Wahrscheinlichkeit je Sekunde und Spieler, dass einer fällt. */
export const odds = { impact: 0.0025 };
const CHANCE = { summer: 0.3, spring: 0.12, autumn: 0.12, winter: 0.06 };

const own = () => memory("meteor", { day: -1, impacts: {} });
export const meteorNight = d => d >= FIRST_DAY && !bloodMoonDay(d) && meteorRoll(d) < CHANCE[seasonOf(d)];
const due = d => d === own().day || meteorNight(d);
export function callMeteors(wanted) {
  own().day = wanted ? day() + (time() >= END ? 1 : 0) : -1;
  remember();
}

defineEvent("meteor", {
  due: () => (time() >= START && time() < END && !raining() && !isBloodMoon() && due(day()) ? { day: day() } : undefined),
  start(data, { resumed }) {
    if (resumed) return;
    tellAll("§7§o", t("message.kingdomsatwar.meteor.shower"));
    for (const player of overworldPlayers()) feat(player, "adventure/meteor_shower");
  },
  second() {
    const { impacts } = own();
    for (const player of overworldPlayers()) {
      if (player.getGameMode() === "Spectator" || (impacts[player.id] ?? 0) >= MAX_IMPACTS || !chance(odds.impact)) continue;
      if (fallNear(player)) {
        impacts[player.id] = (impacts[player.id] ?? 0) + 1;
        remember();
      }
    }
  },
  end() {
    own().impacts = {};
    if (own().day >= 0 && day() >= own().day && !(time() >= START && time() < END)) own().day = -1;
    remember();
  },
});

// ------------------------------------------------------------------------------------------- Leuchtspuren am Himmel
every(13, () => {
  if (!running("meteor")) return;
  for (const player of overworldPlayers()) if (chance(0.5)) shootingStar(player);
}, "Sternschnuppen");

/** Eine Sternschnuppe: Sie blitzt auf, zieht ein Stück über den Himmel und verlischt. */
export function shootingStar(player) {
  const azimuth = rand(0, Math.PI * 2), altitude = rand(18, 73) * Math.PI / 180, turn = rand(0, Math.PI * 2);
  const dir = { x: Math.cos(azimuth) * Math.cos(altitude), y: Math.sin(altitude), z: Math.sin(azimuth) * Math.cos(altitude) };
  // zwei Richtungen quer zum Blick; dazwischen zieht sie irgendwohin
  const side = norm({ x: -dir.z, y: 0, z: dir.x }), rise = { x: -dir.x * dir.y, y: 1 - dir.y * dir.y, z: -dir.z * dir.y };
  const way = norm({ x: side.x * Math.cos(turn) + rise.x * Math.sin(turn), y: side.y * Math.cos(turn) + rise.y * Math.sin(turn), z: side.z * Math.cos(turn) + rise.z * Math.sin(turn) });
  const head = player.getHeadLocation(), life = rand(0.7, 1.3), far = 60;
  showAt(player, { x: head.x + dir.x * far, y: head.y + dir.y * far, z: head.z + dir.z * far },
    { image: "streak", right: way, size: [rand(4, 8), rand(0.3, 0.5)], life, move: mul(way, rand(10, 22) / life) });
}

// ------------------------------------------------------------------------------------------- Der Meteorit
/** Lässt einen in der Nähe des Spielers fallen, wo freies Land geladen ist; wahr, wenn eine Stelle gefunden ist. */
export function fallNear(player, near = 48, far = 150) {
  const target = findSite(player.dimension, player.location, near, far);
  if (!target) return false;
  // er kommt von der Seite des Spielers her
  const toward = Math.atan2(player.location.z - target.z, player.location.x - target.x) + rand(-1, 1);
  fall(player.dimension, target, toward);
  return true;
}

export function findSite(dimension, around, near, far, tries = 20) {
  for (let i = 0; i < tries; i++) {
    const angle = rand(0, Math.PI * 2), distance = near + Math.random() ** 1.5 * (far - near);
    const x = Math.floor(around.x + Math.cos(angle) * distance), z = Math.floor(around.z + Math.sin(angle) * distance);
    if (![[-10, -10], [10, -10], [-10, 10], [10, 10]].every(([dx, dz]) => isLoaded(dimension, x + dx, z + dz))) continue;
    const land = surface(dimension, x, z);
    if (land && isSite(dimension, { x, y: land.y, z })) return { x, y: land.y, z };
  }
  return undefined;
}

/** Eben genug (höchstens drei Blöcke auf und ab), ringsum nur natürlicher Boden, kein Wasser, keine Bäume. */
export function isSite(dimension, top) {
  if (!isGround(idAt(dimension, { ...top, y: top.y - 1 })) || isWater(idAt(dimension, top))) return false;
  const reach = CRATER + 3;
  for (let dx = -reach; dx <= reach; dx++) {
    for (let dz = -reach; dz <= reach; dz++) {
      if (dx * dx + dz * dz > reach * reach) continue;
      const land = surface(dimension, top.x + dx, top.z + dz);
      if (!land || !isGround(land.ground) || Math.abs(land.y - top.y) > 3) return false;
      for (let y = land.y - 4; y <= land.y + 2; y++) if (!isNatural(idAt(dimension, { x: top.x + dx, y, z: top.z + dz }))) return false;
      // eine Baumkrone darüber?
      if ((dx + dz) % 3 === 0 && !isAir(idAt(dimension, { x: top.x + dx, y: land.y + 6, z: top.z + dz }))) return false;
    }
  }
  return true;
}

export function fall(dimension, target, angle, ticks = FALL_TICKS) {
  const end = { x: target.x + 0.5, y: target.y, z: target.z + 0.5 };
  const start = { x: end.x + Math.cos(angle) * 45, y: Math.min(end.y + 100, dimension.heightRange.max - 4), z: end.z + Math.sin(angle) * 45 };
  const at = age => ({ x: start.x + (end.x - start.x) * age / ticks, y: start.y + (end.y - start.y) * age / ticks, z: start.z + (end.z - start.z) * age / ticks });
  const back = norm(sub(start, end)), flight = mul(sub(end, start), 20 / ticks);
  let rock;
  try {
    rock = dimension.spawnEntity("kingdomsatwar:meteorite", start);
  } catch {
    // dort ist gerade nichts geladen: Er schlägt trotzdem ein
  }
  sound(dimension, "FIRECHARGE_USE", start, { volume: 6, pitch: 0.5 });
  launch(rock, {
    ticks, at,
    trail(here, age) {
      const middle = { x: here.x, y: here.y + 0.75, z: here.z };
      if (age % 2 === 0) {
        // Feuerball und Schweif, der zum Himmel zurückweist
        const tail = Math.min(34, dist(here, start));
        showAt(dimension, middle, { image: "halo", size: 5, color: { red: 1, green: 0.55, blue: 0.18 }, alpha: 0.9, life: 0.2, move: flight });
        showAt(dimension, { x: middle.x + back.x * tail * 0.5, y: middle.y + back.y * tail * 0.5, z: middle.z + back.z * tail * 0.5 },
          { image: "streak", right: mul(back, -1), size: [tail / 2, 1.5], color: { red: 1, green: 0.62, blue: 0.25 }, alpha: 0.9, life: 0.2, move: flight });
      }
      particle(dimension, "flame", middle, { count: 4, spread: 0.12 });
      if (age % 3 === 0) particle(dimension, "campfire_cosy_smoke", middle, { motion: { x: 0, y: 0.01, z: 0 } });
    },
    land() {
      if (rock?.isValid) rock.remove();
      strike(dimension, target);
    },
  });
  return rock;
}

/** Der Einschlag: Druckwelle (ohne Blöcke zu zerstören), Donner, Feuer und Staub, dann der Krater. */
export function strike(dimension, target) {
  const at = { x: target.x + 0.5, y: target.y, z: target.z + 0.5 };
  try {
    dimension.createExplosion({ ...at, y: at.y + 0.5 }, 3, { breaksBlocks: false, causesFire: false });
  } catch {
    return;      // niemand mehr da
  }
  sound(dimension, "LIGHTNING_BOLT_THUNDER", at, { volume: 10, pitch: 0.55 });
  sound(dimension, "GENERIC_EXPLODE", at, { volume: 6, pitch: 0.6 });
  showAt(dimension, { ...at, y: at.y + 1.5 }, { image: "halo", size: 14, color: { red: 1, green: 0.8, blue: 0.5 }, life: 0.9 });
  particle(dimension, "explosion_emitter", { ...at, y: at.y + 1 }, { count: 2 });
  particle(dimension, "flame", { ...at, y: at.y + 1 }, { count: 50, spread: { x: 1, y: 0.6, z: 1 }, speed: 0.06 });
  particle(dimension, "lava", { ...at, y: at.y + 0.5 }, { count: 24, spread: { x: 1, y: 0.3, z: 1 } });
  particle(dimension, "campfire_signal_smoke", { ...at, y: at.y + 0.5 }, { count: 12, spread: { x: 0.7, y: 0.2, z: 0.7 }, motion: { x: 0, y: 0.04, z: 0 } });
  for (let i = 0; i < 16; i++) {
    const a = (i / 16) * Math.PI * 2;
    particle(dimension, "explosion", { x: at.x + Math.cos(a) * (CRATER + 1), y: at.y + 0.4, z: at.z + Math.sin(a) * (CRATER + 1) });
  }
  if (isSite(dimension, target)) job(crater(dimension, target), "Krater");
  for (const player of overworldPlayers()) {
    if (dist(player.location, at) > HEARD) continue;
    tell(player, "§6", t("message.kingdomsatwar.meteor.impact", whereTo(player.location, target)));
  }
}

const SCORCHED = ["coarse_dirt", "blackstone", "basalt", "gravel", "coarse_dirt"], EJECTA = ["coarse_dirt", "dirt", "gravel"];
const put = (dimension, x, y, z, id) => dimension.setBlockPermutation({ x, y, z }, BlockPermutation.resolve(id.includes(":") ? id : `minecraft:${id}`));

/** Eine flache Mulde mit verbranntem Grund, Glut und Feuer, ringsum ein Wall aus Auswurf; in der Mitte der Meteorit aus drei bis fünf Blöcken. */
function* crater(dimension, target) {
  let floor = target.y;
  for (let dx = -CRATER - 2; dx <= CRATER + 2; dx++) {
    for (let dz = -CRATER - 2; dz <= CRATER + 2; dz++) {
      const r = Math.hypot(dx, dz), x = target.x + dx, z = target.z + dz;
      if (r > CRATER + 1.6) continue;
      const land = surface(dimension, x, z);
      if (!land) continue;
      const h = land.y;
      for (let y = h + 1; y >= h; y--) if (!isAir(idAt(dimension, { x, y, z }))) put(dimension, x, y, z, "air");
      if (r <= CRATER) {
        const depth = Math.round(2.6 * (1 - (r / CRATER) ** 2)) + (r < 1.5 ? 1 : 0), bottom = h - 1 - depth;
        for (let y = h - 1; y > bottom; y--) put(dimension, x, y, z, "air");
        const glow = r < 2.6 && chance(0.2);
        put(dimension, x, bottom, z, glow ? "magma" : pick(SCORCHED));
        if (!glow && r > 1.4 && chance(0.25)) put(dimension, x, bottom + 1, z, "fire");
        if (dx === 0 && dz === 0) floor = bottom;
      } else if (chance(0.75)) put(dimension, x, h, z, pick(EJECTA));
      yield;
    }
  }
  const spots = [[1, 0], [-1, 0], [0, 1], [0, -1]].sort(() => Math.random() - 0.5).slice(0, randInt(1, 3));
  for (const [dx, dy, dz] of [[0, 0, 0], [0, 1, 0], ...spots.map(([x, z]) => [x, 1, z])]) {
    put(dimension, target.x + dx, floor + dy, target.z + dz, "kingdomsatwar:meteorite");
    if (idAt(dimension, { x: target.x + dx, y: floor + dy + 1, z: target.z + dz }) === "minecraft:fire") put(dimension, target.x + dx, floor + dy + 1, target.z + dz, "air");
  }
}

// Was beim letzten Mal in der Luft hing, ist beim Neuladen vorbei
kind("kingdomsatwar:meteorite", { load: rock => rock.remove() });
