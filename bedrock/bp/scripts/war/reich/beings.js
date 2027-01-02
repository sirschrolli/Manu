// Wesen und Welt für die aus Java übersetzten Klassen der Reiche (generated/): dieselben Namen und Methoden wie dort, darunter die von Bedrock.
//
//   wrap(wesen)              die Hülle eines Wesens: ServerPlayer, SoldierEntity, RealmWarriorEntity …, für `instanceof` und alle Fragen
//   levelOf(dimension)       die Welt dazu
//   enliven(hülle)           ab jetzt denkt sie selbst: jeden Tick ihr `tick()` (Herrscher, Truppen, Raben, Sensen)
//   striking(fn)             im Augenblick eines Treffers (dort darf ein Script nichts ändern): Alles, was darin geschehen soll, geschieht gleich danach
//
// Orte, Schwung und Leben werden je Tick höchstens einmal gefragt. Wer selbst denkt, bewegt sich wie in Java: Sein Schwung (`setDeltaMovement`) gilt genau für diesen Tick
// (march.js trägt ihn, wenn er nur läuft).
import { system, world } from "@minecraft/server";
import { arc, shake, wave, circle, fissure, disc } from "../../boss/core/fx.js";
import { caught, give, impulse } from "../../boss/core/foes.js";
import { alive, besides, hurt } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { particle, sound } from "../../core/fx.js";
import { ahead } from "../../core/lag.js";
import { groundY, wallAt } from "../../core/ray.js";
import { mountBelow } from "../../core/riding.js";
import { every, faded, guard, report } from "../../core/time.js";
import { blocking as shieldUp, breakShield } from "../../mobs/shield.js";
import { footing, isFirm } from "../../world/ground.js";
import { blocking as ownShield } from "../../gear/shields.js";
import { fighterOf } from "../fighter.js";
import { go, halt, pace } from "../march.js";
import { scene } from "../scene.js";
import { ownerId } from "../../core/owner.js";
import { kindOf, outOfPlay } from "../sides.js";
import { AABB, AttributeInstance, BlockPos, DamageSource, Mth, SynchedEntityData, Vec3, luck } from "./mc.js";

const now = () => system.currentTick;
let still = 0;
export function striking(fn) {
  still++;
  try {
    return fn();
  } finally {
    still--;
  }
}
/** Tut es gleich – oder, mitten in einem Treffer, einen Augenblick später. */
export const act = fn => (still ? void system.run(guard("Reiche", fn)) : fn());

// ------------------------------------------------------------------------------------------------ Hüllen
/** Kennung -> Hülle */
const known = new Map();
/** Welche Hülle ein Wesen bekommt: `fn(wesen, art)` -> Hülle oder nichts; die erste Antwort gilt. */
const forms = [];
export const form = fn => void forms.push(fn);
export function wrap(e) {
  if (!e) return null;
  const found = known.get(e.id);
  if (found) return found;
  if (!e.isValid) return null;
  const kind = kindOf(e);
  let body;
  for (const fn of forms) if ((body = fn(e, kind))) break;
  body ??= kind.player ? new ServerPlayer(e) : e.hasComponent("minecraft:projectile") ? new Projectile(e) : kind.inanimate ? new Entity(e) : new Mob(e);
  known.set(e.id, body);
  return body;
}
export const bodyOf = id => known.get(id);
export function unwrap(id) {
  known.delete(id);
  minds.delete(id);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  const body = known.get(removedEntityId);
  if (body && !body._gone) body._gone = true;
  unwrap(removedEntityId);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => unwrap(playerId));

// ------------------------------------------------------------------------------------------------ Die Welt
/** Höhen von Blöcken, wo es darauf ankommt (Stufen, Teppiche …). */
const LOW = /slab$/, FLAT = /carpet$|pressure_plate$/;
class Shape {
  constructor(state) {
    this.state = state;
  }
  isEmpty() {
    return !this.state.firm;
  }
  max() {
    const { id, block } = this.state;
    return LOW.test(id) && block.permutation.getState("minecraft:vertical_half") !== "top" ? 0.5 : 1;
  }
}
/** Ein Block, wie ihn die Klassen aus Java sehen. */
export class BlockState {
  constructor(block, id = block?.typeId ?? "minecraft:air") {
    this.block = block;
    this.id = id;
  }
  get firm() {
    return isFirm(this.block);
  }
  isAir() {
    return !this.block || this.block.isAir;
  }
  isSolid() {
    return this.firm;
  }
  getCollisionShape() {
    return new Shape(this);
  }
  getBlock() {
    return this;
  }
  defaultBlockState() {
    return this;
  }
  is(other) {
    return other.id === this.id;
  }
}
/** Ein Block, der nur seinen Namen kennt (für Teilchen): „POLISHED_DEEPSLATE“. */
export const blockNamed = name => Object.assign(new BlockState(undefined, `minecraft:${name.toLowerCase()}`), { pick: color => blockNamed(`${color.id}_${name}`) });
/** `instanceof StairBlock` */
export class StairBlock {
  static [Symbol.hasInstance](state) {
    return /_stairs$/.test(state?.id ?? "");
  }
}

const levels = new Map();
export function levelOf(dimension) {
  let level = levels.get(dimension.id);
  if (!level) levels.set(dimension.id, (level = new ServerLevel(dimension)));
  return level;
}
export class ServerLevel {
  constructor(dimension) {
    this.dimension = dimension;
  }
  getGameTime() {
    return gameTime();
  }
  isClientSide() {
    return false;
  }
  getRandom() {
    return luck;
  }
  getEntity(id) {
    return known.get(id) ?? wrap(id && world.getEntity(id));
  }
  getPlayerByUUID(id) {
    const player = id && world.getEntity(id);
    return player?.typeId === "minecraft:player" ? wrap(player) : null;
  }
  players() {
    return this.dimension.getPlayers().map(wrap);
  }
  getNearestPlayer(x, y, z, far, test) {
    const at = typeof x === "object" ? x.position() : { x, y, z }, reach = typeof x === "object" ? y : far, fits = typeof x === "object" ? undefined : test;
    let best = null, least = reach < 0 ? Infinity : reach * reach;
    for (const player of this.players()) {
      const d = player.distanceToSqr(at.x, at.y, at.z);
      if (d < least && (fits ? fits(player) : !player.isSpectator() && !player.isCreative())) [best, least] = [player, d];
    }
    return best;
  }
  /** Alle dieser Art, deren Leib in den Kasten reicht. */
  getEntitiesOfClass(Kind, box, test) {
    const out = [], mid = box.getCenter(), wide = Math.max(box.maxX - box.minX, box.maxZ - box.minZ) / 2;
    if (Kind.own) {                                                        // was nur wir aufstellen (Raben, Brandflecken), steht in der Liste der Denkenden
      for (const body of minds.values()) if (body instanceof Kind && body.e?.isValid && body.level() === this && body.getBoundingBox().intersects(box) && (!test || test(body))) out.push(body);
      return out;
    }
    const seen = wide > 30 ? this.dimension.getEntities({ location: mid, maxDistance: wide * 1.42 + 2, excludeTypes: ["minecraft:item", "minecraft:xp_orb"] }).map(e => ({ e, p: e.location })) : scene(this.dimension, mid);
    for (const { e, p } of seen) {
      if (p.x < box.minX - 7 || p.x > box.maxX + 7 || p.z < box.minZ - 7 || p.z > box.maxZ + 7 || !e.isValid) continue;
      const body = wrap(e);
      if (body instanceof Kind && body.getBoundingBox().intersects(box) && (!test || test(body))) out.push(body);
    }
    return out;
  }
  blockAt(pos) {
    try {
      return this.dimension.getBlock(pos);
    } catch {
      return undefined;                                                    // nicht geladen
    }
  }
  getBlockState(pos) {
    return new BlockState(this.blockAt(pos));
  }
  canSeeSky(pos) {
    try {
      const top = this.dimension.getTopmostBlock({ x: pos.x, z: pos.z });
      return !top || top.y < pos.y;
    } catch {
      return false;
    }
  }
  /** Ist in diesem Kasten nichts Festes? */
  noCollision(_, box) {
    for (let x = Math.floor(box.minX); x <= Math.floor(box.maxX); x++) for (let y = Math.floor(box.minY + 0.05); y <= Math.floor(box.maxY); y++) for (let z = Math.floor(box.minZ); z <= Math.floor(box.maxZ); z++) if (isFirm(this.blockAt({ x, y, z }))) return false;
    return true;
  }
  containsAnyLiquid(box) {
    return !!this.blockAt(BlockPos.containing(box.getCenter().x, box.minY, box.getCenter().z))?.isLiquid;
  }
  getCurrentDifficultyAt() {
    return undefined;
  }
  getDifficulty() {
    return world.getDifficulty();
  }
  getFluidState(pos) {
    const block = this.blockAt(pos);
    return { isEmpty: () => !block?.isLiquid };
  }
  /** Wie dort: `count` 0 heißt ein einzelnes mit der Bewegung (dx, dy, dz) mal `speed`. */
  sendParticles(type, x, y, z, count, dx, dy, dz, speed) {
    const at = { x, y, z }, more = type.block ? { block: type.block } : type.color !== undefined ? { color: type.color, size: type.size } : {};
    act(() => particle(this.dimension, type.name, at, count ? { ...more, count, spread: { x: dx, y: dy, z: dz }, speed } : { ...more, motion: { x: dx * speed, y: dy * speed, z: dz * speed } }));
    return count;
  }
  playSound(_, x, y, z, what, source, volume = 1, pitch = 1) {
    act(() => sound(this.dimension, what.id, { x, y, z }, { volume, pitch }));
  }
  /** Stellt auf, was eine übersetzte Klasse gebaut hat. */
  addFreshEntity(body) {
    return body._enter(this);
  }
  addFreshEntityWithPassengers(body) {
    return body._enter(this);
  }
}

// ------------------------------------------------------------------------------------------------ Wesen
/** Eine Art aus der Mod: `new EntityType("war_raven", WarRavenEntity).create(level)`. */
export class EntityType {
  constructor(id, Kind) {
    this.id = id.includes(":") ? id : `kingdomsatwar:${id}`;
    this.Kind = Kind;
  }
  get() {
    return this;
  }
  create(level) {
    return new this.Kind(this, level);
  }
}

export class Entity {
  /** `a`: ein Wesen von Bedrock – oder die Art, wenn es erst noch erscheint (`enter`). */
  constructor(a, level) {
    this._read = this._swung = this._turned = -1;
    this.random = luck;
    this._at = Vec3.ZERO;
    this._dm = Vec3.ZERO;
    this._yaw = this._pitch = 0;
    this.xo = this.yo = this.zo = 0;
    this.damageCooldownTime = 10;
    this.horizontalCollision = this.verticalCollision = false;
    if (a.typeId) this._attach(a);
    else Object.assign(this, { _type: a, _level: level });
  }
  _attach(e) {
    this.e = e;
    this.id = e.id;
    this._kind = kindOf(e);
    this._born = now();
  }
  /** Wer selbst denkt, zählt seine Ticks (`tick`); für alle anderen läuft die Uhr der Welt. */
  get tickCount() {
    return this._ticks ?? now();
  }
  set tickCount(value) {
    this._ticks = value;
  }
  /** Er erscheint. */
  _enter(level) {
    this._ticks ??= 0;
    const e = level.dimension.spawnEntity(this._type.id, this._at, { initialRotation: this._yaw });
    this._attach(e);
    this._level = level;
    this._moved = this._dm !== Vec3.ZERO;
    known.set(e.id, this);
    enliven(this);
    this._entered?.();
    return true;
  }
  /** Sein Ort, einmal je Tick gelesen. */
  get _p() {
    const t = now();
    if (this._read !== t && this.e) {
      this._read = t;
      if (this.e.isValid) this._at = this.e.location;
    }
    return this._at;
  }
  getX() {
    return this._p.x;
  }
  getY(share) {
    return share === undefined ? this._p.y : this._p.y + this.getBbHeight() * share;
  }
  getZ() {
    return this._p.z;
  }
  getEyeY() {
    return this._p.y + this.getEyeHeight();
  }
  getEyeHeight() {
    return this.getBbHeight() * 0.85;
  }
  getEyePosition() {
    const { x, y, z } = this._p;
    return new Vec3(x, y + this.getEyeHeight(), z);
  }
  position() {
    const { x, y, z } = this._p;
    return new Vec3(x, y, z);
  }
  blockPosition() {
    return BlockPos.containing(this._p);
  }
  getBlockX() {
    return Math.floor(this._p.x);
  }
  getBlockY() {
    return Math.floor(this._p.y);
  }
  getBlockZ() {
    return Math.floor(this._p.z);
  }
  getBbWidth() {
    return this._kind?.wide ?? 0.6;
  }
  getBbHeight() {
    return this._kind?.tall ?? 1.8;
  }
  getBoundingBox() {
    const { x, y, z } = this._p, w = this.getBbWidth() / 2;
    return new AABB(x - w, y, z - w, x + w, y + this.getBbHeight(), z + w);
  }
  level() {
    return this.e?.isValid ? (this._level = levelOf(this.e.dimension)) : this._level;
  }
  getUUID() {
    return this.id;
  }
  getId() {
    return this._number ??= Entity.count = (Entity.count ?? 0) + 1;
  }
  getRandom() {
    return luck;
  }
  getSoundSource() {
    return "hostile";
  }
  isAlive() {
    return !this._gone && !!this.e && alive(this.e);
  }
  isRemoved() {
    return !!this._gone || !this.e?.isValid;
  }
  isSpectator() {
    return false;
  }
  isInvisible() {
    return !!this.e.getEffect("invisibility");
  }
  isSilent() {
    return false;
  }
  isInWater() {
    return this.e.isInWater;
  }
  isOnFire() {
    return this.e.hasComponent("minecraft:onfire");
  }
  onGround() {
    return this.e.isOnGround;
  }
  isPassenger() {
    return this.e.hasComponent("minecraft:riding");
  }
  getVehicle() {
    return wrap(mountBelow(this.e));
  }
  getFirstPassenger() {
    return wrap(this.e.getComponent("minecraft:rideable")?.getRiders()[0]);
  }
  stopRiding() {
    const under = mountBelow(this.e);
    if (under) act(() => under.getComponent("minecraft:rideable")?.ejectRider(this.e));
  }
  startRiding(vehicle) {
    return !!vehicle.e.getComponent("minecraft:rideable")?.addRider(this.e);
  }
  distanceToSqr(x, y, z) {
    const o = typeof x === "object" ? (x._p ?? x) : { x, y, z }, { _p: p } = this;
    return (p.x - o.x) ** 2 + (p.y - o.y) ** 2 + (p.z - o.z) ** 2;
  }
  distanceTo(other) {
    return Math.sqrt(this.distanceToSqr(other));
  }
  // ---- Blick
  _look() {
    const t = now();
    if (this._turned !== t && this.e?.isValid) {
      this._turned = t;
      const { x, y } = this.e.getRotation();
      this._pitch = x;
      this._yaw = y;
    }
    return this;
  }
  getYRot() {
    return this._look()._yaw;
  }
  getXRot() {
    return this._look()._pitch;
  }
  setYRot(yaw) {
    this._look();
    this._yaw = yaw;
    this._facing = true;
  }
  setXRot(pitch) {
    this._look();
    this._pitch = pitch;
    this._facing = true;
  }
  setYBodyRot() {}
  setYHeadRot() {}
  getLookAngle() {
    const yaw = this.getYRot() * Mth.DEG_TO_RAD, pitch = this.getXRot() * Mth.DEG_TO_RAD, flat = Math.cos(pitch);
    return new Vec3(-Math.sin(yaw) * flat, -Math.sin(pitch), Math.cos(yaw) * flat);
  }
  getViewVector() {
    return this.getLookAngle();
  }
  getForward() {
    return this.getLookAngle();
  }
  // ---- Bewegung
  getDeltaMovement() {
    const t = now();
    if (this._swung !== t && this.e?.isValid) {
      this._swung = t;
      this._dm = Vec3.of(this.e.getVelocity());
    }
    return this._dm;
  }
  setDeltaMovement(x, y, z) {
    this._dm = typeof x === "number" ? new Vec3(x, y, z) : x;
    this._swung = now();
    const { _dm: dm } = this;
    if (this.e && !this.noPhysics) {
      act(() => {
        this.e.clearVelocity();
        impulse(this.e, dm);
      });
    }
  }
  push(x, y, z) {
    act(() => impulse(this.e, typeof x === "number" ? { x, y, z } : x));
  }
  setPos(x, y, z) {
    this._at = typeof x === "number" ? new Vec3(x, y, z) : Vec3.of(x);
    if (!this.e) return;
    this._read = now();
    const { _at: at } = this;
    act(() => {
      if (!this.e.isValid) return;
      if (!this.noPhysics) return void this.e.teleport(at);
      // (was nur das Script bewegt, gleitet dorthin: Versetzt ruckelte es)
      const l = this.e.location;
      this.e.clearVelocity();
      this.e.applyImpulse({ x: at.x - l.x, y: at.y - l.y, z: at.z - l.z });
    });
  }
  snapTo(x, y, z, yaw = this._yaw, pitch = 0) {
    this._at = typeof x === "number" ? new Vec3(x, y, z) : Vec3.of(x);
    if (typeof x !== "number") [yaw, pitch] = [this._yaw, 0];
    this._yaw = yaw;
    this._pitch = pitch;
    if (!this.e) return;
    this._read = this._turned = now();
    const { _at: at } = this;
    act(() => this.e.isValid && this.e.teleport(at, { rotation: { x: pitch, y: yaw } }));
  }
  teleportTo(x, y, z) {
    this.snapTo(x, y, z, this.getYRot(), 0);
  }
  /** (die Gruppen dafür stehen im Verhaltenspaket: kaw/reichskampf.py) */
  setNoGravity(off) {
    if (!!this._light === off) return;
    this._light = off;
    if (this.e) act(() => this.e.isValid && this.e.triggerEvent(off ? "kaw:luft" : "kaw:boden"));
  }
  resetFallDistance() {}
  setInvisible(on) {
    act(() => (on ? this.e.addEffect("invisibility", 20000000, { showParticles: false }) : this.e.removeEffect("invisibility")));
  }
  igniteForSeconds(s) {
    act(() => this.e.isValid && this.e.setOnFire(s, true));
  }
  igniteForTicks(t) {
    this.igniteForSeconds(Math.max(1, Math.round(t / 20)));
  }
  extinguishFire() {
    act(() => this.e.isValid && this.e.extinguishFire(false));
  }
  discard() {
    this._gone = true;
    act(() => this.e?.isValid && this.e.remove());
  }
  remove() {
    this.discard();
  }
  damageSources() {
    return SOURCES;
  }
  hurtServer() {
    return false;
  }
  killedEntity() {
    return true;
  }
  /** Ein Klang von hier. */
  playSound(what, volume = 1, pitch = 1) {
    const { x, y, z } = this._p;
    this.level().playSound(null, x, y, z, what, "hostile", volume, pitch);
  }
  tick() {
    const { x, y, z } = this._p;
    [this.xo, this.yo, this.zo] = [this._was?.x ?? x, this._was?.y ?? y, this._was?.z ?? z];
    this._was = { x, y, z };
    this.tickCount++;
  }
}
const SOURCES = { mobAttack: by => new DamageSource(by), playerAttack: by => new DamageSource(by), thrown: (shot, by) => new DamageSource(by, shot, "projectile"), indirectMagic: (shot, by) => new DamageSource(by, shot, "magic"), magic: () => new DamageSource(null, null, "magic"), inFire: () => new DamageSource(null, null, "fire") };

const STEADY = { id: "KNOCKBACK_RESISTANCE" }, AXE = /_axe$/;
/** Er sieht ihn: gemerkt für vier Ticks. */
function lineOf(from, to) {
  const t = now(), seen = (from._sights ??= new Map()).get(to.id);
  if (seen && seen.until > t) return seen.free;
  let free = from._sight?.(to);                                             // (vom Wehrgang aus: trooper.js)
  if (free === undefined) {
    const a = from.getEyePosition(), b = to.getEyePosition(), d = b.subtract(a), far = d.length();
    free = far < 1 || far < 128 && wallAt(from.e.dimension, a, d.scale(1 / far), far - 0.3) === undefined;
  }
  if (from._sights.size > 40) from._sights.clear();
  from._sights.set(to.id, { free, until: t + 4 });
  return free;
}
export class LivingEntity extends Entity {
  constructor(a, level) {
    super(a, level);
    this.deathTime = this.hurtTime = 0;
  }
  get _life() {
    return this.e.getComponent("minecraft:health");
  }
  getHealth() {
    return this._life?.currentValue ?? 0;
  }
  getMaxHealth() {
    return this._life?.effectiveMax ?? 20;
  }
  setHealth(value) {
    act(() => this.e.isValid && this._life?.setCurrentValue(Math.min(this.getMaxHealth(), Math.max(0, value))));
  }
  heal(amount) {
    this.setHealth(this.getHealth() + amount);
  }
  isDeadOrDying() {
    return !this.isAlive();
  }
  hasLineOfSight(other) {
    return lineOf(this, other);
  }
  /** Schadet ihm. Hat Java davor `damageCooldownTime = 0` gesetzt, zählt der Treffer ganz, auch gleich nach einem anderen. Sagt, ob er ankam. */
  hurtServer(level, source, amount) {
    if (still) return act(() => this.hurtServer(level, source, amount)), true;
    const whole = this.damageCooldownTime === 0, by = source.by?.e, { e } = this;
    this.damageCooldownTime = 10;
    if (!alive(e)) return false;
    if (whole && !this._guards(source)) return besides(e, amount, by, source.cause === "projectile" ? "entityAttack" : source.cause);
    return hurt(e, amount, by, source.cause);
  }
  /** Wie dort: zurück, weg von der Stelle, zu der (x, z) zeigt, und ein wenig hoch. */
  knockback(strength, x, z) {
    const long = Math.hypot(x, z), power = strength * (1 - (this.getAttributeValue(STEADY) ?? 0));
    if (long < 1e-4 || power <= 0) return;
    this.push(-x / long * power, this.onGround() ? Math.min(0.4, power) : 0, -z / long * power);
  }
  /** So lange (Sekunden) reißt seine Waffe einen Schild herunter: Das können nur Äxte. */
  getSecondsToDisableBlocking() {
    return AXE.test(this.getMainHandItem().id) ? 5 : 0;
  }
  /** Fängt sein Schild diesen Treffer ab? */
  _guards() {
    return false;
  }
  addEffect({ effect, ticks, level, visible }) {
    act(() => alive(this.e) && (this._kind.player ? give(this.e, effect.id, ticks, level) : this.e.addEffect(effect.id, ticks, { amplifier: level, showParticles: visible })));
    return true;
  }
  hasEffect(effect) {
    return !!this.e.getEffect(effect.id);
  }
  removeEffect(effect) {
    act(() => this.e.removeEffect(effect.id));
    return true;
  }
  removeAllEffects() {
    act(() => this.e.isValid && this.e.getEffects().forEach(({ typeId }) => this.e.removeEffect(typeId)));
    return true;
  }
  getMainHandItem() {
    return EMPTY;
  }
  getItemBySlot() {
    return EMPTY;
  }
  getUseItem() {
    return EMPTY;
  }
  isBlocking() {
    return false;
  }
  isUsingItem() {
    return false;
  }
  getTicksUsingItem() {
    return 0;
  }
  stopUsingItem() {}
  getItemBlockingWith() {
    return null;
  }
  setSprinting() {}
  getKillCredit() {
    return null;
  }
  getLastHurtByMob() {
    return this.lastHurtBy ?? null;
  }
  setLastHurtMob(mob) {
    this.lastHurt = mob;
  }
  getLastHurtMob() {
    return this.lastHurt ?? null;
  }
  awardKillScore() {}
  /** Was in Java Attribute sind; wer selbst denkt, trägt seine in `values`. */
  getAttribute(attribute) {
    return this._values?.[attribute.id] ?? null;
  }
  getAttributeValue(attribute) {
    return this.getAttribute(attribute)?.getValue() ?? 0;
  }
  canBeSeenAsEnemy() {
    return this.isAlive();
  }
}
/** Ein Gegenstand, soweit die Klassen aus Java danach fragen. */
export class ItemStack {
  constructor(item) {
    this.id = item?.id ?? "";
    this.item = item;
  }
  isEmpty() {
    return !this.id;
  }
  getItem() {
    return this;
  }
  is(other) {
    return other.id === this.id;
  }
  get() {
    return { disable: (level, victim, seconds) => act(() => breakShield(victim.e, seconds)) };
  }
}
const EMPTY = new ItemStack();
ItemStack.EMPTY = EMPTY;
export class BowItem {
  static [Symbol.hasInstance](stack) {
    return /bow$/.test(stack?.id ?? "") && !/crossbow$/.test(stack.id);
  }
}
export class CrossbowItem {
  static [Symbol.hasInstance](stack) {
    return /crossbow$/.test(stack?.id ?? "");
  }
}
export class ArmorStand extends LivingEntity {}

// ------------------------------------------------------------------------------------------------ Spieler
/** Wer gerade etwas benutzt (isst, trinkt, spannt): Spieler -> { id, seit } */
const using = new Map();
world.afterEvents.itemStartUse?.subscribe(({ source, itemStack }) => void using.set(source.id, { id: itemStack?.typeId ?? "", since: now() }));
for (const event of ["itemStopUse", "itemCompleteUse", "itemReleaseUse"]) world.afterEvents[event]?.subscribe(({ source }) => void using.delete(source.id));
/** Wer seinen Schild hebt, seit wann. */
const raised = new Map();
every(1, () => {
  if (!minds.size) return;
  for (const body of known.values()) {
    if (!(body instanceof ServerPlayer) || !body.e.isValid) continue;
    if (!body._covers()) raised.delete(body.id);
    else if (!raised.has(body.id)) raised.set(body.id, now());
  }
}, "Schilde vor den Reichen");
world.afterEvents.playerLeave.subscribe(({ playerId }) => [using, raised].forEach(map => map.delete(playerId)));

export class Player extends LivingEntity {
  getBbWidth() {
    return 0.6;
  }
  getBbHeight() {
    return this.e.isSneaking ? 1.5 : 1.8;
  }
  getEyeHeight() {
    return this.e.isSneaking ? 1.27 : 1.62;
  }
  isCreative() {
    return this.e.getGameMode() === "Creative";
  }
  isSpectator() {
    return this.e.getGameMode() === "Spectator" || outOfPlay(this.e) && !this.isCreative();
  }
  _covers() {
    return !!ownShield(this.e) || shieldUp(this.e);
  }
  /** Hebt er seinen Schild? (Fünf Ticks braucht er dafür wie dort; über einen Realm kommt das Ducken später an, als er es tat.) */
  isBlocking() {
    return this._covers() && this.getTicksUsingItem() >= 5 - ahead(this.e);
  }
  getTicksUsingItem() {
    const since = raised.get(this.id) ?? using.get(this.id)?.since;
    return since === undefined ? 0 : now() - since;
  }
  isUsingItem() {
    return using.has(this.id) || this._covers();
  }
  getUseItem() {
    const own = using.get(this.id);
    return own ? new ItemStack(own) : EMPTY;
  }
  getMainHandItem() {
    const item = this.e.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
    return item ? new ItemStack({ id: item.typeId }) : EMPTY;
  }
  getItemBlockingWith() {
    return new ItemStack({ id: "minecraft:shield" });
  }
  _guards(source) {
    if (!this.isBlocking()) return false;
    const from = source.getSourcePosition(), look = this.getLookAngle();
    return !!from && look.x * (from.x - this._p.x) + look.z * (from.z - this._p.z) > 0;
  }
  sendSystemMessage() {}
}
export class ServerPlayer extends Player {}

/** Steht er auch auf seinem eigenen Bild noch dort, wo es ihn trifft? (Über einen Realm ist er ein paar Ticks weiter, als der Server weiß.) */
export const stands = (body, inside) => !(body instanceof Player) || caught(body.e, inside, ahead(body.e));

// ------------------------------------------------------------------------------------------------ Wesen, die gehen
/** Der Weg eines Kriegers: march.js, mit dem Tempo von Java. */
class PathNavigation {
  constructor(mob) {
    this.mob = mob;
    this.speed = 1;
  }
  moveTo(a, b, c, d) {
    const { mob } = this, to = typeof a === "number" ? { x: a, y: b, z: c } : a.e ?? a;
    this.speed = typeof a === "number" ? d : b;
    this.goal = to;
    if (!mob.f) return false;
    const state = go(mob.f, to, { speed: this.pace, reach: to.typeId ? 1.1 : 0.8, up: 2.5, face: this.face });
    this.stuck = state === "stuck";
    if (state === "there") this.goal = undefined;
    return !this.stuck;
  }
  get pace() {
    return pace(this.mob.getAttributeValue(SPEED), this.speed);
  }
  setSpeedModifier(speed) {
    this.speed = speed;
    if (this.mob.f?.move) this.mob.f.move.speed = this.pace;
  }
  isDone() {
    return !this.mob.f?.move;
  }
  isStuck() {
    return !!this.stuck;
  }
  stop() {
    this.goal = undefined;
    const { f } = this.mob;
    if (f?.move) act(() => halt(f));
  }
}
const SPEED = { id: "MOVEMENT_SPEED" };
/** Schritte zur Seite und zurück, das Gesicht zum Gegner. */
class MoveControl {
  constructor(mob) {
    this.mob = mob;
  }
  strafe(forward, side) {
    this.mob._pacing = { forward, side };
  }
  setWantedPosition(x, y, z, speed) {
    this.mob.getNavigation().moveTo(x, y, z, speed);
  }
}
class LookControl {
  constructor(mob) {
    this.mob = mob;
  }
  setLookAt(target) {
    this.mob._gaze = { target, until: now() + 12 };
  }
}
class Sensing {
  constructor(mob) {
    this.mob = mob;
  }
  hasLineOfSight(other) {
    return lineOf(this.mob, other);
  }
}
export class Mob extends LivingEntity {
  getNavigation() {
    return this.navigation;
  }
  get navigation() {
    return this._paths ??= new PathNavigation(this);
  }
  getMoveControl() {
    return this._mover ??= new MoveControl(this);
  }
  getLookControl() {
    return this._looker ??= new LookControl(this);
  }
  getSensing() {
    return this._senses ??= new Sensing(this);
  }
  /** Wen er angreift (Wesen des Spiels verraten es dem Script selbst). */
  getTarget() {
    return wrap(fighterOf(this.e)?.target ?? this.e.target);
  }
  setTarget() {}
  /** Gehört es jemandem? */
  getOwnerReference() {
    const id = ownerId(this.e);
    return id ? { getUUID: () => id } : null;
  }
  setPersistenceRequired() {}
  setAggressive() {}
  setItemSlot() {}
  finalizeSpawn() {}
  isLeashed() {
    return !!this.e.getComponent("minecraft:leashable")?.isLeashed;
  }
  removeLeash() {
    act(() => this.e.isValid && this.isLeashed() && this.e.getComponent("minecraft:leashable").unleash());
  }
  dropLeash() {
    this.removeLeash();
  }
  setLeashedTo(holder) {
    act(() => this.e.isValid && this.e.getComponent("minecraft:leashable")?.leashTo(holder.e));
  }
  // ---- Wer selbst denkt, trägt seinen Schwung hier
  getDeltaMovement() {
    return minds.has(this.id) || !this.e ? this._dm : super.getDeltaMovement();
  }
  setDeltaMovement(x, y, z) {
    if (!minds.has(this.id) && this.e) return super.setDeltaMovement(x, y, z);
    this._dm = typeof x === "number" ? new Vec3(x, y, z) : x;
    this._moved = true;
    return undefined;
  }
  push(x, y, z) {
    if (!minds.has(this.id)) return super.push(x, y, z);
    this.setDeltaMovement(this._dm.add(x, y, z));
    return undefined;
  }
  getAttributeValue(attribute) {
    return super.getAttributeValue(attribute) || (attribute.id === "MOVEMENT_SPEED" ? this.f?.role?.speed ?? 0.3 : 0);
  }
  customServerAiStep() {}
  tick() {
    super.tick();
    this.customServerAiStep(this.level());
    if (!this._gone && this.e.isValid) this._travel();
  }
  /** Seitwärts, wohin er tritt: so schnell wie dort (ein Viertel seines Tempos), aber nie über eine Kante. */
  _sidle() {
    const { forward, side } = this._pacing, long = Math.max(1, Math.hypot(forward, side)), speed = this.getAttributeValue(SPEED) * 0.25 * 2.2, yaw = this.getYRot() * Mth.DEG_TO_RAD, s = Math.sin(yaw), c = Math.cos(yaw);
    const x = (side * c - forward * s) / long * speed, z = (forward * c + side * s) / long * speed, { _p: p } = this, far = Math.hypot(x, z) || 1;
    if (this.tickCount % 4 === 0 || this._ledge === undefined) {
      const at = { x: p.x + x / far * 0.9, y: p.y + 1.2, z: p.z + z / far * 0.9 };
      try {
        const under = footing(this.e.dimension, at, 4), ahead = this.e.dimension.getBlock({ x: at.x, y: p.y + 1.1, z: at.z });
        this._ledge = !under || under.isLiquid || isFirm(ahead);
      } catch {
        this._ledge = true;
      }
    }
    return this._ledge ? { x: 0, z: 0 } : { x, z };
  }
  /** Führt aus, was dieser Tick wollte: seinen Schwung – oder, will er nichts, bleibt er dem Spiel (und march.js) überlassen. */
  _travel() {
    const { e } = this, ground = e.isOnGround;
    let { x, y, z } = this._dm;
    if (this._pacing) {
      const step = this._sidle();
      x += step.x;
      z += step.z;
      this._moved = true;
    }
    this._pacing = undefined;
    if (now() < (this.f?.stun ?? 0) && !this.leapTicks) this._moved = false;     // vom Hieb zurückgeworfen: Das trägt das Spiel
    if (this._moved) {
      if (this.f?.move) halt(this.f);
      if (!this._light && ground && y < 0.05) y = 0;
      e.clearVelocity();
      e.applyImpulse({ x, y, z });
      this._driven = true;
    } else if (this._driven && !this.f?.move) {
      this._driven = false;
      e.clearVelocity();
    }
    this._moved = false;
    const drag = this._light ? 0.91 : ground ? 0.546 : 0.91, small = Math.abs(x) + Math.abs(z) < 0.003;
    this._dm = small && !y ? Vec3.ZERO : new Vec3(small ? 0 : x * drag, this._light ? y * 0.98 : ground && y <= 0 ? 0 : (y - 0.08) * 0.98, small ? 0 : z * drag);
    if (this._dm !== Vec3.ZERO && !small) this._moved = true;                 // er gleitet aus
    if (this._facing) {
      this._facing = false;
      if (Math.abs(Mth.wrapDegrees(this._yaw - (this._sent ?? 999))) > 0.4) {
        e.setRotation({ x: 0, y: this._yaw });
        this._sent = this._yaw;
      }
    } else this._sent = undefined;
  }
}
export class SoldierEntity extends Mob {
  getOwnerId() {
    return fighterOf(this.e)?.side.lord ?? null;
  }
}
form((e, kind) => (kind.soldier ? new SoldierEntity(e) : undefined));
/** `instanceof Enemy`: ein Ungeheuer. */
export class Enemy {
  static [Symbol.hasInstance](body) {
    return !!body?._kind && (body._kind.monster || body._kind.bandit);
  }
}
/** `instanceof OwnableEntity`: Es kann jemandem gehören. */
export class OwnableEntity {
  static [Symbol.hasInstance](body) {
    return !!body?.e && !body._kind.player && !body._kind.realm;
  }
}
/** Ein Geschoss, wie es in einem Treffer steht. */
export class Projectile extends Entity {
  setOwner(owner) {
    this.owner = owner;
  }
  getOwner() {
    return this.owner ?? wrap(this.e?.getComponent("minecraft:projectile")?.owner);
  }
  /** Wie dort: `spread` ist die Streuung, 0,0172275 je Punkt. */
  shoot(x, y, z, power, spread) {
    const d = new Vec3(x, y, z).normalize(), off = () => luck.triangle(0, 0.0172275 * spread);
    this.setDeltaMovement(new Vec3(d.x + off(), d.y + off(), d.z + off()).scale(power));
  }
}
export class AbstractArrow extends Projectile {
  setBaseDamage(damage) {
    this.damage = damage;
  }
}
export const Pickup = { DISALLOWED: 0, ALLOWED: 1 };
export const RemovalReason = { KILLED: "killed", DISCARDED: "discarded" };
/** Ein Pfeil des Spiels; ohne Schaden dient er nur dem Auge. */
export class Arrow extends AbstractArrow {
  constructor(level, x, y, z) {
    super(ARROW, level);
    this._at = new Vec3(x, y, z);
  }
  /** (die Pfeile der Truppen schießt trooper.js: `release(pfeil)` -> hat er ihn übernommen?) */
  static release() {
    return false;
  }
  setDeltaMovement(x, y, z) {
    this._dm = typeof x === "number" ? new Vec3(x, y, z) : x;
  }
  _enter(level) {
    if (Arrow.release(this)) return true;
    const e = level.dimension.spawnEntity("minecraft:arrow", this._at), shot = e.getComponent("minecraft:projectile");
    if (this.owner?.e?.isValid) shot.owner = this.owner.e;
    shot.shoot(this._dm);
    this.shot = e;
    system.runTimeout(() => e.isValid && e.remove(), 45);
    return true;
  }
}
const ARROW = new EntityType("minecraft:arrow", Arrow);

// ------------------------------------------------------------------------------------------------ Zauberbilder
/** Was am Boden geschieht: Warnkreise, Erdwellen, Risse – mit denselben Zeiten wie dort. Kein Wesen, nur ein Bild und seine Uhr. */
const shows = new Set();
export const SpellFxEntity_Kind = { CIRCLE: "circle", QUAKE: "quake", FISSURE: "fissure", SHOCKWAVE: "wave", ARC: "arc", ECHO: "wave" };
export class SpellFxEntity {
  constructor(level, kind, at, color, life, size) {
    Object.assign(this, { world: level, form: kind, at, color, life: Math.max(1, life), size, tickCount: 0, extra: 0 });
  }
  static create(level, kind, at, _, color, life, size) {
    return new SpellFxEntity(level, kind, at, color, life, size);
  }
  param(value) {
    this.extra = value;
    return this;
  }
  end(at) {
    this.to = at;
    return this;
  }
  onTick(fn) {
    this.each = fn;
    return this;
  }
  onExpire(fn) {
    this.over = fn;
    return this;
  }
  ringRadius(more = 0) {
    return this.size + this.extra * (this.tickCount + more);
  }
  position() {
    return this.at;
  }
  discard() {
    shows.delete(this);
  }
  spawn() {
    const { world: { dimension }, form, at, color, life, size, to, extra } = this;
    shows.add(this);
    if (form === "circle") act(() => circle(dimension, at, size, life, { color }));
    else if (form === "fissure") act(() => fissure(dimension, at, to ?? at, life, { color: color || 0x2a2320, width: size, late: extra, ground: p => groundY(dimension, p, 1.5, 4) }));
    else if (form === "arc") act(() => [0, 2].forEach(later => system.runTimeout(() => arc(dimension, at, to ?? at, { color, size, ticks: life }), later)));
    else if (form === "wave") act(() => wave(dimension, at, size, size + extra * life, life, { color }));
    return this;
  }
  tick() {
    this.tickCount++;
    if (this.form === "quake") this.debris();
    this.each?.(this);
    if (this.tickCount < this.life) return;
    shows.delete(this);
    this.over?.(this);
  }
  /** Eine Erdwelle ohne Magie: Wo sie gerade ist, springen Brocken des Bodens hoch. */
  debris() {
    const { dimension } = this.world, { at, to } = this, r = this.ringRadius();
    if (this.tickCount % 2) return;
    if (to) {
      const far = Math.hypot(to.x - at.x, to.z - at.z) || 1, k = Math.min(1, r / far), here = { x: at.x + (to.x - at.x) * k, y: at.y + (to.y - at.y) * k, z: at.z + (to.z - at.z) * k };
      if (r <= far) disc(dimension, "dust", here, 1.1, { n: 12, up: 3.2, size: 0.3, ticks: 14 });
      return;
    }
    const around = Math.min(26, 8 + r * 3.2);
    disc(dimension, "dust", at, r, { n: around, r0: Math.max(0.2, r - 0.35), up: 3, size: 0.3, ticks: 13 });
  }
}

// ------------------------------------------------------------------------------------------------ Wer selbst denkt
/** Kennung -> Hülle */
const minds = new Map();
export const isAwake = id => minds.has(id);
export function enliven(body) {
  known.set(body.id, body);
  minds.set(body.id, body);
  return body;
}
export const everyMind = () => minds.values();
/** Was das kostet (für Proben): { ticks, ms, most, count }. */
export const load = { ticks: 0, ms: 0, most: 0, count: 0 };
every(1, () => {
  if (!minds.size && !shows.size) return;
  const clock = Date.now();
  for (const body of minds.values()) {
    if (body._gone || !body.e.isValid) {
      unwrap(body.id);
      continue;
    }
    if (body._asleep?.()) continue;
    try {
      body.tick();
    } catch (error) {
      if (body.e.isValid && !faded(error)) report(`Reiche: ${body.e.typeId}`, error);
    }
  }
  for (const fx of [...shows]) {
    try {
      fx.tick();
    } catch (error) {
      shows.delete(fx);
      if (!faded(error)) report("Reiche: Bild", error);
    }
  }
  const spent = Date.now() - clock;
  load.ticks++;
  load.ms += spent;
  load.count += minds.size;
  load.most = Math.max(load.most, spent);
}, "Reiche");

/** Nachrichten an einen Spieler: Das Beben des Bodens ist hier ein Beben des Bilds. */
export const ModNetwork = { send: (player, { strength, ticks }) => act(() => shake(player.e.dimension, player.e.location, 1.5, strength, ticks)) };
export { AttributeInstance, SynchedEntityData, isFirm };
