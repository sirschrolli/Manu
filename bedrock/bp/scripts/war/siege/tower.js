// Der Belagerungsturm (Java: siege/SiegeTowerEntity): Einer schiebt, bis zu acht Krieger stehen oben. Springen lässt die Fallbrücke nach vorn fallen, bis sie
// auf den Zinnen oder dem Wehrgang aufliegt; dann stürmen die Soldaten einer nach dem anderen hinüber, Spieler gehen mit Ducken. Noch einmal springen zieht sie
// hoch – erst dann rollt der Turm wieder. Drei Leitern setzen ein Stockwerk auf (Plattform 7, 10 oder 13 Blöcke hoch), geduckt mit einer Axt nimmt man eins ab.
import { ItemStack, system } from "@minecraft/server";
import { count, hand, take } from "../../core/coins.js";
import { particle, sound } from "../../core/fx.js";
import { actionbar, join } from "../../core/text.js";
import { later } from "../../core/time.js";
import { fighterOf } from "../fighter.js";
import { order } from "../army/men.js";
import { HOLD } from "../army/types.js";
import { forward } from "./aim.js";
import { soldiersOn } from "./crew.js";
import { K, S, arrivals, chores, healthLine, mayDismantle, nameOf, pages, riders, saveEngine, steer, stir, turnToward, uses, vehicles } from "./engine.js";

export const BASE = 7, STOREY = 3, MOST = 2, LADDERS = 3, HINGE = 23 / 16, BRIDGE = 3;
const HALF = 0.8, FLATTEST = 50, STEEPEST = 140, SWEEP = 1.5, RAD = Math.PI / 180;
const isTower = g => g.type.id === "siege_tower";
export const platform = g => BASE + STOREY * (g.own.s ?? 1);
export const bridgeUp = g => !g.bridgeGoal && (g.bridge ?? 0) <= 0.01;
/** Liegt die Brücke auf, und kann man drüben stehen? */
export const open = g => g.bridgeGoal > 0 && g.bridge >= g.bridgeGoal - 0.01 && !!g.landing;
const hinge = g => {
  const p = g.entity.location, f = forward(g.yaw);
  return { x: p.x + f.x * HINGE, y: p.y + platform(g), z: p.z + f.z * HINGE };
};
arrivals.push(g => {
  if (!isTower(g)) return;
  g.bridge = 0;
  g.entity.triggerEvent(`kaw:storeys_${g.own.s ?? 1}`);
  g.entity.setProperty("kingdomsatwar:look", g.own.s ?? 1);
  g.entity.setProperty("kingdomsatwar:bridge", 0);
});

// ------------------------------------------------------------------------------------------------ Wohin die Brücke fällt
const THIN = /slab|carpet|snow_layer|pressure_plate|trapdoor/;
const hard = block => !!block && !block.isAir && !block.isLiquid && !/torch|short_grass|tall_grass|fern|flower|sapling|vine|lever|button|sign|banner|rail$|candle|lantern|ladder/.test(block.typeId);
/** Wie hoch die Oberseite eines Blocks über seinem Boden liegt. */
const top = block => (/_slab$/.test(block.typeId) && block.permutation.getState("minecraft:vertical_half") === "bottom" ? 0.5 : /_wall$|fence$/.test(block.typeId) ? 1.5 : THIN.test(block.typeId) && !/slab/.test(block.typeId) ? 0.1 : 1);
/** Schwenkt vom Winkel `from` nach vorn, bis die Unterseite auf einen Block trifft: { angle, block } oder nichts. */
function sweep(g, from = 0) {
  const { dimension } = g.entity, f = forward(g.yaw), h = hinge(g), side = { x: -f.z, z: f.x }, hollow = new Set();
  let before = from;
  for (let angle = Math.max(from, 10); angle <= STEEPEST; angle += SWEEP) {
    const sin = Math.sin(angle * RAD), cos = Math.cos(angle * RAD);
    for (let s = 0.5; s <= BRIDGE + 1e-3; s += 0.5) {
      for (let w = -1; w <= 1; w++) {
        const x = h.x + f.x * (sin * s + cos * 0.2) + side.x * w * HALF, y = h.y + cos * s - sin * 0.2, z = h.z + f.z * (sin * s + cos * 0.2) + side.z * w * HALF, key = `${Math.floor(x)},${Math.floor(y)},${Math.floor(z)}`;
        if (hollow.has(key)) continue;
        const block = dimension.getBlock({ x, y, z });
        if (!hard(block)) hollow.add(key);
        else if (y - Math.floor(y) <= top(block)) return { angle: before, block: block.location };
      }
    }
    before = angle;
  }
  return undefined;
}
/** Die höchste Stelle zwischen `high` und `low` in dieser Säule, auf der ein Krieger stehen kann. */
function stand(dimension, x, z, high, low) {
  for (let y = Math.floor(high); y >= Math.floor(low) - 1; y--) {
    const block = dimension.getBlock({ x, y, z });
    if (!hard(block)) continue;
    const surface = y + Math.min(1, top(block)) + (top(block) > 1 ? 0.5 : 0);
    if (surface > high + 0.01 || surface < low) return undefined;         // eine Wand – oder zu tief
    return [0.1, 1.1].every(up => !hard(dimension.getBlock({ x, y: surface + up, z }))) ? { x: Math.floor(x) + 0.5, y: surface, z: Math.floor(z) + 0.5 } : undefined;
  }
  return undefined;
}
/** Wo man drüben ankommt: von der Spitze der Brücke zurück zum Turm gesucht – so landet man auf dem Wehrgang, nicht auf den Zinnen davor. */
function arrival(g, angle) {
  const f = forward(g.yaw), h = hinge(g), sin = Math.max(0.05, Math.sin(angle * RAD)), far = BRIDGE * Math.sin(angle * RAD);
  for (let d = far + 0.4; d >= 0.4; d -= 0.5) {
    const y = h.y + Math.min(d, far) / sin * Math.cos(angle * RAD), spot = stand(g.entity.dimension, h.x + f.x * d, h.z + f.z * d, y + 0.8, y - 2.4);
    if (spot) return spot;
  }
  return undefined;
}
/** { angle, rest, spot } – oder { problem }: warum es nicht geht. */
export function survey(g) {
  const hit = sweep(g);
  if (!hit) return { problem: "no_wall" };
  if (hit.angle < FLATTEST) return { problem: "too_high" };
  const spot = arrival(g, hit.angle);
  return spot ? { angle: hit.angle, rest: hit.block, spot } : { problem: "no_room" };
}

// ------------------------------------------------------------------------------------------------ Brücke
export function lower(g, by) {
  if (g.bridgeGoal) return true;
  const found = survey(g), h = hinge(g), { dimension } = g.entity;
  if (found.problem) {
    if (by?.typeId === "minecraft:player") actionbar(by, "§c", K(`bridge.${found.problem}`)), g.hud = system.currentTick + 50;
    sound(dimension, "block.chain.hit", h, { volume: 0.8, pitch: 0.6 });
    return false;
  }
  Object.assign(g, { bridgeGoal: found.angle, fall: 0, rest: found.rest, landing: found.spot, cross: 12, active: true });
  sound(dimension, "block.chain.break", h, { volume: 1.2, pitch: 0.55 });
  sound(dimension, "open.wooden_trapdoor", h, { volume: 1.2, pitch: 0.5 });
  stir(g);
  return true;
}
export function raise(g) {
  if (!g.bridgeGoal) return;
  Object.assign(g, { bridgeGoal: 0, landing: undefined, rest: undefined });
  sound(g.entity.dimension, "crossbow.loading.start", hinge(g), { volume: 1, pitch: 0.45 });
  stir(g);
}
vehicles.jump = (g, player) => void (isTower(g) && (g.bridgeGoal ? raise(g) : lower(g, player)));
vehicles.rolls = (g, drive) => {
  if (!isTower(g) || !drive || bridgeUp(g)) return true;
  const player = riders(g)[0];
  if (player?.typeId === "minecraft:player" && system.currentTick > (g.hud ?? 0) - 6) actionbar(player, "§c", K("bridge.raise_first")), g.hud = system.currentTick + 40;
  return false;
};
chores.push((g, now) => {
  if (!isTower(g)) return;
  const goal = g.bridgeGoal ?? 0;
  if (g.bridge !== goal) {
    if (g.bridge < goal) {
      g.fall = Math.min(g.fall + 0.7, 11);
      g.bridge = Math.min(goal, g.bridge + g.fall);
      if (g.bridge >= goal) slam(g);
    } else {
      g.bridge = Math.max(goal, g.bridge - 2.2);
      if (!g.bridge) sound(g.entity.dimension, "close.wooden_trapdoor", hinge(g), { volume: 1.2, pitch: 0.5 }), g.active = false;
      else if (now % 6 === 0) sound(g.entity.dimension, "crossbow.loading.middle", hinge(g), { volume: 0.7, pitch: 0.4 });
    }
    g.entity.setProperty("kingdomsatwar:bridge", g.bridge);
  }
  if (!goal || g.bridge < goal) return;
  if (now % 20 === 0) recheck(g);
  if (open(g) && --g.cross <= 0) cross(g);
});
function slam(g) {
  const f = forward(g.yaw), h = hinge(g), a = g.bridgeGoal * RAD, tip = { x: h.x + f.x * BRIDGE * Math.sin(a), y: h.y + BRIDGE * Math.cos(a), z: h.z + f.z * BRIDGE * Math.sin(a) }, { dimension } = g.entity;
  sound(dimension, "mob.zombie.wood", tip, { volume: 1.6, pitch: 0.55 });
  sound(dimension, "dig.wood", tip, { volume: 1, pitch: 0.6 });
  particle(dimension, "block", tip, { block: dimension.getBlock(g.rest)?.typeId ?? "minecraft:stone_bricks", count: 30, spread: { x: 0.6, y: 0.1, z: 0.6 }, speed: 0.15 });
  particle(dimension, "poof", tip, { count: 8, spread: 0.4, speed: 0.02 });
  for (const rider of riders(g).slice(1)) if (rider.typeId === "minecraft:player") actionbar(rider, "§6", K("bridge.cross"));
  g.hud = system.currentTick + 50;
}
/** Ist der Block unter der Brücke zerschlagen, fällt sie weiter – oder wird hochgezogen. */
function recheck(g) {
  if (g.rest && hard(g.entity.dimension.getBlock(g.rest))) return;
  const hit = sweep(g, g.bridgeGoal), spot = hit && arrival(g, hit.angle);
  if (!spot) return raise(g);
  Object.assign(g, { fall: 0, bridgeGoal: hit.angle, rest: hit.block, landing: spot });
}
/** Ein freier Platz drüben: nebeneinander, nicht übereinander. */
function spotFor(g, i) {
  const { landing: at } = g, f = forward(g.yaw);
  for (const lane of [[0, 1, -1], [1, -1, 0], [-1, 0, 1]][i % 3]) {
    const spot = stand(g.entity.dimension, at.x - f.z * lane * 0.9, at.z + f.x * lane * 0.9, at.y + 0.6, at.y - 1.2);
    if (spot && !g.entity.dimension.getEntities({ location: spot, maxDistance: 0.6, excludeTypes: ["minecraft:item"] }).length) return spot;
  }
  return at;
}
/** Der nächste Soldat stürmt hinüber und hält dort Stellung (wer schiebt, bleibt beim Turm). */
function cross(g) {
  const man = riders(g).slice(1).find(r => r.typeId !== "minecraft:player"), f = man && fighterOf(man);
  g.cross = 7;
  if (!f) return;
  const spot = spotFor(g, (g.crossed = (g.crossed ?? 0) + 1));
  f.gun = undefined;
  f.resting = undefined;
  g.entity.getComponent("minecraft:rideable").ejectRider(man);
  man.setProperty("kingdomsatwar:rest", 0);
  man.teleport(spot, { rotation: { x: 0, y: g.yaw } });
  order(f, HOLD, spot);
  sound(man.dimension, "step.wood", spot, { volume: 1, pitch: 0.8 });
}
// Wer sich oben duckt, geht über die Brücke auf die Mauer – sonst klettert er hinten die Leiter hinunter
const aboard = new Map();
chores.push((g, now) => {
  if (!isTower(g) || now % 2) return;
  const here = riders(g), before = aboard.get(g.id) ?? [];
  for (const player of before) {
    if (!player.isValid || here.some(r => r.id === player.id) || player.getComponent("minecraft:riding")) continue;
    const f = forward(g.yaw), p = g.entity.location, at = open(g) ? spotFor(g, 0) : { x: p.x - f.x * 2.2, y: p.y + 0.1, z: p.z - f.z * 2.2 };
    later(1, () => player.isValid && player.tryTeleport(at, { keepVelocity: false }), "Vom Turm");
  }
  aboard.set(g.id, here.slice(1).filter(r => r.typeId === "minecraft:player"));
});

// ------------------------------------------------------------------------------------------------ Der Sturm (Mannschaft)
vehicles.storm = (g, f, now) => {
  const { orders: o, entity } = g;
  if (!o.at || !bridgeUp(g)) return 0;
  g.active = true;
  const p = entity.location, far = Math.hypot(o.at.x - p.x, o.at.z - p.z), straight = Math.atan2(p.x - o.at.x, o.at.z - p.z) / RAD, left = turnToward(g, far > 7 ? steer(g, o.at, now, 6.5) ?? straight : straight, g.type.turn), stands = g.barrier === "wall" || far < HINGE + 1;
  if (left < 12 && now % 10 === 0 && (stands || (o.idle ?? 0) > 40) && !survey(g).problem) {
    lower(g, f.entity);
    o.at = undefined;
    return 0;
  }
  if (left < 12 && !g.speed) {
    if ((o.idle = (o.idle ?? 0) + 1) > 120) return o.at = undefined, g.active = false, 0;
  } else o.idle = 0;
  return left < 20 && far > 0.8 ? 1 : 0;
};
const inherited = vehicles.status;
vehicles.status = (g, rider) => {
  if (!isTower(g)) return inherited(g, rider);
  if (rider) return open(g) ? join("§6", K("bridge.cross")) : join("§7", K("controls.siege_tower.rider"));
  const bridge = open(g) ? join("§a", S("bridge.down"), "§r") : bridgeUp(g) ? join("§7", S("bridge.up"), "§r") : join("§e", S("bridge.moving"), "§r");
  return S("status.siege_tower", join("§6", nameOf(g), "§r"), bridge, Math.max(0, riders(g).length - 1), healthLine(g));
};

// ------------------------------------------------------------------------------------------------ Stockwerke
export function rebuild(g, player, change) {
  const now = g.own.s ?? 1, free = player.getGameMode() === "Creative", { entity } = g, no = (id, ...args) => (actionbar(player, "§c", S(id, ...args)), true);
  if (!mayDismantle(g, player)) return no("not_yours");
  if (change > 0 && now >= MOST) return no("tower.highest");
  if (change < 0 && now <= 0) return no("tower.lowest");
  if (!bridgeUp(g)) return actionbar(player, "§c", K("bridge.raise_first")), true;
  if (change > 0 && !free && count(player, "minecraft:ladder") < LADDERS) return no("tower.ladders", LADDERS);
  const p = entity.location, high = p.y + platform(g) + 1.5;
  if (change > 0) for (const x of [-1.2, 0, 1.2]) for (const z of [-1.2, 0, 1.2]) for (let y = 0.1; y < STOREY; y++) if (hard(entity.dimension.getBlock({ x: p.x + x, y: high + y, z: p.z + z }))) return no("tower.no_room");
  // das neue Stockwerk ist ein anderer Körper mit anderen Plätzen: Wer oben steht, steigt kurz ab und wieder auf
  const crew = riders(g), ride = entity.getComponent("minecraft:rideable");
  ride.ejectRiders();
  g.own.s = now + change;
  saveEngine(g);
  entity.triggerEvent(`kaw:storeys_${g.own.s}`);
  entity.setProperty("kingdomsatwar:look", g.own.s);
  aboard.delete(g.id);
  later(3, () => entity.isValid && crew.forEach(rider => rider.isValid && entity.getComponent("minecraft:rideable")?.addRider(rider)), "Wieder an Bord");
  if (change > 0 && !free) take(player, "minecraft:ladder", LADDERS);
  else if (change < 0 && !free) hand(player, new ItemStack("minecraft:ladder", LADDERS));
  const head = { x: p.x, y: p.y + platform(g), z: p.z };
  sound(entity.dimension, "dig.wood", head, { volume: 1.2, pitch: 0.7 });
  sound(entity.dimension, "SoundEvents.LADDER_PLACE", head, { volume: 1, pitch: 0.8 });
  particle(entity.dimension, "block", { ...head, y: head.y - 1.5 }, { block: "minecraft:oak_planks", count: 30, spread: { x: 1.2, y: 1.2, z: 1.2 }, speed: 0.08 });
  actionbar(player, "§6", S("tower.height", nameOf(g), platform(g)));
  return true;
}
uses.push((g, player, item, sneaking) => {
  if (!isTower(g) || !item) return false;
  if (item.typeId === "minecraft:ladder" && !sneaking) return rebuild(g, player, 1);
  return item.hasTag("minecraft:is_axe") && sneaking ? rebuild(g, player, -1) : false;
});
pages.push((g, player, again) => {
  if (!isTower(g) || !mayDismantle(g, player)) return [];
  const n = g.own.s ?? 1;
  return [
    soldiersOn(g).length || riders(g).length ? { text: K(g.bridgeGoal ? "bridge.lift" : "bridge.drop"), icon: "textures/items/chain", run: () => (g.bridgeGoal ? raise(g) : lower(g, player)) } : undefined,
    n < MOST && { text: K("storey.add"), info: K("storey.add.info", LADDERS, platform(g) + STOREY), icon: "textures/blocks/ladder", run: () => (rebuild(g, player, 1), again()) },
    n > 0 && { text: K("storey.remove"), info: K("storey.remove.info", platform(g) - STOREY), icon: "textures/items/iron_axe", run: () => (rebuild(g, player, -1), again()) },
  ];
});
