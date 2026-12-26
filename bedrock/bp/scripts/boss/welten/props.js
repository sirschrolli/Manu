// Requisiten der Weltenbosse: Zylinder, Schwerter, Riesenkarten, Spiegelbilder, Fangarme, Leiber aus Gliedern … – Wesen ohne Verstand, Schwere und Stoß,
// die ein Script führt (Körper und Aussehen: tools/kaw/welten.py). Sie gehören einem Boss, vergehen mit ihm und werden nie gespeichert.
//
//   const hat = prop(boss, "magic_hat", from, { life: 120, yaw: 90,
//     tick(p, i) { p.go(punkt); p.face(yaw, pitch); if (i === 40) p.stage(1); },      // gleitet in diesem Tick genau dorthin
//     hit(p, hit) { … },                                                              // getroffen: { attacker, amount, cause, projectile }
//     end(p) { … } });                                                                // seine Zeit ist um (nicht, wenn der Boss vergeht)
//   hat.remove();
//
//   dart(boss, "magic_card", from, dir, 1.15, { damage: 5, size: 0.4, look: 2, … })   Geschoss, das das Script führt (siehe unten)
import { hurt } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { every, report, soon } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { fx, height, middle, midst, stands, unit, wallAt, width, yawOf } from "../core/index.js";

const props = new Map();
const RAD = 180 / Math.PI;
/** Zählt jeden Tick weiter, wenn alle Requisiten dran waren: Jede Frage ans Spiel kostet, darum fragt eine nur einmal je Tick, ob es ihr Wesen noch gibt. */
let now = 0;

export class Prop {
  constructor(boss, entity, at, { yaw = 0, pitch = 0, life = 200, ...more }) {
    Object.assign(this, { boss, entity, id: entity.id, at: { ...at }, to: { ...at }, yaw, pitch, life, age: 0, moving: false }, more);
  }
  get valid() {
    if (this.seen !== now) [this.seen, this.there] = [now, this.entity.isValid];
    return this.there;
  }
  get dimension() {
    return (this.where ??= this.entity.dimension);
  }
  /** Gleitet so, dass es nach diesem Tick genau dort ist. */
  go(to) {
    this.to = { x: to.x, y: to.y, z: to.z };
  }
  /** Fliegt um `v` weiter. */
  fly(v) {
    this.to = { x: this.at.x + v.x, y: this.at.y + v.y, z: this.at.z + v.z };
  }
  face(yaw, pitch = this.pitch) {
    this.yaw = yaw;
    this.pitch = pitch;
  }
  /** Dreht die Spitze zu einem Punkt (oder in eine Richtung: `aim(v, true)`). */
  aim(point, direction = false) {
    const d = direction ? point : { x: point.x - this.at.x, y: point.y - this.at.y, z: point.z - this.at.z };
    if (d.x * d.x + d.z * d.z > 1e-6) this.yaw = yawOf(d);
    this.pitch = -Math.atan2(d.y, Math.hypot(d.x, d.z)) * RAD;
  }
  /** Sein Abschnitt (Eigenschaft kingdomsatwar:stage): Was dabei zu sehen ist, steht in tools/kaw/welten.py. */
  stage(n) {
    this.entity.setProperty("kingdomsatwar:stage", n);
  }
  look(n) {
    this.entity.setProperty("kingdomsatwar:look", n);
  }
  remove() {
    this.gone = true;
    props.delete(this.id);
    if (this.entity.isValid) this.entity.remove();
    [this.seen, this.there] = [now, false];
  }

  settle() {
    const { entity, to, at } = this, d = { x: to.x - at.x, y: to.y - at.y, z: to.z - at.z }, far = Math.hypot(d.x, d.y, d.z);
    if (far > 8) entity.teleport(to, { rotation: { x: this.pitch, y: this.yaw } });
    else if (far > 0.004) {
      entity.clearVelocity();
      entity.applyImpulse(d);
      this.moving = true;
    } else if (this.moving) {
      entity.clearVelocity();
      this.moving = false;
    }
    if (Math.abs(this.yaw - this.sentYaw) < 0.6 && Math.abs(this.pitch - this.sentPitch) < 0.6) return;      // (so wenig sieht niemand)
    entity.setRotation({ x: this.pitch, y: this.yaw });
    [this.sentYaw, this.sentPitch] = [this.yaw, this.pitch];
  }
}

/** Der Ort liegt außerhalb dessen, was gerade geladen ist (oder der Welt): kein Fehler, dort ist nur niemand, der es sähe. */
const beyond = error => /Unloaded|OutOfWorld|OutOfBounds/i.test(`${error?.name} ${error}`);

/** Stellt eine Requisite auf; `undefined`, wenn der Ort nicht geladen ist. */
export function prop(boss, name, at, options = {}) {
  try {
    const entity = boss.dimension.spawnEntity(`kingdomsatwar:${name}`, at);
    const p = new Prop(boss, entity, at, options);
    entity.setRotation({ x: p.pitch, y: p.yaw });
    [p.sentYaw, p.sentPitch] = [p.yaw, p.pitch];
    props.set(p.id, p);
    return p;
  } catch (error) {
    if (!beyond(error)) report(`Requisite ${name}`, error);
    return undefined;
  }
}

/** Trifft die Strecke von `a` nach `b` dieses Wesen (Körper als stehende Säule, `size` Blöcke drumherum)? */
export function touches(e, a, b, size) {
  const l = e.location, x = b.x - a.x, y = b.y - a.y, z = b.z - a.z, m = l.y + height(e) * 0.5, s = x * x + y * y + z * z;
  const k = s < 1e-6 ? 0 : Math.max(0, Math.min(1, ((l.x - a.x) * x + (m - a.y) * y + (l.z - a.z) * z) / s));
  return Math.hypot(l.x - a.x - x * k, l.z - a.z - z * k) < width(e) * 0.5 + size && Math.abs(m - a.y - y * k) < height(e) * 0.5 + size;
}

/**
 * Ein Geschoss, das das Script führt: Es dreht seine Spitze in Flugrichtung, trifft nur Gegner des Bosses und stößt nie mit anderen Geschossen zusammen
 * (die des Spiels tun das, wenn sie zugleich starten). `falls`: Schwere (Blöcke je Tick²), `size`: so weit neben dem Körper trifft es noch, `radius`:
 * Wirkungskreis beim Einschlag (ohne: nur der Getroffene), `pierce`: fliegt durch alle hindurch, `ghost`: auch durch Wände, `guide(p, i)`: lenkt `p.v`,
 * `land(p, ort, gegner)`: was der Einschlag zeigt und anrichtet, `hurts: false`: der Einschlag selbst schadet nicht, `deflect`: Ein Schlag schickt es
 * zurück zum Boss. Sonst wie `prop`.
 */
export function dart(boss, name, from, dir, speed, { damage = 5, cause = "magic", push = [0.3, 0.12], afflict, falls = 0, size = 0.3, radius = 0, pierce, ghost, guide, land, life = 90, spark, color, sound, hurts = true, deflect, tick, look, ...more } = {}) {
  const d = unit(dir), v = { x: d.x * speed, y: d.y * speed, z: d.z * speed }, struck = new Set();
  const strikeAt = (p, at, foe) => {
    if (hurts) {
      const near = stands((l, e) => dist(midst(l, e), at) < radius + 0.5), foes = radius ? boss.foes.all().filter(e => e === foe || near(e)) : foe ? [foe] : [];
      boss.hit(foes.filter(e => !struck.has(e.id)), { damage, cause, push, from: radius ? at : { x: at.x - p.v.x * 3, y: at.y, z: at.z - p.v.z * 3 }, afflict, once: struck });
    }
    if (sound) boss.sound(sound[0], sound[1] ?? 1, sound[2] ?? 1, at);
    land?.(p, at, foe);
  };
  const p = prop(boss, name, from, {
    kind: name, life, v, damage, end: q => land?.(q, q.at), ...more,
    ...(deflect && { hit: (q, { attacker }) => reflect(boss, q, attacker) }),
    tick(q, i) {
      tick?.(q, i);
      guide?.(q, i);
      if (!q.valid) return;
      q.v.y -= falls;
      const next = { x: q.at.x + q.v.x, y: q.at.y + q.v.y, z: q.at.z + q.v.z }, far = Math.hypot(q.v.x, q.v.y, q.v.z);
      if (far > 0.01) {
        q.aim(q.v, true);
        const wall = ghost ? undefined : wallAt(q.dimension, q.at, { x: q.v.x / far, y: q.v.y / far, z: q.v.z / far }, far);
        const end = wall === undefined ? next : { x: q.at.x + q.v.x / far * wall, y: q.at.y + q.v.y / far * wall, z: q.at.z + q.v.z / far * wall };
        if (q.turned && touches(boss.entity, q.at, end, size)) {
          hurt(boss.entity, damage, q.turned.isValid ? q.turned : undefined);
          land?.(q, end);
          return q.remove();
        }
        for (const e of q.turned ? [] : boss.foes.all()) {
          if (struck.has(e.id) || !touches(e, q.at, end, size)) continue;
          strikeAt(q, middle(e, Math.max(0.2, Math.min(0.9, (end.y - e.location.y) / height(e)))), e);
          if (!pierce) return q.remove();
        }
        if (wall !== undefined) {
          strikeAt(q, end);
          return q.remove();
        }
      }
      q.to = next;
      if (spark && i % 2 === 0) fx.burst(q.dimension, spark, q.at, { n: 2, radius: 0.12, speed: 0.3, size: 0.2, ticks: 10, color });
    },
  });
  if (p) {
    p.aim(v, true);
    p.entity.setRotation({ x: p.pitch, y: p.yaw });
    if (look) p.look(look);
  }
  return p;
}

/** Zurückgeschlagen: Es fliegt zum Boss und trifft nun ihn. */
function reflect(boss, q, attacker) {
  if (q.turned || !attacker?.isValid) return;
  const m = boss.center, speed = Math.hypot(q.v.x, q.v.y, q.v.z), d = unit({ x: m.x - q.at.x, y: m.y - q.at.y, z: m.z - q.at.z });
  q.turned = attacker;
  q.v = { x: d.x * speed, y: d.y * speed, z: d.z * speed };
  q.life = q.age + 60;
  boss.sound("PLAYER_ATTACK_KNOCKBACK", 1, 1.4, q.at);
}

/** Alle Requisiten eines Bosses (einer Art). */
export const propsOf = (boss, kind) => [...props.values()].filter(p => p.boss === boss && p.valid && (!kind || p.kind === kind));
/** Räumt sie ab. */
export const clearProps = (boss, kind) => propsOf(boss, kind).forEach(p => p.remove());

/** Gibt einen Treffer an den Boss weiter (Glied, Arm): `share` davon kommt an. */
export const passOn = (p, hit, share = 1) => p.boss.valid && hurt(p.boss.entity, hit.amount * share, hit.attacker?.isValid ? hit.attacker : undefined, hit.cause, { quiet: true });

every(1, () => {
  let owner, there;                                           // ob es seinen Boss noch gibt, wird für alle seine Requisiten nur einmal gefragt
  for (const p of props.values()) {
    if (!p.valid) {
      p.gone = true;
      props.delete(p.id);
      continue;
    }
    if (p.boss !== owner) [owner, there] = [p.boss, p.boss.valid && !p.boss.gone];
    if (!there) {
      fx.burst(p.dimension, "cloud", middle(p.entity), { n: 6, radius: 0.3, speed: 1 });
      p.remove();
      continue;
    }
    try {
      p.at = p.entity.location;
    } catch {
      p.remove();                                             // eben erst entladen
      continue;
    }
    try {
      if (++p.age > p.life) {
        p.end?.(p);
        p.remove();
        continue;
      }
      if (p.tick) {
        p.tick(p, p.age);
        if (owner.gone) owner = undefined;                    // der Boss fiel dabei
        if (!p.valid) continue;
      }
      p.settle();
    } catch (error) {
      report(`Requisite ${p.entity.isValid ? p.entity.typeId : ""}`, error);
      p.remove();
    }
  }
  now++;
}, "Requisiten der Bosse");

// Kein Treffer verletzt sie selbst: Wer sie trifft, dem antwortet ihr `hit` – einen Augenblick später, denn hier darf die Welt noch nicht verändert werden
onDamage("Requisiten der Bosse", 205, hit => {
  const p = props.get(hit.target.id);
  if (!p) return;
  hit.cancel = true;
  if (!p.hit || !hit.attacker || hit.attacker.id === p.boss.entity.id) return;
  const { attacker, amount, cause } = hit, projectile = !!hit.projectile;
  soon(() => p.valid && p.boss.valid && p.hit(p, { attacker, amount, cause, projectile }), "Requisite getroffen");
});
