// Geschosse in der Luft: Das Spiel bewegt sie, hier steht, was beim Einschlag geschieht. Fliegt eins aus dem geladenen Gebiet, rechnet das Script seine Bahn zu
// Ende – und weite Würfe laden ihr Ziel für ein paar Sekunden, damit dort auch wirklich etwas zu Bruch geht.
import { ItemStack, system, world } from "@minecraft/server";
import { hand } from "../../core/coins.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { guard, report } from "../../core/time.js";
import { path, slow, strikes, trace } from "./aim.js";
import { bolt, shatters, stone } from "./impacts.js";
import { typeOf } from "./types.js";

const SHOT = "kingdomsatwar:siege_projectile", PIERCE = 3, STUCK = 600;
/** Kennung -> { …schuss, entity, at (Tick), p, v, pierced } */
const flying = new Map(), stuck = new Map();
export const inFlight = () => flying.size;

export function launch(dimension, shot, from, v) {
  // Das Spiel macht erst den Schritt und bremst dann, die Java-Mod bremst zuerst: Mit dem gebremsten Tempo losgeschickt, decken sich die Bahnen
  const { fall } = shot.type, entity = dimension.spawnEntity(SHOT, { x: from.x, y: from.y - 0.3, z: from.z }, shot.type.lobs ? {} : { spawnEvent: "kaw:bolt" }), projectile = entity.getComponent("minecraft:projectile");
  entity.setProperty("kingdomsatwar:look", shot.type.shot);
  if (shot.by?.isValid) projectile.owner = shot.by;
  projectile.shoot(slow(v, fall), { uncertainty: 0 });
  const own = { ...shot, entity, dimension, born: system.currentTick, p: { ...from, y: from.y - 0.3 }, v: slow(v, fall), pierced: shot.pierced ?? new Set() };
  flying.set(entity.id, own);
  if (!shot.pierced) {
    effects(shot.type.id, dimension, from);
    if (shot.type.lobs) reveal(own, dimension, from, v);
  }
  return own;
}
/** Geräusch und Staub beim Abschuss (Java: SiegeImpacts.launchEffects): Schwung und Flug, je laut und hoch; Teilchen, wie viele, wie weit, wie schnell. */
const LAUNCH = {
  catapult: [["SoundEvents.PLAYER_ATTACK_SWEEP", 1.6, 0.45], [1.2, 0.5], ["cloud", 6, 0.3, 0.2, 0.02]],
  trebuchet: [["SoundEvents.PLAYER_ATTACK_SWEEP", 2.4, 0.3], [2, 0.35], ["cloud", 10, 0.5, 0.3, 0.03]],
  ballista: [["crossbow.shoot", 2, 0.45], [1.2, 0.7], ["crit", 6, 0.2, 0.1, 0.15]],
};
function effects(id, dimension, at) {
  const [[swing, loud, deep], [volume, pitch], [dust, count, wide, high, speed]] = LAUNCH[id];
  sound(dimension, swing, at, { volume: loud, pitch: deep });
  sound(dimension, "item.trident.throw", at, { volume, pitch });
  particle(dimension, dust, at, { count, spread: { x: wide, y: high, z: wide }, speed });
}
let areas = 0;
/** Ein weiter Wurf: Das Ziel wird geladen, bis der Stein unten ist. */
function reveal(own, dimension, from, v) {
  const { at, points } = trace(dimension, from, v, 8);
  const goal = at ?? points.find(p => p.y < from.y - 4) ?? points[points.length - 1], ticks = Math.max(20, points.length);
  if (!goal || everyone().some(p => p.dimension.id === dimension.id && Math.hypot(p.location.x - goal.x, p.location.z - goal.z) < 56) || areas >= 4) return;
  const name = `kaw_wurf_${own.born % 1000}_${areas}`, corner = d => ({ x: goal.x + d, y: 0, z: goal.z + d });
  try {
    if (!world.tickingAreaManager.hasCapacity({ dimension, from: corner(-16), to: corner(16) })) return;
    world.tickingAreaManager.createTickingArea(name, { dimension, from: corner(-16), to: corner(16) }).catch(() => undefined);
    areas++;                                                              // (erst jetzt: Wirft das Spiel, zählte sonst einer mit, den es nie gab)
    system.runTimeout(() => {
      areas--;
      try {
        world.tickingAreaManager.removeTickingArea(name);
      } catch {
        // schon fort
      }
    }, Math.min(400, ticks + 60));
  } catch (error) {
    report("Weiter Wurf", error);
  }
}

const unit = v => {
  const d = Math.hypot(v.x, v.y, v.z) || 1;
  return { x: v.x / d, y: v.y / d, z: v.z / d };
};
function strike(own, at, v, target) {
  if (own.done) return;
  own.done = true;
  flying.delete(own.entity.id);
  if (own.entity.isValid) own.entity.remove();
  stone(own.dimension, own, at, unit(v), target);
}
/** Der Bolzen bleibt stecken; `block`: worin, davon spritzen die Splitter. */
function stick(own, at, block) {
  flying.delete(own.entity.id);
  if (own.entity.isValid) stuck.set(own.entity.id, { ...own, until: system.currentTick + STUCK });
  sound(own.dimension, "item.trident.hit", at, { volume: 1.2, pitch: 0.6 });
  particle(own.dimension, "block", at, { block: block?.isValid && !block.isAir ? block.typeId : "minecraft:stone", count: 14, spread: 0.2, speed: 0.1 });
}

world.afterEvents.projectileHitBlock.subscribe(guard("Einschlag", event => {
  const own = event.projectile && flying.get(event.projectile.id);
  if (!own) return;
  const { location: at, hitVector: v } = event;
  if (own.type.lobs) return void strike(own, at, v ?? own.v);
  const { block } = event.getBlockHit();
  if (!shatters(block)) return void stick(own, at, block);
  own.dimension.runCommand(`setblock ${block.location.x} ${block.location.y} ${block.location.z} air destroy`);
  again(own, at, 0.8);
}));
world.afterEvents.projectileHitEntity.subscribe(guard("Treffer", event => {
  const own = event.projectile && flying.get(event.projectile.id), target = event.getEntityHit().entity;
  if (!own || !target?.isValid || own.pierced.has(target.id)) return;
  if (own.type.lobs) return void strike(own, event.location, own.v, target);
  own.pierced.add(target.id);
  const hit = bolt(own, target, own.v);
  if (hit && (own.pierced.size >= PIERCE || typeOf(target))) {                                  // (in einem Belagerungsgerät bleibt er stecken)
    flying.delete(own.entity.id);
    return void (own.entity.isValid && own.entity.remove());
  }
  again(own, event.location, hit ? 0.7 : 1);
}));
/** Der Bolzen fliegt hinter dem Getroffenen weiter: ein neues Geschoss mit dem Rest des Schwungs. */
function again(own, at, factor) {
  const { entity, dimension, v } = own, dir = unit(v), next = { x: v.x * factor, y: v.y * factor, z: v.z * factor };
  flying.delete(entity.id);
  if (entity.isValid) entity.remove();
  if (Math.hypot(next.x, next.y, next.z) < 0.5) return;
  system.run(() => {
    try {
      launch(dimension, { type: own.type, side: own.side, by: own.by, engine: own.engine, pickup: own.pickup, pierced: own.pierced }, { x: at.x + dir.x * 1.1, y: at.y + dir.y * 1.1 + 0.3, z: at.z + dir.z * 1.1 }, next);
    } catch {
      // am Rand des Geladenen
    }
  });
}

system.runInterval(() => {
  if (!flying.size) return;
  const now = system.currentTick;
  for (const own of [...flying.values()]) {
    if (own.entity.isValid) {
      own.p = own.entity.location;
      const v = own.entity.getVelocity();
      if (Math.hypot(v.x, v.y, v.z) > 0.05) own.v = v;
      if (now - own.born > 600) flying.delete(own.entity.id), own.entity.remove();
      else if (own.type.lobs && now % 2 === 0) particle(own.dimension, "smoke", own.p, { count: 1, spread: 0.1, speed: 0 });
      continue;
    }
    // fort: Hat er etwas getroffen, kommt die Meldung des Spiels erst einen Augenblick später
    own.lost ??= now;
    if (now - own.lost < 3) continue;
    // aus dem geladenen Gebiet geflogen (oder vom Spiel weggeräumt): zu Ende rechnen
    if (!own.type.lobs) {
      flying.delete(own.entity.id);
      continue;
    }
    own.rest ??= { points: path(own.p, own.v), i: 0 };
    const { points } = own.rest, a = points[own.rest.i], b = points[++own.rest.i];
    if (!b || b.y < -80) {
      flying.delete(own.entity.id);
      continue;
    }
    const hit = strikes(own.dimension, a, b);
    if (hit && hit !== "away") strike(own, hit.at, b.v);
  }
}, 1);

// Was aus dem Speicher kommt, flog oder steckte dort, als der Letzte ging: Hier weiß niemand mehr davon, und es steckte für immer in der Mauer
kind(SHOT, { load: shot => shot.remove() });
// Steckende Bolzen: aufheben, wer sie verschossen hat (oder wer sonst vorbeikommt); nach einer halben Minute zerfallen sie
system.runInterval(() => {
  if (!stuck.size) return;
  const now = system.currentTick;
  for (const [id, own] of stuck) {
    if (!own.entity.isValid || now > own.until) {
      stuck.delete(id);
      if (own.entity.isValid) own.entity.remove();
      continue;
    }
    if (!own.pickup) continue;
    const p = own.entity.location, player = everyone().find(one => one.dimension.id === own.dimension.id && Math.hypot(one.location.x - p.x, one.location.y + 0.9 - p.y, one.location.z - p.z) < 1.8);
    if (!player) continue;
    stuck.delete(id);
    own.entity.remove();
    hand(player, new ItemStack("kingdomsatwar:ballista_bolt"));
    sound(own.dimension, "random.pop", p, { volume: 0.2, pitch: 1.4 });
  }
}, 10);
