// Wächter und Endgegner: Wer ihre Halle betritt, hinter dem fällt das Gitter. Fällt der Wächter, hebt es sich, und das Gitter zur Treppe dahinter öffnet
// sich – beim Endgegner der Weg zur Schatzkammer. Lebt niemand mehr in der Halle, geht es wieder auf, und der Wächter erholt sich.
import { world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { guard, report } from "../core/time.js";
import { toughen } from "../mobs/hardness.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonRealm } from "./generated/plan.js";
import { DungeonBuilder } from "./generated/rooms.js";
import { bossRooms } from "./generated/neighbours.js";
import { boxOf } from "./floors.js";
import { prepare } from "./construction.js";
import { foesOn, noteOf } from "./mobs.js";
import { byIndex, dungeonOf } from "./record.js";
import { TAG } from "./tags.js";
import { hint, say } from "./words.js";

/** Die Kennung, unter der die Bosse einen Wächter führen: „dungeon/<Nummer>/<Ebene>“. */
const lairId = (dungeon, floor) => `dungeon/${dungeon.index}/${floor}`;
const parse = lair => {
  const [, index, floor] = /^dungeon\/(\d+)\/(\d+)$/.exec(lair ?? "") ?? [];
  return index && { dungeon: byIndex(+index), floor: +floor };
};

/** Die lebenden Wächter einer Ebene. */
export const guardians = (dungeon, floor) => dungeon.dimension.getEntities({ tags: [TAG.boss, `${TAG.floor}${floor}`] }).filter(e => dungeon.contains(e) && alive(e));

/** Das Innere einer Halle. */
export function inside(dungeon, room) {
  const { x0, x1, z0, z1, y0, y1 } = boxOf(dungeon.index, room);
  return { min: { x: x0 + 1, y: y0, z: z0 + 1 }, max: { x: x1, y: y1, z: z1 } };
}

/** Stellt den Wächter in seine Halle (schlafend) – einmal; `players`: wer eben hereinkam. */
export function post(dungeon, room, players) {
  const { floor } = room, guard_ = dungeon.data.guards[floor];
  if (!guard_ || guard_.dead || dungeon.open(floor)) return;
  if (bossRooms?.startBossRoom) {
    try {
      const boss = bossRooms.startBossRoom(guard_.type, { dimension: dungeon.dimension, at: guard_.at, yaw: guard_.yaw, box: inside(dungeon, room), id: lairId(dungeon, floor), health: guard_.health, damage: guard_.damage }, players);
      if (boss) {
        for (const tag of [TAG.boss, `${TAG.floor}${floor}`]) if (!boss.entity.hasTag(tag)) boss.entity.addTag(tag);
        guard_.posted = true;
        return;
      }
    } catch {
      // Diesen Boss kennt das Gerüst (noch) nicht: Er kämpft, wie ihn sein eigenes Verhalten lässt
    }
  }
  if (guard_.posted || guardians(dungeon, floor).length) return;
  try {
    const entity = dungeon.dimension.spawnEntity(guard_.type, guard_.at, { initialRotation: guard_.yaw, initialPersistence: true });
    for (const tag of [TAG.boss, `${TAG.floor}${floor}`]) entity.addTag(tag);
    entity.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: room.id, damage: guard_.damage }));
    if (guard_.health !== 1) toughen(entity, guard_.health);
    guard_.posted = true;
    dungeon.save();
  } catch (error) {
    report(`Wächter ${guard_.type}`, error);
  }
}

/** Er erholt sich ganz (weil niemand mehr in der Halle lebt). */
function recover(dungeon, floor) {
  bossRooms?.resetBossRoom?.(lairId(dungeon, floor));
  const found = guardians(dungeon, floor);
  for (const entity of found) entity.getComponent("minecraft:health")?.resetToMaxValue();
  if (found.length) dungeon.data.heal &= ~(1 << floor);
}

/** Die Ebene darunter entsteht – so lange es auch dauert: Vorher hebt sich kein Gitter. */
const dig = (dungeon, floor, then) => prepare(dungeon, floor, then, { patient: true }).catch(error => report(`Ebene ${floor + 1}`, error));

// ------------------------------------------------------------------------------------------------ Gitter
const middleOf = bars => bars[Math.floor(bars.length / 2)];
function setBars(dungeon, bars, closed) {
  for (const at of bars) {
    const block = dungeon.dimension.getBlock(at);
    if (closed ? block?.isAir : block?.typeId === "minecraft:iron_bars") block.setType(closed ? "minecraft:iron_bars" : "minecraft:air");
  }
}
function lock(dungeon, floor) {
  const bars = DungeonBuilder.bossDoorBars(dungeon.plan, dungeon.index, floor);
  // (steht noch jemand im Tor, fällt es beim nächsten Blick)
  if (!bars.length || dungeon.people.some(p => bars.some(b => Math.abs(p.location.x - b.x - 0.5) < 0.9 && Math.abs(p.location.z - b.z - 0.5) < 0.9 && Math.abs(p.location.y - b.y) < 2))) return;
  setBars(dungeon, bars, true);
  dungeon.setLocked(floor, true);
  const middle = middleOf(bars);
  sound(dungeon.dimension, "IRON_DOOR_CLOSE", middle, { volume: 2, pitch: 0.5 });
  sound(dungeon.dimension, "CHAIN_PLACE", middle, { volume: 2, pitch: 0.6 });
  particle(dungeon.dimension, "crit", { x: middle.x + 0.5, y: middle.y + 1, z: middle.z + 0.5 }, { count: 20, spread: 1, speed: 0.05 });
  for (const player of dungeon.people) if (Math.hypot(player.location.x - middle.x, player.location.z - middle.z) < 40) hint(player, "§c", "locked_in");
  // Die Ebene darunter entsteht schon jetzt
  dig(dungeon, floor + 1 < dungeon.plan.floors ? floor + 1 : floor);
}
function unlock(dungeon, floor, reset) {
  const bars = DungeonBuilder.bossDoorBars(dungeon.plan, dungeon.index, floor);
  setBars(dungeon, bars, false);
  dungeon.setLocked(floor, false);
  if (bars.length) sound(dungeon.dimension, "IRON_DOOR_OPEN", middleOf(bars), { volume: 1.5, pitch: 0.6 });
  if (!reset) return;
  dungeon.data.heal |= 1 << floor;
  recover(dungeon, floor);
}
/** Steht dieses Gitter noch, obwohl es offen sein sollte? Gingen alle auf einmal fort (Schriftrolle der Heimkehr), oder hielt der Server an, war dort nichts mehr geladen, und
 *  es hob sich nicht. Nachgesehen wird, sobald wieder jemand in die Nähe kommt; solange dort nichts geladen ist, ist die Antwort nein. */
const stuck = (dungeon, bars) => bars.length > 0 && dungeon.dimension.getBlock(middleOf(bars))?.typeId === "minecraft:iron_bars";
/** Hinein kommt man immer, nur nicht hinaus: Wer draußen dicht vor dem Gitter steht, den lässt es durch. */
function admit(dungeon, floor, lair) {
  const bars = DungeonBuilder.bossDoorBars(dungeon.plan, dungeon.index, floor), spot = dungeon.plan.bossDoor(floor);
  if (!bars.length || !spot) return;
  const { dir } = spot, middle = middleOf(bars), y0 = DungeonRealm.floorY(floor), across = dir.x ? "z" : "x", along = dir.x ? "x" : "z", sign = dir.x || dir.z;
  const low = Math.min(...bars.map(b => b[across])), high = Math.max(...bars.map(b => b[across]));
  for (const player of dungeon.party) {
    const { location } = player, depth = (location[along] - middle[along] - 0.5) * sign;
    if (depth >= 0 || depth < -1.7 || location[across] < low - 0.2 || location[across] > high + 1.2 || Math.abs(location.y - y0) > 1.2) continue;
    const to = { y: y0, [along]: middle[along] + 0.5 + sign * 1.5, [across]: (low + high + 1) / 2 };
    player.teleport(to, { rotation: { x: player.getRotation().x, y: dir.toYRot() } });
    sound(dungeon.dimension, "CHAIN_PLACE", to, { volume: 1.2, pitch: 0.7 });
    particle(dungeon.dimension, "crit", { ...to, y: to.y + 1 }, { count: 12, spread: 0.4, speed: 0.05 });
    hint(player, "§c", "admitted");
  }
}

/** Wie oft hintereinander ein Wächter nicht zu sehen war, obwohl jemand in seiner Halle steht; nach so vielen Blicken (fünf Sekunden) gilt er als fort. */
const missing = new Map(), PATIENCE = 10;
/** Alle zehn Ticks, solange jemand im Dungeon ist. */
export function lairTick(dungeon) {
  const { plan } = dungeon, party = dungeon.party;
  for (let floor = 0; floor < plan.floors; floor++) {
    const lair = plan.lair(floor);
    if (!lair || !dungeon.built(lair)) continue;
    const door = DungeonBuilder.bossDoorBars(plan, dungeon.index, floor);
    if (dungeon.open(floor)) {
      if (dungeon.locked(floor) || stuck(dungeon, door)) unlock(dungeon, floor, false);
      if (stuck(dungeon, DungeonBuilder.gateBars(plan, dungeon.index, floor))) clearWay(dungeon, floor);
      continue;
    }
    if (dungeon.data.heal & (1 << floor)) recover(dungeon, floor);
    const guests = party.filter(player => dungeon.roomAt(player.location) === lair), key = lairId(dungeon, floor);
    if (guests.length) {
      const here = dungeon.data.guards[floor]?.posted;
      post(dungeon, lair, guests);
      const there = guardians(dungeon, floor).length > 0;
      if (there) missing.delete(key);
      // Verschwunden, ohne dass es jemand sah (ein Befehl, ein Neustart im falschen Augenblick): Dann gilt er als besiegt, sonst käme niemand mehr weiter.
      // Erst nach einer Weile – nach dem Laden der Welt kommen die Wesen später als die Blöcke
      else if (here && (missing.set(key, (missing.get(key) ?? 0) + 1).get(key)) > PATIENCE) {
        missing.delete(key);
        fallen(dungeon, floor);
        continue;
      }
      if (dungeon.locked(floor)) admit(dungeon, floor, lair);
      else if (there) lock(dungeon, floor);
    } else {
      missing.delete(key);
      if (dungeon.locked(floor) || stuck(dungeon, door)) unlock(dungeon, floor, true);
    }
  }
}

// ------------------------------------------------------------------------------------------------ Besiegt
const listeners = [];
/** Wer wissen will, dass ein Wächter fiel: fn(dungeon, floor, last). */
export const onFallen = fn => listeners.push(fn);

/** Das Gitter hinter der Halle hebt sich. */
function raise(dungeon, floor) {
  const bars = DungeonBuilder.gateBars(dungeon.plan, dungeon.index, floor);
  for (const at of bars) {
    const block = dungeon.dimension.getBlock(at);
    if (!block || block.isAir) continue;
    particle(dungeon.dimension, "block", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { block: block.typeId, count: 6, spread: 0.3 });
    block.setType("minecraft:air");
  }
  const middle = middleOf(bars);
  if (!middle) return;
  sound(dungeon.dimension, "IRON_DOOR_OPEN", middle, { volume: 1.5, pitch: 0.6 });
  sound(dungeon.dimension, "CHAIN_BREAK", middle, { volume: 1.5, pitch: 0.7 });
}
/** Wo gerade darauf gewartet wird, dass unten etwas steht: „Nummer/Ebene“ */
const digging = new Set();
/** Gibt den Weg hinter der Halle frei – erst wenn unten etwas steht, geht es hinab. */
function clearWay(dungeon, floor) {
  const key = lairId(dungeon, floor);
  if (floor >= dungeon.plan.floors - 1) return raise(dungeon, floor);
  if (digging.has(key)) return undefined;
  digging.add(key);
  return dig(dungeon, floor + 1, () => raise(dungeon, floor)).finally(() => digging.delete(key));
}

/** Der Wächter der Ebene ist gefallen: Das Gitter dahinter hebt sich, darunter entsteht die nächste Ebene. */
export function fallen(dungeon, floor) {
  if (dungeon.open(floor)) return;
  const { plan } = dungeon, last = floor >= plan.floors - 1, dead = dungeon.data.guards[floor];
  if (dead) dead.dead = true;
  // Verschlossene Treppe: erst, wenn auf der Ebene kein Gegner mehr steht
  if (!last && dungeon.has(DungeonBane.LOCKED_STAIRS)) {
    const foes = foesOn(dungeon, floor);
    if (foes > 0) {
      for (const player of dungeon.party) hint(player, "§c", "locked_stairs", foes);
      if (dungeon.locked(floor)) unlock(dungeon, floor, false);
      return;
    }
  }
  dungeon.setOpen(floor);
  if (last) dungeon.data.slain = true;
  if (dungeon.locked(floor)) unlock(dungeon, floor, false);
  clearWay(dungeon, floor);
  for (const player of dungeon.people) {
    if (last) say(player, "§6", "boss_slain");
    else say(player, "§6", "guardian_slain", floor + 2);
    if (last) emit("feat", { player, id: "adventure/dungeon_boss" });
  }
  if (last) emit("dungeon_cleared", { players: dungeon.people, theme: dungeon.theme.id(), tier: dungeon.mastery, floors: plan.floors });
  for (const fn of listeners) {
    try {
      fn(dungeon, floor, last);
    } catch (error) {
      report("Wächter gefallen", error);
    }
  }
  dungeon.save();
}
/** Fiel der letzte Gegner einer Ebene, deren Wächter schon fiel (Verschlossene Treppe), hebt sich jetzt ihr Gitter. */
export function recheckStairs(dungeon, floor) {
  if (dungeon.data.guards[floor]?.dead && !dungeon.open(floor)) fallen(dungeon, floor);
}

on("boss_defeated", ({ lair }) => {
  const found = parse(lair);
  if (found?.dungeon) fallen(found.dungeon, found.floor);
});
world.afterEvents.entityDie.subscribe(guard("Wächter fällt", ({ deadEntity }) => {
  if (!deadEntity.isValid || !deadEntity.hasTag(TAG.boss)) return;
  const dungeon = dungeonOf(deadEntity), tag = deadEntity.getTags().find(t => t.startsWith(TAG.floor));
  if (dungeon && tag) fallen(dungeon, +tag.slice(TAG.floor.length));
}));
world.afterEvents.entityDie.subscribe(guard("Letzter Gegner", ({ deadEntity }) => {
  if (!deadEntity.isValid || !deadEntity.hasTag(TAG.mob)) return;
  const dungeon = dungeonOf(deadEntity), room = dungeon?.plan.rooms()[noteOf(deadEntity)?.room];
  if (room && dungeon.has(DungeonBane.LOCKED_STAIRS)) recheckStairs(dungeon, room.floor);
}));
