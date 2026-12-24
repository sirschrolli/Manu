// Licht und Klang des Helden: Ringe, Spiralen, Säulen. Alles aus wenigen Teilchen – die Ringe sind ein einziges, das wächst.
import { system, world } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";

export const color = value => ({ red: (value >> 16 & 255) / 255, green: (value >> 8 & 255) / 255, blue: (value & 255) / 255 });
const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

/** Ein Ring aus Licht, der über den Boden läuft (bis `radius`, in `life` Sekunden). */
export const ripple = (dimension, at, value, radius = 3, life = 0.8) =>
  particle(dimension, "kingdomsatwar:hero_ring", up(at, 0.08), { "variable.color": color(value), "variable.radius": radius, "variable.life": life });
/** Eine Spirale, die um den Ort aufsteigt (eine Sekunde lang). */
export const spiral = (dimension, at, value, radius = 1) =>
  particle(dimension, "kingdomsatwar:hero_spiral", up(at, 0.1), { "variable.color": color(value), "variable.radius": radius });
/** Eine kleine Wolke aus Funken in dieser Farbe. */
export const burst = (dimension, at, value, count = 12, spread = 0.5) =>
  particle(dimension, "kingdomsatwar:hero_burst", at, { "variable.color": color(value), "variable.count": count, "variable.spread": spread });
/** Ein einzelner Lichtpunkt, der kurz stehen bleibt. */
export const dot = (dimension, at, value, size = 0.09) =>
  particle(dimension, "kingdomsatwar:hero_dot", at, { "variable.color": color(value), "variable.size": size });

const BEAT = 4, STILL = 2 * BEAT, REST = { x: 0, y: 0, z: 0 };
/** Spieler -> Name des Kranzes -> { at, time, until }: wo der Held beim letzten Takt stand und bis wann sein Kranz noch läuft */
const wheels = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => wheels.delete(playerId));
/**
 * Lichter, die den Helden umkreisen; alle vier Ticks rufen. Es ist ein einziger Auftrag für den ganzen Kranz: Er zieht mit dem Helden mit, und solange der steht,
 * genügt jeder zweite Takt (einzeln waren es bis zu fünfunddreißig Nachrichten je Sekunde an jedes Gerät in der Nähe). `dots`: 1 bis 3 Lichter in `colors`,
 * jedes ein Drittel weiter; `sparks`: dazu steigen Funken in denselben Farben an ihm auf, mit `gold` jeder vierte golden; `pace`: Bogenmaß je Tick.
 */
export function orbit(player, name, { dots = 3, sparks = false, gold = false, colors, radius, high, wave = 0, pace, size }) {
  if (!wheels.has(player.id)) wheels.set(player.id, new Map());
  const own = wheels.get(player.id), last = own.get(name), time = system.currentTick, at = player.location, ticks = last ? time - last.time : Infinity;
  const steady = ticks <= 3 * BEAT, per = 20 / ticks;
  const move = steady ? { x: (at.x - last.at.x) * per, y: (at.y - last.at.y) * per, z: (at.z - last.at.z) * per } : REST;
  const speed = Math.hypot(move.x, move.y, move.z), walks = speed > 0.3 && speed < 40;
  if (steady && !walks && time < last.until) return void own.set(name, { at, time, until: last.until });
  const span = walks ? BEAT : STILL, kinds = dots + (sparks ? 1 : 0), degrees = 180 / Math.PI;
  own.set(name, { at, time, until: time + span });
  particle(player.dimension, "kingdomsatwar:hero_orbit", at, {
    count: kinds * span / BEAT, "variable.span": span / 20, "variable.kinds": kinds, "variable.turn": time * pace * degrees % 360, "variable.pace": pace * 20 * degrees,
    "variable.radius": radius, "variable.high": high, "variable.wave": wave, "variable.size": size, "variable.gold": gold ? 1 : 0, "variable.move": walks ? move : REST,
    "variable.a": color(colors[0]), "variable.b": color(colors[1 % colors.length]), "variable.c": color(colors[2 % colors.length]),
  });
}
/** Goldene Funken wie beim Totem. */
export const sparks = (dimension, at) => particle(dimension, "minecraft:totem_particle", up(at, 1));

/** Teilchen wie `sendParticles` in Java: Name von dort, Anzahl, Streuung, Tempo; `more`: color, size … */
export const cloud = (dimension, name, at, count = 1, spread = 0, speed = 0, more) => particle(dimension, name, at, { count, spread, speed, ...more });
/** Farbiger Staub. */
export const dust = (dimension, at, value, count = 10, spread = 0.3, size = 1.2) => cloud(dimension, "dust", at, count, spread, 0, { color: value, size });

/** Ein Ort am Leib: 0 Füße, 1 Scheitel. */
export function body(entity, share = 0.6) {
  let height = 1.8;
  try {
    height = entity.getAABB().extent.y * 2;
  } catch {
    // schon fort
  }
  return up(entity.location, height * share);
}
/** Ein gezackter Blitz aus Funken. */
export function arc(dimension, a, b) {
  const steps = Math.max(4, Math.min(24, Math.ceil(Math.hypot(b.x - a.x, b.y - a.y, b.z - a.z) * 2)));
  const off = () => (Math.random() - 0.5) * 0.3;
  for (let i = 0; i <= steps; i++) {
    const f = i / steps, still = i === 0 || i === steps;
    cloud(dimension, "electric_spark", { x: a.x + (b.x - a.x) * f + (still ? 0 : off()), y: a.y + (b.y - a.y) * f + (still ? 0 : off()), z: a.z + (b.z - a.z) * f + (still ? 0 : off()) });
  }
}
/** Ein Strahl aus Licht von a nach b. */
export function beam(dimension, a, b, value) {
  const steps = Math.max(4, Math.min(20, Math.ceil(Math.hypot(b.x - a.x, b.y - a.y, b.z - a.z) * 1.6)));
  for (let i = 0; i <= steps; i++) dot(dimension, { x: a.x + (b.x - a.x) * i / steps, y: a.y + (b.y - a.y) * i / steps, z: a.z + (b.z - a.z) * i / steps }, value, 0.12);
}

export { particle, sound, up };
