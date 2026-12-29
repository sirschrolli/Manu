// Reiche und ihre Häupter für die aus Java übersetzten Klassen: `Realm`, `Realm.Kind`, `DyeColor`, `RulerHead`, `RulerTimes` – dahinter stehen realms.js und die Tabelle der
// Bewegungen (data/reiche.js). Dazu, wie ein Herrscher der kleineren Reiche aussieht (in Java client/renderer/ruler/LordTraits).
import { DESIGNS, LORDS, MOVES } from "../../data/reiche.js";
import { Dice } from "../../world/random.js";
import { barColor, fullName, healthFactor, has, pauseFactor, aimFactor, realmOf, shortName } from "../realm/realms.js";
import { heir } from "../realm/names.js";
import { hash } from "../../dungeon/java.js";
import { RulerLook } from "./generated/rulers.js";

const KINDS = ["BARONY", "COUNTY", "MARCH", "PRINCIPALITY", "DUCHY", "KINGDOM"];
export const Realm_Kind = Object.fromEntries(KINDS.map((name, i) => [name, { id: () => name.toLowerCase(), ordinal: () => i, name: () => name }]));
const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"];
export const DyeColor = Object.fromEntries(DYES.map(id => [id.toUpperCase(), { id, getName: () => id, getSerializedName: () => id }]));
const hex = color => (typeof color === "number" ? color : parseInt(String(color).replace("#", ""), 16) || 0x808080);

const realms = new Map();
export class Realm {
  constructor(r) {
    this.r = r;
  }
  /** Die Hülle zu einem Reich aus realms.js. */
  static of(r) {
    let found = realms.get(r.id);
    if (!found) realms.set(r.id, (found = new Realm(r)));
    return found;
  }
  static byId(id) {
    const r = realmOf(id);
    return r ? Realm.of(r) : null;
  }
  id() {
    return this.r.id;
  }
  kind() {
    return Realm_Kind[this.r.kind.toUpperCase()] ?? Realm_Kind.COUNTY;
  }
  great() {
    return this.r.great;
  }
  femaleRuler() {
    return this.r.female;
  }
  ordinal() {
    return Math.max(0, ["eisenmark", "rabenstein", "dornfels", "silberau"].indexOf(this.r.id));
  }
  color() {
    return hex(this.r.hex);
  }
  field() {
    return DyeColor[this.r.dye.toUpperCase()] ?? DyeColor.WHITE;
  }
  charge() {
    return DyeColor[this.r.charge?.toUpperCase()] ?? DyeColor.WHITE;
  }
  accent() {
    return DyeColor[this.r.accent?.toUpperCase()] ?? DyeColor.WHITE;
  }
  has(trait) {
    return has(this.r, typeof trait === "string" ? trait : trait.id);
  }
  barColor() {
    return barColor(this.r);
  }
  fullName() {
    return fullName(this.r);
  }
  shortName() {
    return shortName(this.r);
  }
  healthFactor() {
    return healthFactor(this.r);
  }
  aimFactor() {
    return aimFactor(this.r);
  }
  pauseFactor() {
    return pauseFactor(this.r);
  }
}

// ------------------------------------------------------------------------------------------------ Das Haupt eines Reichs
const heads = new Map();
/** Wer die Krone trägt: der erste Herrscher (`reign` 0) – oder nach ihm seine Erben, einer nach dem anderen. */
export class RulerHead {
  constructor(realm, reign) {
    this.realm$ = realm;
    this.reign$ = reign;
  }
  static first(realm) {
    return new RulerHead(realm, 0);
  }
  static byKey(key) {
    const [id, reign] = key.split("#"), realm = Realm.byId(id);
    return realm && new RulerHead(realm, Math.min(RulerHead.LAST, Math.max(0, Number(reign) || 0)));
  }
  realm() {
    return this.realm$;
  }
  reign() {
    return this.reign$;
  }
  key() {
    return this.reign$ ? `${this.realm$.id()}#${this.reign$}` : this.realm$.id();
  }
  /** { place, first, female, epithet } – bei den vier großen Herrschern selbst nichts. */
  names() {
    if (!this.reign$) return this.realm$.r.names;
    const key = this.key();
    let found = heads.get(key);
    if (!found) heads.set(key, (found = heir(new Dice(0x48454952, hash(key)), (this.reign$ > 1 ? new RulerHead(this.realm$, this.reign$ - 1).names() : this.realm$.r.names) ?? {})));
    return found;
  }
  great() {
    return this.realm$.great() && !this.reign$;
  }
  female() {
    return this.names()?.female ?? this.realm$.femaleRuler();
  }
  epithet() {
    return this.names()?.epithet ?? null;
  }
  look() {
    return RulerLook.of$1(this);
  }
  name() {
    return this.names();
  }
}
RulerHead.LAST = 100;

// ------------------------------------------------------------------------------------------------ Bewegungen
const NONE = [];
/** Eine Bewegung: [Nummer, Ticks, Schleife, Schritt, Augenblicke, Weg] (data/reiche.js). */
export class Move {
  constructor(name, [number, ticks, loop, stride, marks, advance]) {
    Object.assign(this, { name$: name, number, ticks$: ticks, loop$: !!loop, stride$: stride, marks, advance: advance ?? NONE, long: Math.ceil(ticks) });
  }
  name() {
    return this.name$;
  }
  ticks() {
    return this.ticks$;
  }
  loop() {
    return this.loop$;
  }
  stride() {
    return this.stride$;
  }
  length() {
    return this.long;
  }
  at(mark) {
    return this.marks[mark] ?? NONE;
  }
  /** Weg nach vorn (Blöcke) in diesem Tick (0 = erster). */
  step(tick) {
    return tick >= 0 && tick + 1 < this.advance.length ? this.advance[tick + 1] - this.advance[tick] : 0;
  }
}
export class Table {
  constructor(clips) {
    this.moves = new Map(Object.entries(clips).map(([name, clip]) => [name, new Move(name, clip)]));
  }
  has(name) {
    return this.moves.has(name);
  }
  get(name) {
    const move = this.moves.get(name);
    if (!move) throw new Error(`unbekannte Bewegung: ${name}`);
    return move;
  }
  /** Eins weniger als ihre Nummer im Ressourcenpaket: Java zählt ab null und schickt eins mehr. */
  number(name) {
    return (this.moves.get(name)?.number ?? 0) - 1;
  }
}
const tables = new Map(Object.entries(LORDS).map(([look, { clips }]) => [look, new Table(clips)]));
export const RulerTimes = { of: look => tables.get(look) };
/** Kampfart -> die Bewegungen der Truppen */
const arts = new Map(Object.entries(MOVES).map(([kind, { clips }]) => [kind, new Table(clips)]));
export const TroopTimes = { of: kind => arts.get(kind) };

// ------------------------------------------------------------------------------------------------ Aussehen
const FEMALE = /^f/, OLD = { m5: 2, m6: 1, m7: 1, f3: 1 };
const RANKS = KINDS.map(name => name.toLowerCase());
/** Haarfarben der Sätze (tools/kaw/reiche.py, SETS). */
const HAIR = { blond: 0, brown: 1, black: 2, red: 3, chestnut: 4, grey: 5, white: 6 };
/** Was einen Herrscher ausmacht – immer dasselbe, solange er regiert: die Werte der Eigenschaften, die das Ressourcenpaket liest. */
export function traits(head) {
  const look = head.look(), { r } = head.realm(), own = LORDS[look.id()], base = { gestalt: look.ordinal(), wappen: Math.max(0, DESIGNS.indexOf(r.design)) };
  if (!own.faces) return base;
  const dice = new Dice(0x4c4f5244, hash(head.key())), epithet = head.epithet() ?? "", female = head.female(), id = look.id();
  const old = epithet === "old" ? 2 : ["wise", "stern", "lame"].includes(epithet) ? dice.int(3) : ["young", "fair"].includes(epithet) ? 0 : dice.int(10) < 6 ? 0 : 1 + dice.int(2);
  const faces = own.faces.filter(f => FEMALE.test(f) === female), off = f => Math.abs((OLD[f] ?? 0) - old), least = Math.min(...faces.map(off));
  const face = dice.pick(faces.filter(f => off(f) === least));
  const hair = dice.pick(own.hair.filter(h => (female ? h !== "bald" && h !== "short" : h !== "bun" && !(h === "bald" && !old && id !== "brute"))));
  const bearded = { brute: 92, knight: 62, fencer: 68 }[id] ?? 55, shaved = female || epithet === "young" && dice.int(3) > 0 || dice.int(100) >= bearded;
  const beard = dice.pick(own.beard), helm = dice.int(100) < ({ brute: 34, fencer: 48, fox: 62 }[id] ?? 45);
  const shade = epithet === "red" ? "red" : epithet === "black" ? "black" : old === 2 ? (dice.int(3) ? "white" : "grey") : old === 1 ? dice.pick(["grey", "grey", "black", "brown", "chestnut"])
    : dice.pick(["brown", "brown", "blond", "blond", "chestnut", "chestnut", "black", "black", "red"]);
  return { ...base, gesicht: own.faces.indexOf(face), haar: own.hair.indexOf(hair), bart: shaved ? 0 : own.beard.indexOf(beard) + 1, helm: helm ? 1 : 0, rang: Math.max(0, RANKS.indexOf(r.kind)), satz: HAIR[shade] };
}
