// Ziehen: Ein Gerät an der Leine rollt starr hinter dem her, der sie hält – am besten hinter einem Pferd. Wer ein Pferd an der Leine führt und geduckt auf das
// Gerät tippt (oder im Fenster „Pferd vorspannen“ wählt), spannt es vor. Je schwerer die Last, desto langsamer geht das Zugtier; am Zaunpfahl bleibt es stehen.
import { system } from "@minecraft/server";
import { sound } from "../../core/fx.js";
import { actionbar } from "../../core/text.js";
import { mountBelow } from "../../core/riding.js";
import { K, S, claims, nameOf, pages, stir, towing, uses, wrap } from "./engine.js";
import { bridgeUp, raise } from "./tower.js";
import { towLength } from "./types.js";

const MOST = 0.9, HORSE = /horse$|donkey$|mule$|camel$|mammoth$|primeval_elk$/;
const lead = entity => entity.getComponent("minecraft:leashable");
const holderOf = entity => {
  try {
    const leash = lead(entity);
    return leash?.isLeashed ? leash.leashHolder : undefined;
  } catch {
    return undefined;
  }
};
/** Wahr, solange es am Seil hängt (dann fährt es nicht selbst). */
towing.pull = (g, now) => {
  const { entity, type } = g;
  if (!g.leash && now % 5) return false;
  const holder = holderOf(entity);
  g.leash = !!holder;
  if (!holder?.isValid || holder.dimension.id !== entity.dimension.id) return false;
  if (holder.typeId === "minecraft:leash_knot") return true;
  const p = entity.location, q = holder.location, dx = q.x - p.x, dz = q.z - p.z, far = Math.hypot(dx, dz), slack = far - towLength(type);
  if (slack <= 0.02 || far > 24) return true;
  if (type.id === "siege_tower" && !bridgeUp(g)) return raise(g), true;
  const step = Math.min(slack, MOST), yaw = Math.atan2(-dx, dz) * 180 / Math.PI, by = wrap(yaw - g.yaw), rate = 2 + step * 30;
  g.yaw = wrap(g.yaw + Math.max(-rate, Math.min(rate, by)));
  const next = { x: p.x + dx / far * step, y: p.y, z: p.z + dz / far * step }, block = entity.dimension.getBlock({ ...next, y: p.y + 0.1 }), over = entity.dimension.getBlock({ ...next, y: p.y + 1.1 });
  const solid = b => !!b && !b.isAir && !b.isLiquid && !/grass$|fern|flower|snow_layer|carpet|torch|rail|sapling|bush|vine|web/.test(b.typeId);
  if (solid(over)) return entity.setRotation({ x: 0, y: g.yaw }), true;                      // ein Hindernis hält es auf
  if (solid(block)) entity.teleport({ ...next, y: Math.floor(p.y + 0.1) + 1.02 }, { rotation: { x: 0, y: g.yaw } });
  else {
    const v = entity.getVelocity();
    entity.applyImpulse({ x: dx / far * step - v.x, y: 0, z: dz / far * step - v.z });
    entity.setRotation({ x: 0, y: g.yaw });
  }
  if (type.drag >= 0 && now % 5 === 0) (mountBelow(holder) ?? holder).addEffect("slowness", 15, { amplifier: type.drag, showParticles: false });
  if (now % 7 === 0) sound(entity.dimension, "step.wood", p, { volume: 0.7, pitch: 0.6 });
  return true;
};
/** Das Pferd, das der Spieler gerade an der Leine führt oder reitet. */
export function horseOf(player) {
  const under = mountBelow(player);
  if (under && HORSE.test(under.typeId)) return under;
  return player.dimension.getEntities({ location: player.location, maxDistance: 12 }).find(e => HORSE.test(e.typeId) && holderOf(e)?.id === player.id);
}
export function hitch(g, player, horse) {
  const leash = lead(g.entity);
  if (!leash || !horse) return false;
  if (leash.isLeashed) leash.unleash();
  if (holderOf(horse)) lead(horse).unleash();
  leash.leashTo(horse);
  g.leash = true;
  stir(g);
  sound(player.dimension, "leashknot.place", horse.location, { volume: 1 });
  sound(player.dimension, "block.chain.place", g.entity.location, { volume: 0.8, pitch: 0.8 });
  actionbar(player, "§6", S("hitched", horse.nameTag || { translate: horse.localizationKey }, nameOf(g)));
  return true;
}
export function unhitch(g) {
  const leash = lead(g.entity);
  if (leash?.isLeashed) leash.unleash();
  g.leash = false;
}
/** Führt er gerade ein Pferd an der Leine? Dann heißt „geduckt“ vorspannen – auch am Planwagen, dessen Laderaum sonst aufginge. */
const leading = player => {
  const horse = horseOf(player);
  return horse && holderOf(horse)?.id === player.id ? horse : undefined;
};
claims.push((g, player) => !!leading(player));
uses.push((g, player, item, sneaking) => {
  const horse = sneaking && leading(player);
  return !!horse && hitch(g, player, horse);
});
pages.push((g, player, again) => {
  const horse = horseOf(player), tied = holderOf(g.entity), out = [];
  if (horse && tied?.id !== horse.id) out.push({ text: K("hitch"), info: horse.nameTag || { translate: horse.localizationKey }, icon: "textures/items/lead", run: () => hitch(g, player, horse) });
  if (tied) out.push({ text: K("unhitch"), icon: "textures/items/shears", run: () => (unhitch(g), system.currentTick && again()) });
  return out;
});
