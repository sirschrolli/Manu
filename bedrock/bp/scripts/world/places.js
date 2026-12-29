// Das Verzeichnis aller Bauwerke der Welt: was wo steht, wer schon dort war, wo Truhen, Tore und Bosse auf jemanden warten.
//
//   import { placeAt, placesNear, nearest, whenPlaced } from "../world/places.js";
//   placeAt(player.dimension, player.location)?.kind                       // „crypt“, wenn der Spieler gerade darin steht
//   placesNear(player.dimension, player.location, 500, "realm_castle")     // alle, die schon stehen, nächstes zuerst
//   const p = await nearest("volcano", player.dimension, player.location)  // das nächste – auch eins, das noch niemand gesehen hat
//   p.anchor("throne"), p.marks("keeper_stone"), p.dimension, p.x, p.y, p.z, p.box, p.info
//   p.data.besiegt = true; p.save();                                       // was ein Thema sich zu diesem Ort merken will
//
// Nachrichten (core/bus.js): place_entered { player, id, first, place }, person_placed { entity, place, occasion, details, high }, place_built { place }.
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { crashed, read, write } from "../core/store.js";
import { every, guard, report } from "../core/time.js";
import { standNear } from "../core/walk.js";
import { variants } from "./build.js";
import { SITES } from "./generated/sites.js";
import { footing } from "./ground.js";
import { doubts, recent } from "./recent.js";

export const CELL = 256;
/** So viele Felder je Seite liegen in einem Blatt des Verzeichnisses */
const LEAF = 16;
/** Name der Welt bei den Bauwerken -> Dimension */
export const WORLDS = { overworld: "minecraft:overworld", nether: "minecraft:nether", end: "minecraft:the_end", shadow: "kingdomsatwar:shadow_world",
  fae: "kingdomsatwar:fae_realm", void: "kingdomsatwar:the_void", abyss: "kingdomsatwar:the_abyss", urmeer: "kingdomsatwar:urmeer" };
const NAMES = Object.fromEntries(Object.entries(WORLDS).map(([name, id]) => [id, name]));
export const worldOf = dimension => NAMES[typeof dimension === "string" ? dimension : dimension.id];

const leaves = new Map();
const dirty = new Set();

function leaf(worldName, cx, cz) {
  const key = `kaw:orte/${worldName}/${Math.floor(cx / LEAF)},${Math.floor(cz / LEAF)}`;
  let found = leaves.get(key);
  if (!found) {
    // seen: je Feld ein Zeichen (0 = noch nie angesehen, 1 = von einer früheren Fassung erledigt, 2 = erledigt, 3 = wie 1, und auch sein Rand ist geprüft); places: die Bauwerke darin
    found = read(world, key, undefined) ?? { seen: "0".repeat(LEAF * LEAF), places: {} };
    found.key = key;
    found.x = Math.floor(cx / LEAF) * LEAF * CELL;
    found.z = Math.floor(cz / LEAF) * LEAF * CELL;
    leaves.set(key, found);
  }
  return found;
}
/** Alle Blätter einer Welt, auf denen etwas steht: die gespeicherten (einmal nachgesehen) und die neuen. */
const listed = new Set();
function* leavesOf(worldName) {
  const start = `kaw:orte/${worldName}/`;
  if (!listed.has(worldName)) {
    listed.add(worldName);
    for (const id of world.getDynamicPropertyIds()) {
      const [, x, z] = /^(-?\d+),(-?\d+)/.exec(id.startsWith(start) ? id.slice(start.length) : "") ?? [];
      if (x !== undefined) leaf(worldName, Number(x) * LEAF, Number(z) * LEAF);
    }
  }
  for (const [key, l] of leaves) if (key.startsWith(start)) yield l;
}
const slot = (cx, cz) => (((cx % LEAF) + LEAF) % LEAF) * LEAF + (((cz % LEAF) + LEAF) % LEAF);

/** Je Feld ein Zeichen: 0 = noch nie angesehen, 1 = von einer früheren Fassung erledigt (in diesem Land steht nichts vom Weltgenerator, oder anderes), 2 = erledigt */
export const isSettled = (worldName, cx, cz) => leaf(worldName, cx, cz).seen[slot(cx, cz)] !== "0";
/** Hier hat schon eine frühere Fassung nachgesehen: Das Land stammt von damals – jedenfalls dort, wo damals jemand war */
export const isOldLand = (worldName, cx, cz) => "13".includes(leaf(worldName, cx, cz).seen[slot(cx, cz)]);
/** Ob der Weltgenerator im neuen Teil so eines Felds ein angeschnittenes Bauwerk hinterlassen hat, ist noch offen (yard.js). `closeRim`: nachgesehen. */
export const hasOpenRim = (worldName, cx, cz) => leaf(worldName, cx, cz).seen[slot(cx, cz)] === "1";
export function closeRim(worldName, cx, cz) {
  const l = leaf(worldName, cx, cz), i = slot(cx, cz);
  if (l.seen[i] !== "1") return;
  l.seen = l.seen.slice(0, i) + "3" + l.seen.slice(i + 1);
  dirty.add(l);
}

/** Zählt, wie oft sich geändert hat, was als altes Land gilt (beim Laden der Welt; wer sich Antworten merkt, fragt danach) */
export let ageing = 0;
/** Der Weltgenerator setzt ab jetzt anderes als bisher (era.js): Alles schon Erledigte gilt als altes Land, und sein Rand wird noch einmal geprüft. */
export function reopen(worldName, edition) {
  ageing++;
  for (const l of leavesOf(worldName)) {
    l.seen = l.seen.replace(/[23]/g, "1");
    // `o`: Was dort noch nicht ganz geladen war, endet vielleicht am neuen Land. `t`: Und auch einem Bauwerk, das schon ganz dastand, kann ein Stück fehlen – Chunks, in denen sich
    // seit ihrer Entstehung nichts geändert hat, sichert das Spiel oft nicht, sie entstehen dann neu (anchors.js sieht beides nach)
    for (const [key, entry] of Object.entries(l.places)) {
      // (wo etwas steht, ist das Land alt, auch wenn der Bauhof über dieses Feld noch nicht nachgedacht hatte – und was die frühere Tabelle versprochen hat, hält sein Feld)
      if (entry.s >= STANDING || entry.g) grow(l, key);
      if (entry.s < STANDING) continue;
      if (entry.f && entry.f[0] !== "ecken") entry.o = 1;
      entry.t = 1;
      entry.e ??= edition;            // (stand schon, als diese Lostabelle galt: Jemand kennt es)
    }
    dirty.add(l);
  }
  saveAll();
}

/** Dieses Feld gilt als altes Land */
function grow(l, key) {
  const i = slot(...key.split("/")[0].split(",").map(Number));
  if (l.seen[i] === "0") l.seen = l.seen.slice(0, i) + "1" + l.seen.slice(i + 1);
}
/** Dasselbe für Welten, die schon mit 1.0.6 liefen: Dort hielt Versprochenes sein Feld noch nicht frei (era.js) */
export function reservePromised(worldName) {
  ageing++;
  for (const l of leavesOf(worldName)) for (const [key, entry] of Object.entries(l.places)) {
    if (entry.s >= STANDING || !entry.g) continue;
    grow(l, key);
    dirty.add(l);
  }
}

/** Nur für Proben: So sieht ein Feld aus, in dem eine ältere Fassung schon war */
export function pretend(worldName, cx, cz, state) {
  const l = leaf(worldName, cx, cz), i = slot(cx, cz);
  l.seen = l.seen.slice(0, i) + state + l.seen.slice(i + 1);
  ageing++;
}
export function settle(worldName, cx, cz) {
  const l = leaf(worldName, cx, cz), i = slot(cx, cz);
  if (l.seen[i] !== "0") return;
  l.seen = l.seen.slice(0, i) + "2" + l.seen.slice(i + 1);
  dirty.add(l);
}

/** Zustände eines Eintrags: 0 = vorgemerkt (steht noch nicht), 1 = wird gebaut, 2 = steht, 3 = die Bewohner sind da */
export const PLANNED = 0, BUILDING = 1, STANDING = 2, PEOPLED = 3;

/** Dreht eine Stelle des Musters um den Ursprung, q Vierteldrehungen im Uhrzeigersinn */
export const spin = (x, z, q) => (q === 1 ? [-z, x] : q === 2 ? [-x, -z] : q === 3 ? [z, -x] : [x, z]);

/** Ein Bauwerk der Welt. */
export class Place {
  constructor(worldName, key, entry) {
    this.world = worldName;
    this.key = key;
    this.entry = entry;
  }
  get id() {
    return `${this.world}/${this.key}`;
  }
  get kind() {
    return this.entry.k;
  }
  /** Die Spielart: Kasten, Kacheln, Bewohner, Anker, Angaben aus Java */
  get spec() {
    return variants(this.entry.k)[this.entry.v ?? 0];
  }
  get info() {
    return this.spec?.info ?? {};
  }
  get x() {
    return this.entry.p[0];
  }
  get y() {
    return this.entry.p[1];
  }
  get z() {
    return this.entry.p[2];
  }
  get dimension() {
    return world.getDimension(WORLDS[this.world]);
  }
  get standing() {
    return this.entry.s >= STANDING;
  }
  /** Was sich andere Themen zu diesem Ort merken (danach `save()`). */
  get data() {
    return (this.entry.d ??= {});
  }
  save() {
    const [cx, cz] = this.key.split("/")[0].split(",").map(Number);
    dirty.add(leaf(this.world, cx, cz));
  }
  /** Um wie viele Vierteldrehungen (im Uhrzeigersinn, um den Ursprung) das Bauwerk gegen sein Muster gedreht ist: Der Weltgenerator dreht, das Script nie. */
  get turn() {
    return this.entry.q ?? 0;
  }
  /** Der ganze Kasten in Weltkoordinaten: { x0, y0, z0, x1, y1, z1 } */
  get box() {
    // (oft gefragt, darum aus dem, was offen in der Tabelle steht: Die Bauteile eines Dorfes müssen dafür nicht ausgepackt werden)
    const { spec } = this, lifts = this.entry.h ?? [], levels = spec.levels ?? (spec.parts ?? [spec]).flatMap(p => [p.box[1], p.box[4]]);
    const [x0, , z0, x1, , z1] = spec.box ?? spec.whole ?? [0, 1, 2, 3, 4, 5].map(i => Math[i < 3 ? "min" : "max"](...spec.parts.map(p => p.box[i])));
    let low = Infinity, high = -Infinity;
    for (let n = 0; n < levels.length; n += 2) {
      low = Math.min(low, levels[n] + raised(lifts[n / 2]));
      high = Math.max(high, levels[n + 1] + raised(lifts[n / 2]));
    }
    const [ax, az] = spin(x0, z0, this.turn), [bx, bz] = spin(x1, z1, this.turn);
    return { x0: this.x + Math.min(ax, bx), y0: this.y + low, z0: this.z + Math.min(az, bz), x1: this.x + Math.max(ax, bx), y1: this.y + high, z1: this.z + Math.max(az, bz) };
  }
  /** Wo ein Block des Musters in der Welt steht */
  at([a, b, c], lift = 0) {
    const [x, z] = spin(a, c, this.turn);
    return { x: this.x + x, y: this.y + b + lift, z: this.z + z };
  }
  /** Dasselbe für eine Stelle auf Bruchteilen von Blöcken (Bewohner): Gedreht wird um die Mitte des Ursprungsblocks. */
  spot([a, b, c], lift = 0) {
    const [x, z] = spin(a - 0.5, c - 0.5, this.turn);
    return { x: this.x + x + 0.5, y: this.y + b + lift, z: this.z + z + 0.5 };
  }
  /** Ein benannter Anker aus Java („throne“, „treasury“ …). */
  anchor(name) {
    const found = this.spec.anchors?.[name];
    return found && this.at(found);
  }
  /** Alle Stellen, an denen ein bestimmter Block der Mod steht („keeper_stone“, „dungeon_gate“ …); ohne Namen: alle samt Namen. */
  marks(name) {
    const out = [];
    (this.spec.parts ?? [this.spec]).forEach((part, i) => {
      for (const [block, a, b, c] of part.marks ?? []) if (!name || block === name) out.push({ block, ...this.at([a, b, c], raised(this.entry.h?.[i])) });
    });
    return out;
  }
  /** Die vollen Truhen, aus denen eine Mimik werden könnte: { x, y, z, loot } (mobs/beasts/lairs.js); in Dörfern, Burgen und Horten sind das keine. */
  chests() {
    return (this.spec.parts ?? [this.spec]).flatMap((part, i) => (part.chests ?? []).map(([a, b, c, loot]) => ({ ...this.at([a, b, c], raised(this.entry.h?.[i])), loot })));
  }
  /** Um wie viel der i-te Teil eines Dorfs höher steht als im Muster */
  lifted(i) {
    return raised(this.entry.h?.[i]);
  }
  /** Um wie viel das Haus höher steht, zu dem eine Stelle des Musters gehört; draußen: der Platz oder der Weg. */
  lift([a, , c]) {
    const lifts = this.entry.h, { parts } = this.spec;
    if (!lifts) return 0;
    const on = (p, rim) => a >= p.box[0] - rim && a <= p.box[3] + rim && c >= p.box[2] - rim && c <= p.box[5] + rim;
    const house = parts.findIndex(p => p.floor !== undefined && on(p, 1));
    return raised(lifts[house < 0 ? parts.findIndex(p => p.floor === undefined && on(p, 0)) : house]);
  }
  /** Alle Bewohner mit Ort in der Welt: { id, x, y, z, occasion, details } – Orte in den Einzelheiten (Bett, Arbeit, Tür) ebenso. */
  people() {
    const out = [];
    (this.spec.parts ?? [this.spec]).forEach((part, i) => {
      for (const [j, [id, a, b, c, occasion, details]] of (part.people ?? []).entries()) {
        const lift = raised(this.entry.h?.[i], j), moved = {}, own = v => part.floor === undefined && Math.hypot(v[0] + 0.5 - a, v[2] + 0.5 - c) < 1;
        for (const [k, v] of Object.entries(details ?? {})) moved[k] = Array.isArray(v) && v.length === 3 && v.every(n => typeof n === "number") ? this.at(v, own(v) ? lift : this.lift(v)) : v;
        if (this.turn && moved.yaw !== undefined) moved.yaw = (moved.yaw + 90 * this.turn) % 360;
        // (`high`: oben auf einem Turm oder Wehrgang)
        out.push({ id, ...this.spot([a, b, c], lift), occasion, details: moved, high: b >= 6 });
      }
    });
    return out;
  }
  distance(location) {
    return Math.hypot(this.x - location.x, this.z - location.z);
  }
}

/** Wie viel höher ein Teil eines Dorfs steht als im Muster. Wege, Plätze und Mauern liegen Säule für Säule auf dem Land: Dort hat jeder, der daraufsteht, seine
 *  eigene Höhe ([für den ersten, für den zweiten …]), und die erste gilt für alles andere. */
const raised = (h, person = 0) => (Array.isArray(h) ? h[person] ?? h[0] : h) ?? 0;

const cellOf = v => Math.floor(v / CELL);

/** Trägt ein Bauwerk ein; `extra`: ein zweites im selben Feld („t“ = tief im Fels, „w“ = Wachturm, „n“ = vom Weltgenerator, „b“ = vom Bauhof neben einem anderen). */
export function enter(worldName, cx, cz, entry, extra = "") {
  const l = leaf(worldName, cx, cz), key = `${cx},${cz}${extra && "/" + extra}`;
  l.places[key] = entry;
  dirty.add(l);
  return new Place(worldName, key, entry);
}
export function strike(worldName, cx, cz, extra = "") {
  const l = leaf(worldName, cx, cz);
  delete l.places[`${cx},${cz}${extra && "/" + extra}`];
  dirty.add(l);
}
export function entryAt(worldName, cx, cz, extra = "") {
  const key = `${cx},${cz}${extra && "/" + extra}`, entry = leaf(worldName, cx, cz).places[key];
  return entry && new Place(worldName, key, entry);
}
/** Alles, was in einem Feld steht oder vorgemerkt ist */
export function* cellPlaces(worldName, cx, cz) {
  for (const extra of ["", "t", "w", "n", "b"]) {
    const found = entryAt(worldName, cx, cz, extra);
    if (found) yield found;
  }
}

/** Das Bauwerk, in dem dieser Ort liegt (mit etwas Rand). */
export function placeAt(dimension, { x, y, z }, margin = 4) {
  const name = worldOf(dimension);
  if (!name) return undefined;
  // Was der Weltgenerator setzt, sitzt nah an der Ecke seines Feldes und reicht bis zu 78 Blöcke darüber hinaus; Wachtürme stehen genau darauf
  for (const cx of new Set([cellOf(x - 80), cellOf(x + 80)])) {
    for (const cz of new Set([cellOf(z - 80), cellOf(z + 80)])) {
      for (const place of cellPlaces(name, cx, cz)) {
        if (!place.standing) continue;
        const b = place.box;
        if (x >= b.x0 - margin && x <= b.x1 + 1 + margin && z >= b.z0 - margin && z <= b.z1 + 1 + margin && y >= b.y0 - margin && y <= b.y1 + 1 + margin) return place;
      }
    }
  }
  return undefined;
}

/** Alle Bauwerke (einer Art), die im Umkreis schon stehen – das nächste zuerst. `planned`: auch vorgemerkte. */
export function placesNear(dimension, location, radius = 1000, kind, planned = false) {
  const name = worldOf(dimension), out = [];
  if (!name) return out;
  const wide = LEAF * CELL, near = (at, from) => at > from - wide - radius && at < from + radius;
  for (const l of leavesOf(name)) {
    if (!near(l.x, location.x) || !near(l.z, location.z)) continue;
    for (const [key, entry] of Object.entries(l.places)) {
      if (kind && entry.k !== kind) continue;
      const place = new Place(name, key, entry);
      if ((planned || place.standing) && place.distance(location) <= radius) out.push(place);
    }
  }
  return out.sort((a, b) => a.distance(location) - b.distance(location));
}

/** Merkt sich, wohin etwas Vorgemerktes aus diesem Feld (und Fach) gezogen ist: Karten und Wegweiser folgen ihm. */
export function forward(worldName, cx, cz, place, extra = "") {
  const l = leaf(worldName, cx, cz);
  (l.moved ??= {})[`${cx},${cz}${extra && "/" + extra}`] = place.key;
  dirty.add(l);
  return place;
}
/** Ein Ort nach seiner Kennung (`place.id`), auch wenn er inzwischen umziehen musste. */
export function placeById(id) {
  let [worldName, key, extra] = id.split("/");
  for (let i = 0; i < 12; i++) {
    const [cx, cz] = key.split(",").map(Number), found = entryAt(worldName, cx, cz, extra), next = leaf(worldName, cx, cz).moved?.[extra ? `${key}/${extra}` : key];
    if (found || !next) return found;
    [key, extra] = next.split("/");
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------------ Betreten und Bewohner
const inside = new Map();

/** Wege, Plätze, Stege und Mauern eines Dorfs liegen Säule für Säule auf dem Land. Wer dort steht, bekommt den nächsten Platz zum Stehen über oder unter dem
 *  geplanten (und was er sich in derselben Säule merkt, ebenso), ein Boot kommt aufs Wasser. */
function seated(place, { id, x, y, z, details }) {
  const at = { x, y, z }, { dimension } = place;
  if (id === "minecraft:boat") {
    const top = footing(dimension, { x, y: y + 12, z }, 24);
    return { at: top?.isLiquid ? { x, y: top.y + 0.9, z } : at, details };
  }
  const free = standNear(dimension, at, { to: 1, up: 8, down: 8 });
  if (!free) return { at, details };
  const shift = Math.floor(free.y + 0.01) - Math.floor(y + 0.01), beside = v => v && typeof v === "object" && Math.hypot(v.x + 0.5 - x, v.z + 0.5 - z) < 1.5;
  return { at: free, details: Object.fromEntries(Object.entries(details).map(([k, v]) => [k, shift && beside(v) ? { ...v, y: v.y + shift } : v])) };
}

/** Nach einem Absturz: Wer ist schon da, obwohl der Ort es nicht mehr weiß? (Wesen sichert das Spiel für sich: Sonst stünde jede Wache doppelt auf ihrem Posten, auch ihr Herr.)
 *  Die Nummern der Bewohner, die es gibt; undefined: Das Land ist eben erst geladen, seine Wesen kommen noch. */
const arriving = new Map(), SETTLE = 60, NUMBER = "kaw:nummer";
function census(place) {
  const now = system.currentTick, before = arriving.get(place.id), since = now - (before?.last ?? -99) < 60 ? before.since : now, { x0, y0, z0, x1, y1, z1 } = place.box, rim = 24;
  arriving.set(place.id, { since, last: now });
  if (now - since < SETTLE) return undefined;
  const area = { location: { x: x0 - rim, y: y0 - rim, z: z0 - rim }, volume: { x: x1 - x0 + 2 * rim, y: y1 - y0 + 2 * rim, z: z1 - z0 + 2 * rim } };
  return new Set(place.dimension.getEntities(area).filter(e => e.getDynamicProperty("kaw:place") === place.id).map(e => e.getDynamicProperty(NUMBER)));
}

/** Nimmt ein anderer den Platz eines Bewohners ein (eine andere Truppe auf demselben Posten), zählt er als derselbe – sonst zöge der alte nach einem Absturz noch einmal ein. */
export function stepsIn(old, fresh) {
  for (const key of ["kaw:place", NUMBER]) fresh.setDynamicProperty(key, old.getDynamicProperty(key));
}

/** Setzt die Bewohner eines Bauwerks (einmal; was in ungeladenen Chunks steht, kommt beim nächsten Mal). */
function populate(place) {
  // (fehlt ihm noch ein Stück, zieht vorerst niemand ein – anchors.js; und nirgends, wo noch nicht nachgesehen ist)
  const raw = place.entry.f, bare = ({ x, z }) => raw && (raw === 1 || raw.includes(`${Math.floor(x) >> 4},${Math.floor(z) >> 4}`));
  if (place.entry.c?.length) return;
  const people = place.people(), done = place.entry.n ?? 0, outside = (place.spec.parts ?? []).flatMap(part => (part.people ?? []).map(() => part.floor === undefined));
  const there = crashed() ? census(place) : new Set();
  if (!there) return;
  let i = done;
  for (; i < people.length && !bare(people[i]); i++) {
    const { id, occasion, high } = people[i];
    if (there.has(i)) continue;
    try {
      const { at, details } = outside[i] ? seated(place, people[i]) : { at: people[i], details: people[i].details };
      const entity = place.dimension.spawnEntity(id, { x: at.x, y: at.y + 0.05, z: at.z }, { initialPersistence: true, initialRotation: details.yaw ?? 0 });
      entity.setDynamicProperty("kaw:place", place.id);
      entity.setDynamicProperty(NUMBER, i);
      emit("person_placed", { entity, place, occasion, details, high });
    } catch (error) {
      if (String(error).includes("Unloaded") || String(error).includes("unloaded")) break;
      report(`Bewohner ${id}`, error);
    }
  }
  if (i === done && i < people.length) return;
  place.entry.n = i;
  if (i >= people.length) {
    place.entry.s = PEOPLED;
    delete place.entry.n;
    arriving.delete(place.id);
    recent(`leute/${place.id}`);
  }
  place.save();
}
/** Nach einem Absturz: Wo eben erst jemand eingezogen war, fehlen vielleicht alle – oder nur einige. Es wird noch einmal gezählt, und wer fehlt, kommt (`populate`). Was eben erst gebaut
 *  war, sieht nach, wer es gebaut hat: der Bauhof (yard.js), die eigenen Welten (worlds/sites.js). */
world.afterEvents.worldLoad.subscribe(guard("Orte nach einem Absturz", () => {
  for (const id of doubts("leute/")) {
    const place = placeById(id);
    if (place?.entry.s !== PEOPLED) continue;
    place.entry.s = STANDING;
    place.save();
  }
  for (const id of doubts("ort/")) {
    const place = placeById(id);
    if (!place?.standing) continue;
    place.entry.a = 1;
    place.save();
  }
}));

export function watch() {
  for (const player of everyone()) {
    const name = worldOf(player.dimension);
    if (!name) continue;
    const { x, y, z } = player.location;
    for (let cx = cellOf(x - 128); cx <= cellOf(x + 128); cx++) {
      for (let cz = cellOf(z - 128); cz <= cellOf(z + 128); cz++) {
        for (const place of cellPlaces(name, cx, cz)) {
          if (place.entry.f || place.entry.t) emit("place_unfinished", { place });      // (anchors.js zieht nach, was beim Eintragen noch nicht geladen war)
          if (place.entry.s !== STANDING) continue;
          const b = place.box;
          if (Math.max(b.x0 - x, x - b.x1, b.z0 - z, z - b.z1) < 48) populate(place);
        }
      }
    }
    const here = placeAt(player.dimension, { x, y, z }), before = inside.get(player.id);
    if (here?.id === before) continue;
    if (!here) {
      inside.delete(player.id);
      continue;
    }
    inside.set(player.id, here.id);
    const visitors = (here.entry.w ??= []), first = !visitors.includes(player.name);
    if (first) {
      visitors.push(player.name);
      here.save();
    }
    emit("place_entered", { player, id: here.kind, first, place: here });
  }
}
/** Das Bauwerk, in dem ein Spieler gerade ist. */
export const placeOf = player => {
  const id = inside.get(player.id);
  return id && placeById(id);
};

world.afterEvents.worldLoad.subscribe(() => every(20, watch, "Orte"));
world.afterEvents.playerLeave.subscribe(event => inside.delete(event.playerId));

function saveAll() {
  for (const l of dirty) {
    const { key, seen, places, moved } = l;
    write(world, key, { seen, places, moved });
  }
  dirty.clear();
}
every(100, saveAll, "Orte sichern");
system.beforeEvents.shutdown.subscribe(saveAll);
export { saveAll, SITES };
