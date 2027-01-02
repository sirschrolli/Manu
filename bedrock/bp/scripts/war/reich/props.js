// Was die Truppen ins Feld stellen und werfen (Java: entity/realm/troop/PaviseEntity, FirePotEntity, FirePoolEntity): der Setzschild eines Armbrustschützen, der Feuertopf und die
// brennende Lache, die er hinterlässt. Blöcke zündet nichts davon an.
import { afterDamage, onDamage } from "../../core/damage.js";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { groundY } from "../../core/ray.js";
import { read, write } from "../../core/store.js";
import { DESIGNS } from "../../data/reiche.js";
import { disc } from "../../boss/core/fx.js";
import { shoot } from "../../mobs/shots.js";
import { fighterOf } from "../fighter.js";
import { realmOf } from "../realm/realms.js";
import { Entity, EntityType, LivingEntity, Player, SpellFxEntity, act, enliven, form, stands, wrap } from "./beings.js";
import { AABB, DamageSource, Vec3 } from "./mc.js";

const S = "kingdomsatwar:", KEY = "kaw:pavise";

// ------------------------------------------------------------------------------------------------ Setzschild
/** Er steht im Boden und fängt Pfeile und Schläge ab, bis er zerbricht. Zieht sein Besitzer weiter, nimmt er ihn mit; ist der gefallen, kippt er nach einer Weile um. */
export class Pavise extends Entity {
  static own = true;
  constructor(a, level) {
    super(a, level);
    this._ticks = 0;
    this.alone = 0;
  }
  static plant(level, owner, at) {
    const shield = new Pavise(PAVISE, level);
    shield.snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
    Object.assign(shield, { owner: owner.id, realm: owner.f.realm.id });
    level.addFreshEntity(shield);
    return shield;
  }
  _entered() {
    write(this.e, KEY, { o: this.owner, r: this.realm });
    this.e.setProperty(`${S}wappen`, Math.max(0, DESIGNS.indexOf(realmOf(this.realm)?.design)));
  }
  tick() {
    this.tickCount++;
    if (this.tickCount % 20) return;
    const man = this.owner && wrap(this.level().getEntity(this.owner)?.e), there = man?.isAlive() && man.distanceToSqr(this) < 144;
    this.alone = there ? 0 : this.alone + 1;
    if (this.alone > 20) this.splinter();
  }
  splinter() {
    const { x, y, z } = this._p, { dimension } = this.e;
    sound(dimension, "SHIELD_BREAK", { x, y, z }, { volume: 1, pitch: 0.8 });
    particle(dimension, "block", { x, y: y + 0.8, z }, { block: "minecraft:oak_planks", count: 24, spread: { x: 0.3, y: 0.5, z: 0.3 }, speed: 0.08 });
    this.discard();
  }
}
const PAVISE = new EntityType("pavise", Pavise);
form(e => {
  if (e.typeId !== `${S}pavise`) return undefined;
  const shield = new Pavise(e), { o, r } = read(e, KEY, {});             // (aus dem Speicher der Welt)
  return enliven(Object.assign(shield, { owner: o, realm: r }));
});
onDamage("Setzschild", 5, hit => {
  if (hit.target.typeId !== `${S}pavise`) return;
  const from = hit.attacker && fighterOf(hit.attacker), shield = wrap(hit.target);
  if (from?.w?.r === shield.realm) return void (hit.cancel = true);
  if (hit.cause === "projectile") hit.amount = Math.min(3, hit.amount * 0.35);
});
afterDamage("Setzschild", hit => {
  if (hit.target.typeId !== `${S}pavise`) return;
  const { target } = hit, at = target.location;
  sound(target.dimension, "SHIELD_BLOCK", at, { volume: 0.9, pitch: 0.7 });
  if (!alive(target)) wrap(target)?.splinter();
});

// ------------------------------------------------------------------------------------------------ Feuertopf
/** Trifft das Feuer dieses Werfers das Wesen? Die eigenen Leute nicht, Spieler im Kreativmodus auch nicht. */
function harms(owner, victim) {
  if (victim === owner || !victim.isAlive() || victim instanceof Player && (victim.isCreative() || victim.isSpectator())) return false;
  return owner?.fighter?.()?.mayStrike(victim) ?? true;
}
/** Wer auf seinem eigenen Bild schon aus dem Feuer heraus ist, den trifft es nicht. */
const within = (at, reach) => p => Math.abs(p.x - at.x) <= reach && Math.abs(p.z - at.z) <= reach;
export const FirePotEntity = {
  /** Er fliegt im Bogen; wo er zerspringt, brennt der Boden. */
  toss(level, owner, from, velocity, damage) {
    act(() => shoot(owner.e, "POT", from, velocity, 0, { end: at => burst(level, owner, Vec3.of(at), damage) }));
  },
};
function burst(level, owner, at, damage) {
  const { dimension } = level;
  sound(dimension, "FIRECHARGE_USE", at, { volume: 1, pitch: 0.8 });
  disc(dimension, "flame", at, 1.4, { n: 26, up: 2.4, size: 0.4, ticks: 14, glow: true });
  particle(dimension, "lava", { ...at, y: at.y + 0.2 }, { count: 8, spread: { x: 0.4, y: 0.1, z: 0.4 }, speed: 0 });
  const source = new DamageSource(owner, null, "projectile", at);
  for (const victim of level.getEntitiesOfClass(LivingEntity, new AABB(at, at).inflate(2.2, 1.6, 2.2), body => harms(owner, body) && stands(body, within(at, 2.5)))) if (victim.hurtServer(level, source, damage)) victim.igniteForTicks(60);
  spill(level, owner, at, 1.9, 90, damage * 0.35);
}
/** Eine Lache aus brennendem Öl: Sie brennt ein paar Sekunden, und wer darin steht, brennt mit. */
function spill(level, owner, at, radius, life, damage) {
  const { dimension } = level, y = groundY(dimension, { x: at.x, y: at.y + 0.6, z: at.z }, 0.5, 6) ?? at.y, spot = new Vec3(at.x, y, at.z), box = new AABB(spot, spot).inflate(radius + 0.4, 1, radius + 0.4);
  new SpellFxEntity(level, "pool", spot, 0, life, radius).onTick(fx => {
    const t = fx.tickCount;
    if (t % 5 === 1) disc(dimension, "flame", spot, radius, { n: 9, up: 1.3, size: 0.34, ticks: 13, glow: true });
    if (t % 22 === 1) sound(dimension, "FIRE_AMBIENT", spot, { volume: 1, pitch: 0.9 + Math.random() * 0.2 });
    if (t % 10 !== 5) return;
    const by = owner.isAlive() ? owner : null, source = new DamageSource(by, null, "magic", spot);
    for (const victim of level.getEntitiesOfClass(LivingEntity, box, body => harms(by, body) && stands(body, within(spot, radius)))) {
      const p = victim._p;
      if ((p.x - spot.x) ** 2 + (p.z - spot.z) ** 2 < radius * radius && victim.hurtServer(level, source, damage)) victim.igniteForTicks(40);
    }
  }).spawn();
}
