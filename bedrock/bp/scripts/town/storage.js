// Das Lager der Siedlung: alle Truhen und Fässer bis vier Blöcke neben dem Banner und in jedem Lagerhaus. Baustoffe zählen in Einheiten (ein
// Brett ist eine Einheit Holz, ein Stamm vier), Essen nach seinem Nährwert. Gezählt wird höchstens alle paar Sekunden, außer es hat sich etwas geändert.
import { BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { isLocked } from "../core/locked.js";
import { guard, job, report } from "../core/time.js";
import { FOOD, MATERIAL } from "../data/town_goods.js";
import { isFish } from "../fishing/kinds.js";
import { bounds, inside, spot, planOf } from "./plans.js";
import { A, P, dimensionOf, greatSite, having, key, radius, save, today } from "./state.js";

export const REACH = 4, DEPTH = 5, MANY = 2000;
const CHESTS = ["minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel"];
const UNFIT = new Set(["rotten_flesh", "spider_eye", "poisonous_potato", "pufferfish", "suspicious_stew", "chorus_fruit", "golden_apple", "enchanted_golden_apple", "golden_carrot"]
  .map(n => `minecraft:${n}`));

/** Was ein Stück als Baustoff wert ist: [Baustoff, Einheiten] oder undefined. */
export const material = id => MATERIAL[id];
const foods = new Map();
/** Nährwert eines Stücks; 0: isst niemand. */
export function nutrition(id) {
  let value = foods.get(id);
  if (value === undefined) {
    value = FOOD[id] ?? 0;
    if (!value && !UNFIT.has(id) && !isFish(id)) {                        // (Gerichte aus Fisch zählen, rohe Fische aus dem Angelbuch nicht)
      try {
        const stack = new ItemStack(id);                                  // (festgehalten: Sonst ist er weg, ehe das Bauteil antwortet)
        value = Math.max(0, stack.getComponent("minecraft:food")?.nutrition ?? 0);
      } catch {
        value = 0;
      }
    }
    foods.set(id, value);
  }
  return value;
}

/** Alle Truhen in einem Kasten; eine Doppeltruhe zählt einmal. */
function scan(dimension, box, out) {
  const found = [], STEP = 32;                                            // (mehr als 32768 Blöcke auf einmal sieht das Spiel nicht durch)
  for (let y = box.y0; y <= box.y1; y += STEP) {
    for (let x = box.x0; x <= box.x1; x += STEP) {
      for (let z = box.z0; z <= box.z1; z += STEP) {
        try {
          const to = { x: Math.min(box.x1, x + STEP - 1), y: Math.min(box.y1, y + STEP - 1), z: Math.min(box.z1, z + STEP - 1) };
          found.push(...dimension.getBlocks(new BlockVolume({ x, y, z }, to), { includeTypes: CHESTS }, true).getBlockLocationIterator());
        } catch {
          // nicht geladen
        }
      }
    }
  }
  found.sort((a, b) => a.z - b.z || a.y - b.y || a.x - b.x);
  for (const at of found) {
    if (out.some(c => c.at.x === at.x && c.at.y === at.y && c.at.z === at.z || c.other && c.other.x === at.x && c.other.y === at.y && c.other.z === at.z)) continue;
    const block = dimension.getBlock(at), container = block?.getComponent("minecraft:inventory")?.container;
    if (!container) continue;
    let other;
    if (container.size > 27 && block.typeId !== "minecraft:barrel") {
      const along = ["north", "south"].includes(block.permutation.getState("minecraft:cardinal_direction")) ? [1, 0] : [0, 1];
      other = { x: at.x + along[0], y: at.y, z: at.z + along[1] };
      if (dimension.getBlock(other)?.typeId !== block.typeId) other = { x: at.x - along[0], y: at.y, z: at.z - along[1] };
    }
    out.push({ at, other });
  }
}

const known = new Map();
/** Die Truhen des Lagers: [{ at, other }], die der Lagerhäuser zuerst. */
export function chests(town, fresh = false) {
  let entry = known.get(town.id);
  if (entry && !fresh && system.currentTick - entry.since < 200 && entry.houses === town.buildings.length && entry.up === town.up) return entry.list;
  const dimension = dimensionOf(town), list = [];
  for (const b of having(town, "storehouse")) scan(dimension, bounds(b), list);
  if (town.up) {
    const [x, y, z] = town.banner;
    scan(dimension, { x0: x - REACH, y0: y - DEPTH, z0: z - REACH, x1: x + REACH, y1: y + DEPTH, z1: z + REACH }, list);
  }
  for (const site of town.sites) if (greatSite(site)) ring(dimension, bounds(site), list);
  entry = { list, since: system.currentTick, houses: town.buildings.length, up: town.up };
  known.set(town.id, entry);
  sums.delete(town.id);
  return list;
}

// Eine eben aufgestellte (oder abgebaute) Truhe gehört gleich dazu, nicht erst beim nächsten Nachsehen
const placed = guard("Lager", ({ block, brokenBlockPermutation }) => CHESTS.includes(brokenBlockPermutation?.type.id ?? block.typeId) && known.clear());
world.afterEvents.playerPlaceBlock.subscribe(placed);
world.afterEvents.playerBreakBlock.subscribe(placed);

/** Baustellenlager: Truhen bis zehn Blöcke rings um eine Großbaustelle. */
function ring(dimension, s, list) {
  const y0 = s.y0 - 4, y1 = Math.min(s.y1, s.y0 + 12), w = 10;
  scan(dimension, { x0: s.x0 - w, x1: s.x1 + w, y0, y1, z0: s.z0 - w, z1: s.z0 - 1 }, list);
  scan(dimension, { x0: s.x0 - w, x1: s.x1 + w, y0, y1, z0: s.z1 + 1, z1: s.z1 + w }, list);
  scan(dimension, { x0: s.x0 - w, x1: s.x0 - 1, y0, y1, z0: s.z0, z1: s.z1 }, list);
  scan(dimension, { x0: s.x1 + 1, x1: s.x1 + w, y0, y1, z0: s.z0, z1: s.z1 }, list);
}

/** Der Behälter an dieser Stelle. Ein verschlossenes Fass ist keiner: Bürger, Baumeister und Plünderer lassen es in Ruhe (Java: BarrelLocks.container). */
export function containerAt(dimension, at) {
  try {
    const block = dimension.getBlock(at);
    return isLocked(block) ? undefined : block?.getComponent("minecraft:inventory")?.container;
  } catch {
    return undefined;
  }
}
const containers = town => chests(town).map(c => containerAt(dimensionOf(town), c.at)).filter(Boolean);
export const hasStorage = town => chests(town).length > 0;
export const isStorage = (town, at) => chests(town).some(c => key(A(c.at)) === key(A(at)) || c.other && key(A(c.other)) === key(A(at)));

const sums = new Map();
/** Alles, was im Lager liegt: { items: Map(Kennung -> Anzahl), stock: [Holz, Stein, Metall], food, slots, free } */
export function sum(town) {
  chests(town);
  let entry = sums.get(town.id);
  if (entry && system.currentTick - entry.since < 60) return entry;
  entry = { since: system.currentTick, items: new Map(), stock: [0, 0, 0], food: 0, slots: 0, free: 0 };
  for (const container of containers(town)) {
    entry.slots += container.size;
    entry.free += container.emptySlotsCount;
    if (container.emptySlotsCount === container.size) continue;
    for (let i = 0; i < container.size; i++) {
      const slot = container.getSlot(i);
      if (slot.hasItem()) entry.items.set(slot.typeId, (entry.items.get(slot.typeId) ?? 0) + slot.amount);
    }
  }
  for (const [id, n] of entry.items) {
    const m = material(id);
    if (m) entry.stock[m[0]] += m[1] * n;
    entry.food += nutrition(id) * n;
  }
  sums.set(town.id, entry);
  return entry;
}
/** Das Lager hat sich geändert: beim nächsten Blick neu zählen. */
export const stirred = town => void sums.delete(town.id);

export const stock = town => sum(town).stock;
export const pantry = town => sum(town).food;
export const countItem = (town, id) => sum(town).items.get(id) ?? 0;

/** Geht alle Stapel durch; `fn(slot, id, menge)` gibt zurück, wie viele Stücke es nimmt, oder `false` zum Aufhören. */
function each(town, fn) {
  let touched = false;
  for (const container of containers(town)) {
    if (container.emptySlotsCount === container.size) continue;
    for (let i = 0; i < container.size; i++) {
      const slot = container.getSlot(i);
      if (!slot.hasItem()) continue;
      const n = fn(slot, slot.typeId, slot.amount);
      if (n === false) return touched && stirred(town);
      if (!n) continue;
      touched = true;
      if (n >= slot.amount) slot.setItem(undefined);
      else slot.amount -= n;
    }
  }
  if (touched) stirred(town);
}

/** Nimmt Baustoffe heraus, kleine Einheiten zuerst (ein Stamm wird nicht für ein Brett zersägt, solange Bretter da sind). Gibt die Einheiten zurück. */
export function take(town, kind, units) {
  if (stock(town)[kind] <= 0) return 0;
  let got = 0;
  for (let size = 1; size <= 9 && got < units; size++) {
    each(town, (slot, id, amount) => {
      if (got >= units) return false;
      const m = material(id);
      if (m?.[0] !== kind || m[1] !== size) return 0;
      const n = Math.min(amount, Math.ceil((units - got) / size));
      got += n * size;
      return n;
    });
  }
  return got;
}

/** Nimmt bis zu `count` Stück eines Gegenstands und gibt zurück, wie viele es waren. */
export function takeItem(town, id, count) {
  let got = 0;
  if (!countItem(town, id)) return 0;
  each(town, (slot, other, amount) => {
    if (got >= count) return false;
    if (other !== id) return 0;
    const n = Math.min(amount, count - got);
    got += n;
    return n;
  });
  return got;
}

/** Nimmt Essen für `points` Nährwert, das Einfachste zuerst (Braten hebt man auf). Gibt zurück, wie viel es war. */
export function eat(town, points) {
  let got = 0;
  if (pantry(town) <= 0) return 0;
  for (let most = 2; most <= 20 && got < points; most += 2) {
    each(town, (slot, id, amount) => {
      if (got >= points) return false;
      const worth = nutrition(id);
      if (worth <= most - 2 || worth > most) return 0;
      const n = Math.min(amount, Math.ceil((points - got) / worth));
      got += n * worth;
      return n;
    });
  }
  return got;
}

const nearestFirst = (list, p) => [...list].sort((a, b) => (a.at.x - p.x) ** 2 + (a.at.y - p.y) ** 2 + (a.at.z - p.z) ** 2 - ((b.at.x - p.x) ** 2 + (b.at.y - p.y) ** 2 + (b.at.z - p.z) ** 2));
export const nearestChest = (town, from) => nearestFirst(chests(town), from)[0]?.at;

/** Legt einen Stapel ins Lager, in die nächste Truhe zuerst; `except`: nicht in diese. Gibt zurück, was nicht mehr hineinpasst. */
export function store(town, stack, near = P(town.banner), except) {
  const dimension = dimensionOf(town);
  let rest = stack;
  for (const { at } of nearestFirst(chests(town), near)) {
    if (!rest) break;
    if (except && at.x === except.x && at.y === except.y && at.z === except.z) continue;
    const box = containerAt(dimension, at);
    if (box) rest = box.addItem(rest) ?? undefined;                       // (eben erst gesprengt oder entladen: dann in die nächste)
  }
  stirred(town);
  return rest;
}

/** Dasselbe für viele auf einmal: [[Kennung, Anzahl] …]; was nicht passt, kommt zurück. */
export function storeAll(town, goods, near, except) {
  const left = [];
  for (const [id, count] of goods) {
    let n = count, turns = 0;
    while (n > 0) {
      // (So viele Stapel fasst kein Lager: Hinge es hier, risse der Wächter des Spiels die ganze Welt mit. Dann lieber ein Eintrag im Protokoll.)
      if (++turns > MANY) {
        report("Lager", new Error(`${count} Stück ${id} wollen nicht ins Lager: noch ${n} nach ${turns} Stapeln (${goods.length} Sorten, ${chests(town).length} Truhen)`));
        break;
      }
      let stack;
      try {
        stack = new ItemStack(id);
      } catch {
        break;
      }
      stack.amount = Math.min(n, stack.maxAmount);
      // (Gemessen: Ein Stapel Luft hat danach die Menge 0 – es ginge ewig so weiter, und nach zehn Sekunden risse der Wächter des Spiels den Server mit.)
      if (!(stack.amount > 0)) break;
      n -= stack.amount;
      const rest = store(town, stack, near, except);
      if (rest) {
        left.push([id, n + rest.amount]);
        break;
      }
    }
  }
  return left;
}

export const hasRoom = (town, id) => {
  const all = sum(town);
  return all.free > 0 || id !== undefined && containers(town).some(c => {
    for (let i = 0; i < c.size; i++) {
      const slot = c.getSlot(i);
      if (slot.hasItem() && slot.typeId === id && slot.amount < slot.maxAmount) return true;
    }
    return false;
  });
};

const strays = new Map(), WORTH = 8;
/**
 * Sucht in der ganzen Siedlung die nächste Truhe, die nicht zum Lager gehört, aber etwas Gesuchtes enthält: Darauf weisen der Rat und der Baumeister hin.
 * `what`: Baustoff (0, 1, 2) oder die Kennung eines kostbaren Blocks. Generator, Streifen für Streifen – eine Stadt ist groß.
 */
export function* seek(town, what) {
  const entry = { what, at: system.currentTick, chest: strays.get(town.id)?.what === what ? strays.get(town.id).chest : undefined };
  strays.set(town.id, entry);
  if (!town.up) return entry.chest = undefined;
  const [x, y, z] = town.banner, r = radius(town), found = [], dimension = dimensionOf(town), STRIP = 32;
  for (let x0 = x - r; x0 <= x + r; x0 += STRIP) {
    for (let z0 = z - r; z0 <= z + r; z0 += STRIP) {
      scan(dimension, { x0, y0: y - 24, z0, x1: Math.min(x0 + STRIP - 1, x + r), y1: y + 24, z1: Math.min(z0 + STRIP - 1, z + r) }, found);
      yield;
    }
  }
  return entry.chest = nearestFirst(found, P(town.banner)).find(({ at }) => {
    if (isStorage(town, at) || town.buildings.some(b => inside(bounds(b), at))) return false;
    const c = containerAt(dimension, at);
    let units = 0;
    for (let i = 0; c && i < c.size; i++) {
      const slot = c.getSlot(i), m = slot.hasItem() && material(slot.typeId);
      if (slot.hasItem()) units += slot.typeId === what ? WORTH * slot.amount : m && m[0] === what ? m[1] * slot.amount : 0;
    }
    return units >= WORTH;
  })?.at;
}
/** Was dabei zuletzt herauskam; ist das älter als eine halbe Minute, wird nebenher neu gesucht. */
export function stray(town, what) {
  const entry = strays.get(town.id);
  if (entry?.what !== what || system.currentTick - entry.at > 600) job(seek(town, what), "Truhe suchen");
  return entry?.what === what ? entry.chest : undefined;
}

// ------------------------------------------------------------------------------------------------ Was gestern gebracht und gegessen wurde
function turn(life, day) {
  const l = life.larder ??= [day, 0, 0, 0, 0];
  if (l[0] !== day) life.larder = l[0] === day - 1 ? [day, 0, 0, l[1], l[2]] : [day, 0, 0, 0, 0];
  return life.larder;
}
export function brought(town, points) {
  turn(town.life, today())[1] += points;
  save();
}
export function eaten(town, points) {
  turn(town.life, today())[2] += points;
  save();
}
export const yesterday = town => turn(town.life, today()).slice(3);

/** Die Truhe eines Hauses (nach Plan), falls sie noch steht. */
export function houseChest(town, b) {
  const local = planOf(b)?.chest;
  if (!local) return undefined;
  const at = spot(b, local);
  return containerAt(dimensionOf(town), at) ? at : undefined;
}
