// Spielt einen Dungeon ganz durch: vom hellen Tor der Ankunft Raum für Raum zu Fuß (Wegsuche über die Blöcke, die wirklich stehen), durch jede Halle
// eines Wächters, die Wendeltreppen hinab, zum Endgegner, in die Schatzkammer und wieder heim.
import { system, world } from "@minecraft/server";
import { search } from "../../core/walk.js";
import { why } from "../../dungeon/construction.js";
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "../../dungeon/generated/plan.js";
import { DungeonBuilder } from "../../dungeon/generated/rooms.js";
import { HORIZONTAL } from "../../dungeon/java.js";
import { guardians } from "../../dungeon/lairs.js";
import { travel } from "../../dungeon/passage.js";
import { create } from "../../dungeon/record.js";
import { cost } from "../../dungeon/work.js";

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

/** Sucht den Weg auf den Blöcken der Welt. */
export async function way(dimension, from, to, options) {
  const steps = search(dimension, from, to, { reach: 1.6, up: 2.2, limit: 9000, ...options });
  for (let k = 1; ; k++) {
    const { done, value } = steps.next();
    if (done) return value;
    if (k % 12 === 0) await system.waitTicks(1);
  }
}

/**
 * Hält das ganze Raster eines Dungeons geladen: Was um eine simulierte Figur geladen ist, bleibt dort liegen, wo sie in die Welt kam, und geht nicht mit
 * ihr mit (auf dem Server gemessen; bei echten Spielern geht es mit). Gibt die Funktion zurück, die es wieder freigibt.
 */
export async function keepLoaded(dungeon) {
  const { corner, plan, dimension } = dungeon, size = plan.grid * 14;
  await world.tickingAreaManager.createTickingArea("probe_dungeon", { dimension, from: { x: corner.x - 8, y: 0, z: corner.z - 8 }, to: { x: corner.x + size + 8, y: 0, z: corner.z + size + 8 } });
  return () => world.tickingAreaManager.hasTickingArea("probe_dungeon") && world.tickingAreaManager.removeTickingArea("probe_dungeon");
}

/**
 * `tools`: { ok, wait, player } der Probe. Gibt { dungeon, me, rooms, blocked } zurück; der Spieler steht am Ende in der Schatzkammer (oder dort, wo es
 * nicht weiterging).
 */
export async function play(tools, me, theme, { seed = SEEDS[theme], banes = [DungeonBane.CAT_EYES], stage = 0, visit } = {}) {
  const dungeon = create({ theme, seed, banes, stage }), release = await keepLoaded(dungeon);
  try {
    return await through(tools, me, theme, dungeon, visit);
  } finally {
    release();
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
    if (!(await until(() => dungeon.built(room), 700))) return ok(false, `${theme}: ${room} entsteht nicht (von ${dungeon.roomAt(here)}): ${why(dungeon, room)}; Spieler bei ${JSON.stringify(me.location)} in ${me.dimension.id}`);
    const center = DungeonRealm.cellCenter(dungeon.index, room.floor, i, j), to = { x: center.x + dir.x * 9.5 + 0.5, y: center.y, z: center.z + dir.z * 9.5 + 0.5 };
    const { reached, points } = await way(dimension, here, to), end = points.at(-1);
    if (reached) {
      walked++;
      here = { x: end.x, y: end.y, z: end.z };
    } else {
      const last = end ?? here;
      blocked.push(`${dungeon.roomAt(here) ?? "?"}/${dungeon.roomAt(here)?.form} -> ${room}/${room.form} (${dir}): endet bei ${(last.x - dungeon.corner.x).toFixed(1)} ${last.y.toFixed(1)} ${(last.z - dungeon.corner.z).toFixed(1)}, Ziel ${to.x - dungeon.corner.x} ${to.y} ${to.z - dungeon.corner.z}`);
      here = to;
    }
    me.teleport(here, { keepVelocity: false });
    await wait(2);
    await visit?.(dungeon, room);
    return true;
  };
  for (let floor = 0; floor < plan.floors; floor++) {
    const lair = plan.lair(floor), last = floor === plan.floors - 1;
    for (const step of route(plan, plan.entry(floor), lair)) if (!(await go(step))) return { dungeon, me, blocked, walked };
    ok(await until(() => guardians(dungeon, floor).length === 1), `${theme}, Ebene ${floor}: ${guardians(dungeon, floor).length} Wächter in der Halle`);
    me.teleport(middle(dungeon, lair, 0.2));
    ok(await until(() => dungeon.locked(floor), 160), `${theme}, Ebene ${floor}: Das Gitter fällt nicht`);
    const [guardian] = guardians(dungeon, floor);
    guardian?.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
    ok(await until(() => dungeon.open(floor), 400), `${theme}, Ebene ${floor}: Der Weg hinter ${guardian?.isValid ? guardian.typeId : "dem Wächter"} öffnet sich nicht`);
    const bars = [...DungeonBuilder.gateBars(plan, dungeon.index, floor), ...DungeonBuilder.bossDoorBars(plan, dungeon.index, floor)];
    ok(await until(() => bars.every(b => dimension.getBlock(b)?.isAir), 700), `${theme}, Ebene ${floor}: Gitter steht noch`);
    here = { ...me.location };
    const gate = plan.gate(floor);
    if (!(await go({ room: plan.roomAt(floor, gate.i + gate.dir.x, gate.j + gate.dir.z), dir: gate.dir, i: gate.i, j: gate.j })) || last) break;
    // die Wendeltreppe hinab
    const landing = plan.entry(floor + 1);
    if (!ok(await until(() => dungeon.built(landing), 700), `${theme}: Der Fuß der Treppe zur Ebene ${floor + 1} fehlt`)) break;
    const center = DungeonRealm.cellCenter(dungeon.index, floor + 1, landing.i0, landing.j0), to = { x: center.x + 0.5, y: center.y, z: center.z + 3.5 };
    const { reached, points } = await way(dimension, here, to, { reach: 3 });
    if (!reached) blocked.push(`Treppe von Ebene ${floor}: endet bei ${JSON.stringify(points.at(-1))}, Ziel ${JSON.stringify(to)}`);
    here = reached ? { ...points.at(-1) } : to;
    me.teleport({ x: here.x, y: here.y, z: here.z }, { keepVelocity: false });
    await wait(2);
  }
  ok(!blocked.length, `${theme} ${plan.shape}: ${blocked.length} Wege enden: ${blocked.slice(0, 4).join(" | ")}`);
  ok(plan.first(Kind.VAULT) && dungeon.roomAt(me.location)?.kind === Kind.VAULT, `${theme}: nicht in der Schatzkammer, sondern ${dungeon.roomAt(me.location)}`);
  console.warn(`[KAW] ${theme} ${plan.shape} ${plan.grid}², ${plan.floors} Ebenen: Ankunft nach ${(arrived / 1000).toFixed(1)} s, ${walked} Tore zu Fuß, ${((Date.now() - start) / 1000).toFixed(0)} s gespielt; längster Schritt ${cost.step} ms (${cost.name}), längster Tick ${cost.tick} ms, im Mittel ${(cost.sum / Math.max(1, cost.ticks)).toFixed(1)} ms`);
  return { dungeon, me, blocked, walked, home };
}
