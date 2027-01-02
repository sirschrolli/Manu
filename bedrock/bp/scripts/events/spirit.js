// Geister, die durch die Luft gleiten: Wesen ohne Schwere und ohne Hindernisse, von Scripts gelenkt (Spectral in der Java-Mod). Jeden Tick bekommen
// sie genau den Schwung, der sie um ihre Geschwindigkeit weiterträgt – so bewegen sie sich auf jedem Gerät weich.
import { particle } from "../core/fx.js";
import { add, clamp, facing, len, lerp, mul, sub } from "../core/vec.js";
import { crown } from "./land.js";

const STILL = { x: 0, y: 0, z: 0 };
const turn = (from, to, most) => {
  const difference = ((to - from + 540) % 360) - 180;
  return from + clamp(difference, -most, most);
};

/** Oberkante des Geländes (Laub und Wasser eingeschlossen). */
export const ground = (dimension, x, z) => (crown(dimension, x, z)?.y ?? dimension.heightRange.min) + 1;
/** Hebt einen Punkt mindestens so weit über das Gelände. */
export function above(dimension, at, clearance) {
  const least = ground(dimension, at.x, at.z) + clearance;
  return at.y < least ? { ...at, y: least } : at;
}

export class Spirit {
  constructor(entity) {
    this.entity = entity;
    this.v = { ...STILL };
    this.yaw = entity.getRotation().y;
    this.age = Math.floor(Math.random() * 200);
  }
  get valid() {
    return this.entity.isValid;
  }
  get at() {
    return this.entity.location;
  }
  get dimension() {
    return this.entity.dimension;
  }
  get forward() {
    return facing(this.yaw);
  }
  /** Lenkt auf einen Punkt zu; `grip` 0 bis 1: wie schnell er umlenkt. Nah am Ziel wird er langsamer. */
  steer(to, speed, grip) {
    const way = sub(to, this.at), far = len(way);
    this.v = lerp(this.v, far < 1e-3 ? STILL : mul(way, Math.min(speed, far * 0.35) / far), grip);
  }
  slow(share) {
    this.v = mul(this.v, share);
  }
  face(yaw, most = 12) {
    this.yaw = turn(this.yaw, yaw, most);
  }
  faceMotion() {
    if (this.v.x ** 2 + this.v.z ** 2 > 0.0004) this.face(Math.atan2(-this.v.x, this.v.z) * 180 / Math.PI);
  }
  faceTo(at, most) {
    const here = this.at, dx = at.x - here.x, dz = at.z - here.z;
    if (dx * dx + dz * dz > 1e-4) this.face(Math.atan2(-dx, dz) * 180 / Math.PI, most);
  }
  /** Am Ende jedes Ticks: ausführen, was gelenkt wurde. */
  move() {
    this.age++;
    const { entity, v } = this;
    try {
      entity.clearVelocity();
      if (Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z) > 1e-4) entity.applyImpulse(v);
      entity.setRotation({ x: 0, y: ((this.yaw + 540) % 360) - 180 });
    } catch {
      // gerade entladen
    }
  }
  /** Ein Punkt neben ihm: voraus, nach rechts, nach oben. */
  beside(ahead, right, up) {
    const f = this.forward;
    return add(this.at, { x: f.x * ahead - f.z * right, y: up, z: f.z * ahead + f.x * right });
  }
}

/** Er vergeht: ein Wirbel aus Seelenlicht und Nebel, dann ist er fort. */
export function vanish(entity, { height = 1.5, width = 0.6 } = {}) {
  if (!entity?.isValid) return;
  const at = { ...entity.location, y: entity.location.y + height / 2 }, spread = { x: width * 0.6, y: height * 0.35, z: width * 0.6 };
  particle(entity.dimension, "soul", at, { count: 14, spread, speed: 0.04 });
  particle(entity.dimension, "cloud", at, { count: 10, spread, speed: 0.02 });
  entity.remove();
}
