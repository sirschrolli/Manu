// Eine Ebene entsteht: Raum für Raum, in der Reihenfolge vom Eingang aus. Jeder Raum wird erst gerechnet (Hülle, Durchgänge, Einrichtung) und dann gesetzt.
import { BitSet } from "./java.js";
import { DungeonBuilder } from "./generated/rooms.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "./generated/plan.js";

/** Der Baumeister einer Ebene. `dungeon`: { theme, index, seed, banes, mastery }. */
export const master = (ground, { theme, index, seed, banes = [], mastery = 0 }, floor) => new DungeonBuilder(ground, theme, index, seed, banes, mastery, floor, new BitSet());
export const roomsInOrder = d => d.order$;

/** Der Kasten eines Raums in der Welt (die Mauern gehören dazu). */
export function boxOf(index, room) {
  const corner = DungeonRealm.corner(index), y0 = DungeonBuilder.y0(room);
  return { x0: corner.x + DungeonBuilder.x0(room), x1: corner.x + DungeonBuilder.x1(room), z0: corner.z + DungeonBuilder.z0(room), z1: corner.z + DungeonBuilder.z1(room), y0, y1: y0 + DungeonBuilder.height(room) };
}

/** Baut einen Raum (für `work`); gibt { site } zurück. `again`: Er war schon halb gebaut. */
export function* raise(ground, d, room, again = false) {
  const site = (d.b = ground.builder(d, room));
  d.furnisher.rebind();
  for (const steps = d.forms.shell(room); !steps.next().done; ) yield "Hülle";
  d.doorways(room);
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
  return site;
}
