// Der Anker: In jedem Bauwerk, das der Weltgenerator setzt (tools/kaw/puzzle.py), steckt ein unsichtbarer Block. Kommt jemand in die Nähe, tickt er, und das
// Script erfährt, was da steht: Der Ort kommt ins Verzeichnis (places.js), Bewohner, Karten und Aufträge finden ihn wie jeden anderen, und der Anker ist fort.
//
//   dress(place)     holt nach, was der Generator nicht kann: Texte auf Schilder, handgelegte Treppenecken, quer stehende Tore – und nimmt die unsichtbaren
//                    Platzhalter fort, die in Höfen und Gängen verhindern, dass dort Bäume wachsen
import { BlockPermutation, BlockVolume } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { block } from "../core/components.js";
import { report } from "../core/time.js";
import { cornerAt, label } from "./build.js";
import { hasOldLand, isFresh } from "./era.js";
import { hollowed } from "./cellars.js";
import { isSoft } from "./ground.js";
import { PUZZLE } from "./generated/puzzle.js";
import { trace } from "./load.js";
import { work } from "./pace.js";
import { CELL, cellPlaces, enter, entryAt, spin, STANDING, worldOf } from "./places.js";
import { DEEP } from "./layers.js";
import { marksOf, missing, stands } from "./torn.js";

export const ANCHOR = "kingdomsatwar:site_anchor";
const QUARTERS = { north: 0, east: 1, south: 2, west: 3 };

/** Was ein Anker sagt: { kind, variant, q, origin, cx, cz } – der Ursprung des Bauwerks und sein Feld */
export function readAnchor({ x, y, z, permutation: p }) {
  const number = p.getState("kaw:a") + 16 * p.getState("kaw:b") + 256 * p.getState("kaw:c"), found = PUZZLE.anchors[number];
  if (!found) return undefined;
  const [kind, variant, ax, ay, az, mx, mz] = found, q = QUARTERS[p.getState("minecraft:cardinal_direction")] ?? 0;
  const [dx, dz] = spin(ax, az, q), [px, pz] = spin(mx, mz, q), origin = { x: x - dx, y: y - ay, z: z - dz };
  // (die Säule, um die sich das Bauwerk dreht, steht auf der Ecke des Chunks, den der Generator gewürfelt hat: Sie gehört sicher in das Feld)
  return { kind, variant, q, origin, cx: Math.floor((origin.x + px) / CELL), cz: Math.floor((origin.z + pz) / CELL) };
}

/** Ein Anker meldet sich. Gibt den Place zurück; undefined, wenn er schon eingetragen war. */
export function arrive(anchor) {
  const name = worldOf(anchor.dimension), found = readAnchor(anchor);
  anchor.setPermutation(BlockPermutation.resolve("minecraft:air"));
  return name && found ? register(name, found) : undefined;
}
/** Trägt ein Bauwerk des Generators ein: { kind, variant, q, origin, cx, cz }. */
export function register(name, { kind, variant, q, origin, cx, cz }) {
  const p = [origin.x, origin.y, origin.z], all = [...cellPlaces(name, cx, cz)];
  const same = all.find(place => place.kind === kind && (!place.standing || ((place.entry.v ?? 0) === variant && Math.hypot(place.x - p[0], place.z - p[2]) < 12)));
  if (same?.standing) return undefined;
  // vorgemerkt, weil eine Karte oder ein Auftrag hierher weist: Was sich andere dazu gemerkt haben, bleibt. Steht im Feld schon etwas anderes (eine Burg des
  // Bauhofs, ein Bauwerk aus einer älteren Fassung), kommt es in ein freies Fach daneben.
  const { g, m, ...kept } = same?.entry ?? {}, slots = [DEEP.has(kind) ? "t" : "", "n", "b"];
  const extra = same ? (same.key.split("/")[1] ?? "") : slots.find(slot => !entryAt(name, cx, cz, slot)) ?? "n";
  // (`o`: in einer Welt mit älterem Land wird nachgesehen, ob es ganz ist)
  const place = enter(name, cx, cz, { ...kept, k: kind, v: variant, p, q, s: STANDING, f: 1, ...(hasOldLand() && { o: 1 }) }, extra);
  if (!q) delete place.entry.q;
  trace("eingetragen", kind, variant, ...p, "gedreht", q);
  dress(place);
  emit("place_built", { place });
  return place;
}

block(ANCHOR, { onTick: event => void arrive(event.block) });
on("place_unfinished", ({ place }) => (place.entry.f ? dress(place) : prove(place)));

const numbers = new Map(Object.entries(PUZZLE.anchors).map(([number, [kind, variant]]) => [`${kind}/${variant}`, number]));
/** Quer stehende Blöcke mit eigenen Zuständen (Gitter, Pendel) dreht der Generator nicht mit; false: dort ist noch nichts geladen. */
function straighten(dimension, at) {
  const found = dimension.getBlock(at), axis = found?.permutation.getState("kaw:axis");
  if (axis) found.setPermutation(found.permutation.withState("kaw:axis", axis === "x" ? "z" : "x"));
  return Boolean(found);
}

/** So weit außerhalb des Kastens liegen noch Platzhalter (tools/kaw/puzzle.py: RIM) */
const RIM = 3;
const HUSH = { includeTypes: ["kingdomsatwar:site_hush"] }, busy = new Set(), chunkOf = ({ x, z }) => `${x >> 4},${z >> 4}`;
/** Was in jedem Chunk eines Bauwerks nachzuholen ist: Schlüssel -> { signs, corners, across } */
function duties({ spec, turn, entry, box, ...place }, at) {
  const out = new Map(), number = numbers.get(`${entry.k}/${entry.v ?? 0}`), of = where => out.get(chunkOf(where)), corners = spec.corners ?? [], across = turn % 2 ? PUZZLE.across[number] ?? [] : [];
  for (let x = (box.x0 - RIM) >> 4; x <= (box.x1 + RIM) >> 4; x++) for (let z = (box.z0 - RIM) >> 4; z <= (box.z1 + RIM) >> 4; z++) out.set(`${x},${z}`, { x, z, signs: [], corners: [], across: [] });
  for (const sign of spec.signs ?? []) of(at(sign))?.signs.push([sign, at(sign)]);
  for (let i = 0; i < corners.length; i += 4) of(at(corners.slice(i, i + 3)))?.corners.push([at(corners.slice(i, i + 3)), corners[i + 3]]);
  for (let i = 0; i < across.length; i += 3) of(at(across.slice(i, i + 3)))?.across.push(at(across.slice(i, i + 3)));
  return { chunks: out, hush: PUZZLE.hush[number] };
}

/** Gilt als weich, gehört aber zum Bauwerk: Bäume, Hecken, Ranken, Teppiche */
const GROWN = /leaves|_log$|_wood$|_stem$|_hyphae$|_roots$|_block$|_cap$|vine|(?<!moss)_carpet$|_coral|_fan$|_sapling$|_nest$/;
/** Woran man jedes Bauwerk erkennt, das noch nicht ganz geladen war (torn.js) */
const marked = new Map();
/** (nicht nur nach dem Fach im Verzeichnis: Dort kann nacheinander zweierlei stehen, borders.js) */
const nameOf = ({ id, entry }) => `${id} ${entry.k}/${entry.v ?? 0} ${entry.p}`;
/** Steht das Bauwerk in diesem Chunk? Am Rand des alten Landes fehlt es dort vielleicht: Das merkt sich `entry.c`, und der Bauhof baut es nach (yard.js). `undefined`:
 *  noch nicht geladen */
function whole({ entry, dimension }, key, marks) {
  if (!marks?.has(key)) return true;
  const share = stands(dimension, marks.get(key));
  if (share === undefined) return undefined;
  if (missing(share, marks.get(key)) && !entry.c?.includes(key)) (entry.c ??= []).push(key);
  return true;
}

/** Nach einem Wechsel der Lostabelle (places.js: `reopen`): Ein Bauwerk, das schon ganz dastand, verliert die Chunks, die das Spiel nie gesichert hat und jetzt neu erzeugt. Was in
 *  solchen fehlt, merkt sich `entry.c`. (Was ein Spieler abgebaut hat, liegt in altem Land und bleibt, wie es ist.) `entry.t`: 1 = noch jeden Chunk, sonst die übrigen; `entry.u`: Es fehlt der Keller */
function prove(place) {
  const { entry, dimension, box, spec } = place;
  if (busy.has(place.id)) return;
  busy.add(place.id);
  work((function* () {
    const own = numbers.has(`${entry.k}/${entry.v ?? 0}`) && !spec.parts, rest = [];
    let keys = own ? entry.t : [], marks;
    if (keys === 1) {
      keys = [];
      for (let x = box.x0 >> 4; x <= box.x1 >> 4; x++) for (let z = box.z0 >> 4; z <= box.z1 >> 4; z++) keys.push(`${x},${z}`);
    }
    for (const key of keys) {
      const fresh = isFresh(dimension, ...key.split(",").map(Number));
      if (fresh === undefined) rest.push(key);
      if (!fresh) continue;
      marks ??= yield* marksOf(place);
      if (marks.has(key) && !entry.c?.includes(key) && missing(stands(dimension, marks.get(key)) ?? 0, marks.get(key))) (entry.c ??= []).push(key);
      yield;
    }
    if (rest.length === keys.length && Array.isArray(entry.t)) return;
    // (erst nachsehen, dann abhaken: Hielte der Server dazwischen an, wüsste es sonst niemand mehr)
    if (!rest.length && own && !entry.c && (yield* hollowed(place))) entry.u = 1;
    if (rest.length) entry.t = rest;
    else delete entry.t;
    if (entry.c) trace("angeschnitten", place.kind, place.x, place.z, "neu entstanden sind", entry.c.length, "Chunks");
    if (entry.u) trace("ohne Keller", place.kind, place.x, place.z);
    place.save();
  })(), "Bauwerk nachsehen").finally(() => busy.delete(place.id));
}

/** Holt nach, was der Generator nicht kann, Chunk für Chunk. Was noch nicht geladen ist, kommt beim nächsten Blick an die Reihe (places.js: `place_unfinished`).
 *  `entry.f` merkt sich, was fehlt: 1 = alles, sonst die Schlüssel der Chunks; „ecken“: noch einmal alle Treppen, denn eine rührt an der nächsten. */
export function dress(place) {
  if (!place.entry.f || busy.has(place.id)) return;
  busy.add(place.id);
  work(finishing(place), "Bauwerk nachziehen").finally(() => busy.delete(place.id));
}
function* finishing(place) {
  const { entry, dimension, box, y } = place, { chunks, hush } = duties({ spec: place.spec, turn: place.turn, entry, box }, where => place.at(where)), rest = [];
  if (entry.f[0] === "ecken") {
    for (const { corners } of chunks.values()) {
      for (const [at, number] of corners) if (!cornerAt(dimension, at, number)) return;
      yield;
    }
    delete entry.f;
    return place.save();
  }
  // (die Stellen auszusuchen kostet einige Millisekunden: Solange noch nicht alles geladen war, bleiben sie im Gedächtnis)
  const marks = entry.o && !place.spec.parts ? marked.get(nameOf(place)) ?? (yield* marksOf(place)) : undefined;
  if (marks) marked.set(nameOf(place), marks);
  for (const key of entry.f === 1 ? chunks.keys() : entry.f) {
    // (macht eine spätere Fassung ein Bauwerk kleiner, gehört ein gemerkter Chunk vielleicht nicht mehr dazu)
    if (!chunks.has(key)) continue;
    const { x, z, signs, corners, across } = chunks.get(key);
    try {
      if (!whole(place, key, marks)) {
        rest.push(key);
        continue;
      }
      if (hush) {
        const from = { x: Math.max(x * 16, box.x0 - RIM), y: y + hush[0], z: Math.max(z * 16, box.z0 - RIM) }, to = { x: Math.min(x * 16 + 15, box.x1 + RIM), y: y + hush[1], z: Math.min(z * 16 + 15, box.z1 + RIM) };
        const area = new BlockVolume(from, to);
        // Was der Generator obenauf gestreut hat (Laub, Gras), verlöre den Halt und fiele als Gegenstand herunter: Es weicht zuerst
        for (const at of dimension.getBlocks(area, HUSH, true).getBlockLocationIterator()) {
          const above = dimension.getBlock({ x: at.x, y: at.y + 1, z: at.z });
          if (above && !above.isAir && !HUSH.includeTypes.includes(above.typeId) && isSoft(above.typeId) && !GROWN.test(above.typeId)) above.setType("minecraft:air");
        }
        dimension.fillBlocks(area, "minecraft:air", { blockFilter: HUSH });
      }
      // (gedreht wird zuletzt und nur, wenn alles geladen ist: zweimal gedreht wäre wieder falsch)
      const all = signs.every(([sign, at]) => label(sign, dimension, at)) && corners.every(([at, number]) => cornerAt(dimension, at, number)) && across.every(at => dimension.getBlock(at));
      if (!all) rest.push(key);
      else for (const at of across) straighten(dimension, at);
    } catch (error) {
      if (!/nloaded/.test(String(error))) report("Bauwerk nachziehen", error);
      else rest.push(key);
    }
    yield;
  }
  if (!rest.length) {
    marked.delete(nameOf(place));
    delete entry.o;
    // (fehlt nur, was unter der Erde liegt, ist es nicht angeschnitten: cellars.js)
    if (entry.c && marks && (yield* hollowed(place))) {
      delete entry.c;
      entry.u = 1;
      trace("ohne Keller", place.kind, place.x, place.z);
    }
    if (entry.c) trace("angeschnitten", place.kind, place.x, place.z, "es fehlt in", entry.c.length, "von", marks?.size ?? "?", "Chunks");
  }
  entry.f = rest.length ? rest : ["ecken"];
  if (!rest.length && !place.spec.corners) delete entry.f;
  place.save();
}
