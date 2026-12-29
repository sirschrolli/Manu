// Witterung (Java: rules/Hardness.followRangeBonus): Feinde bemerken ihre Beute doppelt so weit wie bei Minecraft, höchstens 48 Blöcke weit. Unsere eigenen tragen das in
// ihrem Verhalten (tools/kaw/combat.py). Die von Minecraft bringen ihr Verhalten selbst mit, und ihre Sicht lässt sich von hier nicht ändern: Auch ein Treffer aus der
// Ferne holt sie nicht herbei (gemessen am 26.12.). Darum führt sie dieses Script: Wer einen Spieler sieht, der ihm von selbst noch zu weit weg wäre, geht ihm entgegen,
// bis er ihn selbst bemerkt.
import { system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { every, report } from "../core/time.js";
import { dist } from "../core/vec.js";
import { fights } from "./fight.js";
import { knownFoe, players, sees, valid } from "./foes.js";
import { propel } from "./strike.js";

const M = name => `minecraft:${name}`;
/** Kennung -> [so weit sieht es von selbst, so weit in der Java-Mod, so viel weiter unter dem Blutmond]. Wer schwimmt, fliegt, hüpft oder nur gereizt angreift, fehlt hier. */
const RANGE = new Map([
  ...["zombie", "husk", "zombie_villager_v2"].map(n => [M(n), [48, 48, 17]]),          // (sie wittern seit 2.0 von selbst so weit: tools/kaw/untote_minds.py)
  ...["skeleton", "stray", "bogged", "parched", "wither_skeleton", "creeper", "spider", "cave_spider"].map(n => [M(n), [15, 32, 8]]),
  [M("witch"), [9, 32, 8]], [M("pillager"), [15, 48, 16]], [M("ravager"), [15, 48, 16]], ...["vindicator", "evocation_illager"].map(n => [M(n), [11, 24, 6]]), [M("silverfish"), [7, 32, 8]],
]);
/** Wen der Blutmond stark machte, der trägt dieses Schlagwort (events/bloodmoon.js: empower). */
const RED = "kaw_blood_moon", FAR = 48, FARTHER = 64;
/** Spinnen greifen nur im Dunkeln an. */
const SHY = new Set([M("spider"), M("cave_spider")]);
/** Höchstens so viele zugleich; je Sekunde und Spieler wird bei so vielen nachgesehen, ob sie ihn sehen. */
const MOST = 12, LOOKS = 8;
/** So lange behält es ihn im Sinn, wenn es ihn nicht mehr sieht (Ticks, wie in Java); so lange lässt es ihn in Ruhe, wenn der Weg versperrt war. */
const MEMORY = 60, SULK = 200;

/** Kennung -> { mob, foe, near, far, seen (zuletzt gesehen), last, stuck, hops } */
const walkers = new Map(), sulking = new Map();
export const walking = mob => walkers.has(mob.id);

/** Hat es gerade etwas anderes vor? Eine Kunst, einen Gegner, der näher ist – oder Soldaten, Dorfbewohner und Golems in Reichweite, mit denen es sich von selbst anlegt. */
const NEARER = ["kaw_soldier", "villager", "irongolem"];
function taken(mob, near) {
  const { location, dimension } = mob, foe = knownFoe(mob, 96);
  return fights.get(mob.id)?.busy || foe && dist(foe.location, location) <= near
    || NEARER.some(family => dimension.getEntities({ location, maxDistance: near, closest: 1, families: [family] }).length > 0);
}

/** Die Monster rings um einen Spieler; weiter als 48 Blöcke sehen nur die Roten. */
const around = (player, at) => [
  ...player.dimension.getEntities({ location: at, minDistance: 7, maxDistance: FAR, families: ["monster"] }), ...player.dimension.getEntities({ location: at, minDistance: FAR, maxDistance: FARTHER, tags: [RED] })];
/** Einmal je Sekunde: Wer sieht einen Spieler, der ihm von selbst zu weit weg wäre? */
export function seek() {
  const now = system.currentTick;
  for (const [id, until] of sulking) if (until < now) sulking.delete(id);
  for (const { player, at, fair, seen } of players()) {
    if (!fair || !player.isValid || walkers.size >= MOST) continue;
    // (jedes Mal fängt ein anderer an: Sonst kämen hinter fünfen, die ihn nie sehen, die übrigen nie dran)
    const herd = around(player, at), first = Math.floor(Math.random() * herd.length);
    let looks = 0;
    for (let i = 0; i < herd.length; i++) {
      const mob = herd[(first + i) % herd.length], range = RANGE.get(mob.typeId);
      if (!range || walkers.has(mob.id) || sulking.has(mob.id)) continue;
      const far = dist(mob.location, at), most = range[1] + (mob.hasTag(RED) ? range[2] : 0);
      if (far <= range[0] || far > most * seen || SHY.has(mob.typeId) && mob.dimension.getLightLevel(mob.location) >= 12 || !mob.isOnGround) continue;
      if (++looks > LOOKS || walkers.size >= MOST) break;
      if (sees(mob, player) && !taken(mob, range[0])) walkers.set(mob.id, { mob, foe: player, near: range[0], far: most + 4, seen: now, look: now + 20, stuck: 0, hops: 0 });
    }
  }
}
every(20, seek, "Witterung");

/** Ein Schritt auf ihn zu; wahr, wenn es weitergeht. */
function step(id, w) {
  const { mob, foe } = w, now = system.currentTick;
  if (!mob.isValid || !alive(mob) || !valid(foe) || foe.dimension.id !== mob.dimension.id || fights.get(id)?.busy) return false;
  const at = mob.location, to = foe.location, x = to.x - at.x, z = to.z - at.z, flat = Math.hypot(x, z) || 1, far = dist(at, to);
  if (far <= w.near || far > w.far) return false;
  if (now >= w.look) {                                                       // (einmal je Sekunde: Sieht es ihn noch, und kommt ihm nichts dazwischen?)
    w.look = now + 20;
    if (sees(mob, foe)) w.seen = now;
    if (now - w.seen > MEMORY || taken(mob, w.near)) return false;
  }
  if (!mob.isOnGround) {
    // Mitten im Sprung über eine Stufe drängt es weiter nach vorn; sonst lenkt in der Luft niemand
    if (now - (w.hopped ?? -99) < 12) mob.applyImpulse({ x: (x / flat) * 0.045, y: 0, z: (z / flat) * 0.045 });
    return true;
  }
  const speed = (mob.getComponent("minecraft:movement")?.currentValue ?? 0.23) * 0.52, dir = { x: x / flat, z: z / flat };
  // Vor einem Abgrund, vor Wasser und vor Lava bleibt es stehen
  if (now % 4 === 0) {
    const ground = mob.dimension.getBlockBelow({ x: at.x + dir.x * 1.2, y: at.y + 1.5, z: at.z + dir.z * 1.2 }, { maxDistance: 5, includeLiquidBlocks: true });
    if (!ground || ground.isLiquid) return sulk(id);
  }
  const gone = w.last ? (at.x - w.last.x) * dir.x + (at.z - w.last.z) * dir.z : speed;
  w.last = at;
  w.stuck = gone < speed * 0.3 ? w.stuck + 1 : 0;
  if (gone > speed * 0.6) w.hops = 0;
  if (w.stuck > 30) return sulk(id);
  // (hängt es an einer Stufe, springt es – dreimal, dann ist es eine Wand)
  const hop = w.stuck > 2 && w.stuck % 10 === 3;
  if (hop && ++w.hops > 3) return sulk(id);
  if (hop) w.hopped = now;
  mob.setRotation({ x: 0, y: (Math.atan2(-dir.x, dir.z) * 180) / Math.PI });
  const pace = hop ? Math.max(speed, 0.2) : speed;                            // (ein langsamer Kriecher käme sonst nicht über die Kante)
  propel(mob, dir.x * pace, hop ? 0.42 : 0, dir.z * pace);
  return true;
}
function sulk(id) {
  sulking.set(id, system.currentTick + SULK);
  return false;
}
/** Jeden Tick: Alle, die unterwegs sind, tun einen Schritt. */
export function lead() {
  for (const [id, w] of walkers) {
    let on = false;
    try {
      on = step(id, w);
    } catch (error) {
      report("Witterung", error);
    }
    if (!on) walkers.delete(id);
  }
}
every(1, lead, "Witterung: unterwegs");
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => walkers.delete(removedEntityId) || sulking.delete(removedEntityId));
