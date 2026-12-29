// Der Kriegshund (Java: entity/realm/WarHoundEntity, seit 2.0): Er läuft mit den Heeren der Reiche und bewacht ihre Burgen. Im Kampf umkreist er seinen Gegner, duckt sich knurrend und
// springt; trifft er, verbeißt er sich – wer ihn am Bein hat, kommt kaum vom Fleck, bis er ihn abschüttelt (ein kräftiger Schlag genügt). Prallt er gegen einen Schild, ist er kurz benommen.
// Als Wachhund liegt er auf seinem Posten und riecht jeden, der sich in den Farben des Reichs einschleicht – außer der hat ihm ein Stück Fleisch zugeworfen.
import { system, world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { particle } from "../../core/fx.js";
import { guard } from "../../core/time.js";
import { spend } from "../../craft/bag.js";
import { everyFighter, fighterOf, mend } from "../fighter.js";
import { fools } from "../realm/disguise.js";
import { keep } from "../realm/warriors.js";
import { Beast } from "./beast.js";
import { Player, stands } from "./beings.js";
import { DamageSource, Mth, Vec3 } from "./mc.js";

const CROUCH = 1, LEAP = 2, HOLD = 3, DAZED = 4, BARK = 5, LIE = 6, CROUCH_TIME = 10, LEAP_TIME = 16, HOLD_TIME = 44;
/** Ein Schlag ab dieser Wucht schüttelt ihn ab. / So lange (Ticks) schweigt er bei jemandem, der ihn gefüttert hat. */
const SHAKE_OFF = 4, FRIEND_TIME = 24000, GRIP = { effect: { id: "slowness" }, ticks: 12, level: 2, visible: false };
const flat = (a, b) => new Vec3(a.x - b.x, 0, a.z - b.z), ahead = v => (v.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : v.normalize()), chance = n => Math.floor(Math.random() * n);

export class Hound extends Beast {
  cries = { hurt: ["mob.wolf.big.hurt", 0.8], death: ["mob.wolf.big.death", 0.8] };
  constructor(e, f) {
    super(e, f, 4);
    this._way = "circle";
    this._timer = 6 + chance(16);
    this._side = Math.random() < 0.5 ? 1 : -1;
    this._tear = 0;
    this._aim = Vec3.ZERO;
  }
  busy() {
    return ["crouch", "leap", "hold", "dazed"].includes(this._way);
  }
  /** Nichts zu tun: Dann ruht er. */
  _asleep() {
    if (this.f.target && !this._dying) return false;
    if (!this._resting) {
      this._resting = true;
      this._put("wut", 0);
      if (this._doing !== LIE) this._do(0);
      this._go("circle", 6 + chance(16));
      this.leapTicks = 0;
    }
    return true;
  }
  /** In Ruhe, ein- bis zweimal je Sekunde: Auf dem Posten legt er sich hin; wer sich in den Farben des Reichs einschleicht, den riecht er. */
  rests() {
    const { f, e } = this, { p } = f.w, at = e.location;
    if (!p) return false;
    const home = Math.hypot(at.x - p[0] - 0.5, at.y - p[1], at.z - p[2] - 0.5) < 2.5;
    const smelt = everyone().find(o => o.dimension.id === e.dimension.id && o.getGameMode() !== "Creative" && o.getGameMode() !== "Spectator" && Math.hypot(o.location.x - at.x, o.location.y - at.y, o.location.z - at.z) < 9 && this.suspects(o));
    if (smelt) {
      e.setRotation({ x: 0, y: Math.atan2(at.x - smelt.location.x, smelt.location.z - at.z) * Mth.RAD_TO_DEG });
      this.bark();
    } else if (home && !f.move && !this._doing && Math.random() < 0.2) this._do(LIE);
    else if (!home && this._doing === LIE) this._do(0);
    if (!smelt && Math.random() < 0.02) this._call("mob.wolf.big.panting", 0.6, 0.85);
    return false;
  }
  /** Traut er dem Spieler nicht, obwohl der die Farben des Reichs trägt? */
  suspects(player) {
    return fools(player, this.f.realm) && !this.befriended(player.id);
  }
  /** Hat ihn der Spieler heute gefüttert? */
  befriended(id) {
    return (this.f.w.fed?.[id] ?? 0) > gameTime();
  }
  feed(player) {
    const { f, e } = this;
    f.w.fed = { [player.id]: gameTime() + FRIEND_TIME };
    keep(f);
    mend(f, 6);
    this._call("random.eat", 1, 0.8);
    particle(e.dimension, "heart", { ...e.location, y: e.location.y + 1.1 }, { count: 3, spread: { x: 0.3, y: 0.2, z: 0.3 } });
  }
  bark() {
    const now = system.currentTick;
    if (now < (this._quiet ?? 0)) return;
    this._quiet = now + 50;
    this._do(BARK, 24);
    this._call("mob.wolf.mad.bark", 1.6, 0.75);
  }

  // ------------------------------------------------------------------------------------------------ Die Jagd: umkreisen, ducken, springen, festbeißen, zurückweichen
  _go(way, ticks) {
    this._way = way;
    this._timer = ticks;
  }
  customServerAiStep(level) {
    const target = this.getTarget();
    if (!target) return;
    if (this._resting) {
      this._resting = false;
      this._put("wut", 1);
      this.bark();
    }
    const distance = Math.hypot(this.getX() - target.getX(), this.getZ() - target.getZ());
    this._timer--;
    this.leapTicks = this._way === "leap" ? 1 : 0;
    this[`_${this._way}`](level, target, distance);
    if (this.tickCount % 60 === 7 && !this.busy()) this._call("mob.wolf.mad.growl", 0.8, 0.8);
  }
  _circle(level, target, distance) {
    if (distance > 8) {
      if (this._timer % 6 === 0) this.getNavigation().moveTo(target, 1.35);
      this._timer = Math.max(this._timer, 1);
      return;
    }
    if (this._timer % 7 === 0) {
      const off = ahead(flat(this._p, target._p)).yRot(this._side * 0.75).scale(4.4);
      if (!this.getNavigation().moveTo(target.getX() + off.x, target.getY(), target.getZ() + off.z, 1.1)) this._side = -this._side;
    }
    if (this._timer <= 0 && distance > 1.6 && distance < 6 && this.onGround() && this.hasLineOfSight(target) && this._mayLeap(target)) {
      this.getNavigation().stop();
      this._go("crouch", CROUCH_TIME);
      this._do(CROUCH, CROUCH_TIME + 2);
      this._call("mob.wolf.mad.growl", 1.2, 0.7);
    } else if (this._timer < -60 && distance < 2.4) {
      this._land(level, target);                                           // zu eng zum Springen: Er schnappt zu
      this._timer = 20;
    }
  }
  /** Springen schon zwei andere? Dann wartet er. */
  _mayLeap(target) {
    let others = 0;
    for (const f of everyFighter()) if (f.role?.id === "hound" && f !== this.f && f.target?.id === target.id && f.man?.busy()) others++;
    return others < 2;
  }
  _face(target) {
    const want = Math.atan2(this.getX() - target.getX(), target.getZ() - this.getZ()) * Mth.RAD_TO_DEG;
    this.setYRot(this.getYRot() + Mth.wrapDegrees(want - this.getYRot()) * 0.5);
  }
  _crouch(level, target) {
    this.getNavigation().stop();
    this._face(target);
    if (this._timer <= 0) this._spring(target);
  }
  _spring(target) {
    const from = this._p, body = target.getDeltaMovement(), to = target._p, raw = new Vec3(to.x + body.x * 5 - from.x, 0, to.z + body.z * 5 - from.z);
    const way = raw.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : raw.normalize().scale(Mth.clamp(raw.length(), 1, 7));
    // (beim Absprung festgelegt: Wer im letzten Augenblick ausweicht, dem fliegt er vorbei)
    this._aim = this.position().add(way);
    this.setDeltaMovement(way.x / 9, 0.36 + Mth.clamp((to.y - from.y) * 0.12, 0, 0.25), way.z / 9);
    this._go("leap", LEAP_TIME);
    this._do(LEAP, LEAP_TIME + 2);
    this._call("mob.wolf.mad.bark", 1.2, 0.8);
  }
  _touches(target) {
    const reach = 0.85 + target.getBbWidth() / 2, { x, y, z } = this._p;
    if (Math.abs(target.getY() - y) > 1.6) return false;
    const inside = at => Math.hypot(at.x - x, at.z - z) < reach;
    return target instanceof Player ? stands(target, inside) : inside(target._p);
  }
  _leap(level, target) {
    if (this._touches(target)) return this._land(level, target);
    if (this._timer <= 0 || this._timer < 9 && this.onGround()) {
      this._go("back", 12 + chance(10));
      return this._do(0);
    }
    if (this._timer > LEAP_TIME - 9) {
      // im Flug hält er seine Bahn (am Boden bremste ihn sonst der erste Schritt)
      let left = flat(this._aim, this._p).scale(1 / (this._timer - (LEAP_TIME - 10)));
      if (left.length() > 1) left = left.normalize();
      this.setDeltaMovement(left.x, this.getDeltaMovement().y, left.z);
    }
    return undefined;
  }
  /** Der Biss: Fängt ihn ein Schild ab, liefert er falsch. */
  _bite(level, target, strong) {
    target.damageCooldownTime = 0;
    const hurt = target.hurtServer(level, new DamageSource(this), this.f.role.attack);
    this._call("mob.fox.bite", 1.2, 0.6);
    if (hurt && strong) particle(this.e.dimension, "crit", { x: target.getX(), y: target.getY(0.4), z: target.getZ() }, { count: 6, spread: { x: 0.25, y: 0.2, z: 0.25 }, speed: 0.1 });
    return hurt;
  }
  /** Er ist dran: Er beißt zu und hält fest – oder prallt vom Schild ab. */
  _land(level, target) {
    if (this._bite(level, target, true)) {
      this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
      const grip = target.getBbWidth() < 1.2 && target.getBbHeight() < 2.6;
      this._tear = 0;
      this._go(grip ? "hold" : "back", grip ? HOLD_TIME : 16);
      if (grip) {
        this._do(HOLD, HOLD_TIME + 4);
        target.addEffect(GRIP);
      } else this._do(0);
    } else if (target.isBlocking()) {
      const away = ahead(flat(this._p, target._p)).scale(0.6);
      this.setDeltaMovement(away.x, 0.3, away.z);
      this._go("dazed", 32);
      this._do(DAZED, 34);
      this._call("mob.wolf.big.whine", 1.2, 0.8);
    } else {
      this._go("back", 14);
      this._do(0);
    }
  }
  /** Verbissen: Er hängt am Bein, zerrt und lässt ihn kaum laufen. */
  _hold(level, target, distance) {
    if (this._timer <= 0 || distance > 3 || Math.abs(target.getY() - this.getY()) > 1.6 || !target.isAlive()) {
      this._go("back", 20);
      return this._do(0);
    }
    this._face(target);
    this.getNavigation().stop();
    const at = target.position().add(ahead(flat(this._p, target._p)).scale(target.getBbWidth() * 0.5 + 0.75)), pull = flat(at, this._p).scale(0.45);
    this.setDeltaMovement(pull.x, this.getDeltaMovement().y, pull.z);
    if (this._timer % 6 === 0) target.addEffect(GRIP);
    if (++this._tear % 16 === 0) {
      this._bite(level, target, false);
      this._call("mob.wolf.mad.growl", 1, 0.75);
    }
    return undefined;
  }
  _back(level, target) {
    if (this._timer % 8 === 0) {
      const away = ahead(flat(this._p, target._p)).yRot(this._side * 0.6).scale(6).add(this.position());
      this.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
    }
    if (this._timer > 0) return;
    this._side = -this._side;
    this._go("circle", 8 + chance(22));
  }
  _dazed() {
    this.getNavigation().stop();
    if (this._timer > 0) return;
    this._do(0);
    this._go("back", 10);
  }

  // ------------------------------------------------------------------------------------------------ Treffer
  _struck(hit) {
    if (this._way === "dazed") hit.amount *= 1.4;
    this._weight = hit.amount;
    this._foe = hit.attacker;
    return true;
  }
  /** Ein kräftiger Schlag: Er lässt los und weicht zurück. */
  _hurt() {
    super._hurt();
    if (!(this._weight >= SHAKE_OFF) || this._way !== "hold" && this._way !== "crouch") return;
    this._go("back", 24);
    this._do(0);
    if (this._foe?.isValid) {
      const away = ahead(flat(this._p, this._foe.location)).scale(0.55);
      this.setDeltaMovement(away.x, 0.32, away.z);
    }
    this._call("mob.wolf.big.whine", 1, 0.85);
  }
}

/** Ein Stück Fleisch: Der Wachhund frisst es und hält den Rest des Tages still. */
const MEAT = /^(minecraft:(cooked_)?(beef|porkchop|mutton|chicken|rabbit)|minecraft:rotten_flesh|kingdomsatwar:(cooked_)?venison|kingdomsatwar:(raw_)?sausage)$/;
world.beforeEvents.playerInteractWithEntity.subscribe(guard("Wachhund", event => {
  const { player, target, itemStack } = event;
  if (target.typeId !== "kingdomsatwar:realm_hound" || !MEAT.test(itemStack?.typeId ?? "")) return;
  const hound = fighterOf(target)?.man;
  if (!hound || hound.f.target || hound.befriended(player.id)) return;
  event.cancel = true;
  system.run(guard("Wachhund", () => {
    if (!player.isValid || !target.isValid || hound.befriended(player.id)) return;
    spend(player);
    hound.feed(player);
  }));
}));
