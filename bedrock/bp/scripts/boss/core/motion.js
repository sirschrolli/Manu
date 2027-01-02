// Wie sich ein Boss bewegt: Der Boden trägt ihn, in der Luft schwebt er, als Geist gleitet er durch Fels. Alles in Blöcken je Tick; ausgeführt wird
// es einmal je Tick in `move()`. Teil der Klasse Boss (boss.js).
import { afterDamage } from "../../core/damage.js";
import { struck, wallAt } from "../../core/ray.js";
import { clamp, flat } from "../../core/vec.js";
import { vanilla } from "../../craft/pieces.js";
import { bossOf } from "./define.js";
import { height, impulse, isPlayer } from "./foes.js";
import { approach, clear, groundY, spin, toward, turn, wrap, yawOf } from "./space.js";

/** Weiter zur Seite (Grad) dreht sich kein Hals, auch nicht im Bild. */
const NECK = 75;

/** Liegt hier Wasser, bevor `far` Blöcke tief Boden kommt? */
function wet(dimension, from, far) {
  try {
    return /water$/.test(struck(dimension, from, { x: 0, y: -1, z: 0 }, far, { liquids: true })?.block.typeId ?? "");
  } catch {
    return false;                                                         // nicht geladen
  }
}

export const MOTION = {
  /** So steht er, wenn er weder fliegt noch springt: Schwimmer (`swims`) und Schwebende (`floats`) ohne Schwerkraft. */
  get still() {
    return this.def.swims || this.def.floats ? "water" : "ground";
  },
  /** ground: Schwerkraft und Stufen; air, water: frei schwebend; ghost: durch Blöcke hindurch. */
  setMode(mode) {
    if (this.mode === mode && this.modeSet) return;
    this.modeSet = true;
    this.mode = mode;
    this.modeTicks = 0;
    this.fall = 0;
    this.entity.triggerEvent(mode === "ground" ? "kaw:boden" : mode === "ghost" ? "kaw:geist" : "kaw:luft");
    if (this.def.flies) this.pose("air", mode === "air");
    this.facing = undefined;
  },
  /** Setzt ihn sofort an einen Ort. */
  place(at, yaw = this.yaw) {
    this.yaw = yaw;
    this.entity.teleport(at, { rotation: { x: 0, y: yaw } });
    this.pos = { x: at.x, y: at.y, z: at.z };
    this.vel = { x: 0, y: 0, z: 0 };
    this.fall = 0;
  },
  turnTo(point, step = 6) {
    const d = { x: point.x - this.pos.x, z: point.z - this.pos.z };
    if (d.x * d.x + d.z * d.z > 1e-3) this.yaw = turn(this.yaw, yawOf(d), step);
  },
  /** Kopf (und Hals) zum Ziel, höchstens 70 Grad zur Seite. */
  lookAt(target, at = target.location) {
    // (Drehte sich der Leib auf einmal – versetzt, gesprungen –, stünde der Kopf noch nach hinten. Er zielt vom Maul aus, und das säße dann hinter ihm: So fand er nie zurück, und Biss
    // und Odem gingen ins Leere)
    this.head = this.yaw + clamp(wrap(this.head - this.yaw), -NECK, NECK);
    const from = this.mouth, to = { x: at.x, y: at.y + height(target) * 0.85, z: at.z };
    const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
    this.head = turn(this.head, this.yaw + clamp(wrap(yawOf(d) - this.yaw), -70, 70), 8);
    this.pitch = approach(this.pitch, clamp(-Math.atan2(d.y, Math.hypot(d.x, d.z)) * 180 / Math.PI, -50, 60), 5);
  },
  stop() {
    const f = this.mode === "air" ? 0.8 : 0.5;
    this.vel = { x: this.vel.x * f, y: this.mode === "ground" ? 0 : this.vel.y * f, z: this.vel.z * f };
  },
  /** Geht in Blickrichtung, `speed` in Blöcken je Tick. */
  walk(speed) {
    const d = this.forward;
    this.vel = { x: d.x * speed, y: 0, z: d.z * speed };
  },
  /**
   * So viel Platz braucht seine Figur um sich (Blöcke von der Mitte; 0: keinen). Wer näher steht, sieht nur noch Stoff und Schuppen. Große halten sich darum
   * jeden vom Leib; `def.berth` setzt es fest (Weltenfresser und Kraken: 0, dort gehört Berührung zum Kampf).
   */
  get berth() {
    if (this.def.berth !== undefined) return this.def.berth;
    const { width, height: tall } = this.body;
    if (tall < 2.9 && width < 1.6) return 0;
    // so weit, dass man ihm ins Gesicht sieht – und doch so nah, dass er noch zuschlagen kann (Reichweite eines Wesens in Java) und der Spieler auch (drei Blöcke)
    return Math.min(width * 0.5 + Math.min(2.6, tall * 0.65, 1.2 + width * 0.6), Math.sqrt(4 * width * width + 0.6) - 0.4);
  },
  /** Schiebt sanft hinaus, wer in seiner Figur steht: am Rand kaum, in der Mitte fest. */
  makeRoom() {
    const room = this.berth, { x, y, z } = this.pos;
    if (!room) return;
    for (const e of this.foes.all()) {
      if (!isPlayer(e)) continue;
      const l = e.location, dx = l.x - x, dz = l.z - z, d = Math.hypot(dx, dz);
      if (d >= room || l.y > y + this.body.height || l.y < y - 1.5 || e.isGliding) continue;
      const force = 0.14 + 0.5 * (1 - d / room), way = d > 0.05 ? { x: dx / d, z: dz / d } : this.forward;
      impulse(e, { x: way.x * force, y: 0, z: way.z * force });
    }
  },
  /**
   * Derselbe Ort – aber nie auf einem Spieler: So weit rückt er (oder sein Doppelgänger, `min`) fort, dass man die ganze Figur sieht. Taugt der neue Platz nichts,
   * bleibt es beim alten.
   */
  apart(at, min = Math.max(3, this.berth + 0.8)) {
    let { x, z } = at, moved = false;
    for (const player of this.players(60)) {
      const l = player.location, dx = x - l.x, dz = z - l.z, d = Math.hypot(dx, dz);
      if (d >= min || Math.abs(l.y - at.y) > this.body.height + 2) continue;
      const look = player.getViewDirection(), a = d > 0.2 ? Math.atan2(dz, dx) : Math.atan2(look.z, look.x);
      [x, z, moved] = [l.x + Math.cos(a) * min, l.z + Math.sin(a) * min, true];
    }
    if (!moved) return at;
    const y = groundY(this.dimension, { x, y: at.y + 1.2, z }, 2, 5);
    return y === undefined || !clear(this.dimension, { x, y: y + 0.4, z }, { x, y: y + Math.max(1.6, this.body.height * 0.8), z }) ? at : { x, y, z };
  },
  /** Gleitet so, dass er im nächsten Augenblick genau dort ist (für Erwachen, Griffe, feste Bahnen); in der Luft oder als Geist. */
  glide(at) {
    this.vel = { x: at.x - this.pos.x, y: at.y - this.pos.y, z: at.z - this.pos.z };
  },
  jump(up = 0.5) {
    this.fall = up;
    this.jumping = true;
  },
  /** Ein Stoß von `from` her (Java: LivingEntity.knockback). Er nimmt ihn nur zu `body.yields` an und hüpft dabei ein wenig; Boden und Luft bremsen ihn wie dort. */
  shoved(from, strength) {
    const force = strength * (this.body.yields ?? 0), dx = this.pos.x - from.x, dz = this.pos.z - from.z, d = Math.hypot(dx, dz);
    if (force < 0.02 || d < 0.01) return;
    this.recoil = { x: (this.recoil?.x ?? 0) / 2 + dx / d * force, z: (this.recoil?.z ?? 0) / 2 + dz / d * force };
    if (this.mode === "ground" && this.entity.isOnGround && !this.jumping) this.jump(Math.min(0.4, force));
  },
  /** Schwebt weich auf einen Punkt zu (Blöcke je Tick) und blickt in Flugrichtung. */
  flyTo(point, speed, accel = 0.08, { floor = 3, turnRate = 5 } = {}) {
    const d = { x: point.x - this.pos.x, y: point.y - this.pos.y, z: point.z - this.pos.z }, l = Math.hypot(d.x, d.y, d.z);
    if (l < 0.01) return;
    const f = Math.min(speed, l * 0.2) / l;
    const v = this.vel;
    v.x += (d.x * f - v.x) * accel;
    v.y += (d.y * f - v.y) * accel;
    v.z += (d.z * f - v.z) * accel;
    if (floor && this.age % 2 === 0) {
      const g = groundY(this.dimension, this.pos, 1, 12);
      this.low = g !== undefined && this.pos.y < g + floor;
    }
    if (floor && this.low) v.y = Math.max(v.y, 0.25);
    if (v.x * v.x + v.z * v.z > 0.01 && turnRate) this.turnTo({ x: this.pos.x + v.x, y: 0, z: this.pos.z + v.z }, turnRate);
  },
  circle(center, radius, up, speed) {
    speed *= this.speed;
    this.circleAngle += speed / radius;
    const at = { x: center.x + Math.cos(this.circleAngle) * radius, y: center.y, z: center.z + Math.sin(this.circleAngle) * radius };
    const g = groundY(this.dimension, { x: at.x, y: center.y + 8, z: at.z }, 6, 30);
    this.flyTo({ x: at.x, y: Math.max(center.y, g ?? center.y) + up, z: at.z }, speed);
  },

  /** Am Boden auf das Ziel zu, Hindernisse umgehend; `stopAt`: so nah genügt es. `speed` in Blöcken je Tick. */
  chase(target, { stopAt = 1.5 + this.body.width * 0.5, speed = 0.2, turnRate = 9, angle = 60 } = {}) {
    const to = target.location ?? target, d = flat(to, this.pos);
    if (this.detour && (--this.detour.ticks <= 0 || flat(this.detour.at, this.pos) < 1)) this.detour = undefined;
    const goal = this.detour?.at ?? to;
    this.turnTo(goal, turnRate * (1 + 0.5 * this.rage));
    if ((d > stopAt || this.detour) && this.angleTo(goal) < angle) {
      // Vor einem Abgrund hält er an und sucht einen Weg darum herum (auf schwebenden Inseln liefe er sonst ins Leere)
      if (this.age % 3 === 0) {
        const f = this.forward, far = this.body.width * 0.5 + 0.8;
        this.brink = this.mode === "ground" && !this.leads({ x: this.pos.x + f.x * far, y: this.pos.y + 0.6, z: this.pos.z + f.z * far }, to);
        if (this.brink && this.age % 9 === 0) this.way(to);
      }
      if (this.brink) return this.stop(), d;
      this.walk(speed * this.speed);
      this.progress(to);
    } else {
      this.stop();
      this.blocked = 0;
      this.walkedFrom = undefined;
    }
    return d;
  },
  /** Geht es hier weiter? Tiefer als ein paar Blöcke springt er nur jemandem nach, der selbst dort unten steht; ins Wasser steigt er auch so. */
  leads(foot, to) {
    const { dimension } = this, few = clamp(this.body.height * 1.6, 4, 14), down = far => wallAt(dimension, foot, { x: 0, y: -1, z: 0 }, far + 0.6) !== undefined;
    return down(few) || (few < 14 && (to.y < this.pos.y - 3 || wet(dimension, foot, few + 0.6)) && down(14));
  },
  /** Kommt er nicht voran, sucht er einen Weg herum, springt oder fliegt. */
  progress(to) {
    if (this.age % 10) return;
    if (this.walkedFrom && flat(this.walkedFrom, this.pos) < 0.6) {
      this.blocked += 10;
      if (!this.def.flies || this.blocked >= 20) this.way(to);
      if (this.blocked >= 20 && this.entity.isOnGround && !this.def.flies) this.jump(0.52);
    } else this.blocked = 0;
    this.walkedFrom = this.pos;
  },
  way(to) {
    const from = { x: this.pos.x, y: this.pos.y + this.body.step + 0.4, z: this.pos.z };
    const dir = toward(this.pos, to, this.forward);
    const far = this.body.width + 5;
    for (const a of [0.6, -0.6, 1.1, -1.1, 1.7, -1.7, 2.4, -2.4]) {
      const d = spin(dir, a);
      const at = { x: from.x + d.x * far, y: from.y, z: from.z + d.z * far };
      if (clear(this.dimension, from, at) && groundY(this.dimension, at, 1, 5) !== undefined) {
        this.detour = { at, ticks: 30 };
        return;
      }
    }
  },

  move() {
    const e = this.entity, pushed = this.recoil, v = pushed ? { x: this.vel.x + pushed.x, y: this.vel.y, z: this.vel.z + pushed.z } : this.vel;
    if (pushed) {
      const left = this.mode === "ground" && e.isOnGround ? 0.546 : 0.91;
      this.recoil = Math.abs(pushed.x) + Math.abs(pushed.z) > 0.02 ? { x: pushed.x * left, z: pushed.z * left } : undefined;
    }
    if (this.mode === "ground") {
      const moving = Math.abs(v.x) + Math.abs(v.z) > 1e-3;
      if (moving || this.jumping || this.fall) {
        this.fall = this.jumping ? this.fall : e.isOnGround ? 0 : (this.fall - 0.08) * 0.98;
        this.jumping = false;
        e.clearVelocity();
        e.applyImpulse({ x: v.x, y: this.fall, z: v.z });
      }
    } else {
      e.clearVelocity();
      if (Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z) > 1e-4) e.applyImpulse(v);
    }
    // (die Neigung vergisst das Spiel von selbst, darum kommt sie öfter)
    if (Math.abs(this.yaw - (this.sentYaw ?? 999)) > 0.4 || Math.abs(this.pitch - (this.sentPitch ?? 99)) > 1 || (this.pitch && this.age % 3 === 0)) {
      e.setRotation({ x: this.pitch, y: this.yaw });
      [this.sentPitch, this.sentYaw] = [this.pitch, this.yaw];
    }
    if (this.age % 3 === 0) {
      const neck = clamp(wrap(this.head - this.yaw), -NECK, NECK);
      if (Math.abs(neck - (this.sentNeck ?? 0)) > 3) {
        this.sentNeck = neck;
        e.setProperty("kingdomsatwar:neck", neck);
      }
      if (this.body.zones) {
        const step = ((Math.round(this.yaw / 45) % 8) + 8) % 8;
        const name = `kaw:dreh_${step}${this.flying && this.body.zones.some(z => z.air) ? "_luft" : ""}`;
        if (name !== this.facing) {
          this.facing = name;
          e.triggerEvent(name);
        }
      }
    }
  },
};

/** Was in Java stößt: Hieb, Geschoss und Zauber in jemandes Namen. Ein Hieb im Lauf und die Verzauberung „Rückstoß“ legen je einen halben Stoß darauf. */
const SHOVES = new Set(["entityAttack", "projectile", "magic"]);
afterDamage("Rückstoß der Bosse", hit => {
  const boss = bossOf(hit.target), { attacker } = hit;
  if (!boss?.body.yields || !attacker?.isValid || attacker.id === hit.target.id || !SHOVES.has(hit.cause)) return;
  boss.shoved(attacker.location, 0.4);
  const more = hit.melee && !hit.scripted && isPlayer(attacker) ? vanilla(hit.weapon, "knockback") + (attacker.isSprinting ? 1 : 0) : 0;
  if (more) boss.shoved(attacker.location, 0.5 * more);
});
