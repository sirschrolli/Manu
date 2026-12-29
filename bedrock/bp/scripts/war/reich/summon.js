// Was die Herrscher aufbieten: Wachen, Raben, Morwens geworfene Sense, Messer – und die Namen, unter denen die aus Java übersetzten Klassen danach fragen.
import { ROLES } from "../realm/roles.js";
import { muster } from "../realm/warriors.js";
import { WEAKNESS, sabotaged } from "../realm/state.js";
import { AbstractArrow, EntityType, Mob, wrap } from "./beings.js";
import { Vec3 } from "./mc.js";
import { ThrownScytheEntity, WarRavenEntity } from "./generated/rulers.js";

/** Die Rollen heißen in Java wie hier, nur groß geschrieben. */
export const WarriorRole = Object.fromEntries(Object.keys(ROLES).map(id => [id.toUpperCase(), ROLES[id]]));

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
    const f = muster(level.dimension, this.role.id, this.realm.r, this.at, { ...this.duty, ...this.lord?.() }, this.yaw);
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
export const ThrowingWeaponItem_Kind = { KNIFE: "knife", AXE: "axe", JAVELIN: "javelin", BOLA: "bola" };

export const Reign = { sabotage: (level, realm) => (sabotaged(realm.id()) ? WEAKNESS : 1) };
/** (die Ereignisse des Spiels melden einen Tod hier selbst) */
export const CommonHooks = { onLivingDeath: () => false };
export const RealmWar = { castleAt: () => null };
