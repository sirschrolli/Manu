// Requisiten der Weltenbosse: Zylinder, Schwerter, Riesenkarten, Spiegelbilder, Fangarme, Leiber aus Gliedern … – Wesen ohne Verstand, Schwere und Stoß,
// die ein Script führt (Körper und Aussehen: tools/kaw/welten.py). Sie gehören einem Boss, vergehen mit ihm und werden nie gespeichert.
//
//   const hat = prop(boss, "magic_hat", from, { life: 120, yaw: 90,
//     tick(p, i) { p.go(punkt); p.face(yaw, pitch); if (i === 40) p.stage(1); },      // gleitet in diesem Tick genau dorthin
//     hit(p, hit) { … },                                                              // getroffen: { attacker, amount, cause, projectile }
//     end(p) { … } });                                                                // seine Zeit ist um (nicht, wenn der Boss vergeht)
//   hat.remove();
import { hurt } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { every, report, soon } from "../../core/time.js";
import { fx, middle, yawOf } from "../core/index.js";

const props = new Map();
const RAD = 180 / Math.PI;

export class Prop {
  constructor(boss, entity, at, { yaw = 0, pitch = 0, life = 200, ...more }) {
    Object.assign(this, { boss, entity, id: entity.id, at: { ...at }, to: { ...at }, yaw, pitch, life, age: 0, moving: false }, more);
  }
  get valid() {
    return this.entity.isValid;
  }
  get dimension() {
    return this.entity.dimension;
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
    props.delete(this.id);
    if (this.entity.isValid) this.entity.remove();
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
    if (this.yaw === this.sentYaw && this.pitch === this.sentPitch) return;
    entity.setRotation({ x: this.pitch, y: this.yaw });
    [this.sentYaw, this.sentPitch] = [this.yaw, this.pitch];
  }
}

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
    report(`Requisite ${name}`, error);
    return undefined;
  }
}
/** Alle Requisiten eines Bosses (einer Art). */
export const propsOf = (boss, kind) => [...props.values()].filter(p => p.boss === boss && p.valid && (!kind || p.kind === kind));
export const strike = (boss, kind) => propsOf(boss, kind).forEach(p => p.remove());

/** Gibt einen Treffer an den Boss weiter (Glied, Arm): `share` davon kommt an. */
export const passOn = (p, hit, share = 1) => p.boss.valid && hurt(p.boss.entity, hit.amount * share, hit.attacker?.isValid ? hit.attacker : undefined, hit.cause, { quiet: true });

every(1, () => {
  for (const p of props.values()) {
    if (!p.entity.isValid) {
      props.delete(p.id);
      continue;
    }
    if (!p.boss.valid || p.boss.gone) {
      fx.burst(p.dimension, "cloud", middle(p.entity), { n: 6, radius: 0.3, speed: 1 });
      p.remove();
      continue;
    }
    p.at = p.entity.location;
    try {
      if (++p.age > p.life) {
        p.end?.(p);
        p.remove();
        continue;
      }
      p.tick?.(p, p.age);
      if (p.valid) p.settle();
    } catch (error) {
      report(`Requisite ${p.entity.isValid ? p.entity.typeId : ""}`, error);
      p.remove();
    }
  }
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
