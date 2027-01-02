// Im Gefolge: Wer dem Herrn folgt, hat seinen Platz in der Ordnung hinter ihm – die Schweren vorn, die Schützen dahinter, die Reiter an den Flanken.
// Wer zu weit zurückbleibt, ist wieder da; wer mit seiner Gegend entladen wurde, bekommt beim Herrn einen neuen Körper.
import { world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { struck } from "../../core/ray.js";
import { mountBelow } from "../../core/riding.js";
import { every } from "../../core/time.js";
import { standNear } from "../../core/walk.js";
import { ARENAS } from "../../data/arenas.js";
import { isNatural, isSoft } from "../../world/ground.js";
import { place } from "../march.js";
import { bodyOfMan, embody, troops } from "./men.js";
import { menOf } from "./roster.js";
import { FOLLOW } from "./types.js";

const ROW = { knight: 0, man_at_arms: 0, shieldbearer: 0, swordsman: 1, spearman: 1, captain: 1, engineer: 3, archer: 2, crossbowman: 2, field_surgeon: 3, lancer: 4 };
const WIDTH = 6, SPACE = 1.7, BEHIND = 2.6;
/** Herr -> { order: Map(Nummer -> Platz), until, yaw, at, still } */
const columns = new Map();

function columnOf(lord, now) {
  let column = columns.get(lord.id);
  if (!column) columns.set(lord.id, (column = { order: new Map(), until: 0, yaw: lord.getRotation().y, at: lord.location, looked: 0, still: true }));
  if (now >= column.until) {
    column.until = now + 40;
    const list = troops(lord.id, lord.dimension).filter(f => f.me.m === FOLLOW).sort((a, b) => ROW[a.me.t] - ROW[b.me.t] || a.me.n - b.me.n);
    column.order = new Map();
    let foot = 0, horse = 0;
    for (const f of list) column.order.set(f.id, f.type.mounted && f.mount ? { horse: horse++ } : { foot: foot++ });
  }
  if (column.tick !== now) {
    column.tick = now;
    column.here = lord.location;                                          // einmal je Tick für alle, die ihm folgen
    tread(lord, column.here);
  }
  if (now >= column.looked) {
    column.looked = now + 8;
    const p = column.here, dx = p.x - column.at.x, dz = p.z - column.at.z, step = Math.hypot(dx, dz);
    column.still = step < 0.35;
    if (step > 0.5) {
      const yaw = Math.atan2(-dx, dz) * 180 / Math.PI, by = ((yaw - column.yaw + 540) % 360 + 360) % 360 - 180;
      column.yaw += Math.max(-50, Math.min(50, by));
    }
    column.at = p;
  }
  return column;
}

/**
 * Herr -> seine Spur { in, marks: [{ x, y, z, wet, n }], n }: alle anderthalb Blöcke ein Abdruck, die letzten sechzig Blöcke. Wo er gegangen ist, kommt auch sein
 * Gefolge durch. Sonst suchte in Wald, Fels und Stadt jeder Mann für sich einen Weg zu seinem Platz – das war am Marsch das Teuerste, und im Dickicht blieben
 * manche zurück. Fliegt der Herr, springt er durch ein Portal oder klettert er eine Leiter hinauf, beginnt die Spur neu.
 */
const tracks = new Map(), APART = 1.5, MARKS = 40;
function tread(lord, p) {
  let own = tracks.get(lord.id);
  const last = own?.marks[own.marks.length - 1], away = last ? Math.hypot(p.x - last.x, p.z - last.z) : Infinity, rise = last ? p.y - last.y : 0;
  if (last && own.in === lord.dimension.id && away < APART && Math.abs(rise) < 1) return;
  const body = mountBelow(lord) ?? lord, wet = body.isInWater;
  if (!wet && !grounded(lord)) return;                                    // im Sprung, im Flug: erst, wo er wieder steht
  if (!own || own.in !== lord.dimension.id || away > 7 || !wet && !last?.wet && (rise > Math.max(1.3, away * 1.35 + 0.6) || rise < -3.6)) tracks.set(lord.id, (own = { in: lord.dimension.id, marks: [], n: own?.n ?? 0 }));
  own.marks.push({ x: p.x, y: p.y, z: p.z, wet, n: own.n++ });
  if (own.marks.length > MARKS) own.marks.shift();
}
export const tracksOf = lord => tracks.get(lord.id);
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  tracks.delete(playerId);
  columns.delete(playerId);
  strides.delete(playerId);
});

/** Wo er im Gefolge steht: { x, y, z, still }. */
export function slotOf(f, lord, now) {
  const column = columnOf(lord, now), slot = column.order.get(f.id) ?? { foot: 0 }, a = column.yaw * Math.PI / 180, p = column.here;
  let side, back;
  if (slot.horse !== undefined) {
    side = (slot.horse % 2 ? -1 : 1) * (WIDTH / 2 * SPACE + 1.5 + Math.floor(slot.horse / 4) * 2.4);
    back = 1.5 + (Math.floor(slot.horse / 2) % 2) * 3;
  } else {
    const row = Math.floor(slot.foot / WIDTH), i = slot.foot % WIDTH;
    side = (i % 2 ? -1 : 1) * (Math.floor(i / 2) + 0.5) * SPACE;
    back = BEHIND + row * SPACE;
  }
  const sin = Math.sin(a), cos = Math.cos(a), spot = { x: p.x + sin * back + cos * side, y: p.y, z: p.z - cos * back + sin * side, still: column.still };
  // In einer Gasse, einem Gang, einem Torweg läge sein Platz hinter der Mauer: Dann gehen sie zu zweit in der Spur des Herrn, statt draußen nebenher zu laufen
  if (now >= (f.squeezed?.until ?? 0)) f.squeezed = { until: now + 10, on: walled(lord.dimension, p, spot) };
  const marks = f.squeezed.on && tracks.get(lord.id)?.marks, mark = marks?.[Math.max(0, marks.length - 2 - Math.floor((slot.foot ?? slot.horse * 2) / 2))];
  return mark ? { x: mark.x, y: mark.y, z: mark.z, still: column.still } : spot;
}
/** Steht zwischen den beiden etwas Gebautes? */
function walled(dimension, from, to) {
  try {
    const way = { x: to.x - from.x, y: 0, z: to.z - from.z }, hit = struck(dimension, { ...from, y: from.y + 1.25 }, way, Math.hypot(way.x, way.z));
    return !!hit && !isNatural(hit.block.typeId) && !isSoft(hit.block.typeId);
  } catch {
    return false;                                                         // nicht geladen
  }
}

/** Herr -> { p, t, on }: Zieht er gerade weiter? Höchstens einmal je Sekunde gemessen, für alle gemeinsam; zwei Messungen nacheinander müssen es zeigen. */
const strides = new Map();
export function onTheMove(lord, now) {
  const p = lord.location, own = strides.get(lord.id);
  if (!own || now - own.t > 100) return strides.set(lord.id, { p, t: now, on: 0 }), false;
  if (now - own.t >= 20) {
    const pace = Math.hypot(p.x - own.p.x, p.z - own.p.z) / (now - own.t);
    Object.assign(own, { p, t: now, on: pace > 0.1 ? own.on + 1 : 0 });
  }
  return own.on >= 2;
}
/** Steht er auf festem Boden – oder sein Reittier? (Wer reitet, gilt dem Spiel selbst nie als am Boden.) */
export const grounded = lord => (mountBelow(lord) ?? lord).isOnGround && !lord.isGliding && !lord.isFlying;
/** Er ist zu weit zurück: Er steht wieder hinter seinem Herrn (nicht, solange der fliegt, schwimmt oder fällt). Wahr, wenn es ging. */
export function towed(f, lord) {
  const spot = grounded(lord) && behind(lord);
  if (!spot || !place(f, spot)) return false;
  tows.n++;
  return true;
}
/** Zählwerk für Proben: wie oft jemand nachgeholt werden musste. */
export const tows = { n: 0 };
function behind(lord) {
  const p = lord.location, back = lord.getViewDirection(), a = Math.random() * 2 - 1;
  return standNear(lord.dimension, { x: p.x - back.x * 3 - back.z * a * 2, y: p.y, z: p.z - back.z * 3 + back.x * a * 2 }, { to: 3, up: 2, down: 3 });
}

/** In einer Kampfwelt wartet keiner: War er dort zuletzt gesehen, hat ihn sein Kampf längst heimgeschickt (boss/core/arena.js) – nur war das Land daheim wieder entladen, ehe er
 *  sich merken konnte, wo er steht. */
const passing = world => !!world && world.slice(14) in ARENAS;
// Wer auf dem Schlachtzug mit seiner Gegend entladen wurde, holt den Herrn ein (höchstens zwei alle zwei Sekunden)
every(40, () => {
  for (const lord of everyone()) {
    if (!alive(lord) || !grounded(lord)) continue;
    let left = 2;
    for (const me of menOf(lord.id)) {
      if (me.m !== FOLLOW || !me.ca || me.d && me.d !== lord.dimension.id && !passing(me.d) || bodyOfMan(me)) continue;
      const spot = behind(lord);
      if (!spot || !left--) break;
      embody(me, lord.dimension, spot);
    }
  }
}, "Gefolge holt auf");
