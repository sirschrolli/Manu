// Spielt einen Dungeon ganz durch: vom hellen Tor der Ankunft Raum für Raum zu Fuß (Wegsuche über die Blöcke, die wirklich stehen), durch jede Halle
// eines Wächters, die Wendeltreppen hinab, zum Endgegner, in die Schatzkammer und wieder heim.
import { system, world } from "@minecraft/server";
import { roomBoss } from "../../boss/hueter/index.js";
import { why } from "../../dungeon/construction.js";
import { boxOf } from "../../dungeon/floors.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "../../dungeon/generated/plan.js";
import { DungeonBuilder } from "../../dungeon/generated/rooms.js";
import { HORIZONTAL } from "../../dungeon/java.js";
import { guardians } from "../../dungeon/lairs.js";
import { travel } from "../../dungeon/passage.js";
import { create } from "../../dungeon/record.js";
import { cost } from "../../dungeon/work.js";
import { chart, foot } from "./foot.js";

/** Samen mit drei Ebenen (der Turm hat fünf), jede Art eine andere Bauform: Irrgarten, Höhlen, Inseln, Ring, Palast, Netz, Turm, Zitadelle. */
export const SEEDS = { crypt: 195, forge: 1174, ice: 808, sunken: 1087, tomb: 269, nest: 477, fungal: 144, clockwork: 620 };

export async function until(what, ticks = 400) {
  for (let i = 0; i < ticks; i += 4) {
    if (await what()) return true;
    await system.waitTicks(4);
  }
  return false;
}
export const middle = (dungeon, room, up = 0) => ({ x: dungeon.corner.x + (room.i0 + room.i1 + 1) * 7 + 0.5, y: DungeonRealm.floorY(room.floor) + up, z: dungeon.corner.z + (room.j0 + room.j1 + 1) * 7 + 0.5 });

/** Die Räume von einem zum anderen: [{ room, dir, i, j }] (durch welches Tor es hineingeht); `gates`: auch durch die Gitter hinter den Wächtern. */
export function route(plan, from, to, gates = false) {
  const came = new Map([[from, null]]), queue = [from];
  while (queue.length) {
    const room = queue.shift();
    if (room === to) break;
    for (let i = room.i0; i <= room.i1; i++) for (let j = room.j0; j <= room.j1; j++) for (const dir of HORIZONTAL) {
      const link = plan.link(room.floor, i, j, dir), next = plan.roomAt(room.floor, i + dir.x, j + dir.z);
      if (!next || came.has(next) || !(link === Link.ARCH || link === Link.BOSS || (gates && link === Link.GATE))) continue;
      came.set(next, { room: next, from: room, dir, i, j });
      queue.push(next);
    }
  }
  const out = [];
  for (let step = came.get(to); step; step = came.get(step.from)) out.unshift(step);
  return out;
}

/** Schlägt zu, bis er fällt (Bosse lassen von einem einzelnen Hieb nur so viel durch); gibt die Zahl der Hiebe zurück. */
export async function slay(foe, me, most = 60) {
  let blows = 0;
  for (; blows < most && foe?.isValid && (foe.getComponent("minecraft:health")?.currentValue ?? 0) > 0; blows++) {
    foe.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
    await system.waitTicks(11);
  }
  return blows;
}

/** Sucht den Weg zwischen zwei Orten auf den Blöcken der Welt, ohne diese Räume zu verlassen; gibt es keinen, steht eine Karte im Protokoll. */
async function walk(dungeon, rooms, from, to, blocked, label, options) {
  const boxes = rooms.map(room => boxOf(dungeon.index, room)), box = { x0: Math.min(...boxes.map(b => b.x0)), x1: Math.max(...boxes.map(b => b.x1)), z0: Math.min(...boxes.map(b => b.z0)), z1: Math.max(...boxes.map(b => b.z1)) };
  let found = await foot(dungeon.dimension, from, to, box, options);
  if (!found.reached) {
    // (hängt noch ein Schleier, fällt er im nächsten Augenblick)
    await system.waitTicks(20);
    found = await foot(dungeon.dimension, from, to, box, options);
  }
  if (found.reached) return found.at;
  const { corner } = dungeon, short = ({ x, y, z }) => `${(x - corner.x).toFixed(1)} ${y.toFixed(1)} ${(z - corner.z).toFixed(1)}`;
  blocked.push(label);
  console.warn(`[KAW] Weg endet: ${label}: von ${short(from)} nach ${short(to)} nur bis ${short(found.at)} (${found.seen} Plätze)`);
  if (blocked.length <= 5) for (const [i, line] of chart(dungeon.dimension, from, to, Math.floor(from.y + 0.1)).entries()) console.warn(`[KAW] Karte ${String(i).padStart(2, "0")} ${line}`);
  return { ...to };
}

/**
 * Hält die Gegend um eine simulierte Figur geladen: Was um sie geladen ist, bleibt dort liegen, wo sie in die Welt kam, und geht nicht mit ihr mit (auf
 * dem Server gemessen; bei echten Spielern geht es mit). Erst das neue Gebiet, dann fällt das alte weg – mehr als zwei kleine sind es nie, denn Bedrock
 * erlaubt nur 300 Chunks für alle zusammen. Gibt { stop } zurück.
 */
export function follow(dungeon, me, reach = 48) {
  const manager = world.tickingAreaManager, { dimension } = dungeon, names = [];
  let at, busy = false, count = 0, over = false;
  const drop = name => manager.hasTickingArea(name) && manager.removeTickingArea(name);
  const move = async () => {
    if (busy || over || !me.isValid || !dungeon.contains(me)) return;
    const { x, z } = me.location;
    if (at && Math.abs(at.x - x) < 16 && Math.abs(at.z - z) < 16) return;
    const name = `probe_dungeon_${++count}`, options = { dimension, from: { x: x - reach, y: 0, z: z - reach }, to: { x: x + reach, y: 0, z: z + reach } };
    if (!manager.hasCapacity(options)) return;
    busy = true;
    try {
      await manager.createTickingArea(name, options);
      names.push(name);
      at = { x, z };
      if (over) drop(name);
      while (names.length > 1) drop(names.shift());
    } catch {
      // voll: beim nächsten Blick
    } finally {
      busy = false;
    }
  };
  const run = system.runInterval(move, 4);
  return { stop() {
    over = true;
    system.clearRun(run);
    names.forEach(drop);
  } };
}

/**
 * `tools`: { ok, wait, player } der Probe. Gibt { dungeon, me, rooms, blocked } zurück; der Spieler steht am Ende in der Schatzkammer (oder dort, wo es
 * nicht weiterging).
 */
export async function play(tools, me, theme, { seed = SEEDS[theme], banes = [DungeonBane.CAT_EYES], stage = 0, visit } = {}) {
  const dungeon = create({ theme, seed, banes, stage }), area = follow(dungeon, me);
  try {
    return await through(tools, me, theme, dungeon, visit);
  } finally {
    area.stop();
  }
}
async function through({ ok, wait }, me, theme, dungeon, visit) {
  const { plan } = dungeon, home = { ...me.location }, blocked = [];
  let walked = 0;
  me.addEffect("resistance", 200000, { amplifier: 4, showParticles: false });
  Object.assign(cost, { step: 0, name: "", tick: 0, ticks: 0, sum: 0 });
  const start = Date.now();
  await travel(me, dungeon, { d: me.dimension.id, ...home, yaw: 90 });
  if (!ok(dungeon.contains(me), `${theme}: nicht angekommen (${me.dimension.id})`)) return { dungeon, me, blocked, walked };
  const arrived = Date.now() - start, { dimension } = dungeon;
  let here = { ...me.location };
  /** Zu Fuß durch das nächste Tor. */
  const go = async ({ room, dir, i, j }) => {
    if (!(await until(() => dungeon.built(room), 100)) && dungeon.roomAt(here)) {
      // (am anderen Ende einer großen Halle ist die Gegend dahinter noch nicht geladen: Er geht erst bis vor das Tor, wie jeder andere auch)
      const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, room.floor, i, j);
      here = { ...(await foot(dimension, here, { x: x + 0.5, y, z: z + 0.5 }, boxOf(dungeon.index, dungeon.roomAt(here)), { reach: 3 })).at };
      me.teleport(here, { keepVelocity: false });
    }
    if (!(await until(() => dungeon.built(room), 700))) return ok(false, `${theme}: ${room} entsteht nicht (von ${dungeon.roomAt(here)}): ${why(dungeon, room)}; Spieler bei ${JSON.stringify(me.location)} in ${me.dimension.id}`);
    const center = DungeonRealm.cellCenter(dungeon.index, room.floor, i, j), to = { x: center.x + dir.x * 9.5 + 0.5, y: center.y, z: center.z + dir.z * 9.5 + 0.5 };
    const before = blocked.length, from = dungeon.roomAt(here);
    here = await walk(dungeon, [from, room].filter(r => r), here, to, blocked, `${from ?? "?"}/${from?.form} -> ${room}/${room.form} (${dir})`);
    if (blocked.length === before) walked++;
    me.teleport(here, { keepVelocity: false });
    await wait(2);
    await visit?.(dungeon, room);
    return true;
  };
  for (let floor = 0; floor < plan.floors; floor++) {
    const lair = plan.lair(floor), last = floor === plan.floors - 1;
    for (const step of route(plan, plan.entry(floor), lair)) if (!(await go(step))) return { dungeon, me, blocked, walked };
    ok(await until(() => guardians(dungeon, floor).length === 1), `${theme}, Ebene ${floor}: ${guardians(dungeon, floor).length} Wächter in der Halle: ${JSON.stringify(dungeon.data.guards[floor])}, Boss ${roomBoss(`dungeon/${dungeon.index}/${floor}`)?.state}, Spieler in ${dungeon.roomAt(me.location)} (${JSON.stringify(me.location)}), Halle ${lair}`);
    me.teleport(middle(dungeon, lair, 0.2));
    ok(await until(() => dungeon.locked(floor), 160), `${theme}, Ebene ${floor}: Das Gitter fällt nicht`);
    const [guardian] = guardians(dungeon, floor), type = guardian?.typeId, blows = await slay(guardian, me);
    ok(await until(() => dungeon.open(floor), 400), `${theme}, Ebene ${floor}: Der Weg hinter ${type} öffnet sich nicht (${blows} Hiebe, ${guardian?.isValid ? `lebt mit ${guardian.getComponent("minecraft:health")?.currentValue}` : "fort"})`);
    const bars = [...DungeonBuilder.gateBars(plan, dungeon.index, floor), ...DungeonBuilder.bossDoorBars(plan, dungeon.index, floor)];
    ok(await until(() => bars.every(b => dimension.getBlock(b)?.isAir), 700), `${theme}, Ebene ${floor}: Gitter steht noch`);
    here = { ...me.location };
    const gate = plan.gate(floor);
    if (!(await go({ room: plan.roomAt(floor, gate.i + gate.dir.x, gate.j + gate.dir.z), dir: gate.dir, i: gate.i, j: gate.j })) || last) break;
    // die Wendeltreppe hinab
    const landing = plan.entry(floor + 1);
    if (!ok(await until(() => dungeon.built(landing), 700), `${theme}: Der Fuß der Treppe zur Ebene ${floor + 1} fehlt`)) break;
    const center = DungeonRealm.cellCenter(dungeon.index, floor + 1, landing.i0, landing.j0), to = { x: center.x + 0.5, y: center.y, z: center.z + 3.5 };
    here = await walk(dungeon, [dungeon.roomAt(here), landing].filter(r => r), here, to, blocked, `Treppe von Ebene ${floor}`, { reach: 3 });
    me.teleport({ x: here.x, y: here.y, z: here.z }, { keepVelocity: false });
    await wait(2);
    await visit?.(dungeon, landing);
  }
  ok(!blocked.length, `${theme} ${plan.shape}: ${blocked.length} Wege enden`);
  ok(plan.first(Kind.VAULT) && dungeon.roomAt(me.location)?.kind === Kind.VAULT, `${theme}: nicht in der Schatzkammer, sondern ${dungeon.roomAt(me.location)}`);
  console.warn(`[KAW] ${theme} ${plan.shape} ${plan.grid}², ${plan.floors} Ebenen: Ankunft nach ${(arrived / 1000).toFixed(1)} s, ${walked} Tore zu Fuß, ${((Date.now() - start) / 1000).toFixed(0)} s gespielt; längster Schritt ${cost.step} ms (${cost.name}), längster Tick ${cost.tick} ms, im Mittel ${(cost.sum / Math.max(1, cost.ticks)).toFixed(1)} ms`);
  return { dungeon, me, blocked, walked, home };
}
