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
// kleinen Stücken als Auftrag. Alles, was in einem Stück Land schmilzt, schmilzt im selben Augenblick: Das Gerät baut es dann nur einmal neu.)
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
/** So viele Stücke weit um jeden Spieler; nach so vielen Funden eine Atempause. */
const REACH = 8, BREATH = 20;
/** Die Schneegrenze des Weltgenerators schwankt um so viele Blöcke (gemessen: tests/schneegrenze.js): Was knapp darunter liegt, gehört zum Berg und bleibt. */
export const EDGE = 8;

let layers;
/** Die Schneeschichten nach ihrer Höhe (0 bis 7). */
const heights = () => (layers ??= Array.from({ length: 8 }, (_, height) => [false, true].map(covered_bit => BlockPermutation.resolve(SNOW, { height, covered_bit }))));
const ANY = { includePassableBlocks: true, includeLiquidBlocks: true };
/** Liegt es obenauf? Dann ist darüber nur Himmel – oder Laub und der Schnee darauf. (Dem Spiel bei jeder Frage alle Laubarten mitzugeben, die es übergehen soll, ist
 *  teurer: Ein ganz verschneiter Chunk kostete so 11 ms statt 3.) */
function bare(dimension, { x, y, z }) {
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

/**
 * Lässt das Stück Land mit der Ecke (x, z) tauen: ganz und auf einmal (`all`) oder hier und da eine Schicht. Gibt { melted: an so vielen Stellen, left: kann dort
 * noch etwas tauen? } zurück. Ein Auftrag (core/time.js): Bis zum nächsten `yield` vergeht etwa eine Millisekunde (gemessen: tests/tauen.js).
 */
export function* melt(dimension, x, z, { now = season(), all = false } = {}) {
  const { min, max } = dimension.heightRange, box = new BlockVolume({ x, y: min, z }, { x: x + 15, y: max - 1, z: z + 15 });
  const has = type => dimension.containsBlock(box, { includeTypes: [type] }, true), find = filter => [...dimension.getBlocks(box, filter, true).getBlockLocationIterator()];
  // (nur, wo noch steht, was vorhin dort stand: Dazwischen kann jemand gebaut haben)
  const change = (spots, to, blockFilter) => (spots.length ? dimension.fillBlocks(new ListBlockVolume(spots), to, { blockFilter, ignoreChunkBoundErrors: true }).getCapacity() : 0);
  const warm = at => {
    const place = biomeAt(dimension, at);
    return seasonal(place) && !freezes(place, at.y + EDGE, now);
  };
  let melted = 0, left = false, turn = 0;
  if (has(SNOW)) {
    const changes = [];
    for (const [height, includePermutations] of heights().entries()) {
      const spots = [];
      for (const at of find({ includePermutations })) {
        if (++turn % BREATH === 0) yield;
        if (!warm(at) || !bare(dimension, at)) continue;
        left = true;
        if (all || chance((height + 1) / PATIENCE)) spots.push(at);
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
      const above = { x: at.x, y: at.y + 1, z: at.z };
      if (!warm(above) || !bare(dimension, at) || !frozen(dimension, at)) continue;
      left = true;
      if (idAt(dimension, above) !== SNOW && (all || chance(1 / PATIENCE))) spots.push(at);
    }
    melted += change(spots, "minecraft:water", { includeTypes: [ICE] });
  }
  return { melted, left: left && !all };
}

// ------------------------------------------------------------------------------------------- Reihum
/** Das geladene Land um die Spieler: „x,z“ -> { x, z, fresh: Es kam erst dazu, als es schon warm war; due: wann es wieder an der Reihe ist } */
const pieces = new Map();
/** Wo gerade jemand steht – alle auf einmal gefragt: Wer zwischen zwei Atemzügen eines Auftrags die Welt verlässt, hat keinen Ort mehr. */
const whereabouts = () => overworldPlayers().filter(player => player.isValid).map(({ location }) => location);
/** Sieht nach, was noch geladen ist und was dazukam. */
function* look(fresh) {
  const dimension = overworld();
  for (const [key, { x, z }] of pieces) if (!isLoaded(dimension, x, z)) pieces.delete(key);
  for (const location of whereabouts()) {
    const px = Math.floor(location.x / 16), pz = Math.floor(location.z / 16);
    for (let cx = px - REACH; cx <= px + REACH; cx++) {
      yield;
      for (let cz = pz - REACH; cz <= pz + REACH; cz++) {
        const key = `${cx},${cz}`, x = cx * 16, z = cz * 16;
        if (!pieces.has(key) && isLoaded(dimension, x, z)) pieces.set(key, { x, z, fresh, due: system.currentTick + randInt(0, ROUND) });
      }
    }
  }
}
/** Nur für Proben: als wäre das Land eben erst geladen worden. */
export const forgetLand = () => pieces.clear();

/** Fürs Protokoll: wie viel auf einmal verschwand, seit zuletzt etwas Neues kam. */
const freed = { spots: 0, pieces: 0 };
let busy = false;
function* round() {
  try {
    const now = season(), dimension = overworld();
    yield* look(true);
    const eyes = whereabouts(), far =({ x, z }) => Math.min(...eyes.map(at => Math.hypot(at.x - x - 8, at.z - z - 8)));
    const all = [...pieces], fresh = all.filter(([, piece]) => piece.fresh).map(entry => [far(entry[1]), entry]).sort((a, b) => a[0] - b[0]).map(([, entry]) => entry);
    if (!fresh.length && freed.spots) {
      trail.note?.(`Tauwetter: Alter Schnee und altes Eis, ${freed.spots} Stellen in ${freed.pieces} eben geladenen Stücken Land sind frei`);
      Object.assign(freed, { spots: 0, pieces: 0 });
    }
    for (const [key, piece] of [...fresh, ...all.filter(([, { fresh: late, due }]) => !late && due <= system.currentTick)]) {
      yield;
      if (season() !== now) return;
      if (!isLoaded(dimension, piece.x, piece.z)) {
        pieces.delete(key);
        continue;
      }
      let left = false;
      try {
        const done = yield* melt(dimension, piece.x, piece.z, { now, all: piece.fresh });
        left = done.left;
        if (piece.fresh && done.melted) {
          freed.spots += done.melted;
          freed.pieces++;
        }
      } catch (error) {
        report("Tauwetter", error);
      }
      piece.fresh = false;
      piece.due = system.currentTick + (left ? ROUND : CALM);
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
    pieces.clear();
    const steps = look(false);
    while (before && now !== "winter" && !steps.next().done);
    before = now;
  }
  if (busy || now === "winter" || !overworldPlayers().length) return;
  busy = true;
  job(round(), "Tauwetter");
}, "Tauwetter");
