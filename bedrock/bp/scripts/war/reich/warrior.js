// Ein Krieger eines Reichs für die aus Java übersetzten Klassen: Wer er ist und wem er dient, weiß warriors.js (sein Kämpfer `f`), hier steht es unter den Namen von dort.
import { world } from "@minecraft/server";
import { finish } from "../../core/combat.js";
import { fighterOf } from "../fighter.js";
import { allied, kindOf } from "../sides.js";
import { castleOf, engage, intrudes, keep } from "../realm/warriors.js";
import { realmOf } from "../realm/realms.js";
import { Mob, act, form, wrap } from "./beings.js";
import { AttributeInstance, BlockPos } from "./mc.js";
import { roleOf } from "./ranks.js";
import { Realm } from "./realm.js";

export class RealmWarriorEntity extends Mob {
  /** `e`: das Wesen, `f`: sein Kämpfer (fighter.js). */
  constructor(e, f) {
    super(e);
    this.f = f;
  }
  get role$() {
    return roleOf(this.f.role.id);
  }
  role() {
    return roleOf(this.f.role.id);
  }
  /** Seine Kampfkunst (trooper.js); die Herrscher haben ihre eigene. */
  fighter() {
    return null;
  }
  hasYielded() {
    return !!this.f.yields;
  }
  realm() {
    return Realm.of(this.f.realm);
  }
  setRealm(realm) {
    this.f.realm = realmOf(realm.id());
    this.f.w.r = realm.id();
    keep(this.f);
  }
  /** Wohin er gehört, und die Mitte seiner Burg. */
  post() {
    const { p } = this.f.w;
    return p ? new BlockPos(p[0], p[1], p[2]) : null;
  }
  castle() {
    const { w } = this.f, box = w.c && castleOf(w.c);
    return box ? new BlockPos(Math.floor(box.x), box.y, Math.floor(box.z)) : null;
  }
  setPost(post, castle) {
    this.f.w.p = post.list;
    if (castle && this.f.w.c === undefined) this.f.w.c = fighterOf(this.e)?.w.c;
    keep(this.f);
  }
  raid() {
    return this.f.w.raid ?? null;
  }
  escortOf() {
    return this.f.w.lord ?? null;
  }
  getTarget() {
    const { target } = this.f;
    return target?.isValid ? wrap(target) : null;
  }
  setTarget(body) {
    const { f } = this;
    if (!body) f.target = undefined;
    else if (f.target?.id !== body.id) engage(f, body.e, true);
  }
  /** Hält er diesen Spieler für einen Eindringling? */
  isIntruder(body) {
    return intrudes(this.f, { e: body.e, id: body.id, p: body._p, kind: body._kind, side: fighterOf(body.e)?.side ?? { lord: body.id } });
  }
  sidesWith(other) {
    return other.f ? allied(this.f.side, other.f.side) || this.f.side.key === other.f.side.key : true;
  }
  holdsPost() {
    return !!this.f.w.p && !!this.f.role.ranged && !this.f.role.mounted;
  }
  holdsGround() {
    return this.holdsPost();
  }
  getAttribute(attribute) {
    return this._values?.[attribute.id] ?? null;
  }
  /** Ein Wert, der sich im Kampf ändern darf; `f.fresh` sagt dem Kämpfer, dass er neu rechnen soll. */
  _attributes(values) {
    this._values = Object.fromEntries(Object.entries(values).map(([name, value]) => [name, new AttributeInstance(value, () => (this.f.fresh = false))]));
  }
  hurtServer(level, source, amount) {
    if (this._hit) {                                                       // der Treffer fällt gerade (lord.js): Das Spiel zieht ihn gleich ab
      this._hit.amount = amount;
      return true;
    }
    return super.hurtServer(level, source, amount);
  }
  customServerAiStep(level) {
    this.lordTick?.(level);
  }
  die(source) {
    this._fall?.(source);
  }
  /** Er fällt wirklich, durch den, der ihn schlug: Erst jetzt gibt es Beute und Erfahrung. */
  _perish(source) {
    act(() => this.e.isValid && finish(this.e, 1e6, source?.by?.e?.isValid ? source.by.e : undefined));
  }
}
form((e, kind) => {
  if (!kind.realm) return undefined;
  const f = fighterOf(e);
  return f?.brain ?? f?.man ?? (f?.w ? new RealmWarriorEntity(e, f) : new RealmWarriorEntity(e, { entity: e, w: {}, role: { id: "footman" }, realm: undefined, side: {} }));
});
export class RealmEnvoyEntity {
  static [Symbol.hasInstance](body) {
    return body?.e?.typeId === "kingdomsatwar:realm_envoy";
  }
}
export const playerBy = id => {
  const player = id && world.getEntity(id);
  return player?.isValid && kindOf(player).player ? player : undefined;
};
