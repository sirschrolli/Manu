// Wer nach Stunden zurückkommt, findet seine Siedlung nicht stehen geblieben: Was die Leute in der Zwischenzeit geschafft hätten, holen sie nach –
// höchstens zwei Arbeitstage, und nur für Zeit, in der die Welt lief. Dazu eine Sicherung: Kommt eine versorgte Baustelle eine Weile nicht voran
// (jemand steht verkeilt), geht sie trotzdem weiter.
import { ItemStack, system, world } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { t, tell } from "../core/text.js";
import { turn, work as paced } from "../world/pace.js";
import { bodyOfPerson, citizensOf } from "./citizens.js";
import { SEEDS, cropsOf } from "./jobs/farmer.js";
import { put } from "./jobs/goods.js";
import { woodAround } from "./jobs/lumberjack.js";
import { find } from "./jobs/miner.js";
import { GLUM, MERRY, UNREST, alarm, eaters, meal } from "./life.js";
import { bounds } from "./plans.js";
import { P, clock, dimensionOf, greatSite, key, rulersOnline, save, workplaceOf } from "./state.js";
import { brought, containerAt, countItem, eat, houseChest, material, nutrition, pantry, stock, storeAll, take, takeItem } from "./storage.js";
import { puff } from "./strokes.js";
import { DAY } from "./types.js";
import { tear } from "./upkeep.js";
import { lack, workOf, wrapUp } from "./work.js";

export const GAP = 1200;
const MAX_DAYS = 2, BUILD_RATE = 0.08, TELL_FROM = 6000, MINE = 220, TREE = 1700, HARVESTS = 0.5, PATIENCE = 600, STANDSTILL = 400, BATCH = 32, SMELT = 160, PER_COAL = 8;

/** Arbeitsticks zwischen zwei Zeitpunkten (nur zu den Arbeitszeiten, höchstens zwei Tage). */
export function workTicks(from, to, start, end) {
  const most = MAX_DAYS * (end - start);
  let total = 0;
  for (let day = Math.floor(from / DAY.length); day <= Math.floor(to / DAY.length) && total < most; day++) {
    total += Math.max(0, Math.min(to, day * DAY.length + end) - Math.max(from, day * DAY.length + start));
  }
  return Math.min(total, most);
}

const waiting = new Map();
/** Sind alle da, und ist die Baustelle geladen? (Eine Welt lädt Stück für Stück; länger als eine halbe Minute warten wir nicht.) */
export function ready(town) {
  const since = waiting.get(town.id) ?? system.currentTick;
  waiting.set(town.id, since);
  const site = town.sites[0], box = site && bounds(site), dimension = dimensionOf(town);
  const all = town.people.every(p => bodyOfPerson(p)) && (!box || [[box.x0, box.z0], [box.x1, box.z1]].every(([x, z]) => dimension.isChunkLoaded({ x, y: box.y0, z })));
  if (!all && system.currentTick - since < PATIENCE) return false;
  waiting.delete(town.id);
  return true;
}

/** Holt nach, was zwischen zwei Zeitpunkten geschehen wäre – nach und nach (pace.js: turn), denn wer heimkommt, sieht zu: Tausend Blöcke auf einmal ruckelten. */
export function catchUp(town, from, to) {
  paced(run(town, from, to), "Nachholen");
}

export function* run(town, from, to) {
  const crew = town.people.filter(p => !p.rebel && bodyOfPerson(p)), mood = town.rule.mood;
  const spirit = mood >= MERRY ? 1.1 : mood < UNREST ? 0.8 : mood < GLUM ? 0.9 : 1, gather = Math.round(workTicks(from, to, DAY.work, DAY.end) * spirit);
  let built = 0, items = 0;
  // erst, was gesammelt wurde – was die Baustelle braucht, gleich ins Lager –, dann baut der Baumeister damit weiter
  for (const p of crew) if (p.job === "farmer") items += farm(town, p, gather), yield;
  for (const p of crew) {
    if (p.hungry) continue;
    if (p.job === "lumberjack") items += yield* fell(town, p, gather);
    if (p.job === "miner") items += mine(town, p, gather);
    yield;
  }
  if (crew.some(p => p.job === "smith" && p.work && !p.hungry)) smelt(town, gather);
  yield;
  const hands = crew.filter(p => p.job === "builder").reduce((sum, p) => sum + (p.hungry ? 0.5 : 1), 0);
  if (hands) built = yield* build(town, Math.round(workTicks(from, to, DAY.work, DAY.builderEnd) * spirit * BUILD_RATE * hands));
  // gegessen wurde auch
  const days = Math.min(MAX_DAYS, Math.floor(to / DAY.length) - Math.floor(from / DAY.length) - 1), one = meal(town) * crew.filter(p => !p.hungry).length;
  const points = days > 0 && one > 0 ? Math.min(days * one, pantry(town) - one - 10) : 0;
  if (points > 0) eat(town, points);
  save();
  if (to - from >= TELL_FROM && (built || items)) for (const player of rulersOnline(town)) tell(player, "§6", t("message.kingdomsatwar.town.catch_up", town.name, built, items));
  return { built, items };
}

/**
 * Baut (oder trägt ab), so weit Zeit und Baustoffe reichen; Generator, gibt die Zahl der Schritte zurück. `great`: auch an einer Großbaustelle – sonst
 * nicht: Die wächst nur, solange jemand da ist.
 */
export function* build(town, budget, great = false) {
  const bag = [0, 0, 0], torn = [0, 0, 0];
  let placed = 0;
  const pay = m => {
    if (m < 0) return true;
    if (bag[m] <= 0) {
      const helper = town.people.find(p => p.mat?.[m] > 0);
      if (helper) return helper.mat[m]--, true;
      bag[m] += take(town, m, BATCH);
    }
    return bag[m] > 0 && bag[m]-- > 0;
  };
  try {
    while (placed < budget && town.sites.length) {
      const site = town.sites[0];
      if (greatSite(site) && !great) break;
      const work = workOf(town, site), before = placed;
      if (!work.loaded) break;
      if (!work.down && !work.clear) yield* work.survey();
      if (!work.down && !work.clear) break;                               // nicht geladen
      while (placed < budget && work.clear?.length) {
        const at = work.clear.shift();
        const block = work.dimension.getBlock(at);
        if (block && !block.isAir) tear(town, site, block, { id: block.typeId, material: -1 });
        if (++placed % 30 === 0) yield* turn(work.dimension, at.x, at.z, 2);
      }
      if (work.clear && !work.clear.length) work.sweep();
      for (let i = site.n; i < work.total && placed < budget; i++) {
        if (work.done.has(i)) continue;
        const block = work.dimension.getBlock(work.at(i));
        if (!block) return placed;                                        // nicht geladen
        if (!work.needs(i)) {
          work.finish(i);
          if (i % 40 === 0) yield;
          continue;
        }
        if (work.down) {
          const kind = tear(town, site, block, work.piece(i));             // (was in einer Truhe lag oder ein Spieler dazugestellt hat, kommt ins Lager)
          if (kind >= 0 && ++torn[kind] % 2 === 0) bag[kind]++;
          work.finish(i);
        } else {
          const item = work.piece(i)?.item;
          if (item && takeItem(town, item, 1) < 1 || !pay(work.cost(i))) return placed;      // den Rest meldet der Baumeister selbst
          work.apply(i, false);
        }
        if (++placed % 20 === 0) yield* turn(work.dimension, block.location.x, block.location.z, 2);
      }
      if (!work.finished) break;
      if (!work.down) for (const i of yield* work.review()) work.apply(i, false);
      if (work.more) {
        work.next();
        continue;
      }
      if (town.sites.includes(site)) wrapUp(work);
      if (placed === before && town.sites[0] === site) break;
    }
  } finally {
    const goods = ["minecraft:oak_planks", "minecraft:cobblestone", "minecraft:iron_ingot"].map((id, m) => [id, bag[m]]).filter(([, n]) => n > 0);
    if (goods.length) storeAll(town, goods);
  }
  return placed;
}

// ------------------------------------------------------------------------------------------------ Bauer, Holzfäller, Bergmann, Schmied
/** Legt die Ausbeute ab: Dringendes ins Lager, den Rest in die Truhe der Werkstatt. Gibt zurück, wie viele Stücke Platz fanden. */
function deliver(town, work, goods, urgent) {
  const chest = houseChest(town, work), box = chest && containerAt(dimensionOf(town), chest);
  let stored = 0;
  for (const [id, n] of goods) {
    let left = n;
    if (urgent(id) || !box) {
      left = storeAll(town, [[id, n]], chest ?? P(work.at))[0]?.[1] ?? 0;
      if (nutrition(id)) brought(town, nutrition(id) * (n - left));
    }
    if (left && box) left = put(box, id, left);
    stored += n - left;
  }
  return stored;
}
const pile = list => Object.entries(list.reduce((all, [id, n]) => ({ ...all, [id]: (all[id] ?? 0) + n }), {}));

function farm(town, me, ticks) {
  const field = workplaceOf(town, me), crops = field && cropsOf(field);
  if (!crops?.length) return 0;
  const harvests = Math.round(crops.length * HARVESTS * ticks / (DAY.end - DAY.work)), tools = world.getLootTableManager(), hoe = new ItemStack("minecraft:iron_hoe"), found = [];
  for (let i = 0; i < harvests; i++) {
    const c = crops[Math.floor(Math.random() * crops.length)], state = c.piece.permutation(0), name = state.getState("growth") === undefined ? "kaw:age" : "growth";
    let seed = SEEDS[c.piece.id];
    for (const stack of tools.generateLootFromBlockPermutation(state.withState(name, 7), hoe) ?? []) {
      // ein Samen je Ernte geht ins Nachsäen
      const sown = stack.typeId === seed ? 1 : 0;
      if (sown) seed = undefined;
      if (stack.amount > sown) found.push([stack.typeId, stack.amount - sown]);
    }
  }
  const hungry = pantry(town) < meal(town) * eaters(town);
  return deliver(town, field, pile(found), id => hungry && nutrition(id) > 0);
}
const missing = town => (town.sites.length ? lack(town, town.sites[0]) : [0, 0, 0]);
const needed = town => {
  const need = missing(town);
  return id => {
    const m = material(id);
    return !!m && need[m[0]] > 0;
  };
};
function* fell(town, me, ticks) {
  const hut = workplaceOf(town, me), trees = Math.floor(ticks / TREE);
  if (!hut || trees <= 0) return 0;
  let logs = 0;
  for (let i = 0; i < trees; i++) logs += 4 + Math.floor(Math.random() * 3);
  return deliver(town, hut, [[yield* woodAround(town, hut), logs]], needed(town));
}
function mine(town, me, ticks) {
  const pit = workplaceOf(town, me), need = missing(town);
  if (!pit) return 0;
  return deliver(town, pit, pile(Array.from({ length: Math.floor(ticks / MINE) }, () => find(need))), needed(town));
}
function smelt(town, ticks) {
  let left = Math.floor(ticks / (2 * SMELT));
  for (const [raw, ingot] of [["minecraft:raw_iron", "minecraft:iron_ingot"], ["minecraft:raw_copper", "minecraft:copper_ingot"], ["minecraft:raw_gold", "minecraft:gold_ingot"]]) {
    const n = Math.min(left, countItem(town, raw));
    if (n <= 0) continue;
    const coal = Math.ceil(n / PER_COAL), fuel = takeItem(town, "minecraft:coal", coal) || takeItem(town, "minecraft:charcoal", coal), got = takeItem(town, raw, Math.min(n, fuel * PER_COAL));
    if (got) storeAll(town, [[ingot, got]]);
    left -= got;
  }
}

// ------------------------------------------------------------------------------------------------ Die Sicherung
const paces = new Map();
/** Für Proben: wie oft eine stehen gebliebene Baustelle weitergeschoben wurde. */
export const rescues = { count: 0, tell: undefined };
export function guard(town) {
  const site = town.sites[0], at = clock();
  if (!site || site.wait !== undefined || at < DAY.work + 200 || at > DAY.builderEnd - 100 || alarm(town)) return void paces.delete(town.id);
  const work = workOf(town, site), state = `${key(site.at)} ${work.part} ${site.n} ${work.done.size} ${work.clear?.length}`, pace = paces.get(town.id);
  if (!pace || pace.state !== state) return void paces.set(town.id, { state, since: system.currentTick });
  if (system.currentTick - pace.since < STANDSTILL) return;
  paces.set(town.id, { state, since: system.currentTick });
  const crew = citizensOf(town).filter(b => b.me.job === "builder" && b.doing === "arbeit builder");
  if (!crew.length) return;
  const m = work.front[0]?.m ?? -1;
  if (m >= 0 && stock(town)[m] <= 0 && !town.people.some(p => p.mat?.[m] > 0)) return;
  rescues.count++;
  rescues.tell?.(town, work, crew);
  const next = work.front[0];
  if (next) {
    puff(work.dimension, { x: next.x + 0.5, y: next.y + 0.8, z: next.z + 0.5 }, 8);
    sound(work.dimension, "WOOD_PLACE", next, { volume: 0.7, pitch: 0.8 });
  }
  paced(build(town, Math.round(STANDSTILL * BUILD_RATE), true), "Baustelle weiterschieben");
}
