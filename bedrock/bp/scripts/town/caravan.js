// Was man von einer Karawane sieht: der Führer und zwei Packlamas am Strick. Bricht sie auf, ziehen sie in Richtung des Dorfs davon; kommt sie heim und ist
// jemand da, der es sieht, kommen sie die Straße herauf zum Tisch und liefern den Erlös ab. Die Fahrt selbst rechnet der Kartentisch (maptable.js): Diese
// drei werden nie gespeichert, nichts kann ihnen etwas anhaben, und sie sind fort, sobald sie außer Sicht sind.
import { system, world } from "@minecraft/server";
import { look } from "../core/body.js";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { go, mind, rethink, stroll } from "../core/mind.js";
import { guard } from "../core/time.js";
import { flat, norm } from "../core/vec.js";
import { STROLL, standNear, standable } from "../core/walk.js";
import { groundAt } from "../world/ground.js";
import { hold } from "./people.js";

const LEADER = "kingdomsatwar:caravan_leader", LLAMA = "minecraft:trader_llama", PACK = "kaw_caravan_pack";
/** So lange ist er höchstens zu sehen; so weit zieht er davon; so weit weg taucht er bei der Heimkehr auf. */
const LIFETIME = 1400, DEPART = 40, APPEAR = 34;
/** Kennung des Führers -> { from, goal, deliver, pack: Lamas, since } – nur im Speicher */
const trains = new Map();

const ground = (dimension, x, z, y) => {
  for (let dy = 2; dy >= -4; dy--) if (standable(dimension, { x, y: Math.floor(y) + dy, z })) return Math.floor(y) + dy;
  const found = groundAt(dimension, Math.floor(x), Math.floor(z));
  return found && !found.water ? found.y + 1 : undefined;
};
const way = (from, to) => (flat(from, to) < 0.01 ? { x: 0, y: 0, z: 1 } : norm({ x: to.x - from.x, y: 0, z: to.z - from.z }));

function start(dimension, from, goal, deliver) {
  const leader = dimension.spawnEntity(LEADER, from), d = way(from, goal), yaw = Math.atan2(-d.x, d.z) * 180 / Math.PI, train = { from, goal, deliver, pack: [], since: system.currentTick };
  trains.set(leader.id, train);
  leader.setRotation({ x: 0, y: yaw });
  look(leader, Math.floor(Math.random() * 3));
  rethink(leader);
  let before = leader;
  for (let i = 0; i < 2; i++) {
    const at = { x: from.x - d.x * 1.9 - d.z * i * 1.4, y: from.y, z: from.z - d.z * 1.9 + d.x * i * 1.4 }, y = ground(dimension, at.x, at.z, from.y);
    if (y === undefined) continue;
    const llama = dimension.spawnEntity(LLAMA, { ...at, y });
    llama.addTag(PACK);
    llama.setRotation({ x: 0, y: yaw });
    llama.getComponent("minecraft:leashable")?.leashTo(before);
    train.pack.push(llama);
    before = llama;
  }
  sound(dimension, "mob.llama.idle", from, { volume: 0.8 });
  return leader;
}

/** Sie bricht auf: in Richtung des Dorfs, vierzig Blöcke weit. */
export function setOff(dimension, table, to) {
  const d = way(table, to), at = r => ({ x: table.x + d.x * r, z: table.z + d.z * r }), a = at(3.2), b = at(DEPART);
  const y = ground(dimension, a.x, a.z, table.y);
  if (y === undefined) return undefined;
  return start(dimension, { ...a, y }, { ...b, y: ground(dimension, b.x, b.z, table.y) ?? table.y });
}
/** Sie kommt heim: aus der Richtung des Dorfs; wahr, wenn sie irgendwo auftauchen konnte. `deliver` läuft, sobald sie am Tisch ist (oder verschwindet). */
export function appear(dimension, table, from, deliver) {
  const d = way(table, from), goal = standNear(dimension, { x: table.x + d.x * 2, y: table.y, z: table.z + d.z * 2 }, { to: 2 }) ?? table;
  for (const [turn, r] of [[0, APPEAR], [25, APPEAR], [-25, APPEAR], [50, APPEAR], [-50, APPEAR], [0, APPEAR * 0.6]]) {
    const a = turn * Math.PI / 180, x = table.x + (d.x * Math.cos(a) - d.z * Math.sin(a)) * r, z = table.z + (d.x * Math.sin(a) + d.z * Math.cos(a)) * r;
    if (!dimension.isChunkLoaded({ x, y: table.y, z })) continue;
    const y = ground(dimension, x, z, table.y);
    if (y === undefined || Math.abs(y - table.y) > 12) continue;
    start(dimension, { x: Math.floor(x) + 0.5, y, z: Math.floor(z) + 0.5 }, goal, deliver);
    return true;
  }
  return false;
}

mind(LEADER, {
  adopt(entity) {
    const train = trains.get(entity.id);
    // von früher (gespeichert, bevor die Welt zuging): Die Fahrt läuft längst ohne ihn weiter
    if (!train && entity.hasTag(PACK)) return void system.run(() => entity.isValid && entity.remove());
    if (train) entity.addTag(PACK);
    return { train, held: null, resting: 0 };
  },
  decide: ({ train }) => (train ? ["zug", march] : ["spazieren", function* (body) { yield* stroll(body, body.entity.location, 6); }]),
});
function* march(body) {
  const { entity, train } = body, { dimension } = entity;
  hold(body, "minecraft:lead");
  try {
    const left = () => Math.max(20, LIFETIME - (system.currentTick - train.since));
    yield* go(body, train.goal, { speed: STROLL * 1.15, reach: 2.2, up: 3, jump: false, patience: left() });
    if (!train.deliver) return;
    // am Tisch: den Erlös abliefern, dann wieder fort – den Weg zurück, den er gekommen ist
    const { deliver } = train, p = entity.location;
    train.deliver = undefined;
    deliver();
    yield 60;
    const d = way(p, train.from), x = p.x + d.x * 32, z = p.z + d.z * 32;
    yield* go(body, { x, y: ground(dimension, x, z, p.y) ?? p.y, z }, { speed: STROLL * 1.15, reach: 2.5, up: 3, jump: false, patience: 700 });
  } finally {
    away(entity);
  }
}
/** Fort: er und seine Lamas. Hat er den Erlös noch nicht abgeliefert, landet der trotzdem am Tisch. */
function away(entity) {
  const train = trains.get(entity.id);
  trains.delete(entity.id);
  if (!train) return;
  system.run(() => {
    train.deliver?.();
    for (const one of [...train.pack, entity]) {
      if (!one.isValid) continue;
      const p = one.location;
      for (let i = 0; i < 5; i++) particle(one.dimension, "minecraft:basic_smoke_particle", { x: p.x + Math.random() - 0.5, y: p.y + Math.random() * 1.6, z: p.z + Math.random() - 0.5 });
      one.remove();
    }
  });
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  const train = trains.get(removedEntityId);
  if (!train) return;
  trains.delete(removedEntityId);
  train.deliver?.();
  for (const llama of train.pack) if (llama.isValid) llama.remove();
});
world.afterEvents.entityLoad.subscribe(guard("Karawane", ({ entity }) => {
  if (entity.isValid && entity.typeId === LLAMA && entity.hasTag(PACK)) entity.remove();
}));
onDamage("Karawane", 260, hit => {
  if (hit.target?.hasTag(PACK) && !["void", "selfDestruct", "override"].includes(hit.cause)) hit.cancel = true;
});
