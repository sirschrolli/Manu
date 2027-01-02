// Was kein Mensch ist und doch zu den Heeren der Reiche zählt (seit 2.0): der Kriegshund (hound.js) und der Streitwagen (chariot.js). Beide denken jeden Tick selbst, solange sie zu tun
// haben; sonst ruhen sie, und warriors.js schickt sie auf ihren Posten oder mit dem Haufen. Die Kampfkunst der Truppen (TroopFighter) kennen sie nicht: `fighter()` ist leer.
import { system } from "@minecraft/server";
import { DESIGNS } from "../../data/reiche.js";
import { sound } from "../../core/fx.js";
import { later } from "../../core/time.js";
import { fullLife, setShare, share } from "../fighter.js";
import { act } from "./beings.js";
import { RealmWarriorEntity } from "./warrior.js";

export class Beast extends RealmWarriorEntity {
  constructor(e, f, coats) {
    super(e, f);
    const { role } = f;
    this._attributes({ MAX_HEALTH: role.health, ARMOR: role.armor, ARMOR_TOUGHNESS: role.tough, KNOCKBACK_RESISTANCE: role.stand, MOVEMENT_SPEED: role.speed, ATTACK_DAMAGE: role.attack });
    this._shown = {};
    this._began = system.currentTick;
    this._put("wappen", Math.max(0, DESIGNS.indexOf(f.realm.design)));
    this._put("tracht", (f.w.v ?? 0) % coats);
  }
  get tickCount() {
    return system.currentTick - (this._began ?? 0);
  }
  set tickCount(_) {}
  _put(name, value) {
    if (this._shown[name] === value) return;
    this._shown[name] = value;
    act(() => this.e.isValid && this.e.setProperty(`kingdomsatwar:${name}`, value));
  }
  /** Was er gerade tut, für so viele Ticks (0: bis auf Weiteres). */
  _do(what, ticks) {
    const mark = (this._mark = (this._mark ?? 0) + 1);
    this._put("tat", what);
    if (ticks) later(ticks, () => mark === this._mark && this.e.isValid && !this._dying && this._put("tat", 0), "Tier der Reiche");
  }
  get _doing() {
    return this._shown.tat ?? 0;
  }
  _call(id, volume = 1, pitch = 1) {
    act(() => this.e.isValid && sound(this.e.dimension, id, this.e.location, { volume, pitch: pitch + (Math.random() - 0.5) * 0.08 }));
  }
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
  isAlive() {
    return !this._dying && super.isAlive();
  }
  // ---- was trooper.js auch noch gefragt wird
  aboard() {
    return false;
  }
  drives() {
    return false;
  }
  hasPlanted() {
    return false;
  }
  setLoaded() {}
  lightArrows() {}
  rests() {
    return false;
  }
  _yield() {}
  _struck() {
    return true;
  }
  _hurt() {
    this.hurtTime = 10;
  }
  _last() {}
}
