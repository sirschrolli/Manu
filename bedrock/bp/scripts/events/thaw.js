// Tauwetter (season/Thaw der Java-Mod): Ist der Winter vorbei, verschwinden Schnee und Eis überall um die Spieler, wo die Landschaft die Jahreszeiten spürt
// und es gerade warm genug ist.
//   – Was schon geladen ist, wenn es warm wird, taut nach und nach: Jedes Stück Land (16 × 16) kommt alle zwanzig Sekunden an die Reihe, und jedes Mal schmilzt
//     hier und da eine Schicht Schnee oder ein Stück Eis. Nach etwa zehn Minuten ist alles fort.
//   – Land, das erst geladen wird, wenn es schon warm ist, ist gleich ganz frei – auch dort ist die Zeit ja vergangen. So verschwinden auch die Reste alter Winter
//     in bestehenden Welten.
// Geschmolzen wird nur, was obenauf liegt (auch unter Laub): Schneeschichten und gewöhnliches Eis, nie Schneeblöcke, Packeis oder Blaueis. Auf den Bergen und in
// kalten Ländern bleibt es zu kalt. Eis, das frei steht oder ein Dach ist, ist gebaut und nicht gefroren: Es bleibt (sonst liefe dort Wasser aus).
//
// (Gemessen auf 1.26.71: Einen ganzen Chunk nach Schnee und Eis abzusuchen kostet das Spiel etwa 0,02 ms. Teuer sind nur die Fragen je Fund, und auch die laufen in
// kleinen Stücken als Auftrag. Alles, was in einem Stück Land schmilzt, schmilzt im selben Augenblick: Das Gerät baut es dann nur einmal neu.
// Wer reitet, lädt zwanzig Stücke in der Sekunde. Darum wird jedes nur einmal abgesucht, auch wenn er denselben Weg zurückkommt, und für den, der schnell
// unterwegs ist, zuerst nur das Land gleich um ihn.)
import { BlockPermutation, BlockVolume, ListBlockVolume, system } from "@minecraft/server";
import { every, job, report, trail } from "../core/time.js";
import { chance, randInt } from "../core/vec.js";
import { season } from "./calendar.js";
import { overworldPlayers } from "./frame.js";
import { biomeAt, idAt, isAir, isLeaves, isLoaded, isWater, overworld, seasonal } from "./land.js";
import { freezes } from "./seasons.js";

const SNOW = "minecraft:snow_layer", ICE = "minecraft:ice";
/** Alle so viele Ticks kommt jedes geladene Stück Land einmal an die Reihe. Eine einzelne Schicht (oder ein Stück Eis) schmilzt dabei im Schnitt jedes
 *  soundsovielte Mal, hoher Schnee entsprechend öfter. */
const ROUND = 400, PATIENCE = 5;
/** Wo nichts mehr tauen kann, wird nur noch so selten nachgesehen. */
const CALM = 6000;
/** So viele Stücke weit um jeden Spieler. Ist einer schneller unterwegs als FAST Blöcke je Sekunde, sind es erst nur NEAR; der Rest kommt, wenn er langsamer wird. */
const REACH = 8, NEAR = 4, FAST = 8;
/** Nach so vielen Funden eine Atempause. */
const BREATH = 20;
/** Die Schneegrenze des Weltgenerators schwankt um so viele Blöcke (gemessen: tests/schneegrenze.js): Was knapp darunter liegt, gehört zum Berg und bleibt. */
export const EDGE = 8;

let layers;
/** Die Schneeschichten nach ihrer Höhe (0 bis 7). */
const heights = () => (layers ??= Array.from({ length: 8 }, (_, height) => [false, true].map(covered_bit => BlockPermutation.resolve(SNOW, { height, covered_bit }))));
const ANY = { includePassableBlocks: true, includeLiquidBlocks: true };
/** Liegt es obenauf? Dann ist darüber nur Himmel – oder Laub und der Schnee darauf. (`getTopmostBlock` übersieht Laub und Schnee von selbst: Meist genügt diese eine
 *  Frage. Dem Spiel sonst jedes Mal alle Laubarten mitzugeben, die es übergehen soll, ist teurer, als Block für Block zu fragen.) */
function bare(dimension, { x, y, z }) {
  if (dimension.getTopmostBlock({ x, z })?.y <= y) return true;
  for (let from = y + 1, i = 0; i < 24; i++) {
    const block = dimension.getBlockAbove({ x, y: from, z }, ANY);
    if (!block) return true;
    if (block.typeId !== SNOW && !isLeaves(block.typeId)) return false;
    from = block.y + 1;
  }
  return false;
}
/** Ist dieses Eis gefrorenes Wasser? Dann liegt es auf Wasser oder in einer Mulde: Grund darunter und ringsum eingefasst. (Was nicht geladen ist, zählt nicht als Luft.) */
function frozen(dimension, { x, y, z }) {
  const under = idAt(dimension, { x, y: y - 1, z });
  return isWater(under) || !isAir(under) && ![[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dz]) => isAir(idAt(dimension, { x: x + dx, y, z: z + dz })));
}
/** Ist es an einer Stelle dieses Stücks warm genug? Gibt die Antwort als Funktion – oder nichts, wenn dort nirgends die Jahreszeiten zu spüren sind. Sechzehn Fragen
 *  zeigen, ob überall dieselbe Landschaft ist; dann zählt nur noch die Höhe, sonst wird an jeder Stelle nachgesehen. (Gefragt wird am Boden: Hoch oben gilt an jeder
 *  zwanzigsten Stelle eine andere. Wie selten sich das irrt, misst tests/schneegrenze.js.) */
export function climate(dimension, x, z, now) {
  const places = new Set(), known = new Map(), exact = at => {
    const place = biomeAt(dimension, at);
    return seasonal(place) && !freezes(place, at.y + EDGE, now);
  };
  for (let i = 0; i < 16; i++) {
    const at = { x: x + (i & 3) * 5, z: z + (i >> 2) * 5 };
    places.add(biomeAt(dimension, { ...at, y: (dimension.getTopmostBlock(at)?.y ?? 63) + 1 }));
  }
  if (![...places].some(seasonal)) return undefined;
  if (places.size > 1) return exact;
  return at => {
    if (!known.has(at.y)) known.set(at.y, exact(at));
    return known.get(at.y);
  };
}

/**
 * Lässt das Stück Land mit der Ecke (x, z) tauen: ganz und auf einmal (`all`) oder hier und da eine Schicht. Gibt { melted: an so vielen Stellen, left: kann dort
 * noch etwas tauen? } zurück. Ein Auftrag (core/time.js): Bis zum nächsten `yield` vergeht etwa eine Millisekunde (gemessen: tests/tauen.js).
 */
export function* melt(dimension, x, z, { now = season(), all = false } = {}) {
  const { min, max } = dimension.heightRange, box = new BlockVolume({ x, y: min, z }, { x: x + 15, y: max - 1, z: z + 15 });
  const has = (...includeTypes) => dimension.containsBlock(box, { includeTypes }, true), find = filter => [...dimension.getBlocks(box, filter, true).getBlockLocationIterator()];
  const warm = has(SNOW, ICE) && climate(dimension, x, z, now);
  if (!warm) return { melted: 0, left: false };
  // (nur, wo noch steht, was vorhin dort stand: Dazwischen kann jemand gebaut haben)
  const change = (spots, to, blockFilter) => (spots.length ? dimension.fillBlocks(new ListBlockVolume(spots), to, { blockFilter, ignoreChunkBoundErrors: true }).getCapacity() : 0);
  const above = at => ({ x: at.x, y: at.y + 1, z: at.z }), snowMelts = at => warm(at) && bare(dimension, at), iceMelts = at => warm(above(at)) && bare(dimension, at) && frozen(dimension, at);
  // Was diesmal nicht an der Reihe ist, wird nur angesehen, wenn sonst nichts schmolz: Kann dort überhaupt noch etwas tauen?
  const waiting = [], changes = [];
  let melted = 0, turn = 0;
  if (has(SNOW)) {
    for (const [height, includePermutations] of heights().entries()) {
      const spots = [];
      for (const at of find({ includePermutations })) {
        if (++turn % BREATH === 0) yield;
        if (!all && !chance((height + 1) / PATIENCE)) waiting.push([at, snowMelts]);
        else if (snowMelts(at)) spots.push(at);
      }
      changes.push([spots, all || !height ? "minecraft:air" : heights()[height - 1][0], { includePermutations }]);
    }
    for (const [spots, to, filter] of changes) melted += change(spots, to, filter);
  }
  // Erst wenn kein Schnee mehr darauf liegt, schmilzt das Eis
  if (has(ICE)) {
    yield;
    const spots = [];
    for (const at of find({ includeTypes: [ICE] })) {
      if (++turn % BREATH === 0) yield;
      if (!all && !chance(1 / PATIENCE) || idAt(dimension, above(at)) === SNOW) waiting.push([at, iceMelts]);
      else if (iceMelts(at)) spots.push(at);
    }
    melted += change(spots, "minecraft:water", { includeTypes: [ICE] });
  }
  if (all || melted) return { melted, left: !all };
  for (const [at, melts] of waiting) {
    if (++turn % BREATH === 0) yield;
    if (melts(at)) return { melted, left: true };
  }
  return { melted, left: false };
}

// ------------------------------------------------------------------------------------------- Reihum
/** Das Land um die Spieler: Nummer -> { x, z, fresh: Es kam erst dazu, als es schon warm war; due: wann es wieder an der Reihe ist } */
const pieces = new Map();
/** Die Nummern der Stücke, in denen seit dem letzten Wechsel der Jahreszeit nichts mehr taut – auch derer, die inzwischen entladen sind. (Wächst höchstens bis MANY.) */
const free = new Set(), MANY = 8192;
const numberOf = (cx, cz) => (cx + 0x200000) * 0x400000 + cz + 0x200000;
/** Wo jeder beim letzten Nachsehen war: Kennung -> { x, z, tick }; wie viele Stücke nach dem letzten Aufräumen übrig waren */
let tracks = new Map(), tidy = 0;
/** Wer gerade wirklich da ist: Wer zwischen zwei Atemzügen eines Auftrags die Welt verlässt, hat keinen Ort mehr. */
const present = () => overworldPlayers().filter(player => player.isValid);
/** Sieht nach, was um die Spieler geladen ist und noch nicht an die Reihe kommt. */
function* look(fresh) {
  const dimension = overworld(), tick = system.currentTick, was = tracks, eyes = [];
  tracks = new Map();
  // (sonst wüchse die Liste, solange einer reitet)
  if (pieces.size > tidy + 512) {
    for (const [key, { x, z }] of pieces) if (!isLoaded(dimension, x, z)) pieces.delete(key);
    tidy = pieces.size;
  }
  for (const { id, location: { x, z } } of present()) {
    const from = was.get(id), fast = from && Math.hypot(x - from.x, z - from.z) * 20 > FAST * (tick - from.tick);
    tracks.set(id, { x, z, tick });
    eyes.push([Math.floor(x / 16), Math.floor(z / 16), fresh && fast ? NEAR : REACH]);
  }
  for (const [px, pz, reach] of eyes) {
    for (let cx = px - reach; cx <= px + reach; cx++) {
      yield;
      for (let cz = pz - reach; cz <= pz + reach; cz++) {
        const key = numberOf(cx, cz), x = cx * 16, z = cz * 16;
        if (pieces.has(key) || !isLoaded(dimension, x, z)) continue;
        const calm = free.has(key);
        pieces.set(key, { x, z, fresh: fresh && !calm, due: tick + randInt(0, calm ? CALM : ROUND) });
      }
    }
  }
}
/** Von vorn, als wäre das Land eben erst geladen worden. */
export function forgetLand() {
  pieces.clear();
  free.clear();
  tidy = 0;
}

/** Fürs Protokoll: wie viel auf einmal verschwand, seit zuletzt etwas Neues kam. */
const freed = { spots: 0, pieces: 0 };
let busy = false;
function* round() {
  try {
    const now = season(), dimension = overworld();
    yield* look(true);
    const tick = system.currentTick, eyes = present().map(player => player.location), fresh = [], due = [];
    for (const [key, piece] of pieces) {
      if (piece.fresh) fresh.push([Math.min(...eyes.map(at => Math.hypot(at.x - piece.x - 8, at.z - piece.z - 8))), key, piece]);
      else if (piece.due <= tick) due.push([0, key, piece]);
    }
    if (!fresh.length && freed.spots) {
      trail.note?.(`Tauwetter: Alter Schnee und altes Eis, ${freed.spots} Stellen in ${freed.pieces} eben geladenen Stücken Land sind frei`);
      Object.assign(freed, { spots: 0, pieces: 0 });
    }
    for (const [, key, piece] of [...fresh.sort((a, b) => a[0] - b[0]), ...due]) {
      yield;
      if (season() !== now) return;
      const here = () => isLoaded(dimension, piece.x, piece.z);
      let done;
      try {
        if (here()) done = yield* melt(dimension, piece.x, piece.z, { now, all: piece.fresh });
      } catch (error) {
        if (here()) report("Tauwetter", error);
      }
      // Entladen, vielleicht mitten in der Arbeit: Kommt es wieder, meldet es sich neu
      if (!here()) {
        pieces.delete(key);
        continue;
      }
      if (piece.fresh && done?.melted) {
        freed.spots += done.melted;
        freed.pieces++;
      }
      piece.fresh = false;
      piece.due = system.currentTick + (done?.left ? ROUND : CALM);
      if (!done || done.left || season() !== now) continue;
      free.add(key);
      if (free.size > MANY) free.delete(free.values().next().value);
    }
  } finally {
    busy = false;
  }
}
/** Die Jahreszeit beim letzten Nachsehen (gleich nach dem Start der Welt: noch keine). */
let before;
every(40, () => {
  const now = season();
  if (now !== before) {
    // Was schon geladen ist, wenn es warm wird (oder noch wärmer: Dann taut es auch weiter oben), taut nach und nach
    forgetLand();
    const steps = look(false);
    while (before && now !== "winter" && !steps.next().done);
    before = now;
  }
  if (busy || now === "winter" || !overworldPlayers().length) return;
  busy = true;
  job(round(), "Tauwetter");
}, "Tauwetter");
