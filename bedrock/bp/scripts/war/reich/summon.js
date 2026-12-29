// Was die Herrscher aufbieten: Wachen, Raben, Morwens geworfene Sense, Messer – und die Namen, unter denen die aus Java übersetzten Klassen danach fragen.
import { standNear } from "../../core/walk.js";
import { shoot, snare } from "../../mobs/shots.js";
import { muster } from "../realm/warriors.js";
import { WEAKNESS, sabotaged } from "../realm/state.js";
import { AbstractArrow, EntityType, Mob, Projectile, act, wrap } from "./beings.js";
import { Vec3 } from "./mc.js";
import { ThrownScytheEntity, WarRavenEntity } from "./generated/rulers.js";

/** Ein Krieger, der gleich erscheint: Erst mit `addFreshEntity` steht er wirklich da. */
class Recruit {
  constructor(role) {
    this.role = role;
    this.duty = {};
  }
  setRealm(realm) {
    this.realm = realm;
  }
  snapTo(x, y, z, yaw) {
    Object.assign(this, { at: new Vec3(x, y, z), yaw });
  }
  setPost(post) {
    this.duty.p = post.list;
  }
  finalizeSpawn() {}
  setPersistenceRequired() {}
  setTarget(target) {
    this.body?.setTarget(target);
  }
  _enter(level) {
    const f = muster(level.dimension, this.role.id(), this.realm.r, this.at, { ...this.duty, ...this.lord?.() }, this.yaw);
    this.body = f && wrap(f.entity);
    return !!f;
  }
}
export const ModEntities = { REALM_WARRIORS: { get: role => () => ({ create: () => new Recruit(role) }) } };

let raven, scythe;
export const RulerEntities = { WAR_RAVEN: () => (raven ??= new EntityType("war_raven", WarRavenEntity)), THROWN_SCYTHE: () => (scythe ??= new EntityType("thrown_scythe", ThrownScytheEntity)) };

/** Ein Rabe in der Luft (Java: SoaringBird): Er zieht weich auf sein Ziel zu, gegen eine Wand steigt er. */
export class RavenEntity extends Mob {
  static own = true;
  _entered() {
    this._light = true;                                                    // (Schwere kennt sein Wesen gar nicht)
    this.e.setProperty("kingdomsatwar:poses", 1);
  }
  isFlying() {
    return !!this.wings;
  }
  setFlying(on) {
    this.wings = on;
  }
  flyTo(x, y, z, factor) {
    this.wanted = { at: new Vec3(x, y, z), factor };
  }
  getBbWidth() {
    return 0.5;
  }
  getBbHeight() {
    return 0.55;
  }
  _travel() {
    const { e, wanted } = this;
    let v = this._dm;
    if (wanted) {
      // (Reisegeschwindigkeit 0,42; kurz vor dem Ziel langsamer)
      const d = wanted.at.subtract(this.position()), far = d.length(), speed = 0.42 * wanted.factor * Math.min(1, Math.max(0.25, far / 3));
      if (far > 0.35) v = v.add(d.scale(speed / far).subtract(v).scale(0.14));
      else v = v.scale(0.5);
    }
    const moved = this._was2 && Math.hypot(this._p.x - this._was2.x, this._p.z - this._was2.z);
    this.horizontalCollision = moved !== undefined && Math.hypot(v.x, v.z) > 0.12 && moved < 0.03;
    if (this.horizontalCollision) v = v.add(0, 0.18, 0);
    this._was2 = { ...this._p };
    e.clearVelocity();
    e.applyImpulse(v);
    this._dm = v.scale(0.94);
    if (v.x * v.x + v.z * v.z > 0.001) e.setRotation({ x: 0, y: Math.atan2(-v.x, v.z) * 180 / Math.PI });
  }
}

/** Eine geworfene Waffe: das Geschoss des Pakets, im Namen dessen, der sie warf. */
export class ThrownWeaponEntity extends AbstractArrow {
  constructor(level, owner, stack, kind) {
    super(new EntityType(`thrown_${kind}`, ThrownWeaponEntity), level);
    this.owner = owner;
  }
  _enter(level) {
    const e = level.dimension.spawnEntity(this._type.id, this._at), shot = e.getComponent("minecraft:projectile");
    if (this.owner?.e?.isValid) shot.owner = this.owner.e;
    shot.shoot(this._dm, { uncertainty: 0 });
    return true;
  }
}
/** Ein Netz: Wen es trifft, den hält es eine Weile fest; daneben zerfällt es (mobs/shots.js). */
export class GladiatorNetEntity extends Projectile {
  static SPEED = 1.15;
  constructor(level, owner) {
    super(new EntityType("monster_shot", GladiatorNetEntity), level);
    this.owner = owner;
  }
  loose() {
    return this;
  }
  launch(from, to) {
    const way = to.subtract(from), ticks = way.length() / GladiatorNetEntity.SPEED;
    this._at = from;
    this._dm = way.normalize().scale(GladiatorNetEntity.SPEED).add(0, 0.035 * ticks * 0.5, 0);
  }
  _enter() {
    const { e } = this.owner;
    act(() => e.isValid && shoot(e, "NET", this._at, this._dm, 2, { hit: victim => snare(victim, 60) }));
    return true;
  }
}
/** Der Feuerball des Kampfmagiers: Er fliegt geradeaus und setzt in Brand, wen er trifft – keine Blöcke. */
export const SpellProjectile_Kind = { FIREBOLT: "SPARK" };
export const SpellProjectile = {
  shoot(level, owner, kind, from, way, speed, damage) {
    const v = way.normalize().scale(speed);
    act(() => owner.e.isValid && shoot(owner.e, kind, from, v, damage, { gravity: 0, inertia: 1, hit: victim => victim.setOnFire(4, true) }));
  },
};
/** Ein Platz, der von dieser Stelle wegführt (Java würfelt zehnmal; hier genügen vier Richtungen). */
export const DefaultRandomPos = {
  getPosAway(mob, far, high, from) {
    const p = mob._p, away = Math.atan2(p.z - from.z, p.x - from.x);
    for (let i = 0; i < 4; i++) {
      const a = away + (Math.random() - 0.5) * (1.1 + i * 0.5), d = far * (0.55 + Math.random() * 0.45), spot = standNear(mob.e.dimension, { x: p.x + Math.cos(a) * d, y: p.y, z: p.z + Math.sin(a) * d }, { to: 2, up: high, down: high });
      if (spot) return Vec3.of(spot);
    }
    return null;
  },
};
export class DragonEntity {
  static [Symbol.hasInstance](body) {
    return !!body?._kind?.dragon;
  }
}
Mob.prototype.isFlying = function () {
  return !!this._kind.dragon && !this.e.isOnGround;
};

export const ThrowingWeaponItem_Kind = { KNIFE: "knife", AXE: "axe", JAVELIN: "javelin", BOLA: "bola" };

export const Reign = { sabotage: (level, realm) => (sabotaged(realm.id()) ? WEAKNESS : 1) };
/** (die Ereignisse des Spiels melden einen Tod hier selbst) */
export const CommonHooks = { onLivingDeath: () => false };
export const RealmWar = { castleAt: () => null };
