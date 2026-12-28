// Der Odem der sechs Arten (DragonBreath): ein Kegel vor dem Maul, gut anderthalb Sekunden lang, alle vier Ticks ein Treffer. Er geht nicht durch
// Mauern, zerstört nichts und verschont die eigene Seite.
//   Feuer brennt · Eis lässt erstarren · Blitz schlägt ein und verrät · Natur vergiftet und heilt Freunde · Erde schleudert und lähmt · Wasser stößt fort
import { world } from "@minecraft/server";
import { play } from "../../core/body.js";
import { alive, around, effect, heal, hurt, push } from "../../core/combat.js";
import { apply } from "../../core/effects.js";
import { LAG, particle, sound } from "../../core/fx.js";
import { clear, struck } from "../../core/ray.js";
import { now } from "../../core/time.js";
import { add, clamp, dist, dot, facing, len, mul, norm, sub } from "../../core/vec.js";
import { hasYielded, isAlly, ownerId } from "../bond.js";
import { SIT, flies, isDragon, stageOf } from "./data.js";

export const BREATH_TICKS = 36;
const CONE = Math.cos(22 * Math.PI / 180);
const NARROW = 1.5;

/** Ungefähre Lage des Mauls: gut drei Blöcke vor der Mitte. */
export function mouthOf(state) {
  const { dragon } = state, scale = stageOf(state).scale, ahead = facing(dragon.getRotation().y);
  return add(dragon.location, { x: ahead.x * 3.2 * scale, y: (state.saved.mode === SIT && !flies(state) ? 2.6 : 1.7) * scale, z: ahead.z * 3.2 * scale });
}
export const middleOf = entity => {
  const { center } = entity.getAABB();
  return center;
};

/**
 * Wo man das Maul beim Speien sieht: tiefer als oben, denn der Hals streckt sich dabei – und im Flug neigt sich der Rumpf mit (sechs Zehntel des Steigwinkels,
 * wie im Aussehen: animation „lean“). Nachgerechnet am Modell. `v`: seine Fahrt in Blöcken je Tick.
 */
function snoutOf(state, v) {
  const { dragon } = state, { scale } = stageOf(state), ahead = facing(dragon.getRotation().y), at = dragon.location;
  const young = clamp((1 - scale) / 0.72, 0, 1), reach = 3.45 - 0.62 * young;          // (Halbwüchsige: kürzerer Hals, größerer Kopf)
  if (!flies(state)) return add(at, { x: ahead.x * reach * scale, y: (1.6 - 0.95 * young) * scale, z: ahead.z * reach * scale });
  const wanted = clamp(Math.atan2(v.y, Math.max(Math.hypot(v.x, v.z), 0.08)), -1.08, 0.87) * 0.6;
  state.tilt = state.tilt === undefined ? wanted : state.tilt + (wanted - state.tilt) * 0.28;
  const far = reach * Math.cos(state.tilt) * scale;
  return add(at, { x: ahead.x * far, y: (0.95 - 0.3 * young + 3.1 * Math.sin(state.tilt)) * scale, z: ahead.z * far });
}

/** Beginnt den Odem in Richtung `direction` (Länge 1). `rider`: Er folgt dem Blick des Reiters. */
export function startBreath(state, direction) {
  const stage = stageOf(state);
  if (!stage.range || state.breath > 0 || state.cooldown > 0) return false;
  state.breath = BREATH_TICKS;
  state.cooldown = BREATH_TICKS + (state.order ? 20 : 60);                  // im Kriegsflug holt er schneller wieder Luft
  state.aim = direction;
  state.tilt = undefined;
  state.frost = undefined;
  const { dragon } = state;
  dragon.setProperty("kingdomsatwar:breath", true);
  play(dragon, flies(state) ? "breath_air" : "breath", { stop: "!query.property('kingdomsatwar:breath')", blend: 0.35, quiet: true });
  sound(dragon.dimension, `kaw.entity.dragon.breath.${state.element}`, dragon.location, { volume: 2, pitch: stage.pitch });
  return true;
}

export function stopBreath(state) {
  state.breath = 0;
  if (state.dragon.isValid) state.dragon.setProperty("kingdomsatwar:breath", false);
}

/** Der Strahl trifft, was der Reiter ansieht – vom Maul aus gerechnet, nicht aus seinen Augen; und so, wie er es sah: In voller Fahrt ist der Server schon
 *  ein paar Blöcke weiter, als sein Bildschirm zeigt. */
function riderAim(rider, mouth, range, v) {
  const eye = sub(rider.getHeadLocation(), mul(v, LAG)), look = rider.getViewDirection(), far = range + 5;
  let hit;
  try {
    hit = struck(rider.dimension, add(eye, mul(look, 2)), look, far)?.point;
  } catch {
    // über den Wolken: Oberhalb der Welt trifft der Blick keinen Block (das Spiel wirft dort)
  }
  const way = sub(hit ?? add(eye, mul(look, far)), mouth);
  return dot(norm(way), look) > 0.3 ? norm(way) : look;                      // (was hinter dem Maul liegt, zählt nicht)
}

/** Einen Tick lang speien; `rider`: der Spieler im Sattel. */
export function tickBreath(state, rider, foe) {
  if (state.cooldown > 0) state.cooldown--;
  // Er schlug zu, als der Drache noch Luft holte: Das gilt, sobald er wieder kann
  if (rider && !state.cooldown && now() < (state.eager ?? 0)) startBreath(state, rider.getViewDirection());
  if (state.breath <= 0) return;
  const { dragon } = state, mouth = mouthOf(state);
  const left = state.breath--;
  if (left <= 1) return stopBreath(state);
  if (left % 2) return;
  const range = stageOf(state).range;
  const v = dragon.getVelocity();
  const aim = rider ? riderAim(rider, mouth, range, v) : foe?.isValid ? norm(sub(foe.getHeadLocation(), mouth)) : state.aim ?? dragon.getViewDirection();
  blow(state, aim, range, v);
  if (left % 4 === 0) strike(state, mouth, aim, range, left, other => !rider && other.id !== foe?.id && (isPlayer(other) || ownerId(other) !== undefined || hasYielded(other)));
}
const isPlayer = entity => entity.typeId === "minecraft:player";

/** Womit seine Fahrt in den Strahl eingeht: Die Teilchen bremst die Luft (2,1 je Sekunde), den Drachen nicht – am Ende ihres Lebens (gut 0,6 Sekunden) sollen sie
 *  so weit vor dem Maul sein, als stünde er. */
const CARRY = 1.8 * 20;
/** Der Strahl: ein Ruf je zwei Ticks, die Teilchen fliegen selbst weiter. In voller Fahrt nehmen sie den Schwung des Drachen mit – sonst flöge er samt Reiter
 *  durch seine eigenen Flammen. Geteilt durch das Maß ihrer Geschwindigkeit steht er im Ziel selbst: So bleibt der Strahl so schmal wie im Stehen. */
function blow(state, aim, range, v) {
  const { scale } = stageOf(state);
  particle(state.dragon.dimension, `kingdomsatwar:odem_${state.element}`, sub(snoutOf(state, v), mul(v, LAG)),
    { "variable.aim": aim, "variable.range": range, "variable.size": 0.55 + scale * 0.45, "variable.count": 0, "variable.push": mul(v, CARRY) });
}

function reachable(dimension, mouth, target) {
  for (const point of [target.getHeadLocation(), middleOf(target)]) {
    if (dist(point, mouth) < 0.3 || clear(dimension, mouth, point)) return true;
  }
  return false;
}

/**
 * `spares(wesen)`: Wen er verschont, wenn ihn niemand führt – Mitspieler, was ihnen gehört, und Gefangene (Java: `DragonBreath.isBystander`). Er greift nie von sich aus einen Spieler
 * an; steht der Freund beim Kampf gegen denselben Zombie im Strahl, verbrannte er sonst mit (uralt: gut fünfzig Schaden in anderthalb Sekunden). Lenkt ihn ein Reiter, gilt, was PvP sagt.
 */
function strike(state, mouth, aim, range, left, spares) {
  const { dragon, element } = state, { dimension } = dragon;
  const damage = stageOf(state).attack * 0.35;
  const riders = new Set(dragon.getComponent("minecraft:rideable")?.getRiders().map(r => r.id) ?? []);
  let struck = false;
  for (const target of around(dimension, add(mouth, mul(aim, range / 2)), range * 0.5 + 4, dragon)) {
    if (riders.has(target.id)) continue;
    const way = sub(middleOf(target), mouth), far = len(way);
    if (far > range + 1 || far > NARROW && dot(norm(way), aim) < CONE) continue;
    if (!reachable(dimension, mouth, target)) continue;
    const ally = state.saved.owner === undefined ? isDragon(target) : isAlly(dragon, target);
    if (ally) {
      if (element === "nature") heal(target, 1.5);
      continue;
    }
    if (spares(target) || isPlayer(target) && !world.gameRules.pvp) continue;
    hurt(target, damage, dragon);
    if (!alive(target)) continue;
    affect(state, target, damage);
    if (element === "lightning" && !struck && left % 12 === 0) {
      struck = true;
      bolt(dimension, target);
      hurt(target, damage * 2.5, dragon, "lightning");
    }
  }
}

/** So viele Treffer eines Odems, und ein Gegner ist durchgefroren. */
const FROZEN = 4;
function affect(state, target, damage) {
  const { element, dragon } = state;
  switch (element) {
    case "fire":
      target.setOnFire(5, true);
      break;
    case "ice":
      effect(target, "slowness", 80, 2);
      state.frost ??= new Map();
      state.frost.set(target.id, (state.frost.get(target.id) ?? 0) + 1);
      if (state.frost.get(target.id) >= FROZEN) apply(target, "chilled", 80);     // erstarrt: Raureif, und der Frost zehrt an ihm
      break;
    case "lightning":
      apply(target, "glowing", 100);
      break;
    case "nature":
      effect(target, "poison", 80, 1);
      break;
    case "earth":
      push(target, dragon.location, 0.9 + damage * 0.03, 0.4);
      effect(target, "slowness", 40, 4);
      break;
    case "water":
      push(target, dragon.location, 1.2, 0.35);
      target.extinguishFire(true);
      break;
  }
}

/** Ein Blitz nur fürs Auge (der echte zündete Dächer an). */
function bolt(dimension, target) {
  const { x, y, z } = target.location;
  let at = { x, y, z };
  for (let i = 0; i < 9; i++) {
    const next = { x: x + (Math.random() - 0.5) * 2.4, y: y + (i + 1) * 1.6, z: z + (Math.random() - 0.5) * 2.4 };
    for (let f = 0; f < 1; f += 0.25) particle(dimension, "kingdomsatwar:odem_bolt", add(at, mul(sub(next, at), f)));
    at = next;
  }
  sound(dimension, "ambient.weather.lightning.impact", target.location, { volume: 0.8, pitch: 1.3 });
}
