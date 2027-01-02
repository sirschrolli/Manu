// Sind die Häuser noch ganz? Reihum sieht die Siedlung nach (verteilt auf viele Ticks): Fehlt etwas, lässt es sich ausbessern; steht fast nichts
// mehr, gehört der Bau nicht länger dazu. Hier steht auch, wie ein Bau abgetragen wird.
import { ItemStack, system } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { isLocked } from "../core/locked.js";
import { t, tell } from "../core/text.js";
import { job } from "../core/time.js";
import { changed } from "../core/walk.js";
import { settle } from "./beds.js";
import { bounds, isGreat, middle, planOf, spot } from "./plans.js";
import { P, contains, dimensionOf, key, rules, rulersOnline, same, save } from "./state.js";
import { MAX_SITES, isGrowth, isWater, nameOf, startSite } from "./sites.js";
import { containerAt, store } from "./storage.js";

const LARGE = 6000, SCAFFOLD = "kingdomsatwar:builder_scaffold";
const states = new Map(), suspects = new Set();
const id = (town, b) => `${town.id} ${key(b.at)}`;

/** Zustand eines Gebäudes, wie es zuletzt aussah: { missing, total } */
export const stateOf = (town, b) => states.get(id(town, b)) ?? { missing: 0, total: 0, unknown: true };
export const isDamaged = s => s.missing >= 4 && s.missing / s.total >= 0.04;
const busy = (town, b) => town.sites.some(site => same(site.at, b.at));
export const damaged = (town, b) => isDamaged(stateOf(town, b)) && !busy(town, b);
/** Zu groß, um ihn nachzuzählen, auszubessern oder abzureißen: eine Burg. */
export const large = b => !!b.plan && (!planOf(b) || isGreat(planOf(b)) || planOf(b).n > LARGE);
export const forget = (town, b) => {
  states.delete(id(town, b));
  suspects.delete(id(town, b));
};

/** Steht hier nichts (Luft, Wasser, Gras, Feuer, Gerüst)? */
const empty = name => name === "minecraft:air" || isWater(name) || /lava$|fire$/.test(name) || name === SCAFFOLD || isGrowth(name) && !/_log$|_wood$|_stem$|_planks$|_leaves$/.test(name);
/** Fehlt dieser Block des Plans? (Was ein Spieler stattdessen hingesetzt hat, gilt als Umbau, nicht als Schaden.) */
export const missing = (block, piece) => !piece.air && !piece.plant && block.typeId !== piece.id && empty(block.typeId);
/** Steht hier noch etwas vom Bau? `strict`: nur das, was der Plan hier vorsieht. */
export const standsStill = (block, piece, strict) => !piece.air && (block.typeId === piece.id || !strict && !empty(block.typeId) && block.typeId !== "minecraft:bedrock");

/** Zählt nach, was fehlt; `undefined`, wenn es nicht ganz geladen ist. */
export function* inspect(town, b) {
  const p = planOf(b), dimension = dimensionOf(town);
  let lost = 0, total = 0, there = 0, above = 0;
  for (let i = 0; p && i < p.n; i++) {
    if (i % 40 === 0) yield;
    const piece = p.piece(i);
    if (piece.air || piece.plant) continue;
    let block;
    try {
      block = dimension.getBlock(spot(b, [p.x[i], p.y[i], p.z[i]]));
    } catch {
      return undefined;
    }
    if (!block) return undefined;
    total++;
    const gone = missing(block, piece);
    if (gone) lost++;
    if (p.y[i] >= 1) {
      above++;
      if (!gone && !empty(block.typeId)) there++;
    }
  }
  const state = { missing: lost, total, gone: above >= 24 && there * 10 < above, at: system.currentTick };
  states.set(id(town, b), state);
  return state;
}

const turns = new Map();
/** Alle paar Sekunden ein Gebäude; was verdächtig war, kommt gleich noch einmal dran. */
export function watch(town) {
  if (!town.buildings.length || turns.get(town.id) === "busy") return;
  const i = (turns.get(town.id) ?? 0) % town.buildings.length;
  const b = town.buildings.find(x => suspects.has(id(town, x))) ?? town.buildings[i];
  if (large(b) || busy(town, b)) return void turns.set(town.id, i + 1);
  turns.set(town.id, "busy");
  job((function* () {
    try {
      const state = yield* inspect(town, b);
      if (!state?.gone) return void suspects.delete(id(town, b));
      if (!suspects.has(id(town, b))) return void suspects.add(id(town, b));
      release(town, b);
      for (const player of rulersOnline(town)) tell(player, "§6", t("message.kingdomsatwar.town.building_gone", nameOf(b), town.name));
    } finally {
      turns.set(town.id, i + 1);
    }
  })(), "Gebäude ansehen");
}

/** Der Bau gehört nicht mehr zur Siedlung (er bleibt stehen). */
export function release(town, b) {
  const i = town.buildings.indexOf(b);
  if (i < 0) return;
  town.buildings.splice(i, 1);
  forget(town, b);
  settle(town);
  save();
}

const fair = (player, town, b) => rules(town, player.id) && town.buildings.includes(b);
/** Ausbessern lassen: Ergebnis wie in Java (Texte: gui.kingdomsatwar.town.upkeep.*). */
export async function repair(player, town, b) {
  if (!fair(player, town, b)) return "unknown";
  if (busy(town, b)) return "busy";
  if (large(b)) return "too_large";
  let state;
  await new Promise(resolve => job((function* () {
    try {
      state = yield* inspect(town, b);
    } finally {
      resolve();
    }
  })(), "Gebäude ansehen"));
  // (solange nachgezählt wurde, kann ein Mitregent hier schon etwas in Auftrag gegeben haben)
  if (busy(town, b)) return "busy";
  if (!fair(player, town, b)) return "unknown";
  if (!state) return "far";
  if (!state.missing) return "whole";
  if (town.sites.length >= MAX_SITES) return "limit";
  startSite(town, b, "repair");
  return "repair";
}
/** So weit draußen, dass kein Baumeister hinkommt: Abreißen heißt dann nur, dass es nicht mehr zur Siedlung gehört. */
export const outlying = (town, b) => !contains(town, town.dim, middle(bounds(b))) && (b.at[0] - town.banner[0]) ** 2 + (b.at[2] - town.banner[2]) ** 2 > 128 ** 2;
export function demolish(player, town, b) {
  if (!fair(player, town, b)) return "unknown";
  if (busy(town, b)) return "busy";
  if (large(b) || outlying(town, b)) {
    release(town, b);
    return "released";
  }
  if (town.sites.length >= MAX_SITES) return "limit";
  startSite(town, b, "demolish").print = b.print;
  release(town, b);
  sound(dimensionOf(town), "dig.wood", P(b.at), { pitch: 0.7 });
  return "demolish";
}

/** Trägt einen Block ab. Inhalt von Truhen kommt ins Lager, ebenso, was ein Spieler dazugestellt hat. Gibt den Baustoff zurück (−1: keiner). Ein verschlossenes Fass bleibt stehen. */
export function tear(town, site, block, piece) {
  if (isLocked(block)) return -1;
  const dimension = block.dimension, at = block.location, box = containerAt(dimension, at);
  if (box && !box.isPaired) {
    for (let i = 0; i < box.size; i++) {
      const stack = box.getItem(i);
      if (!stack) continue;
      box.setItem(i, undefined);
      const rest = store(town, stack, at, at);
      if (rest) dimension.spawnItem(rest, { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 });
    }
  }
  const own = block.typeId === piece.id;
  if (!own) {
    let stack;
    try {
      stack = block.getItemStack(1, false);
    } catch {
      stack = undefined;
    }
    const rest = stack && store(town, stack, at, at);
    if (rest) dimension.spawnItem(rest, { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 });
  }
  block.setType(at.y < site.at[1] ? "minecraft:dirt" : "minecraft:air");
  changed(dimension, at);
  return own ? piece.material : -1;
}
/** Baustoff als Gegenstand. */
export const asItem = (kind, units) => new ItemStack(["minecraft:oak_planks", "minecraft:cobblestone", "minecraft:iron_ingot"][kind], units);
