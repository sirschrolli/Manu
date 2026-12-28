// Ein Leib aus Gliedern (Weltenfresser, Quetzara): Der Kopf ist der Boss selbst, jedes Glied eine Requisite. Alle folgen genau der Bahn des Kopfes und
// geben ihre Treffer an ihn weiter.
//
//   boss.data.leib = new Body(boss, { up: 2.25, limbs: [{ name: "weltenglied", back: 5.4, tall: 4.4, look: 0, share: 0.55 }, …] })
//   leib.follow()   je Tick, nachdem feststeht, wohin der Kopf gleitet (boss.vel)
//   steer(boss, ziel, tempo, wende)   lenkt den Kopf: höchstens `wende` Grad je Tick (`true` dahinter: wirklich so viel, siehe unten)
import { fx, unit } from "../core/index.js";
import { clamp } from "../../core/vec.js";
import { passOn, prop } from "./props.js";

const DEG = 180 / Math.PI;

/** Mitte des Kopfes. */
export const headOf = boss => ({ x: boss.pos.x, y: boss.pos.y + (boss.data.up ?? 0), z: boss.pos.z });
export const headingOf = boss => (boss.data.heading ??= { ...boss.forward });

/** Richtet den Kopf nach seiner Flugrichtung aus. */
export function align(boss, dir = headingOf(boss)) {
  if (dir.x * dir.x + dir.z * dir.z > 1e-6) boss.yaw = boss.head = Math.atan2(-dir.x, dir.z) * DEG;
  boss.pitch = -Math.asin(clamp(dir.y, -1, 1)) * DEG;
}

/** Dreht die Richtung `now` um `angle` (Bogenmaß) zu `want` hin. */
function swing(now, want, angle) {
  const along = now.x * want.x + now.y * want.y + now.z * want.z, side = { x: want.x - now.x * along, y: want.y - now.y * along, z: want.z - now.z * along };
  // (liegt es genau in seinem Rücken, bricht er zur Seite aus)
  const way = Math.hypot(side.x, side.y, side.z) > 1e-3 ? unit(side) : Math.abs(now.y) > 0.9 ? { x: 1, y: 0, z: 0 } : unit({ x: -now.z, y: 0, z: now.x });
  const c = Math.cos(angle), s = Math.sin(angle);
  return unit({ x: now.x * c + way.x * s, y: now.y * c + way.y * s, z: now.z * c + way.z * s });
}
/**
 * Lenkt den Kopf auf `goal` zu: `speed` Blöcke je Tick, höchstens `turn` Grad Wendung. Gibt den Abstand zurück. Wie in Java wird die Richtung dem Ziel nur angenähert; das gibt die weiten
 * Bögen, doch je mehr er wenden muss, desto langsamer dreht er sich, und wer das Ziel im Rücken hat, fliegt noch vierzig Blöcke und weiter davon. `sharp`: Er wendet wirklich so schnell.
 */
export function steer(boss, goal, speed, turn, sharp = false) {
  const h = headOf(boss), d = { x: goal.x - h.x, y: goal.y - h.y, z: goal.z - h.z }, far = Math.hypot(d.x, d.y, d.z);
  if (far < 1e-3) {
    boss.vel = { x: 0, y: 0, z: 0 };
    return 0;
  }
  const want = { x: d.x / far, y: d.y / far, z: d.z / far }, now = headingOf(boss);
  const angle = Math.acos(clamp(now.x * want.x + now.y * want.y + now.z * want.z, -1, 1)), max = turn / DEG;
  let dir = want;
  if (angle > max && sharp) dir = swing(now, want, max);
  else if (angle > max) {
    const f = max / angle;
    dir = { x: now.x + (want.x - now.x) * f, y: now.y + (want.y - now.y) * f, z: now.z + (want.z - now.z) * f };
    dir = dir.x * dir.x + dir.y * dir.y + dir.z * dir.z < 1e-6 ? unit({ x: now.x + 0.1, y: now.y, z: now.z + 0.1 }) : unit(dir);
  }
  boss.data.heading = dir;
  const step = Math.min(speed, far);
  boss.vel = { x: dir.x * step, y: dir.y * step, z: dir.z * step };
  align(boss, dir);
  return far;
}

/** Bleibt auf der Stelle und wendet den Kopf zu einem Punkt. */
export function face(boss, point, turn = 10) {
  const h = headOf(boss), d = unit({ x: point.x - h.x, y: point.y - h.y, z: point.z - h.z });
  steer(boss, { x: h.x + d.x, y: h.y + d.y, z: h.z + d.z }, 0.03, turn, true);
}

export class Body {
  constructor(boss, { up = 0, limbs, end }) {
    this.boss = boss;
    boss.data.up = up;
    this.limbs = limbs;
    this.end = end;
    this.long = Math.max(...limbs.map(l => l.back)) + 4;
    this.reset();
  }
  /** Legt den Leib gerade hinter den Kopf. */
  reset(back = headingOf(this.boss)) {
    const h = headOf(this.boss);
    this.trail = Array.from({ length: Math.ceil(this.long / 1.5) + 2 }, (_, i) => ({ x: h.x - back.x * i * 1.5, y: h.y - back.y * i * 1.5, z: h.z - back.z * i * 1.5 }));
  }
  /** Die Mitten der Glieder, die noch da sind: [{ limb, prop, at }]. */
  get parts() {
    return this.limbs.filter(l => l.prop?.valid).map(l => ({ limb: l, prop: l.prop, at: l.at }));
  }
  /** Legt die Glieder auf die Bahn; Fehlende wachsen nach. */
  follow() {
    const { boss, trail } = this, h = headOf(boss), v = boss.vel, next = { x: h.x + v.x, y: h.y + v.y, z: h.z + v.z };
    if (Math.hypot(next.x - trail[0].x, next.y - trail[0].y, next.z - trail[0].z) > 0.05) trail.unshift(next);
    let k = 0, past = 0, from = next;
    for (const limb of this.limbs) {
      if (limb.gone) continue;
      let to = trail[k];
      for (; k < trail.length; k++) {
        to = trail[k];
        const d = Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z);
        if (past + d >= limb.back) break;
        past += d;
        from = to;
      }
      const d = Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z), f = d > 1e-6 ? Math.min(1, (limb.back - past) / d) : 0;
      const at = { x: from.x + (to.x - from.x) * f, y: from.y + (to.y - from.y) * f, z: from.z + (to.z - from.z) * f }, ahead = limb.lead?.at ?? next;
      this.put(limb, at, ahead);
    }
    if (trail.length > k + 4) trail.length = k + 4;
  }
  put(limb, at, ahead) {
    limb.at = at;
    const foot = { x: at.x, y: at.y - limb.tall / 2, z: at.z };
    if (!limb.prop?.valid) {
      if (this.boss.age < (limb.again ?? 0)) return;
      limb.again = this.boss.age + 20;
      limb.prop = prop(this.boss, limb.name, foot, { kind: "glied", life: Infinity, tick() {}, hit: (p, hit) => (this.boss.data.limbHit?.(limb, hit) ?? passOn(p, hit, limb.share ?? 1)) });
      if (!limb.prop) return;
      if (limb.look) limb.prop.look(limb.look);
      if (limb.size) limb.prop.entity.setProperty("kingdomsatwar:size", limb.size);
    }
    limb.prop.go(foot);
    limb.prop.aim({ x: ahead.x - at.x, y: ahead.y - at.y, z: ahead.z - at.z }, true);
  }
  /** Wen Kopf oder Leib berühren (`wide`: halbe Dicke samt Rand). */
  touching(foes, wide, head = wide) {
    const points = [[headOf(this.boss), head], ...this.parts.map(p => [p.at, wide])];
    return foes.filter(e => {
      const l = e.location;
      return points.some(([c, r]) => Math.abs(l.y + 0.9 - c.y) < r + 0.9 && Math.hypot(l.x - c.x, l.z - c.z) < r + 0.3);
    });
  }
  /** Das hinterste Glied zerbirst (für den Tod). */
  burst(show) {
    const limb = [...this.limbs].reverse().find(l => !l.gone);
    if (!limb) return false;
    limb.gone = true;
    if (limb.at) show?.(limb.at, limb);
    limb.prop?.remove();
    return true;
  }
  remove() {
    for (const limb of this.limbs) {
      if (limb.prop?.valid) fx.burst(limb.prop.dimension, "smoke", limb.at, { n: 6, radius: limb.tall * 0.3, speed: 1, size: 0.7 });
      limb.prop?.remove();
    }
  }
}
