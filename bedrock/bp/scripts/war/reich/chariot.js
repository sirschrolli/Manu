// Der Streitwagen (Java: entity/realm/WarChariotEntity, seit 2.0): zwei Rosse, ein Lenker und ein Schütze. Die Rosse steigen, dann rollt er an, durch den Feind hindurch und in weitem Bogen
// zurück: Was vor die Hufe kommt, wird überrannt, was zu nah an den Rädern steht, trifft die Sensen. Er kann nicht auf der Stelle wenden – wer zur Seite tritt, hinter ihm bleibt oder ihn
// zwischen Bäume und Häuser lockt, ist im Vorteil. Fällt der Lenker, greift der Schütze nach den Zügeln; fallen beide, gehen die Rosse durch, bis der Wagen bricht. Bricht er vorher, kämpfen
// die beiden zu Fuß weiter.
import { fallen, finish } from "../../core/combat.js";
import { countHit } from "../../core/damage.js";
import { particle } from "../../core/fx.js";
import { soon } from "../../core/time.js";
import { groundAt } from "../../world/ground.js";
import { fighterOf } from "../fighter.js";
import { engage, keep, muster } from "../realm/warriors.js";
import { field } from "./dynasty.js";
import { Beast } from "./beast.js";
import { LivingEntity, Player, act, stands } from "./beings.js";
import { DamageSource, Mth, Vec3 } from "./mc.js";

const REAR = 1, BROKEN = 2, REAR_TIME = 18, FALL = 40;
/** Höchstes Tempo (Blöcke je Tick) und wie schnell er es erreicht. / So viel Grad je Tick dreht er höchstens (im vollen Lauf weniger). / Ab diesem Tempo überrennt er. / So lange (Ticks) ist
 *  einer, den er getroffen hat, vor dem nächsten Treffer sicher. / So lange (Ticks) gehen die Rosse durch, wenn keiner mehr die Zügel hält. */
const TOP = 0.46, GAIN = 0.022, TURN = 5.2, RUSH = 0.2, AGAIN = 16, BOLT = 110;
const S = "kingdomsatwar:", chance = n => Math.floor(Math.random() * n);

export class Chariot extends Beast {
  cries = { hurt: ["mob.horse.hit", 0.9], death: ["mob.horse.death", 0.9] };
  constructor(e, f) {
    super(e, f, 4);
    Object.assign(this, { pace: 0, _struckBy: new Map(), _stuck: 0, _time: 0, _charging: false, _side: 1, _drift: 0, _rested: 40, _bolting: 0, overrun: 0, _crew: [] });
  }
  // ------------------------------------------------------------------------------------------------ Die Besatzung
  /** Lenker und Schütze steigen auf. */
  _board() {
    const { e, f } = this, duty = { ...f.w }, at = e.location, yaw = e.getRotation().y;
    for (const own of ["v", "r", "manned"]) delete duty[own];
    f.w.manned = 1;
    keep(f);
    ["footman", chance(3) ? "archer" : "longbowman"].forEach((role, i) => {
      const g = muster(e.dimension, role, f.realm, { x: at.x, y: at.y + 1, z: at.z }, duty, yaw);
      if (!g) return;
      e.getComponent("minecraft:rideable")?.addRider(g.entity);
      this._seat(g, i === 0);
      if (f.w.raid) field.enlist(f.w.raid, g);
      if (f.target?.isValid) engage(g, f.target, true);
    });
  }
  _seat(g, reins) {
    Object.assign(g.man, { _wagon: this.e, _reins: reins });
    if (g.role.id === "footman") g.man._put("lenkt", reins ? 1 : 0);
  }
  /** Einmal in der Sekunde: Wer steht noch auf dem Wagen? (Nach dem Laden finden sie sich so wieder.) */
  _muster() {
    const riders = this.e.getComponent("minecraft:rideable")?.getRiders() ?? [];
    this._crew = riders.map(fighterOf).filter(g => g?.man?.isAlive());
    this._crew.forEach((g, i) => (g.man._wagon !== this.e || !!g.man._reins !== (i === 0)) && this._seat(g, i === 0));
  }
  driver() {
    return this._crew.find(g => g.entity.isValid && g.man.isAlive());
  }
  _asleep() {
    if (this._dying || this.f.target || this.pace > 0.01 || !this.f.w.manned || this.f.w.raid && this.f.w.goal && this._far(this.f.w.goal) > 7) return false;
    if (this.f.w.manned && !this.driver() && this.tickCount % 20 === 3) this._muster();
    return !!this.driver();
  }
  _far(goal) {
    return Math.hypot(goal[0] + 0.5 - this.getX(), goal[2] + 0.5 - this.getZ());
  }

  // ------------------------------------------------------------------------------------------------ Fahren
  tick() {
    if (this._dying) return this._sink();
    if (!this.f.w.manned) this._board();
    if (this.tickCount % 20 === 3 || !this._crew.length) this._muster();
    this._drive();
    this._roll();
    return this.e.isValid ? this._travel() : undefined;
  }
  _ahead() {
    const yaw = this.getYRot() * Mth.DEG_TO_RAD;
    return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
  }
  _yawTo(to) {
    return Math.atan2(to.z - this.getZ(), to.x - this.getX()) * Mth.RAD_TO_DEG - 90;
  }
  _drive() {
    const target = this.getTarget();
    this._time++;
    if (this.f.w.manned && !this.driver()) {
      // durchgegangen: immer geradeaus, mal hierhin, mal dorthin
      this._drift = (this._drift + (Math.random() - 0.5) * 1.6) * 0.94;
      this.pace = Math.min(TOP, this.pace + GAIN);
      const yaw = this.getYRot() + this._drift * 3;
      return this._go(this._free(yaw, 4) ? yaw : this._steer(this.position().add(this._ahead().scale(12))));
    }
    if (this._doing === REAR) {
      this.pace = Math.max(0, this.pace - GAIN * 3);
      return this._go(target ? this._yawTo(target._p) : this.getYRot());
    }
    let to, want = 0;
    if (target?.isAlive()) {
      if (this.pace < 0.05 && this._rested > 30) {
        this._aim = undefined;
        this._charging = false;
        this._rested = 0;
        return this._rear();
      }
      to = this._battle(target);
      want = TOP;
    } else {
      this._aim = undefined;
      const { raid, goal } = this.f.w;
      if (raid && goal && this._far(goal) > 7) {
        to = new Vec3(goal[0] + 0.5, goal[1], goal[2] + 0.5);
        want = TOP * 0.5;                                                  // im Schritt des Heers
      }
    }
    this._rested = this.pace < 0.05 ? this._rested + 1 : 0;
    if (!to) {
      this.pace = Math.max(0, this.pace - GAIN * 2);
      return this._go(this.getYRot());
    }
    const yaw = this._steer(to), turn = Math.abs(Mth.wrapDegrees(yaw - this.getYRot()));
    want *= turn > 70 ? 0.45 : turn > 35 ? 0.7 : 1;
    this.pace = this.pace < want ? Math.min(want, this.pace + GAIN) : Math.max(want, this.pace - GAIN * 1.6);
    return this._go(yaw);
  }
  /** Die Rosse steigen: ein Augenblick, in dem man aus dem Weg gehen kann. */
  _rear() {
    this._do(REAR, REAR_TIME);
    this._call("mob.horse.angry", 1.6, 0.9);
    this._reinsAt = this.tickCount + REAR_TIME - 4;
  }
  /** Wohin er im Kampf fährt: durch den Gegner hindurch und darüber hinaus, dann im Bogen zurück. */
  _battle(target) {
    const p = this._p, q = target._p, distance = Math.hypot(q.x - p.x, q.z - p.z), raw = new Vec3(q.x - p.x, 0, q.z - p.z), way = raw.lengthSqr() < 0.01 ? this._ahead() : raw.normalize();
    if (!this._aim || this._time > 130 || Math.hypot(this._aim.x - p.x, this._aim.z - p.z) < 3) {
      this._time = 0;
      this._charging = !this._charging && distance > 8;
      if (!this._charging) {
        this._side = chance(4) ? this._side : -this._side;
        this._aim = Vec3.of(q).add(this._ahead().yRot(this._side * 0.9).scale(16));
      }
    }
    // im Anlauf hält er auf ihn zu; auf den letzten Metern kann er nicht mehr nachlenken – wer dann zur Seite tritt, ist vorbei
    if (this._charging && (distance > 6 || !this._aim)) this._aim = Vec3.of(q).add(way.scale(13));
    return this._aim;
  }
  /** Die Richtung, in der es am ehesten zum Ziel geht, ohne irgendwo anzustoßen. */
  _steer(to) {
    const now = this.getYRot(), straight = this._yawTo(to);
    if (this._free(now + Mth.clamp(Mth.wrapDegrees(straight - now), -30, 30), 5)) return straight;
    let best = now + 180, cost = Infinity;
    for (let k = 0; k <= 8; k++) for (const s of k ? [-1, 1] : [1]) {
      const yaw = now + s * k * 20, c = Math.abs(Mth.wrapDegrees(straight - yaw)) + k * 6;
      if (c < cost && this._free(yaw, 5)) [best, cost] = [yaw, c];
    }
    return best;
  }
  /** Der Boden einer Säule, für eine Sekunde gemerkt: Er fragt danach dutzendfach. */
  _column(x, z) {
    const key = `${x},${z}`, cache = (this._ground ??= new Map()), t = this.tickCount;
    if (!(cache.until > t)) {
      cache.clear();
      cache.until = t + 20;
    }
    if (!cache.has(key)) cache.set(key, groundAt(this.e.dimension, x, z, Math.floor(this.getY()) + 6) ?? null);
    return cache.get(key);
  }
  /** Ist der Weg dorthin breit und eben genug? */
  _free(yaw, length) {
    const a = yaw * Mth.DEG_TO_RAD, way = { x: -Math.sin(a), z: Math.cos(a) }, p = this._p, wet = this.isInWater();
    let before = Math.floor(p.y + 0.1);
    for (let d = 1.6; d <= length; d++) {
      let next = before;
      for (const s of [-1, 0, 1]) {
        const g = this._column(Math.floor(p.x + way.x * d + way.z * s * 1.1), Math.floor(p.z + way.z * d - way.x * s * 1.1)), y = g ? g.y + 1 : undefined;
        if (y === undefined || Math.abs(y - before) > 1 || !wet && g.water || /fence|wall$|gate$|lava|campfire/.test(g.id)) return false;
        if (!s) next = y;
      }
      before = next;
    }
    return true;
  }
  _go(yaw) {
    const now = this.getYRot(), off = Mth.wrapDegrees(yaw - now), most = Math.abs(this.pace) > 0.03 ? TURN * (1.25 - this.pace / TOP * 0.6) : 1.8;
    if (Math.abs(this.pace) > 0.03 || Math.abs(off) > 8) this.setYRot(now + Mth.clamp(off, -most, most));
    // steht er trotz Tempo auf der Stelle, setzt er ein Stück zurück und versucht es in eine andere Richtung
    const p = this._p, went = this._last$ ? Math.hypot(p.x - this._last$.x, p.z - this._last$.z) : 1;
    this._last$ = { x: p.x, z: p.z };
    this._stuck = this.pace > 0.08 && went < this.pace * 0.25 ? this._stuck + 1 : Math.max(0, this._stuck - 1);
    if (this._stuck > 12) {
      this.pace = -0.14;
      this._side = -this._side;
      this._aim = undefined;
      this._stuck = 0;
    }
    const way = this._ahead().scale(this.pace);
    this.setDeltaMovement(way.x, this.getDeltaMovement().y, way.z);
  }
  _roll() {
    const t = this.tickCount, { pace } = this;
    for (const [id, until] of this._struckBy) if (until < t) this._struckBy.delete(id);
    if (pace > RUSH) this._trample();
    if (pace > 0.1 && t % (pace > 0.3 ? 5 : 8) === 0) this._call("mob.horse.gallop", 0.8, 0.95);
    if (pace > 0.06 && t % 17 === 0) this._call(`${S}entity.chariot.roll`, 0.6 + pace * 1.6, 0.78 + pace * 0.55);
    if (pace > 0.2 && t % 5 === 0) {
      const { x, y, z } = this._p, way = this._ahead(), under = this._column(Math.floor(x - way.x), Math.floor(z - way.z));
      for (const side of under ? [-0.95, 0.95] : []) particle(this.e.dimension, "block", { x: x - way.x + way.z * side, y: y + 0.1, z: z - way.z - way.x * side }, { block: under.id, count: 2, spread: 0.12, speed: 0.05 });
    }
    if (t === this._reinsAt && this.driver()) this._call(`${S}entity.chariot.reins`, 1.2, 1);
    // hält keiner mehr die Zügel, gehen die Rosse durch, bis der Wagen bricht (der Sieg gilt dem, der zuletzt traf)
    this._bolting = !this.f.w.manned || this.driver() ? 0 : this._bolting + 1;
    if (this._bolting > BOLT) this._break(this._foe);
  }
  /** Wen die Rosse überrennen und wen die Sensen treffen. */
  _trample() {
    const ahead = this._ahead(), side = { x: ahead.z, z: -ahead.x }, level = this.level(), p = this._p;
    for (const victim of level.getEntitiesOfClass(LivingEntity, this.getBoundingBox().inflate(2.2, 0.4, 2.2), body => body !== this && body.isAlive() && !this._crew.some(g => g.entity.id === body.id) && this._wounds(body))) {
      if (this._struckBy.has(victim.id)) continue;
      const half = victim.getBbWidth() / 2, high = Math.abs(victim._p.y - p.y);
      let how;
      const inside = at => {
        const along = (at.x - p.x) * ahead.x + (at.z - p.z) * ahead.z, beside = Math.abs((at.x - p.x) * side.x + (at.z - p.z) * side.z);
        if (along > -0.4 && along < 2.1 + half && beside < 0.95 + half) how = "hooves";
        else if (along > -1.8 && along < -0.2 && beside >= 0.7 && beside < 2 + half && high < 1.4) how = "scythe";
        else return false;
        return true;
      };
      if (!(victim instanceof Player ? stands(victim, inside) : inside(victim._p)) || !how) continue;
      const scythe = how === "scythe", right = (victim._p.x - p.x) * side.x + (victim._p.z - p.z) * side.z >= 0 ? 1 : -1;
      this._struckBy.set(victim.id, this.tickCount + AGAIN);
      victim.damageCooldownTime = 0;
      const hurt = victim.hurtServer(level, new DamageSource(this), this.f.role.attack * (scythe ? 1.15 : 0.85 + this.pace));
      // die Hufe werfen ihn zur Seite, die Sensen reißen ihn mit
      const push = scythe ? { x: ahead.x * 0.45, z: ahead.z * 0.45 } : { x: ahead.x * 0.7 + side.x * right * 0.8, z: ahead.z * 0.7 + side.z * right * 0.8 };
      victim.push(push.x * this.pace * 1.7, hurt ? 0.28 : 0.1, push.z * this.pace * 1.7);
      if (hurt) {
        this.overrun++;
        particle(this.e.dimension, "crit", { x: victim.getX(), y: victim.getY(0.5), z: victim.getZ() }, { count: 8, spread: 0.3, speed: 0.2 });
        this._call(scythe ? `${S}entity.chariot.scythe` : "mob.ravager.bite", 1.2, 1);
      }
      // ein schwerer Leib oder ein Schild bremst ihn
      this.pace *= victim.getBbWidth() > 1.4 || victim.isBlocking() ? 0.45 : 0.86;
    }
  }
  /** Trifft er den? Nur Feinde (und wen er gerade jagt). */
  _wounds(victim) {
    if (victim.f?.w) return !this.sidesWith(victim) && (victim.id === this.f.target?.id || victim.f.target?.id === this.id);
    return victim.id === this.f.target?.id || this.isIntruder(victim);
  }

  // ------------------------------------------------------------------------------------------------ Bruch
  _struck(hit) {
    this._foe = hit.attacker ?? this._foe;
    return true;
  }
  _last(hit) {
    hit.cancel = true;
    if (!this._dying) soon(() => countHit(hit), "Streitwagen getroffen");
    this._break(hit.attacker);
  }
  _break(by) {
    if (this._dying) return;
    this._dying = { by, id: by?.id, cause: "entityAttack" };
    this._sinks = 0;
    fallen.add(this.id);
    soon(() => {
      if (!this.e.isValid) return;
      const { dimension } = this.e, { x, y, z } = this.e.location, ride = this.e.getComponent("minecraft:rideable");
      this._do(BROKEN);
      particle(dimension, "block", { x, y: y + 1, z }, { block: "minecraft:spruce_planks", count: 60, spread: { x: 1.1, y: 0.7, z: 1.1 }, speed: 0.15 });
      particle(dimension, "cloud", { x, y: y + 0.6, z }, { count: 20, spread: { x: 1.2, y: 0.4, z: 1.2 }, speed: 0.03 });
      this._call(`${S}entity.chariot.crash`, 1.8, 1);
      this._call("mob.horse.death", 1.2, 0.9);
      const way = this._ahead();
      for (const g of this._crew) {
        if (!g.entity.isValid) continue;
        ride?.ejectRider(g.entity);
        Object.assign(g.man, { _wagon: undefined, _reins: false });
        if (g.role.id === "footman") g.man._put("lenkt", 0);
        g.entity.teleport({ x: x - way.x * 1.9, y: y + 0.3, z: z - way.z * 1.9 });
        if (this.f.target?.isValid && !g.target) engage(g, this.f.target, true);
      }
      this._crew = [];
    }, "Streitwagen bricht");
  }
  _sink() {
    this.pace = Math.max(0, this.pace - GAIN * 2);
    const way = this._ahead().scale(this.pace);
    this.setDeltaMovement(way.x, this.getDeltaMovement().y, way.z);
    if (++this._sinks < FALL) return this._travel();
    if (this._over) return undefined;
    this._over = true;
    fallen.delete(this.id);
    const { by } = this._dying;
    act(() => this.e.isValid && finish(this.e, 1e7, by?.isValid ? by : undefined));
    return undefined;
  }
}
