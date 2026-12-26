// Geschosse, die ein Script lenkt: Das Wesen fliegt mit der Bewegung des Spiels (so gleitet es auf jedem Bildschirm), Treffer und Wirkung stehen hier.
//
//   shoot("kingdomsatwar:ink_bolt", player, from, { x, y, z }, {
//     life: 70, gravity: 0,            so lange fliegt es (Ticks), so stark fällt es
//     look: 0,                         Gestalt (Eigenschaft kingdomsatwar:look)
//     steer(shot, velocity) { return … },   jeden Tick: neue Geschwindigkeit (nichts: bleibt)
//     trail(at, shot, t) { … },        jeden zweiten Tick: Spur
//     strike(entity, shot, at) { … },  trifft ein Wesen, das getroffen werden darf (durch Verbündete fliegt es hindurch)
//     ground(at, block, face, shot) { … },  trifft einen Block
//     end(at, shot) { … },             Zeit um, ohne zu treffen
//   });
import { system, world } from "@minecraft/server";
import { every, guard, report } from "../core/time.js";
import { foe } from "./lib.js";

/** Kennung des Geschosses -> { shot, player, options, born, velocity } */
const flying = new Map();

const call = (state, name, ...args) => {
  if (!state.options[name]) return undefined;
  try {
    return state.options[name](...args);
  } catch (error) {
    report(`Geschoss ${state.shot.typeId ?? state.id}.${name}`, error);
    return undefined;
  }
};

export function shoot(id, player, from, velocity, options = {}) {
  let shot;
  try {
    shot = player.dimension.spawnEntity(id, from);
  } catch (error) {
    if (!/unloaded|LocationInUnloaded/i.test(String(error))) report("Geschoss", `${id}: ${error}`);
    return undefined;
  }
  if (options.look !== undefined) shot.setProperty("kingdomsatwar:look", options.look);
  const flight = shot.getComponent("minecraft:projectile");
  flight.owner = player;
  if (options.gravity !== undefined) flight.gravity = options.gravity;
  if (options.inertia !== undefined) flight.airInertia = flight.liquidInertia = options.inertia;
  flight.shoot(velocity);
  flying.set(shot.id, { id, shot, player, options, born: options.born ?? system.currentTick, velocity });
  return shot;
}
export const isShot = entity => flying.has(entity?.id);

/** Hängt dieselben Regeln an ein Geschoss, das das Spiel selbst abgefeuert hat (Pfeile, Wurfmesser). */
export function adopt(shot, player, options = {}) {
  flying.set(shot.id, { id: shot.typeId, shot, player, options, born: system.currentTick, velocity: shot.getVelocity(), adopted: true });
}

const gone = shot => {
  try {
    if (shot.isValid) shot.remove();
  } catch {
    // das Spiel hat es schon entfernt
  }
};

every(1, () => {
  for (const [id, state] of flying) {
    const { shot, options } = state, t = system.currentTick - state.born;
    if (!shot.isValid) {
      if (t > 2 && system.currentTick - (state.lost ??= system.currentTick) > 2) flying.delete(id);      // der Treffer wird noch gemeldet
      continue;
    }
    state.at = { ...shot.location };
    if (state.adopted) state.velocity = shot.getVelocity();
    if (options.life && t > options.life) {
      flying.delete(id);
      call(state, "end", state.at, shot);
      gone(shot);
      continue;
    }
    if (options.steer) {
      const now = shot.getVelocity(), next = call(state, "steer", shot, now, t);
      if (next === false) {
        flying.delete(id);
        gone(shot);
        continue;
      }
      if (next) shot.getComponent("minecraft:projectile").shoot((state.velocity = next));
    }
    if (options.trail && t % 2 === 0) call(state, "trail", state.at, shot, t);
  }
}, "Geschosse");

world.afterEvents.projectileHitEntity.subscribe(guard("Geschoss trifft", event => {
  const key = event.projectile?.id, state = flying.get(key);
  if (!state) return;
  const entity = event.getEntityHit()?.entity;
  const { options, player } = state, other = flying.get(entity?.id);
  // Zwei unserer Geschosse stoßen zusammen: Das andere fliegt weiter wie zuvor
  if (other && other.shot.isValid) other.shot.getComponent("minecraft:projectile").shoot(other.velocity);
  if (!entity?.isValid || !(options.canHit ? options.canHit(entity) : foe(player, entity))) {
    // ein Verbündeter: es fliegt dahinter weiter
    if (state.adopted || !player.isValid) return;
    const v = state.velocity, long = Math.hypot(v.x, v.y, v.z) || 1, beyond = 1.6;
    flying.delete(key);
    gone(state.shot);
    const at = event.location;
    shoot(state.id, player, { x: at.x + (v.x / long) * beyond, y: at.y + (v.y / long) * beyond, z: at.z + (v.z / long) * beyond }, v, { ...options, born: state.born });
    return;
  }
  flying.delete(key);
  call(state, "strike", entity, state.shot, event.location, event.hitVector);
  if (!options.stays) gone(state.shot);
}));
world.afterEvents.projectileHitBlock.subscribe(guard("Geschoss trifft Block", event => {
  const key = event.projectile?.id, state = flying.get(key);
  if (!state) return;
  flying.delete(key);
  const hit = event.getBlockHit();
  call(state, "ground", event.location, hit?.block, hit?.face, state.shot);
  if (!state.options.stays) gone(state.shot);
}));
