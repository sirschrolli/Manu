// Eine Ebene entsteht: Raum für Raum, in der Reihenfolge vom Eingang aus. Jeder Raum wird erst gerechnet (Hülle, Durchgänge, Einrichtung) und dann gesetzt.
import { BitSet, HORIZONTAL } from "./java.js";
import { B } from "./generated/blocks.js";
import { DungeonBuilder } from "./generated/rooms.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "./generated/plan.js";

/** Der Baumeister einer Ebene. `dungeon`: { theme, index, seed, banes, mastery }. */
export const master = (ground, { theme, index, seed, banes = [], mastery = 0 }, floor) => new DungeonBuilder(ground, theme, index, seed, banes, mastery, floor, new BitSet());
export const roomsInOrder = d => d.order$;

/** Der Kasten eines Raums in der Welt (die Mauern gehören dazu). */
export function boxOf(index, room) {
  const corner = DungeonRealm.corner(index), y0 = DungeonBuilder.y0(room);
  return { x0: corner.x + DungeonBuilder.x0(room), x1: corner.x + DungeonBuilder.x1(room), z0: corner.z + DungeonBuilder.z0(room), z1: corner.z + DungeonBuilder.z1(room), y0, y1: y0 + DungeonBuilder.height(room) };
}

/** Der Schleier in einem Durchgang, hinter dem noch nichts steht: Niemand läuft ins Leere, wenn er schneller ist als der Bau. */
export const VEIL = "minecraft:tinted_glass";
/** Alle Durchgänge eines Raums: { link, dir, i, j, other, cells: Orte in der Welt }. */
export function* doorsOf(plan, index, room) {
  for (let i = room.i0; i <= room.i1; i++) for (let j = room.j0; j <= room.j1; j++) for (const dir of HORIZONTAL) {
    const link = plan.link(room.floor, i, j, dir);
    if (!link || link === Link.OPEN || room.covers(i + dir.x, j + dir.z)) continue;
    yield { link, dir, i, j, other: plan.roomAt(room.floor, i + dir.x, j + dir.z), cells: DungeonBuilder.opening(index, room.floor, i, j, dir, link) };
  }
}
function veil(d, room, stands) {
  const corner = DungeonRealm.corner(d.index);
  for (const { link, other, cells } of doorsOf(d.plan, d.index, room)) {
    if ((link !== Link.ARCH && link !== Link.BOSS) || !other || stands(other)) continue;
    for (const { x, y, z } of cells) if (d.b.get(x - corner.x, y, z - corner.z).isAir()) d.b.set(x - corner.x, y, z - corner.z, B.tinted_glass);
  }
}

/** Der Baumeister einer Ebene arbeitet ab jetzt an diesem Bauplatz. */
export function bind(d, site) {
  if (d.b === site) return;
  d.b = site;
  d.furnisher.rebind();
}

/**
 * Baut einen Raum (für `work`); gibt den Bauplatz zurück. `again`: Er war schon halb gebaut. `stands`: Steht dieser Nachbar schon? Zwischen zwei
 * Schritten kann derselbe Baumeister an einem anderen Raum arbeiten (ein dringender Raum, Gegner, die erwachen) – darum bekommt er seinen Bauplatz vor
 * jedem Schritt zurück.
 */
export function* raise(ground, d, room, again = false, stands = () => true) {
  const site = ground.builder(d, room);
  for (const steps = build(ground, d, site, room, again, stands); ; ) {
    bind(d, site);
    const { done, value } = steps.next();
    if (done) return site;
    yield value;
  }
}
function* build(ground, d, site, room, again, stands) {
  for (const steps = d.forms.shell(room); !steps.next().done; ) yield "Hülle";
  d.doorways(room);
  veil(d, room, stands);
  yield "Durchgänge";
  if (room.kind === Kind.LANDING && d.floor > 0) {
    const stairs = d.plan.stairs(d.floor - 1);
    if (stairs) d.spiral(d.floor - 1, stairs[0], stairs[1]);
    yield "Treppe";
  }
  d.furnisher.furnish(room);
  yield "Einrichtung";
  d.forms.after(room);
  yield "Nachtrag";
  site.finish();
  yield "Abschluss";
  for (const steps = ground.roof(site); !steps.next().done; ) yield "Decke";
  const { x0, x1, z0, z1 } = boxOf(d.index, room);
  // (am Fuß einer Treppe ragt der Schacht von oben herein, dort steht vielleicht schon etwas)
  for (const steps = ground.write(site, again || room.kind === Kind.LANDING || room.kind === Kind.STAIRS ? undefined : { x0, x1, z0, z1 }); !steps.next().done; ) yield "Setzen";
}
