// Der Odem der sechs Arten (DragonBreath): ein Kegel vor dem Maul, gut anderthalb Sekunden lang, alle vier Ticks ein Treffer. Er geht nicht durch
// Mauern, zerstört nichts und verschont die eigene Seite.
//   Feuer brennt · Eis lässt erstarren · Blitz schlägt ein und verrät · Natur vergiftet und heilt Freunde · Erde schleudert und lähmt · Wasser stößt fort
import { world } from "@minecraft/server";
import { play } from "../../core/body.js";
import { alive, around, effect, heal, hurt, push } from "../../core/combat.js";
import { apply } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { add, dot, facing, len, mul, norm, sub } from "../../core/vec.js";
import { isAlly } from "../bond.js";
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

/** Beginnt den Odem in Richtung `direction` (Länge 1). `rider`: Er folgt dem Blick des Reiters. */
export function startBreath(state, direction) {
  const stage = stageOf(state);
  if (!stage.range || state.breath > 0 || state.cooldown > 0) return false;
  state.breath = BREATH_TICKS;
  state.cooldown = BREATH_TICKS + (state.order ? 20 : 60);                  // im Kriegsflug holt er schneller wieder Luft
  state.aim = direction;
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

/** Der Strahl trifft, was der Reiter ansieht – vom Maul aus gerechnet, nicht aus seinen Augen. */
function riderAim(rider, mouth, range) {
  const eye = rider.getHeadLocation(), look = rider.getViewDirection(), far = range + 5;
  const hit = rider.dimension.getBlockFromRay(add(eye, mul(look, 2)), look, { maxDistance: far, includePassableBlocks: false, includeLiquidBlocks: false });
  const point = hit ? add(hit.block.location, hit.faceLocation) : add(eye, mul(look, far));
  const way = sub(point, mouth);
  return dot(norm(way), look) > 0.3 ? norm(way) : look;                      // (was hinter dem Maul liegt, zählt nicht)
}

/** Einen Tick lang speien; `rider`: der Spieler im Sattel. */
export function tickBreath(state, rider, foe) {
  if (state.cooldown > 0) state.cooldown--;
  if (state.breath <= 0) return;
  const { dragon } = state, mouth = mouthOf(state);
  const left = state.breath--;
  if (left <= 1) return stopBreath(state);
  if (left % 2) return;
  const range = stageOf(state).range;
  const aim = rider ? riderAim(rider, mouth, range) : foe?.isValid ? norm(sub(foe.getHeadLocation(), mouth)) : state.aim ?? dragon.getViewDirection();
  blow(dragon.dimension, state.element, mouth, aim, range, stageOf(state).scale);
  if (left % 4 === 0) strike(state, mouth, aim, range, left);
}

/** Der Strahl: ein Ruf je zwei Ticks, die Teilchen fliegen selbst weiter. */
function blow(dimension, element, mouth, aim, range, scale) {
  particle(dimension, `kingdomsatwar:odem_${element}`, mouth, { "variable.aim": aim, "variable.range": range, "variable.size": 0.55 + scale * 0.45, "variable.count": 0 });
}

function reachable(dimension, mouth, target) {
  for (const point of [target.getHeadLocation(), middleOf(target)]) {
    const way = sub(point, mouth), far = len(way);
    if (far < 0.3 || !dimension.getBlockFromRay(mouth, norm(way), { maxDistance: far, includeLiquidBlocks: false, includePassableBlocks: false })) return true;
  }
  return false;
}

function strike(state, mouth, aim, range, left) {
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
    if (target.typeId === "minecraft:player" && !world.gameRules.pvp) continue;
    hurt(target, damage, dragon);
    if (!alive(target)) continue;
    affect(element, target, dragon, damage);
    if (element === "lightning" && !struck && left % 12 === 0) {
      struck = true;
      bolt(dimension, target);
      target.applyDamage(damage * 2.5, { cause: "lightning", damagingEntity: dragon });
    }
  }
}

function affect(element, target, dragon, damage) {
  switch (element) {
    case "fire":
      target.setOnFire(5, true);
      break;
    case "ice":
      effect(target, "slowness", 80, 2);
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
