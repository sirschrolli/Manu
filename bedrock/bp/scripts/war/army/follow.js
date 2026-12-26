// Im Gefolge: Wer dem Herrn folgt, hat seinen Platz in der Ordnung hinter ihm – die Schweren vorn, die Schützen dahinter, die Reiter an den Flanken.
// Wer zu weit zurückbleibt, ist wieder da; wer mit seiner Gegend entladen wurde, bekommt beim Herrn einen neuen Körper.
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { mountBelow } from "../../core/riding.js";
import { every } from "../../core/time.js";
import { standNear } from "../../core/walk.js";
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
  const sin = Math.sin(a), cos = Math.cos(a);
  return { x: p.x + sin * back + cos * side, y: p.y, z: p.z - cos * back + sin * side, still: column.still };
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

// Wer auf dem Schlachtzug mit seiner Gegend entladen wurde, holt den Herrn ein (höchstens zwei alle zwei Sekunden)
every(40, () => {
  for (const lord of everyone()) {
    if (!alive(lord) || !grounded(lord)) continue;
    let left = 2;
    for (const me of menOf(lord.id)) {
      if (me.m !== FOLLOW || !me.ca || me.d && me.d !== lord.dimension.id || bodyOfMan(me)) continue;
      const spot = behind(lord);
      if (!spot || !left--) break;
      embody(me, lord.dimension, spot);
    }
  }
}, "Gefolge holt auf");
