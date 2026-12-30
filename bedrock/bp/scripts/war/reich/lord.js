// Der Herrscher eines Reichs in Bedrock: Wie er kämpft, steht in der aus Java übersetzten Klasse (generated/rulers.js); hier ist, was dieses Spiel anders braucht – seine Bewegungen als
// Eigenschaften des Wesens, der Thron aus dem Bauplan der Burg, Treffer aus den Ereignissen des Spiels, sein Zustand am Wesen gespeichert („kaw:lord“).
//
//   { n: Fassung, reign, grudge, phase, fate, victor, ledger: [x, y, z], jailed: Spielzeit, share: Anteil seines Lebens }
//
// Er denkt jeden Tick, solange jemand in der Nähe ist, der ihn sehen kann. Wen er für einen Feind hält und wann er heimgeht, weiß weiter warriors.js.
import { system } from "@minecraft/server";
import { fallen, finish as last } from "../../core/combat.js";
import { countHit } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { groundY } from "../../core/ray.js";
import { read, write } from "../../core/store.js";
import { soon } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { fullLife, setShare, share } from "../fighter.js";
import { halt } from "../march.js";
import { castleOf } from "../realm/warriors.js";
import { Player, Projectile, act, enliven, stands, striking, wrap } from "./beings.js";
import { RealmLordEntity } from "./generated/rulers.js";
import { BlockPos, DamageSource, Direction, Mth, SynchedEntityData, Vec3 } from "./mc.js";
import { peek } from "../realm/state.js";
import { traits } from "./realm.js";
import { playerBy } from "./warrior.js";

const KEY = "kaw:lord", ERA = 2, ROW = 70, SEEN = 64, CHAIN = 24;
/** Was es gibt, wenn er besiegt kniet: `fn(kämpfer, spieler, täter)` (realm/lordfight.js: Beute und Erfahrung, realm/castle.js: sein Schwert). */
export const spoils = [];
/** Die Kette zur Hand dessen, der ihn führt (bounty/captive.js trägt sie ein). */
export const chain = { on() {}, off() {}, keep() {} };
const P = name => `kingdomsatwar:${name}`;
/** In welche Richtung eine Treppe ansteigt (`weirdo_direction`): Dort ist die Lehne. */
const BACK = [Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH];

export class Lord extends RealmLordEntity {
  constructor(e, f) {
    super(e, f);
    const kept = read(e, KEY, undefined), { D } = Lord;
    this.entityData = new SynchedEntityData().define(D.DATA_MOVE, 0).define(D.DATA_PHASE, kept?.phase ?? 1).define(D.DATA_POISE, 100).define(D.DATA_REIGN, kept?.reign ?? 0).define(D.DATA_FATE, kept?.fate ?? 0);
    this._attributes({ MAX_HEALTH: 1200, ARMOR: 12, ARMOR_TOUGHNESS: 4, KNOCKBACK_RESISTANCE: 0.95, MOVEMENT_SPEED: 0.3, ATTACK_DAMAGE: 8 });
    this.bar = { setName() {}, setColor() {}, removeAllPlayers: () => f.gauge?.close() };
    Object.assign(this, { grudge$: kept?.grudge ?? 0, victor$: kept?.victor ?? null, jailedAt$: kept?.jailed ?? 0, ledger: kept?.ledger ? Vec3.of({ x: kept.ledger[0], y: kept.ledger[1], z: kept.ledger[2] }) : null });
    this._shown = {};
    this._row = 0;
    this._bunk = kept?.bunk;
    if (kept?.lead) this._lead = kept.lead;
    if (!kept) {
      setShare(f, 1);                                                      // er kommt aus einer Fassung vor 2.0 oder ist gerade erst erschienen
      const throne = peek(f.realm.id)?.throne;
      this.entityData.set(D.DATA_REIGN, throne?.reign ?? 0);
      this.grudge$ = throne?.grudge ?? 0;
    }
    this._tangible();
    this.rank();
    this._dress();
    this._keep();
  }
  /** Was an ihm bleibt, wenn die Welt schließt. */
  _keep() {
    if (!this.e.isValid) return;
    const state = { n: ERA, reign: this.head().reign(), grudge: this.grudge$, phase: this.phase(), fate: this.fate(), victor: this.victor$ ?? undefined, jailed: this.jailedAt$ || undefined, ledger: this.ledger ? [this.ledger.x, this.ledger.y, this.ledger.z] : undefined, bunk: this._bunk, lead: this._lead };
    const text = JSON.stringify(state);
    if (text === this._kept) return;
    this._kept = text;
    write(this.e, KEY, state);
  }
  setHead(reign, grudge) {
    super.setHead(reign, grudge);
    this._dress();
  }
  /** Gestalt, Gesicht, Haar, Rüstung, Wappen. */
  _dress() {
    const { e } = this;
    for (const [name, value] of Object.entries(traits(this.head()))) e.setProperty(P(name), value);
    this.f.head = this.head();
    e.nameTag = this._title(true);
  }
  _title() {
    const names = this.head().names();
    return names ? `${names.first} · ${this.f.realm.names?.place ?? { eisenmark: "Eisenmark", rabenstein: "Rabenstein", dornfels: "Dornfels", silberau: "Silberau" }[this.f.realm.id]}`
      : { eisenmark: "Harald · Eisenmark", rabenstein: "Morwen · Rabenstein", dornfels: "Kasimir · Dornfels", silberau: "Ansgar · Silberau" }[this.f.realm.id];
  }

  // ------------------------------------------------------------------------------------------------ Besiegt: knien, an der Kette, im Kerker
  fate$1(fate) {
    super.fate$1(fate);
    this._tangible();
    this._keep();
  }
  /** Wer kniet oder an der Kette geht, lässt sich ansprechen (auch mit dem Finger: Dafür steht der Knopf im Verhalten). */
  _tangible() {
    const on = [RealmLordEntity.KNEELS, RealmLordEntity.BOUND].includes(this.fate());
    if (!!this._touchable === on) return;
    this._touchable = on;
    act(() => this.e.isValid && this.e.triggerEvent(on ? "kaw:kniet" : "kaw:steht"));
  }
  /** Beute und Ehre, obwohl er lebt. */
  dropAllDeathLoot(level, source) {
    const by = source.by?.e?.isValid ? source.by.e : undefined, player = playerBy(this.victor$);
    // (jedes für sich, einen Augenblick später: Was dabei schiefgeht, hält ihn nicht davon ab zu knien)
    spoils.forEach(fn => soon(() => this.e.isValid && fn(this.f, player, by), "Beute des Herrschers"));
  }
  setLeashedTo(holder) {
    this._lead = holder.id;
    act(() => this.e.isValid && holder.e.isValid && chain.on(this.e, holder.e));
  }
  removeLeash() {
    this._lead = undefined;
    act(() => this.e.isValid && chain.off(this.e));
  }
  /** Hält noch jemand die Kette? */
  isLeashed() {
    const player = playerBy(this._lead);
    return !!player && player.dimension.id === this.e.dimension.id && dist(player.location, this.e.location) < CHAIN;
  }
  /** In den Kerker: auf diese Pritsche (bounty/jail.js). */
  lockUp(ledger, bunk, yaw) {
    this._bunk = [bunk.x, bunk.y, bunk.z, yaw];
    this.imprison(this.level(), BlockPos.containing(ledger.x, ledger.y, ledger.z));
    this.lieDown();
    this._keep();
  }
  /** Zurück auf seine Pritsche. */
  lieDown() {
    if (!this._bunk) return;
    const [x, y, z, yaw] = this._bunk;
    this.snapTo(x + 0.5, y + 0.57, z + 0.5, yaw, 0);
    this.setNoGravity(true);
  }
  isPassenger() {
    if (this.fate() !== RealmLordEntity.JAILED) return super.isPassenger();
    return !this._bunk || Math.hypot(this._p.x - this._bunk[0] - 0.5, this._p.z - this._bunk[2] - 0.5) < 0.4;
  }
  tickFate(level) {
    super.tickFate(level);
    if (this.fate() !== RealmLordEntity.BOUND || this.tickCount % 5) return;
    const player = this.isLeashed() && playerBy(this._lead);
    if (player) {
      chain.keep(this.e, player);
      const far = dist(player.location, this.e.location);
      if (far > 3.2) this.navigation.moveTo(wrap(player), far > 6 ? 1.15 : 0.95);
      else this.navigation.stop();
    } else if (this._lead) this.removeLeash();
  }

  // ------------------------------------------------------------------------------------------------ Leben
  getMaxHealth() {
    return fullLife(this.f);
  }
  getHealth() {
    return share(this.f) * fullLife(this.f);
  }
  setHealth(value) {
    if (this._ranking) return;
    const part = value / fullLife(this.f);
    act(() => this.e.isValid && setShare(this.f, part));
  }
  /** (sein Anteil bleibt, was sich auch an seinen Werten ändert: Das Spiel kennt nur den Anteil) */
  rank() {
    this._ranking = true;
    super.rank();
    this._ranking = false;
    this.f.fresh = false;
  }
  /** Was ihm sein Reich und die Härte des Spiels noch dazugeben, rechnet warriors.js. */
  get _stats() {
    const value = name => this._values[name].getValue();
    return { health: value("MAX_HEALTH"), armor: value("ARMOR"), tough: value("ARMOR_TOUGHNESS"), stand: value("KNOCKBACK_RESISTANCE"), attack: value("ATTACK_DAMAGE") };
  }

  // ------------------------------------------------------------------------------------------------ Jeder Tick
  /** Hat er gerade etwas zu tun (sitzt, kniet, führt eine Bewegung aus)? Dann schickt ihn niemand auf seinen Posten. */
  get busy() {
    return this.seated || !!this.move || this.fate() !== RealmLordEntity.FREE || !!this._dying;
  }
  /** Niemand sieht ihn, und er hat nichts zu tun: Dann ruht er. */
  _asleep() {
    if (this.f.target || ![RealmLordEntity.FREE, RealmLordEntity.JAILED].includes(this.fate()) || this.move && !this.move.loop() || this._dying) return false;
    const now = system.currentTick;
    if (now >= (this._peer ?? 0)) {
      this._peer = now + 20;
      this._watched = everyone().some(p => p.isValid && p.dimension.id === this.e.dimension.id && dist(p.location, this.e.location) < SEEN);
    }
    return !this._watched;
  }
  tick() {
    if (this._dying) return this._sink();
    super.tick();
    if (this.e.isValid) this._show();
    return undefined;
  }
  /** Überträgt, was er tut, auf das Wesen: Bewegung (abwechselnd in zwei Reihen, dann beginnt auch dieselbe neu), Gang, Blick. */
  _show() {
    const { e } = this, told = this._shown, put = (name, value) => {
      if (told[name] === value) return;
      told[name] = value;
      e.setProperty(P(name), value);
    };
    const sequence = this.moveSequence(), number = this.moveNumber() + 1;
    if (sequence !== this._told) {
      this._told = sequence;
      if (number) this._row ^= 1;
      put("zug", number ? number + this._row * ROW : 0);
    }
    put("bruch", this.phase() === 2 ? 1 : 0);
    if (this.tickCount % 2 === 0) {
      put("gang", this._gait());
      put("neck", this._neck());
    }
    if (this.tickCount % 40 === 0) this._keep();
  }
  /** 0 vorwärts, 1 zurück, 2 links, 3 rechts – nach seinem Blick. */
  _gait() {
    const v = this.e.getVelocity(), fast = Math.hypot(v.x, v.z);
    if (fast < 0.02) return this._shown.gang ?? 0;
    const f = this.forward(), ahead = (v.x * f.x + v.z * f.z) / fast, side = (v.x * f.z - v.z * f.x) / fast;
    return Math.abs(side) > 0.75 ? (side > 0 ? 2 : 3) : ahead < -0.3 ? 1 : 0;
  }
  _neck() {
    let to = this.getTarget();
    if (!to && this.fate() === RealmLordEntity.FREE && this.tickCount % 20 === 0) this._near = this.level().getNearestPlayer(this, 9);
    to ??= this._near?.e?.isValid ? this._near : null;
    if (!to || this.attack) return 0;
    const d = to.position().subtract(this.position()), want = Math.atan2(-d.x, d.z) * Mth.RAD_TO_DEG;
    return Math.round(Mth.clamp(Mth.wrapDegrees(want - this.getYRot()), -70, 70) / 5) * 5;
  }

  // ------------------------------------------------------------------------------------------------ Thron
  /** Er setzt sich: Der Thron ist die Treppe, vor der sein Posten liegt; er blickt, wie der Bauplan es sagt. */
  sitDown(level) {
    const seat = this._throne ??= this._findThrone(level);
    return !!seat && this.sitOn(level, seat.pos, seat.facing);
  }
  _findThrone(level) {
    const place = this.f.w.c && castleOf(this.f.w.c)?.place;
    if (!place?.standing) return undefined;
    const yaw = this.f.w.y ?? 0, facing = Direction.fromYRot(yaw), a = place.anchor("throne");
    let best, least = 99;
    for (let x = -3; x <= 3; x++) for (let y = -1; y <= 2; y++) for (let z = -3; z <= 3; z++) {
      const block = level.blockAt({ x: Math.floor(a.x) + x, y: Math.floor(a.y) + y, z: Math.floor(a.z) + z });
      if (!block || !/_stairs$/.test(block.typeId) || block.permutation.getState("upside_down_bit")) continue;
      if (BACK[block.permutation.getState("weirdo_direction")] !== facing.getOpposite()) continue;
      const far = Math.hypot(x, z) + Math.abs(y) * 0.5;
      if (far < least) [best, least] = [{ pos: block.location, facing }, far];
    }
    return best;
  }

  /** (seine Leiste: realm/lordbar.js) */
  tickBar() {}

  // ------------------------------------------------------------------------------------------------ Boden und Treffer
  ground(at) {
    const y = groundY(this.e.dimension, { x: at.x, y: at.y + 0.5, z: at.z }, 1.2, 8);
    return y === undefined ? at : new Vec3(at.x, y, at.z);
  }
  /** Wer auf seinem eigenen Bild schon draußen ist, wird nicht getroffen (über einen Realm hinkt der Server hinterher). */
  around(level, reach) {
    const { x, z } = this._p;
    return super.around(level, reach).filter(victim => stands(victim, at => Math.hypot(at.x - x, at.z - z) - 0.3 <= reach));
  }
  near(level, at, radius, height) {
    return super.near(level, at, radius, height).filter(victim => stands(victim, p => Math.hypot(p.x - at.x, p.z - at.z) - 0.3 <= radius));
  }
  angleTo(other) {
    const angle = super.angleTo(other);
    if (!(other instanceof Player) || angle > 90) return angle;
    const v = other.e.getVelocity();
    if (Math.abs(v.x) + Math.abs(v.z) < 0.05) return angle;
    let most = angle;
    const f = this.forward();
    stands(other, at => {
      const d = this.toward(Vec3.of(at));
      most = Math.max(most, Math.acos(Mth.clamp(f.x * d.x + f.z * d.z, -1, 1)) * Mth.RAD_TO_DEG);
      return true;
    });
    return most;
  }
  /** Ein Hieb des Spiels, der ihn gleich trifft (vor dem Schaden): Weicht er aus, wehrt er ab? Falsch: Er richtet nichts aus. Sonst steht in `hit.amount`, was davon ankommt. */
  _struck(hit) {
    const by = wrap(hit.attacker), shot = hit.projectile?.isValid ? new Projectile(hit.projectile) : undefined;
    const source = new DamageSource(by, shot ?? by, hit.cause, hit.projectile?.isValid ? Vec3.of(hit.projectile.location) : undefined);
    this._hit = hit;
    try {
      return striking(() => this.hurtServer(this.level(), source, hit.amount));
    } finally {
      this._hit = undefined;
    }
  }
  /** Der letzte Hieb: Einem Spieler ergibt er sich, sonst fällt er. */
  _last(hit) {
    const by = wrap(hit.attacker);
    hit.cancel = true;
    if (this._dying || this._ending) return;
    this._ending = true;
    soon(() => {
      this._ending = false;
      if (!this.e.isValid || this.fate() !== RealmLordEntity.FREE) return;
      this.die(new DamageSource(by, by, hit.cause));
      countHit(hit);
    }, "Herrscher besiegt");
  }
  /** Er sinkt in die Knie und fällt vornüber; dann bleibt nur Staub – und seine Beute. */
  _fall(source) {
    this._dying = source;
    fallen.add(this.id);
    halt(this.f);
    this.seated = false;
    this.setNoGravity(false);
    this.attack = null;
    this.f.gauge?.close({ fallen: true });
    this.play("faellt");
    this._show();
  }
  _sink() {
    this.tickCount++;
    this.tickDeath();
    if (!this.e.isValid) return;
    this._travel();
    this._show();
  }
  /** (nach der Bewegung des Fallens) */
  remove() {
    if (!this._dying || this._over) return;
    this._over = true;
    const by = this._dying.by?.e, { e } = this;
    fallen.delete(this.id);
    act(() => e.isValid && last(e, 1e7, by?.isValid ? by : undefined));
  }
}
Lord.D = Object.fromEntries(["DATA_MOVE", "DATA_PHASE", "DATA_POISE", "DATA_REIGN", "DATA_FATE"].map(name => [name, { id: name }]));
Object.assign(RealmLordEntity, Lord.D);

/** Ein Herrscher ist da: Ab jetzt denkt er selbst. */
export function crown(f) {
  const lord = new Lord(f.entity, f);
  f.brain = lord;
  enliven(lord);
  return lord;
}
