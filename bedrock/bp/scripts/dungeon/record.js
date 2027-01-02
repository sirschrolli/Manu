// Die Dungeons dieser Welt und was in jedem geschah – gespeichert im Buch der Welt. Ein Dungeon entsteht, wenn der Erste durch seinen Schlund geht; sein
// Grundriss, seine Steine und seine Flüche ergeben sich aus dem Samen.
import { system, world } from "@minecraft/server";
import { gameTime } from "../core/clock.js";
import { everyone } from "../core/everyone.js";
import { alive } from "../core/combat.js";
import { book } from "../core/store.js";
import { t } from "../core/text.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonRealm } from "./generated/plan.js";
import { floorMod, mix } from "./java.js";
import { planOf } from "./plans.js";
import { DungeonTheme } from "./theme.js";

const pages = book("kaw:dungeons", () => ({ next: 1, list: [], choices: [] }));
const known = new Map();

/** Wer mitspielt: weder Kreativ- noch Zuschauermodus. */
export const plays = player => player.getGameMode() === "Survival" || player.getGameMode() === "Adventure";

/** So lange gilt ein wechselnder Fluch (Ticks). */
const SHIFT = 12000;
/** Manuels Stufen 0 bis 3: Leben und Schaden der Gegner dazu, Flüche dazu, jeder wievielte ein Segen, Erfahrung. */
export const MASTERY = { health: [0, 0.5, 1, 2], damage: [0, 0, 0.25, 0.5], banes: [0, 1, 3, 4], odds: [4, 4, 5, 6], xp: [1, 1.25, 1.5, 2] };

/** Eine Menge kleiner Zahlen, gespeichert als 32-Bit-Zahlen. */
const has = (bits, i) => ((bits[i >> 5] ?? 0) >>> (i & 31)) % 2 === 1;
function put(bits, i) {
  while (bits.length <= i >> 5) bits.push(0);
  bits[i >> 5] |= 1 << (i & 31);
}

export class Dungeon {
  constructor(data) {
    this.data = data;
    this.index = data.n;
    this.seed = data.seed;
    this.theme = DungeonTheme.byId(data.theme);
    this.own = DungeonBane.parse(data.banes);
  }
  get dimension() {
    // (jeder Takt fragt danach – die Welt immer neu zu holen kostet mehr als alles andere daran)
    return (this.home ??= world.getDimension(this.theme.world));
  }
  get plan() {
    return planOf(this.seed);
  }
  get corner() {
    return DungeonRealm.corner(this.index);
  }
  get mastery() {
    return this.data.mastery;
  }
  get name() {
    return t(`dungeon.kingdomsatwar.name.${this.theme}.${floorMod(this.seed >>> 7, 8)}`);
  }
  save() {
    pages.touch();
  }

  // ---- Räume
  built(room) {
    return has(this.data.built, room.id);
  }
  setBuilt(room) {
    put(this.data.built, room.id);
    this.save();
  }
  /** Sind die Gegner dieses Raums schon erwacht? */
  awake(room) {
    return has(this.data.awake, room.id);
  }
  setAwake(room) {
    put(this.data.awake, room.id);
    this.save();
  }
  /**
   * Die Ebene, auf der dieser Punkt liegt (−1: auf keiner). Gruben und Schächte reichen tiefer, als eine Ebene hoch ist: Wer über der Decke des Raums
   * darunter ist, gehört noch nach oben.
   */
  floorOf({ x, y, z }) {
    const floor = DungeonRealm.floorOf(y + 0.1), { plan } = this;
    if (floor <= 0 || floor > plan.floors) return floor;
    const below = floor < plan.floors ? DungeonRealm.room(plan, this.index, x, y + 0.1, z) : null;
    return below && y < DungeonRealm.floorY(floor) + below.height ? floor : floor - 1;
  }
  /** Der Raum, in dem dieser Punkt liegt – oder null. */
  roomAt(at) {
    const floor = this.floorOf(at), cell = DungeonRealm.cell(this.index, at.x, at.z);
    return floor < 0 || !cell ? null : this.plan.roomAt(floor, cell[0], cell[1]);
  }

  // ---- Wächter und Gitter (je Ebene ein Bit)
  open(floor) {
    return has([this.data.open], floor);
  }
  setOpen(floor) {
    this.data.open |= 1 << floor;
    this.save();
  }
  locked(floor) {
    return has([this.data.locked], floor);
  }
  setLocked(floor, on) {
    this.data.locked = on ? this.data.locked | (1 << floor) : this.data.locked & ~(1 << floor);
    this.save();
  }

  // ---- Flüche
  /** Alle Flüche und Segen, die gerade gelten: der eigene, die von Manuel, dazu der wechselnde. */
  get banes() {
    if (!this.own.includes(DungeonBane.SHIFTING_CURSES)) return this.own;
    const epoch = Math.floor(gameTime() / SHIFT);
    if (this.epoch !== epoch) {
      this.epoch = epoch;
      const now = DungeonBane.shifting(this.seed, epoch, this.own, this.theme);
      this.shifted = now ? [...this.own, now] : this.own;
    }
    return this.shifted;
  }
  has(bane) {
    return this.banes.includes(bane);
  }

  // ---- Leute
  contains(entity) {
    return entity.isValid && entity.dimension.id === this.theme.world && DungeonRealm.index(entity.location.x) === this.index;
  }
  /** Alle Spieler darin. */
  get people() {
    return visitors().filter(({ dungeon }) => dungeon === this).map(({ player }) => player);
  }
  /** Wer darin spielt und lebt. */
  get party() {
    return this.people.filter(player => plays(player) && alive(player));
  }
  /** Woher jemand kam: { d, x, y, z, yaw }. */
  returnOf(player) {
    return this.data.returns[player.id];
  }
  remember(player, back) {
    this.data.returns[player.id] = back;
    this.save();
  }
  forget(player) {
    delete this.data.returns[player.id];
    this.save();
  }

  // ---- Zeit
  /** Eingestürzt: nicht mehr spielbar. */
  get collapsed() {
    return (this.data.ruin & 1) !== 0;
  }
  get buried() {
    return (this.data.ruin & 2) !== 0;
  }
  /** Von der Sanduhr geschlossen: Wer noch darin ist, steht draußen, statt begraben zu sein. */
  get sanded() {
    return (this.data.ruin & 4) !== 0;
  }
  ruin(bits) {
    this.data.ruin |= bits;
    this.save();
  }
}

const wrap = data => {
  let found = known.get(data.n);
  if (!found || found.data !== data) known.set(data.n, (found = new Dungeon(data)));
  return found;
};

export const allDungeons = () => pages.data.list.map(wrap);
export const byIndex = index => {
  const data = pages.data.list.find(d => d.n === index);
  return data && wrap(data);
};
// Jeder Takt fragt danach, wer wo ist – nachgesehen wird nur einmal je Tick (und neu, sobald jemand die Welt wechselt oder geht)
let guests;
const forgetGuests = () => void (guests = undefined);
system.runInterval(forgetGuests, 1);
world.afterEvents.playerDimensionChange.subscribe(forgetGuests);
world.beforeEvents.playerLeave.subscribe(forgetGuests);
/** Alle, die gerade in einem Dungeon sind: [{ player, dungeon }]. */
export const visitors = () => (guests ??= everyone().flatMap(player => {
  const dungeon = dungeonOf(player);
  return dungeon ? [{ player, dungeon }] : [];
}));
/** Die Dungeons, in denen gerade jemand ist. */
export const visited = () => [...new Set(visitors().map(({ dungeon }) => dungeon))];
/** Der Dungeon, in dem ein Wesen steht – oder undefined. */
export function dungeonOf(entity) {
  const theme = entity.isValid && DungeonTheme.of(entity.dimension.id);
  if (!theme) return undefined;
  const found = byIndex(DungeonRealm.index(entity.location.x));
  return found?.theme === theme ? found : undefined;
}

// ---- Schlünde: Ein Schlund ist mehrere Blöcke breit, was näher als sechs Blöcke liegt, ist derselbe
const near = (a, b) => a.d === b.d && (a.x - b.x) ** 2 + (a.y - b.y) ** 2 + (a.z - b.z) ** 2 <= 36;
export const byGate = gate => {
  const data = pages.data.list.find(d => d.gate && near(d.gate, gate));
  return data && wrap(data);
};
/** Die Stufe, die bei Manuel vor diesem Schlund gewählt wurde. */
export const choice = gate => pages.data.choices.find(c => near(c.gate, gate))?.stage ?? 0;
export function choose(gate, stage) {
  pages.data.choices = pages.data.choices.filter(c => !near(c.gate, gate));
  if (stage > 0) pages.data.choices.push({ gate, stage });
  pages.touch();
}

/**
 * Ein neuer Dungeon. `gate`: sein Schlund ({ d, x, y, z, axis }) oder nichts (Spielleiter, Proben). `blessing`: Segensglück dessen, der ihn öffnet;
 * `banes`: feste Flüche statt gewürfelter.
 */
export function create({ gate = null, theme, seed, group = false, stage = gate ? choice(gate) : 0, blessing = 0, banes }) {
  seed = mix(seed | 0);
  if (!banes) {
    const first = DungeonBane.roll$4(seed, group, theme, blessing);
    banes = [first, ...DungeonBane.rollExtra$6(seed, [first], MASTERY.banes[stage], group, theme, MASTERY.odds[stage])];
  }
  const data = { n: pages.data.next++, seed, theme: theme.id(), gate, banes: DungeonBane.ids(banes), mastery: stage, manuel: 0, built: [], begun: [], awake: [], open: 0, locked: 0, heal: 0, guards: {},
    mirrors: {}, returns: {}, fallen: {}, clock: 0, ruin: 0, doom: 0, slain: false };
  pages.data.list.push(data);
  pages.touch();
  if (gate) choose(gate, 0);
  return wrap(data);
}
/** Vergisst einen Dungeon ganz (Proben räumen so hinter sich auf). */
export function forget(dungeon) {
  pages.data.list = pages.data.list.filter(d => d.n !== dungeon.index);
  known.delete(dungeon.index);
  pages.touch();
}
