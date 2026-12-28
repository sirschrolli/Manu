// Eine Baustelle von innen: in welcher Reihenfolge gebaut wird, was schon steht, was noch fehlt. Die Schritte einer Baustelle sind erst das
// Fundament, dann die Blöcke des Plans; vorher wird geräumt. Gespeichert ist nur `site.n` (so viele Schritte sind fertig) – der Rest ergibt sich
// aus der Welt, darum geht auch nach einem Absturz nichts verloren.
//
// Eine Großbaustelle (parts.js) hat immer nur einen Abschnitt offen: `site.part` ist seine Nummer, und `site.n` zählt in ihm. Steht er, geht es mit `next()`
// weiter – beim Wegräumen einer aufgegebenen Burg rückwärts.
import { BlockVolume, system } from "@minecraft/server";
import { LOCKED, isLocked } from "../core/locked.js";
import { job } from "../core/time.js";
import { changed } from "../core/walk.js";
import { cover } from "./areas.js";
import { Grid, PART, hanging } from "./parts.js";
import { bounds, planOf, put, spot, stands, unturn } from "./plans.js";
import { clearScaffolds, completeSite, costs, isGrowth, isWater, tidy } from "./sites.js";
import { dimensionOf, key, save } from "./state.js";
import { countItem, stock, sum } from "./storage.js";
import { cleared, laid } from "./strokes.js";
import { missing, standsStill } from "./upkeep.js";

const AROUND = [[0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0]];

class Work {
  constructor(town, site) {
    this.town = town;
    this.site = site;
    this.plan = planOf(site);
    this.dimension = dimensionOf(town);
    this.box = bounds(site);
    this.down = site.kind === "demolish" || site.kind === "clear";
    this.free = !costs(site).some(Boolean);
    this.parts = this.plan.parts;
    this.torn = [0, 0, 0];
    if (this.parts && site.part === undefined) {                          // neu – oder in einer früheren Fassung begonnen, die alles auf einmal zählte: Was steht, erkennt er wieder
      site.part = this.down ? this.parts.length - 1 : 0;
      if (this.down) site.from = site.part;
      site.n = 0;
      delete site.cleared;
    }
    this.unfold();
  }

  /** Schlägt den Plan auf – auf einer Großbaustelle nur das Blatt des Abschnitts, der gerade dran ist. */
  unfold() {
    const { site, down, parts } = this, p = this.sheet = parts ? parts[this.part].sheet() : this.plan;
    this.columns = down || site.kind === "repair" ? [] : [...p.foot.map(c => [c, this.plan.base]), ...p.yard.map(c => [c, undefined])];
    const cells = Array.from({ length: p.n }, (_, i) => i);
    if (down) cells.reverse().sort((a, b) => p.y[b] - p.y[a]);
    // Die Schritte: −1, −2 … sind Säulen des Fundaments, 0, 1 … Blöcke des Plans
    this.steps = [...this.columns.map((_, i) => -i - 1), ...cells];
    this.total = this.steps.length;
    this.done = new Set();                                                // fertig, obwohl weiter vorn noch etwas offen ist
    this.front = [];                                                      // die nächsten offenen Schritte: { i, x, y, z, hangs, m }
    this.scan = site.n;                                                   // bis hierher ist die Front gefüllt
    this.open = new Map();                                                // „x,y,z“ -> Schritt der Front
    this.taken = new Map();                                               // Schritt -> wer ihn gerade tut
    this.cells = new Grid(p.box);                                         // alle Stellen des Plans …
    this.solid = new Grid(p.box);                                         // … und die, an die ein Block kommt (dort steht niemand im Weg)
    for (let i = 0; i < p.n; i++) {
      this.cells.add(p.x[i], p.y[i], p.z[i]);
      if (!p.piece(i).air) this.solid.add(p.x[i], p.y[i], p.z[i]);
    }
    this.places = undefined;
    this.need = [0, 0, 0];                                                // was noch verbaut wird: Einheiten je Baustoff …
    this.goods = new Map();                                               // … und kostbare Blöcke
    for (let i = site.n; i < this.total; i++) this.count(i, 1);
    if (parts && !down && !this.free) {
      for (const part of parts.slice(this.part + 1)) {
        part.need.forEach((n, m) => (this.need[m] += n));
        for (const [id, n] of part.goods) this.goods.set(id, (this.goods.get(id) ?? 0) + n);
      }
    }
    this.clear = this.swept ? [] : undefined;
    this.reviewed = false;                                                // hat der Baumeister zum Schluss noch einmal nachgesehen?
    this.columnsUp = new Map();                                           // Gerüstsäulen „x,z“ -> { x, z, y0, y1 }
    this.bad = new Map();                                                 // Plätze, zu denen der Baumeister nicht kam -> bis wann er sie meidet
  }

  /** Nummer des Abschnitts, der dran ist. */
  get part() {
    return this.parts ? Math.max(0, Math.min(this.parts.length - 1, this.site.part ?? 0)) : 0;
  }

  /** Kommt nach diesem Abschnitt noch einer? */
  get more() {
    return !!this.parts && (this.down ? this.part > 0 : this.part < this.parts.length - 1);
  }

  /** Dieser Abschnitt ist fertig: weiter mit dem nächsten. */
  next() {
    const { site } = this;
    clearScaffolds(this.town, site, this.place);
    if (this.down) tidy(this.town, site, this.sheet.foot, this.place);
    site.part = this.part + (this.down ? -1 : 1);
    site.n = 0;
    delete site.cleared;
    this.unfold();
    save();
  }

  /** Ist hier schon geräumt? */
  get swept() {
    return this.site.kind !== "build" || !!this.site.cleared;
  }

  sweep() {
    if (!this.swept) this.site.cleared = true, save();
  }

  /** Der Kasten in der Welt, um den es gerade geht: der ganze Bau oder der Abschnitt. */
  get place() {
    if (!this.parts) return this.box;
    const [x, z] = this.parts[this.part].corner, [, , , x1, , z1] = this.plan.box, p = spot(this.site, [x, 0, z]), q = spot(this.site, [Math.min(x1, x + PART - 1), 0, Math.min(z1, z + PART - 1)]);
    return { x0: Math.min(p.x, q.x), x1: Math.max(p.x, q.x), z0: Math.min(p.z, q.z), z1: Math.max(p.z, q.z), y0: this.box.y0, y1: this.box.y1 };
  }

  /** Ist der Bauplatz geladen, und zwar ganz? Was in entladenes Land gesetzt würde, wäre bezahlt, gälte als fertig und stünde doch nicht da. (Eine Großbaustelle wächst nur dort, wo jemand in
   *  der Nähe ist.) */
  get loaded() {
    const { x0, z0, x1, z1 } = this.place, y = this.site.at[1], rim = this.parts ? 1 : 0;
    return [[x0 - rim, z0 - rim], [x1 + rim, z1 + rim], [x0 - rim, z1 + rim], [x1 + rim, z0 - rim]].every(([x, z]) => this.dimension.isChunkLoaded({ x, y, z }));
  }

  count(i, sign) {
    const m = this.cost(i), item = this.down ? undefined : this.piece(i)?.item;
    if (m >= 0) this.need[m] += sign;
    if (item) this.goods.set(item, (this.goods.get(item) ?? 0) + sign);
  }

  /** Was geräumt werden muss, von oben nach unten: alles, was nicht zum Plan gehört. */
  *survey() {
    const { site } = this, box = this.place, list = [];
    for (let y = this.box.y1 + 1; y >= site.at[1]; y--) {
      let row = [];
      try {
        row = [...this.dimension.getBlocks(new BlockVolume({ x: box.x0, y, z: box.z0 }, { x: box.x1, y, z: box.z1 }), { excludeTypes: ["minecraft:air", "kingdomsatwar:builder_scaffold", LOCKED] }, true)
          .getBlockLocationIterator()];
      } catch {
        return;                                                           // nicht geladen: später noch einmal
      }
      for (const at of row) {
        const [x, z] = unturn(site.r, at.x - site.at[0], at.z - site.at[2]);
        if (!this.cells.has(x, y - site.at[1], z)) list.push(at);
      }
      yield;
    }
    this.clear = list;
  }

  /** Kommt an diese Stelle der Welt noch ein Block des Plans? */
  will({ x, y, z }) {
    const { site } = this, [px, pz] = unturn(site.r, x - site.at[0], z - site.at[2]);
    return this.solid.has(px, y - site.at[1], pz);
  }

  /** Ist dieser Schritt eine Säule des Fundaments? */
  isColumn(i) {
    return this.steps[i] < 0;
  }

  /** Stelle eines Schritts in der Welt. */
  at(i) {
    const k = this.steps[i], p = this.sheet;
    if (k < 0) return spot(this.site, [this.columns[-k - 1][0][0], -1, this.columns[-k - 1][0][1]]);
    return spot(this.site, [p.x[k], p.y[k], p.z[k]]);
  }

  piece(i) {
    const k = this.steps[i];
    return k < 0 ? undefined : this.sheet.piece(k);
  }

  hangs(i) {
    const piece = this.piece(i);
    return !!piece && hanging(piece);
  }

  /** Baustoff eines Schritts (−1: kostet nichts). */
  cost(i) {
    if (this.down || this.free) return -1;
    const k = this.steps[i];
    if (k >= 0) return this.sheet.piece(k).air ? -1 : this.sheet.piece(k).material;
    return this.columns[-k - 1][1] ? this.plan.baseMaterial : -1;
  }

  /** Muss hier noch etwas getan werden? */
  needs(i) {
    const at = this.at(i), block = this.dimension.getBlock(at);
    if (!block) return true;
    if (isLocked(block)) return false;                                    // (ein verschlossenes Fass überbaut niemand und reißt niemand ab)
    if (this.isColumn(i)) return this.foundation(i, at, false);
    const piece = this.piece(i);
    if (this.down) return standsStill(block, piece, this.site.kind === "clear");
    if (this.site.kind === "repair") return missing(block, piece);
    return !stands(block, piece, this.site.r);
  }

  /** Das Fundament einer Säule: von −1 hinab, bis fester Boden kommt (höchstens zwölf tief). */
  foundation(i, at, build) {
    const want = this.columns[-this.steps[i] - 1][1];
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

  /** Tut einen Schritt (ohne nach Baustoff zu fragen). `loud`: true mit Klang und Splittern, "still" nur mit Splittern (der nächste Block im selben Zug), false ohne beides. */
  apply(i, loud = true) {
    const at = this.at(i), piece = this.piece(i), gone = loud && piece?.air ? this.dimension.getBlock(at)?.typeId : undefined;
    this.site.begun = true;
    if (this.isColumn(i)) this.foundation(i, at, true);
    else {
      put(this.dimension, at, piece, this.site.r);
      changed(this.dimension, at);
      this.join(i, piece);
    }
    if (gone && gone !== "minecraft:air") cleared(this.dimension, at, gone, loud === true);
    else if (loud && !gone) laid(this.dimension, at, piece?.id ?? this.columns[-this.steps[i] - 1][1]?.type.id ?? "minecraft:dirt", loud === true);
    this.finish(i);
  }

  /** Ein Bett, eine Tür, eine Statue steht im selben Augenblick ganz da: Eine halbe fiele um, sobald daneben etwas gesetzt wird. */
  join(i, { mates }) {
    if (!mates?.length) return;
    const p = this.sheet, k = this.steps[i];
    if (!this.places) {
      this.places = new Map();
      for (let n = 0; n < p.n; n++) if (p.piece(n).mates?.length) this.places.set(`${p.x[n]},${p.y[n]},${p.z[n]}`, n);
    }
    for (const [dx, dy, dz] of mates) {
      const n = this.places.get(`${p.x[k] + dx},${p.y[k] + dy},${p.z[k] + dz}`);
      if (n === undefined) continue;
      const at = spot(this.site, [p.x[n], p.y[n], p.z[n]]), block = this.dimension.getBlock(at);
      if (!block || isLocked(block) || stands(block, p.piece(n), this.site.r)) continue;
      put(this.dimension, at, p.piece(n), this.site.r);
      changed(this.dimension, at);
    }
  }

  /** Was fertig war und nicht mehr dasteht (eine abgefallene Fackel, ein umgefallenes Bett) – als Generator, denn ein Bau hat tausend Stellen. */
  *review() {
    const gone = [];
    if (this.down) return gone;
    for (let i = 0, looked = 0; i < this.total; i++) {
      if (this.isColumn(i) || this.piece(i).crop) continue;
      if (this.needs(i)) gone.push(i);
      if (++looked % 150 === 0) yield 1;
    }
    return gone;
  }

  /** Was schon richtig dasteht, braucht keinen Baustoff mehr: Einmal ansehen (Generator, denn ein Haus hat tausend Stellen). */
  *weigh() {
    for (let i = this.site.n, looked = 0; i < this.total; i++) {
      if (i >= this.site.n && !this.done.has(i) && !this.needs(i)) this.finish(i);
      if (++looked % 40 === 0) yield;
    }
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
    if (i >= this.site.n && !this.done.has(i)) this.count(i, -1), this.done.add(i);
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

  /** Ist hier (auf einer Großbaustelle: in diesem Abschnitt) alles getan? */
  get finished() {
    return this.site.n >= this.total;
  }

  /** Wie viel des Baus steht (0 … 1). */
  get fraction() {
    const own = this.site.n + this.done.size;
    if (!this.parts) return this.total ? Math.min(1, own / this.total) : 1;
    const sizes = this.sizes ??= this.parts.map(part => part.n + part.columns), add = (from, to) => sizes.slice(from, to).reduce((a, b) => a + b, 0);
    const [before, all] = this.down ? [add(this.part + 1, (this.site.from ?? this.part) + 1), add(0, (this.site.from ?? this.part) + 1)] : [add(0, this.part), add(0)];
    return all ? Math.min(1, (before + own) / all) : 1;
  }

  /** Baustoffe für die nächsten `ahead` offenen Schritte. */
  demand(ahead = Infinity) {
    if (ahead === Infinity) return [...this.need];
    const need = [0, 0, 0];
    let n = 0;
    for (let i = this.site.n; i < this.total && n < ahead; i++) {
      if (this.done.has(i)) continue;
      n++;
      const m = this.cost(i);
      if (m >= 0) need[m]++;
    }
    // auf einer Großbaustelle nimmt er gleich mit, was der nächste Abschnitt braucht
    for (let k = this.part + 1; this.parts && !this.down && !this.free && k < this.parts.length && n < ahead; k++) {
      this.parts[k].need.forEach((many, m) => (need[m] += many));
      n += this.parts[k].n;
    }
    return need;
  }
}

const works = new Map();
const nameOf = (town, site) => `${town.id} ${key(site.at)} ${site.kind}`;
export function workOf(town, site) {
  const name = nameOf(town, site);
  let work = works.get(name);
  if (!work || work.site !== site) {
    works.set(name, (work = new Work(town, site)));
    // (ginge dabei etwas schief – sein Land kommt oder geht gerade –, wartete das Fenster der Baustellen sonst für immer)
    if (!work.down && !work.parts) work.weighing = new Promise(done => job((function* () {
      try {
        yield* work.weigh();
      } finally {
        done();
      }
    })(), "Baustelle ansehen"));
  }
  return work;
}

/** Ist alles getan? Dann ist der Bau fertig. */
export function wrapUp(work) {
  works.delete(nameOf(work.town, work.site));
  completeSite(work.town, work.site, work.place, work.parts && work.sheet.foot);
}

/** Stellt eine Baustelle sofort fertig (Spielleiter, Proben) – verteilt auf mehrere Ticks und ohne Baustoffe. Generator für `job`. */
export function* finishNow(town, site) {
  const work = workOf(town, site);
  for (;;) {
    // (eine Großbaustelle reicht weiter, als geladen ist: Abschnitt für Abschnitt)
    if (work.parts && !work.loaded) {
      cover(town);
      for (const until = system.currentTick + 400; !work.loaded && system.currentTick < until;) yield;
    }
    if (work.down) {
      for (let i = site.n; i < work.total; i++) {
        const block = work.dimension.getBlock(work.at(i));
        if (block && work.needs(i)) block.setType(block.y < site.at[1] ? "minecraft:dirt" : "minecraft:air"), changed(work.dimension, block.location);
        work.finish(i);
        if (i % 40 === 39) yield;
      }
    } else {
      if (!work.clear) yield* work.survey();
      for (const at of work.clear ?? []) work.dimension.getBlock(at)?.setType("minecraft:air");
      work.clear = [];
      work.sweep();
      for (let i = site.n; i < work.total; i++) {
        if (work.needs(i)) work.apply(i, false);
        else work.finish(i);
        if (i % 40 === 39) yield;
      }
      for (const i of yield* work.review()) work.apply(i, false);
    }
    if (!work.more || !town.sites.includes(site)) break;
    work.next();
  }
  if (town.sites.includes(site)) wrapUp(work);
}

/** Stellt ein Haus ganz ohne Siedlung hin (die Herberge eines Dorfs); `false`: Es ist nicht geladen. Generator für `job`. */
export function* erect(dimension, b) {
  const site = { ...b, kind: "build", n: 0 }, work = new Work({ id: "dorf", dim: dimension.id, banner: b.at, people: [], buildings: [], sites: [site], rulers: [] }, site);
  yield* work.survey();
  if (!work.clear) return false;
  for (const at of work.clear) dimension.getBlock(at)?.setType("minecraft:air");
  for (let i = 0; i < work.total; i++) {
    if (work.needs(i)) work.apply(i, false);
    else work.finish(i);
    if (i % 40 === 39) yield;
  }
  for (const i of yield* work.review()) work.apply(i, false);
  return true;
}

/** Alles, was die Baumeister dieser Siedlung bei sich tragen: [Holz, Stein, Metall] */
export const carried = town => town.people.reduce((all, p) => (p.mat ? all.map((n, m) => n + p.mat[m]) : all), [0, 0, 0]);

/**
 * Was für den Rest einer Baustelle noch fehlt – über das hinaus, was im Lager liegt und getragen wird. Mehrere Baustellen bedienen sich der Reihe nach:
 * Was eine frühere noch braucht, zählt für die nächste nicht mehr. Worauf sie gerade wartet, steht auf jeden Fall dabei. `items`: kostbare Blöcke [[Kennung, Zahl]].
 */
export function lack(town, site) {
  const work = workOf(town, site), bags = carried(town), left = stock(town).map((n, m) => n + bags[m]), gone = new Map();
  for (const other of town.sites) {
    if (other === site) break;
    const first = workOf(town, other);
    if (first.down) continue;
    first.demand().forEach((n, m) => (left[m] = Math.max(0, left[m] - n)));
    for (const [id, n] of first.goods) gone.set(id, (gone.get(id) ?? 0) + n);
  }
  const missing = work.demand().map((n, m) => Math.max(site.wait === m ? 1 : 0, n - left[m]));
  missing.items = work.down ? [] : [...work.goods].map(([id, n]) => [id, n - Math.max(0, countItem(town, id) - (gone.get(id) ?? 0))]).filter(([, n]) => n > 0);
  return missing;
}
/** Kostbare Blöcke eines eigenen Plans (Glocke, Amboss, Golderz …): Der Baumeister braucht genau diesen Gegenstand aus dem Lager. */
export const lacksItem = (town, step) => !!step.item && countItem(town, step.item) < 1;
/** Was die erste Baustelle vom Lager noch braucht (das hebt der Schmied nicht auf, sondern lässt es liegen). */
export function spare(town, m) {
  const have = stock(town)[m];
  if (!town.sites.length) return have;
  return Math.max(0, have - Math.max(0, workOf(town, town.sites[0]).demand()[m] - carried(town)[m]));
}

export { sum };
