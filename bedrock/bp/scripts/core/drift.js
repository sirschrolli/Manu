// Wohin es einen Spieler gerade trägt. Was fern am Himmel hängt (events/sky.js, ambience/vault.js), sind Teilchen in sechzig Blöcken Abstand: Sie müssen mit ihm wandern, sonst bleiben sie
// zurück, und mit jeder Erneuerung steht alles doppelt da (Film vom 26.12.2026: jeder Stern zweimal, 35 Bildpunkte auseinander). `getVelocity()` hilft dabei nicht: Auf einem Realm
// bewegt sich jeder auf seinem eigenen Gerät, und der Server meldet Stillstand. Darum zählt, wo er in den letzten Ticks wirklich war.
//
//   eye(player)     { at, move } – wo sein Auge ist, wenn ein Bild bei ihm ankommt, und wie es weitergeht (Blöcke je Tick)
import { system, world } from "@minecraft/server";
import { lagOf } from "./lag.js";
import { every } from "./time.js";

/** So viele Ticks zurück: waagerecht nur die letzten (er schwenkt um), senkrecht ein ganzer Sprung – beim Hüpfen bleibt der Himmel stehen, beim Fliegen steigt er mit. */
const FLAT = 3, HIGH = 12;
/** Weiter kommt in einem Tick niemand: Dann wurde er versetzt. */
const LEAP = 6;
/** Nach so vielen Ticks ohne Nachfrage hört das Zusehen auf. */
const FORGET = 60;
/** Spieler -> { player, asked, dimension, way: die letzten Orte, der neueste vorn } */
const seen = new Map();

function step(own, now) {
  const { player } = own, { x, y, z } = player.location, { id } = player.dimension, last = own.way[0];
  if (last && (own.dimension !== id || Math.abs(x - last.x) + Math.abs(y - last.y) + Math.abs(z - last.z) > LEAP * Math.max(1, now - last.tick))) own.way.length = 0;
  own.dimension = id;
  if (own.way[0]?.tick === now) return;
  own.way.unshift({ x, y, z, tick: now });
  if (own.way.length > HIGH + 1) own.way.pop();
}
every(1, () => {
  const now = system.currentTick;
  for (const [id, own] of seen) {
    if (own.player.isValid && now - own.asked < FORGET) step(own, now);
    else seen.delete(id);
  }
}, "Wohin es ihn trägt");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void seen.delete(playerId));

const pace = (way, back, axis) => {
  const then = way[Math.min(back, way.length - 1)], ticks = way[0].tick - then.tick;
  return ticks > 0 ? (way[0][axis] - then[axis]) / ticks : 0;
};
export function eye(player) {
  const now = system.currentTick, head = player.getHeadLocation();
  let own = seen.get(player.id);
  if (!own) seen.set(player.id, (own = { way: [] }));
  Object.assign(own, { player, asked: now });
  step(own, now);
  const { way } = own, move = { x: pace(way, FLAT, "x"), y: pace(way, HIGH, "y"), z: pace(way, FLAT, "z") }, late = lagOf(player);
  // die Höhe aus der Mitte des letzten Sprungs, auf jetzt hochgerechnet
  const mean = way.reduce((sum, p) => sum + p.y, 0) / way.length, age = way.reduce((sum, p) => sum + now - p.tick, 0) / way.length;
  return { move, at: { x: head.x + move.x * late, y: head.y - way[0].y + mean + move.y * (age + late), z: head.z + move.z * late } };
}
