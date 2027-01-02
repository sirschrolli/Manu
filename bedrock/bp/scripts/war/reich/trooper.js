// Ein Krieger der Reiche in Bedrock (seit 2.0): Wie er kämpft, steht in den aus Java übersetzten Klassen (generated/troops.js – TroopFighter und was dazugehört); hier ist, was
// dieses Spiel anders braucht: seine Bewegungen als Eigenschaften des Wesens, Treffer aus den Ereignissen des Spiels, Pfeile mit genau berechneter Bahn, der Setzschild, das Fallen.
//
// Solange er einen Gegner hat, einem Befehl folgt oder etwas ausführt, denkt er jeden Tick. Sonst ruht er, und warriors.js schickt ihn auf seinen Posten, mit dem Haufen oder zu dem,
// dem er folgt; dort fragt ihn `rests` nebenbei, ob er etwas zu tun hat (spannen, Verwundete versorgen, Ausschau halten).
import { system } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { fallen, finish } from "../../core/combat.js";
import { countHit } from "../../core/damage.js";
import { particle } from "../../core/fx.js";
import { groundY } from "../../core/ray.js";
import { soon } from "../../core/time.js";
import { ATTACK } from "../../data/war.js";
import { ROLES as LOOKS, DESIGNS } from "../../data/reiche.js";
import { loose, shotOf, vantage } from "../blows.js";
import { fullLife, setShare, share } from "../fighter.js";
import { halt } from "../march.js";
import { afoot } from "../realm/warriors.js";
import { Arrow, Player, Projectile, act, enliven, stands, striking, wrap } from "./beings.js";
import { TroopFighter, TroopWays } from "./generated/troops.js";
import { DamageSource, Mth, Vec3 } from "./mc.js";
import { Pavise } from "./props.js";
import { RealmWarriorEntity } from "./warrior.js";

const ROW = 70, FALL = 44, NEAR = 26, HORSE = 0.34, P = name => `kingdomsatwar:${name}`;
/** Wie viele verschiedene Leute es je Rolle gibt (TroopLook.VARIETY). */
export const PEOPLE = 96;
const now = () => system.currentTick;

export class Trooper extends RealmWarriorEntity {
  constructor(e, f) {
    super(e, f);
    const { role } = f;
    this._attributes({ MAX_HEALTH: role.health, ARMOR: role.armor, ARMOR_TOUGHNESS: role.tough, KNOCKBACK_RESISTANCE: role.stand, MOVEMENT_SPEED: role.mounted ? HORSE : role.speed, ATTACK_DAMAGE: role.attack + (ATTACK[role.main] ?? 0) });
    this._shown = {};
    this._row = 0;
    this._has = LOOKS[role.id];
    this._began = now();
    this._art = new TroopFighter(this);
    this._dress();
  }
  /** (zählt auch weiter, solange er ruht) */
  get tickCount() {
    return now() - (this._began ?? 0);
  }
  set tickCount(_) {}
  fighter() {
    return this._art;
  }

  // ------------------------------------------------------------------------------------------------ Aussehen
  /** Tracht, Gesicht, Haar: einer von sechsundneunzig, dazu die Farben und das Wappen seines Reichs. */
  _dress() {
    const { e, f, _has: has } = this;
    if (!has?.looks || !e.isValid) return;
    const [tracht, kopf, leute] = has.looks[(f.w.v ?? 0) % has.looks.length];
    this._put("wappen", Math.max(0, DESIGNS.indexOf(f.realm.design)));
    this._put("tracht", tracht);
    this._put("kopf", kopf);
    this._put("leute", leute);
  }
  _put(name, value) {
    if (this._shown[name] === value) return;
    this._shown[name] = value;
    act(() => this.e.isValid && this.e.setProperty(P(name), value));
  }
  /** Die Nummer der Bewegung (unten acht Bit) und ein Zähler, damit auch dieselbe neu beginnt: abwechselnd in zwei Reihen. */
  showAct(act$) {
    const number = act$ & 0xFF;
    if (number) this._row ^= 1;
    this._put("zug", number ? number + this._row * ROW : 0);
  }
  isAlert() {
    return !!this._shown.wut;
  }
  setCharging(on) {
    this._put("wut", on ? 1 : 0);
  }
  isLoaded() {
    return !!this._loaded;
  }
  setLoaded(on) {
    this._loaded = on;
    if (this._has.moves === "xbow") this._put("geladen", on ? 1 : 0);
  }
  isSneaking() {
    return !!this._sneaks;
  }
  setSneaking(on) {
    if (!!this._sneaks === on) return;
    this._sneaks = on;
    if (this._has.moves === "knives") this._put("leise", on ? 1 : 0);
  }
  /** Gang und Kopf: nur wo es jemand sieht, und nie öfter als nötig (jede Änderung geht an jeden Mitspieler). */
  _show(target) {
    const t = this.tickCount;
    if ((t + this.getId()) % 4) return;
    const { e, f } = this, v = (f.mount?.isValid ? f.mount : e).getVelocity(), fast = Math.hypot(v.x, v.z);
    if (this._has.moves.startsWith("rider")) this._put("trab", fast < 0.03 ? 0 : fast < 0.24 ? 1 : 2);
    if (fast > 0.02) {
      const ahead = this.forward(), along = (v.x * ahead.x + v.z * ahead.z) / fast, side = (v.x * ahead.z - v.z * ahead.x) / fast;
      this._put("gang", Math.abs(side) > 0.75 ? (side > 0 ? 2 : 3) : along < -0.3 ? 1 : 0);
    }
    if ((t + this.getId()) % 8) return;
    let turn = 0;
    if (target && !this._art.rooted() && this.distanceToSqr(target) < NEAR * NEAR) {
      const d = target._p, { x, z } = this._p, want = Math.atan2(x - d.x, d.z - z) * Mth.RAD_TO_DEG;
      turn = Math.round(Mth.clamp(Mth.wrapDegrees(want - this.getYRot()), -60, 60) / 15) * 15;
    }
    this._put("neck", turn);
  }
  forward() {
    const yaw = this.getYRot() * Mth.DEG_TO_RAD;
    return { x: -Math.sin(yaw), z: Math.cos(yaw) };
  }

  // ------------------------------------------------------------------------------------------------ Was er über sich weiß
  getMaxHealth() {
    return fullLife(this.f);
  }
  getHealth() {
    return share(this.f) * fullLife(this.f);
  }
  setHealth(value) {
    const part = value / fullLife(this.f);
    act(() => this.e.isValid && setShare(this.f, part));
  }
  hasYielded() {
    return !!this.f.yields;
  }
  isAlive() {
    return !this._dying && super.isAlive();
  }
  /** (das Ross trägt ihn; fragt nicht jedes Mal das Spiel) */
  isPassenger() {
    return !!this.f.mount?.isValid || !!this._wagon?.isValid;
  }
  getVehicle() {
    return this.f.mount?.isValid ? wrap(this.f.mount) : this._wagon?.isValid ? wrap(this._wagon) : null;
  }
  aboard() {
    return !!this._wagon?.isValid;
  }
  drives() {
    return this.aboard() && !!this._reins;
  }
  holdsPost() {
    const { w, role } = this.f;
    return !!w.p && !w.raid && !w.lord && !w.hunt && !!role.ranged && !role.mounted;
  }
  holdsGround() {
    return this.holdsPost() || this.aboard() || this._art.ordered();
  }
  mayReach() {
    return true;
  }
  /** Vom Wehrgang und vom Turm aus sieht er alles, was vor der Mauer steht: Er tritt an die Brüstung (blows.js), und von dort fliegt auch sein Pfeil. */
  _sight(to) {
    if (!this.holdsPost()) return undefined;
    const spot = vantage(this.f, to.e);
    this._rim = spot?.from && { id: to.id, at: Vec3.of(spot.from), until: now() + 20 };
    return !!spot;
  }
  getEyePosition() {
    const { _rim: rim } = this;
    return rim && rim.until > now() && rim.id === this.f.target?.id ? rim.at : super.getEyePosition();
  }
  isSpying() {
    return !!this.f.spies;
  }
  /** Aus dem Sattel: Er kämpft zu Fuß weiter. */
  dismounted() {
    if (this._afoot) return;
    this._afoot = true;
    soon(() => this.e.isValid && !this._dying && afoot(this.f), "Aus dem Sattel");
  }
  // ---- Pfeile
  lightArrows(until) {
    this._fire = until;
  }
  shootsFire() {
    return (this._fire ?? 0) > this.level().getGameTime();
  }
  // ---- Setzschild
  hasPlanted() {
    return !!this._planted;
  }
  plantPavise(level, at) {
    this._planted = Pavise.plant(level, this, at);
    this._put("gestellt", 1);
  }
  takePavise() {
    if (!this._planted) return;
    this._planted.discard();
    this._planted = undefined;
    this._put("gestellt", 0);
  }

  // ------------------------------------------------------------------------------------------------ Jeder Tick
  /** Nichts zu tun: Dann ruht er (und warriors.js geht mit ihm um). */
  _asleep() {
    if (this._dying || this.f.target || this.f.yields || this._art.acting() || this._art.ordered()) return false;
    if (!this._resting) {
      this._resting = true;
      this._put("neck", 0);
      if (!this.f.role.mounted || this._shown.wut) this._put("wut", 0);
      this.setSneaking(false);
      this.navigation.stop();
    }
    return true;
  }
  tick() {
    if (this._dying) return this._sink();
    this._resting = false;
    super.tick();
    return undefined;
  }
  customServerAiStep(level) {
    const { _art: art, f } = this;
    if (f.yields) {
      if (!art.plays("kniet_nieder") && !art.plays("kniet")) art.perform("kniet", 0);
      return art.tick(level);
    }
    const target = this.getTarget();
    if (!this.drives()) {
      if (art.ordered()) art.obey(level);
      else if (target?.isAlive() && (!this.holdsPost() || this.distanceToSqr(target) < 2304)) art.fight(level, target);
    }
    art.tick(level);
    if (!f.role.mounted) this._put("wut", target ? 1 : 0);
    else if (!target) this._put("wut", 0);
    if (!target) this.setSneaking(false);
    return this.e.isValid ? this._show(target) : undefined;
  }
  /** In Ruhe, ein- bis zweimal je Sekunde: Wahr, wenn er jetzt zu tun hat. */
  rests(near) {
    const { _art: art, f: { role } } = this, level = this.level();
    if (this.hasPlanted()) this.takePavise();
    if (role.crossbow && !this.isLoaded()) return near ? art.start$2(level, "laedt") : (this.setLoaded(true), false);
    if (role.id === "healer") return art.ways.tend(level, null);
    if (role.id === "scout" && near && !this.f.move && Math.random() < 0.1) art.gesture("spaeht");
    return false;
  }

  // ------------------------------------------------------------------------------------------------ Treffer
  /** Ein Hieb des Spiels, der ihn gleich trifft (vor dem Schaden): Fängt er ihn ab? Falsch: Er richtet nichts aus. */
  _struck(hit) {
    const by = wrap(hit.attacker), shot = hit.projectile?.isValid ? new Projectile(hit.projectile) : undefined;
    const source = new DamageSource(by, shot ?? by, hit.cause, hit.projectile?.isValid ? Vec3.of(hit.projectile.location) : undefined), { _art: art } = this;
    return striking(() => {
      if (art.defends(this.level(), source, hit.amount)) {
        if (hit.attacker) act(() => emit("parried", { target: this.e, attacker: hit.attacker }));
        return false;
      }
      this._wound = { source, amount: hit.amount, at: now() };
      hit.amount *= art.exposed();
      return true;
    });
  }
  /** Es hat ihn wirklich getroffen. */
  _hurt() {
    const { _wound: wound } = this;
    this._wound = undefined;
    this.hurtTime = 10;
    if (wound && this.isAlive()) this._art.wounded(this.level(), wound.source, wound.amount);
  }
  /** Der letzte Hieb: Er fällt, bleibt einen Augenblick liegen, und erst dann ist er fort. */
  _last(hit) {
    hit.cancel = true;
    if (this._dying) return;
    const by = hit.attacker;
    this._dying = { by, id: by?.id, cause: hit.cause };
    this._sinks = 0;
    fallen.add(this.id);
    soon(() => {
      if (!this.e.isValid) return;
      countHit(hit);
      halt(this.f);
      const { mount } = this.f;
      if (mount?.isValid) mount.getComponent("minecraft:rideable")?.ejectRider(this.e);
      this.takePavise();
      this.setNoGravity(false);
      this._art.perform(this.getId() & 1 && this._art.knows("faellt2") ? "faellt2" : "faellt", FALL + 30);
      enliven(this);
    }, "Krieger fällt");
  }
  _sink() {
    if (++this._sinks >= FALL) return this._perish();
    return this._travel();
  }
  /** Erst jetzt gibt es Beute und Erfahrung. */
  _perish() {
    if (this._over) return;
    this._over = true;
    fallen.delete(this.id);
    const { by } = this._dying, { e } = this;
    if (!e.isValid) return;
    // (sein Bild vergeht in diesem Augenblick – tools/kaw/reiche.py, `living`: Minecraft legte ihn sonst noch einmal auf die Seite)
    particle(e.dimension, "poof", { ...e.location, y: e.location.y + 0.3 }, { count: 14, spread: { x: 0.6, y: 0.15, z: 0.6 }, speed: 0.02 });
    finish(e, 1e7, by?.isValid ? by : undefined);
  }
  /** Er ergibt sich: auf ein Knie, das Gesicht zum Sieger. */
  _yield() {
    this._art.perform("kniet_nieder", 1);
    enliven(this);
  }

  // ------------------------------------------------------------------------------------------------ Boden
  ground(at) {
    const y = groundY(this.e.dimension, { x: at.x, y: at.y + 0.5, z: at.z }, 1.2, 8);
    return y === undefined ? at : new Vec3(at.x, y, at.z);
  }
}

/**
 * Wer auf seinem eigenen Bild schon außer Reichweite ist, wird nicht getroffen (über einen Realm hinkt der Server hinterher). Bei Hieben zählt der Abstand zu ihm. Was anderswo einschlägt –
 * Flammen und Blitz des Kampfmagiers (`burn`), der Feuertopf (props.js) –, misst von dort aus: Mit dem Abstand zum Werfer traf es einen Spieler fast nie (bis 1.0.16).
 */
const { canStrike } = TroopFighter.prototype, { burn } = TroopWays.prototype;
/** Darf er ihm überhaupt schaden, gleich von wo? */
TroopFighter.prototype.mayStrike = canStrike;
TroopFighter.prototype.canStrike = function (body) {
  if (!canStrike.call(this, body)) return false;
  if (!(body instanceof Player)) return true;
  const { spot$ } = this;
  if (spot$) return stands(body, at => Math.hypot(at.x - spot$.x, at.z - spot$.z) - 0.3 <= spot$.radius);
  return !this.act || stands(body, at => Math.hypot(at.x - this.me.getX(), at.z - this.me.getZ()) - 0.3 <= this.reach(0) + 1.2);
};
TroopWays.prototype.burn = function (level, at, radius, damage, ticks) {
  this.f.spot$ = { x: at.x, z: at.z, radius };
  try {
    return burn.call(this, level, at, radius, damage, ticks);
  } finally {
    this.f.spot$ = undefined;
  }
};
/** Der Boden unter einer Stelle, mit einem Strahl statt Block für Block. */
TroopFighter.prototype.ground = function (at) {
  return this.me.ground(at);
};

// Ein Pfeil der Truppen trägt genau den Schaden, den seine Klasse ausgerechnet hat (blows.js rechnet Rüstung, Schild und Härte)
Arrow.release = arrow => {
  const me = arrow.owner;
  if (!(me instanceof Trooper) || !me.e.isValid) return false;
  // (steht sein Setzschild vor ihm, beginnt der Bolzen erst dahinter: Hier finge ihn der eigene Schild ab)
  const v = arrow._dm, at = me.hasPlanted() ? arrow._at.add(v.normalize().scale(1.8)) : arrow._at;
  arrow.shot = loose(me.f, at, v, { amount: arrow.damage * Math.max(0.6, v.length()) });
  return true;
};
Arrow.prototype.igniteForSeconds = function (seconds) {
  const mine = this.shot?.isValid && shotOf(this.shot);
  if (!mine) return;
  mine.fire = 5;
  this.shot.setOnFire(seconds, true);
};

/** Ein Krieger ist da: Ab jetzt weiß er zu kämpfen. */
export function train(f) {
  const man = new Trooper(f.entity, f);
  f.man = man;
  enliven(man);
  return man;
}

