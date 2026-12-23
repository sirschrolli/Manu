// Eine Baustelle von innen: in welcher Reihenfolge gebaut wird, was schon steht, was noch fehlt. Die Schritte einer Baustelle sind erst das
// Fundament, dann die Blöcke des Plans; vorher wird geräumt. Gespeichert ist nur `site.n` (so viele Schritte sind fertig) – der Rest ergibt sich
// aus der Welt, darum geht auch nach einem Absturz nichts verloren.
import { BlockVolume } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";
import { changed } from "../core/walk.js";
import { bounds, planOf, put, spot, stands } from "./plans.js";
import { completeSite, costs, isGrowth, isWater } from "./sites.js";
import { dimensionOf, key, save } from "./state.js";
import { countItem, stock, sum } from "./storage.js";
import { missing, standsStill } from "./upkeep.js";

/** Was erst hält, wenn die Wand dahinter oder der Boden darunter steht: kommt nie vor seinen Nachbarn. */
const HANGS = /torch|ladder|door|lantern|chain|candle|carpet|banner|bed$|_sign|button|lever|plate|rail$|flower_pot|sapling|bell|vine|tripwire|water|wheat|carrots|potatoes|beetroot|grass$|fern|tulip|bush|flower|poppy|dandelion|orchid|allium|bluet|daisy|lily|peony|lilac|barley|cabbage|onion|garlic|tomato|hops|grape|chandelier|gravel|sand$/;

const AROUND = [[0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0]];

class Work {
  constructor(town, site) {
    this.town = town;
    this.site = site;
    this.plan = planOf(site);
    this.dimension = dimensionOf(town);
    this.box = bounds(site);
    const { plan: p } = this, down = site.kind === "demolish" || site.kind === "clear";
    this.down = down;
    this.columns = down || site.kind === "repair" ? [] : [...p.foot.map(c => [c, p.base]), ...p.yard.map(c => [c, undefined])];
    this.base = this.columns.length;
    this.order = Array.from({ length: p.n }, (_, i) => i);
    if (down) this.order.reverse().sort((a, b) => p.y[b] - p.y[a]);
    this.total = this.base + p.n;
    this.done = new Set();                                                // fertig, obwohl weiter vorn noch etwas offen ist
    this.front = [];                                                      // die nächsten offenen Schritte: { i, x, y, z, hangs, m }
    this.scan = site.n;                                                   // bis hierher ist die Front gefüllt
    this.open = new Map();                                                // „x,y,z“ -> Schritt der Front
    this.taken = new Map();                                               // Schritt -> wer ihn gerade tut
    this.planned = new Set();                                             // Stellen, an die noch etwas kommt (dort steht niemand im Weg)
    for (let i = 0; i < p.n; i++) if (!p.piece(i).air) this.planned.add(key([p.x[i], p.y[i], p.z[i]]));
    this.clear = site.kind === "build" && !site.cleared ? undefined : [];
    this.columnsUp = new Map();                                           // Gerüstsäulen „x,z“ -> { x, z, y0, y1 }
    this.torn = [0, 0, 0];
    this.bad = new Map();                                                 // Plätze, zu denen der Baumeister nicht kam -> bis wann er sie meidet
  }

  /** Was geräumt werden muss, von oben nach unten: alles, was nicht zum Plan gehört. */
  *survey() {
    const { box, site, plan: p } = this, list = [];
    const keep = new Set();
    for (let i = 0; i < p.n; i++) {
      const at = spot(site, [p.x[i], p.y[i], p.z[i]]);
      keep.add(`${at.x},${at.y},${at.z}`);
    }
    for (let y = box.y1 + 1; y >= site.at[1]; y--) {
      let row = [];
      try {
        row = [...this.dimension.getBlocks(new BlockVolume({ x: box.x0, y, z: box.z0 }, { x: box.x1, y, z: box.z1 }), { excludeTypes: ["minecraft:air", "kingdomsatwar:builder_scaffold"] }, true)
          .getBlockLocationIterator()];
      } catch {
        return;                                                           // nicht geladen: später noch einmal
      }
      for (const at of row) if (!keep.has(`${at.x},${at.y},${at.z}`)) list.push(at);
      yield;
    }
    this.clear = list;
  }

  /** Stelle eines Schritts in der Welt. */
  at(i) {
    if (i < this.base) return spot(this.site, [this.columns[i][0][0], -1, this.columns[i][0][1]]);
    const k = this.order[i - this.base], { plan: p } = this;
    return spot(this.site, [p.x[k], p.y[k], p.z[k]]);
  }

  piece(i) {
    return i < this.base ? undefined : this.plan.piece(this.order[i - this.base]);
  }

  hangs(i) {
    const piece = this.piece(i);
    return !!piece && (piece.hangs ??= HANGS.test(piece.id));
  }

  /** Baustoff eines Schritts (−1: kostet nichts). */
  cost(i) {
    if (this.down || !costs(this.site).some(Boolean)) return -1;
    if (i >= this.base) return this.piece(i).air ? -1 : this.piece(i).material;
    return this.columns[i][1] ? this.plan.baseMaterial : -1;
  }

  /** Muss hier noch etwas getan werden? */
  needs(i) {
    const at = this.at(i), block = this.dimension.getBlock(at);
    if (!block) return true;
    if (i < this.base) return this.foundation(i, at, false);
    const piece = this.piece(i);
    if (this.down) return standsStill(block, piece, this.site.kind === "clear");
    if (this.site.kind === "repair") return missing(block, piece);
    return !stands(block, piece, this.site.r);
  }

  /** Das Fundament einer Säule: von −1 hinab, bis fester Boden kommt (höchstens zwölf tief). */
  foundation(i, at, build) {
    const want = this.columns[i][1];
    let changedAny = false;
    for (let d = 0; d < 12; d++) {
      const block = this.dimension.getBlock({ x: at.x, y: at.y - d, z: at.z });
      if (!block) return changedAny;
      const solid = !block.isAir && !isWater(block.typeId) && !isGrowth(block.typeId) && !/lava|fence|wall$|slab|stairs|torch/.test(block.typeId);
      if (d > 0 && solid) return changedAny;
      const right = want ? block.typeId === want.type.id : solid;
      if (!right) {
        if (!build) return true;
        if (want) block.setPermutation(want);
        else block.setType("minecraft:dirt");
        changed(this.dimension, block.location);
        changedAny = true;
      }
    }
    return changedAny;
  }

  /** Tut einen Schritt (ohne nach Baustoff zu fragen). */
  apply(i, loud = true) {
    const at = this.at(i), piece = this.piece(i);
    if (i < this.base) this.foundation(i, at, true);
    else {
      put(this.dimension, at, piece, this.site.r);
      changed(this.dimension, at);
      this.join(i, piece);
    }
    if (loud) sound(this.dimension, `dig.${piece?.material === 0 ? "wood" : piece?.material < 0 ? "grass" : "stone"}`, at, { volume: 0.6, pitch: 0.85 });
    this.finish(i);
  }

  /** Ein Bett, eine Tür, eine Statue steht im selben Augenblick ganz da: Eine halbe fiele um, sobald daneben etwas gesetzt wird. */
  join(i, { mates }) {
    if (!mates?.length) return;
    const { plan: p } = this, k = this.order[i - this.base];
    if (!this.places) {
      this.places = new Map();
      for (let n = 0; n < p.n; n++) if (p.piece(n).mates?.length) this.places.set(`${p.x[n]},${p.y[n]},${p.z[n]}`, n);
    }
    for (const [dx, dy, dz] of mates) {
      const n = this.places.get(`${p.x[k] + dx},${p.y[k] + dy},${p.z[k] + dz}`);
      if (n === undefined) continue;
      const at = spot(this.site, [p.x[n], p.y[n], p.z[n]]), block = this.dimension.getBlock(at);
      if (!block || stands(block, p.piece(n), this.site.r)) continue;
      put(this.dimension, at, p.piece(n), this.site.r);
      changed(this.dimension, at);
    }
  }

  /** Was fertig war und nicht mehr dasteht (eine abgefallene Fackel, ein umgefallenes Bett) – als Generator, denn ein Bau hat tausend Stellen. */
  *review() {
    const gone = [];
    if (this.down) return gone;
    for (let i = this.base; i < this.total; i++) {
      if (!this.piece(i).crop && this.needs(i)) gone.push(i);
      if (i % 150 === 149) yield 1;
    }
    return gone;
  }

  /** Füllt die Front auf `n` offene Schritte auf (höchstens `look` ansehen). `false`: Es gibt noch mehr anzusehen. */
  fill(n, look = 80) {
    while (this.front.length < n && this.scan < this.total) {
      if (look-- <= 0) return false;
      const i = this.scan++;
      if (this.done.has(i)) continue;
      if (!this.needs(i)) this.finish(i);
      else {
        const at = this.at(i);
        const step = { i, x: at.x, y: at.y, z: at.z, hangs: this.hangs(i), m: this.cost(i), item: this.down ? undefined : this.piece(i)?.item };
        this.front.push(step);
        this.open.set(`${at.x},${at.y},${at.z}`, step);
      }
    }
    return true;
  }

  /** Fehlt noch ein Nachbar, an dem dieser Schritt hängen könnte? (Hängt der selbst, entscheidet die Reihenfolge des Plans.) */
  early({ i, x, y, z, hangs }) {
    if (!hangs) return false;
    return AROUND.some(([dx, dy, dz]) => {
      const other = this.open.get(`${x + dx},${y + dy},${z + dz}`);
      return other && (!other.hangs || other.i < i);
    });
  }

  finish(i) {
    this.done.add(i);
    this.taken.delete(i);
    const k = this.front.findIndex(step => step.i === i);
    if (k >= 0) {
      const [{ x, y, z }] = this.front.splice(k, 1);
      this.open.delete(`${x},${y},${z}`);
    }
    const { site } = this;
    while (this.done.has(site.n)) this.done.delete(site.n++);
    save();
  }

  get finished() {
    return this.site.n >= this.total;
  }

  /** Wie viel des Baus steht (0 … 1). */
  get fraction() {
    return this.total ? Math.min(1, (this.site.n + this.done.size) / this.total) : 1;
  }

  /** Baustoffe für die nächsten `ahead` offenen Schritte. */
  demand(ahead = Infinity) {
    const need = [0, 0, 0];
    for (let i = this.site.n, n = 0; i < this.total && n < ahead; i++) {
      if (this.done.has(i)) continue;
      n++;
      const m = this.cost(i);
      if (m >= 0) need[m]++;
    }
    return need;
  }
}

const works = new Map();
const nameOf = (town, site) => `${town.id} ${key(site.at)} ${site.kind}`;
export function workOf(town, site) {
  const name = nameOf(town, site);
  let work = works.get(name);
  if (!work || work.site !== site) works.set(name, (work = new Work(town, site)));
  return work;
}

/** Ist alles getan? Dann ist der Bau fertig. */
export function wrapUp(work) {
  works.delete(nameOf(work.town, work.site));
  completeSite(work.town, work.site);
}

/** Stellt eine Baustelle sofort fertig (Spielleiter, Proben) – verteilt auf mehrere Ticks und ohne Baustoffe. Generator für `job`. */
export function* finishNow(town, site) {
  const work = workOf(town, site);
  if (work.down) {
    for (let i = 0; i < work.total; i++) {
      const block = work.dimension.getBlock(work.at(i));
      if (block && work.needs(i)) block.setType(block.y < site.at[1] ? "minecraft:dirt" : "minecraft:air"), changed(work.dimension, block.location);
      work.finish(i);
      if (i % 40 === 39) yield;
    }
  } else {
    if (!work.clear) yield* work.survey();
    for (const at of work.clear ?? []) work.dimension.getBlock(at)?.setType("minecraft:air");
    site.cleared = true;
    for (let i = 0; i < work.total; i++) {
      if (work.needs(i)) work.apply(i, false);
      else work.finish(i);
      if (i % 40 === 39) yield;
    }
    for (const i of yield* work.review()) work.apply(i, false);
  }
  if (town.sites.includes(site)) wrapUp(work);
}

/** Alles, was die Baumeister dieser Siedlung bei sich tragen: [Holz, Stein, Metall] */
export const carried = town => town.people.reduce((all, p) => (p.mat ? all.map((n, m) => n + p.mat[m]) : all), [0, 0, 0]);

/** Was für den Rest einer Baustelle noch fehlt – über das hinaus, was im Lager liegt und getragen wird; `items`: kostbare Blöcke [[Kennung, Zahl]]. */
export function lack(town, site) {
  const work = workOf(town, site), need = work.demand(), have = stock(town), bags = carried(town), missing = need.map((n, m) => Math.max(0, n - have[m] - bags[m]));
  missing.items = lackItems(town, work);
  return missing;
}
/** Kostbare Blöcke eines eigenen Plans (Glocke, Amboss, Golderz …): Der Baumeister braucht genau diesen Gegenstand aus dem Lager. */
export const lacksItem = (town, step) => !!step.item && countItem(town, step.item) < 1;
function lackItems(town, work) {
  if (!work.plan.precious?.length || work.down) return [];
  const open = new Map();
  for (let i = work.site.n; i < work.total; i++) {
    const item = !work.done.has(i) && work.piece(i)?.item;
    if (item) open.set(item, (open.get(item) ?? 0) + 1);
  }
  return [...open].map(([id, n]) => [id, n - countItem(town, id)]).filter(([, n]) => n > 0);
}
/** Was die erste Baustelle vom Lager noch braucht (das hebt der Schmied nicht auf, sondern lässt es liegen). */
export function spare(town, m) {
  const have = stock(town)[m];
  if (!town.sites.length) return have;
  return Math.max(0, have - Math.max(0, workOf(town, town.sites[0]).demand()[m] - carried(town)[m]));
}

export function dust(dimension, at, n = 3) {
  for (let i = 0; i < n; i++) particle(dimension, "minecraft:basic_smoke_particle", { x: at.x + Math.random(), y: at.y + Math.random(), z: at.z + Math.random() });
}
export { sum };
