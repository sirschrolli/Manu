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
import { PUZZLE } from "./generated/puzzle.js";
import { trace } from "./load.js";
import { work } from "./pace.js";
import { CELL, cellPlaces, enter, entryAt, spin, STANDING, worldOf } from "./places.js";
import { DEEP } from "./layers.js";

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

/** Trägt ein Bauwerk des Generators ein. Gibt den Place zurück; undefined, wenn es schon eingetragen war. */
export function arrive(anchor) {
  const name = worldOf(anchor.dimension), found = readAnchor(anchor);
  anchor.setPermutation(BlockPermutation.resolve("minecraft:air"));
  if (!name || !found) return undefined;
  const { kind, variant, q, origin, cx, cz } = found, p = [origin.x, origin.y, origin.z], same = [...cellPlaces(name, cx, cz)].find(place => place.kind === kind);
  if (same?.standing) return undefined;
  // vorgemerkt, weil eine Karte oder ein Auftrag hierher weist: Was sich andere dazu gemerkt haben, bleibt. Steht im Feld schon etwas anderes (eine Burg des
  // Bauhofs), kommt es daneben.
  const { g, m, ...kept } = same?.entry ?? {}, own = DEEP.has(kind) ? "t" : "", extra = same ? (same.key.split("/")[1] ?? "") : own || !entryAt(name, cx, cz) ? own : "n";
  const place = enter(name, cx, cz, { ...kept, k: kind, v: variant, p, q, s: STANDING, f: 1 }, extra);
  if (!q) delete place.entry.q;
  trace("eingetragen", kind, variant, ...p, "gedreht", q);
  dress(place);
  emit("place_built", { place });
  return place;
}

block(ANCHOR, { onTick: event => void arrive(event.block) });
on("place_unfinished", ({ place }) => dress(place));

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
  for (const key of entry.f === 1 ? chunks.keys() : entry.f) {
    const { x, z, signs, corners, across } = chunks.get(key);
    try {
      if (hush) {
        const from = { x: Math.max(x * 16, box.x0 - RIM), y: y + hush[0], z: Math.max(z * 16, box.z0 - RIM) }, to = { x: Math.min(x * 16 + 15, box.x1 + RIM), y: y + hush[1], z: Math.min(z * 16 + 15, box.z1 + RIM) };
        dimension.fillBlocks(new BlockVolume(from, to), "minecraft:air", { blockFilter: HUSH });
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
  entry.f = rest.length ? rest : ["ecken"];
  if (!rest.length && !place.spec.corners) delete entry.f;
  place.save();
}
