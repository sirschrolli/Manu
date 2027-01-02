// Schmied, Wirt, Händler, Kartograf und Glasbläser: Sie stehen an ihrem Platz und bedienen. Der Schmied schmilzt dazwischen Erz und macht am
// Morgen gutes Werkzeug für alle; der Wirt holt die Zutaten und kocht für die ganze Siedlung.
import { particle, sound } from "../../core/fx.js";
import { face } from "../../core/mind.js";
import { STROLL } from "../../core/walk.js";
import { system } from "@minecraft/server";
import { gesture, hold, jobTasks } from "../citizens.js";
import { reach } from "../doorsteps.js";
import { toolIron, tooled } from "../life.js";
import { planOf, spot } from "../plans.js";
import { clock, dimensionOf, save, today, workplaceOf } from "../state.js";
import { countItem, material, nearestChest, pantry, storeAll, takeItem } from "../storage.js";
import { DAY, JOBS } from "../types.js";
import { spare } from "../work.js";
import { bagCount, carry, has, jobless, spend, ticks, toChest } from "./goods.js";

const SMELT = 160, PER_COAL = 8, LOAD = 16;
const MELTS = [["minecraft:raw_iron", "minecraft:iron_ingot"], ["minecraft:raw_copper", "minecraft:copper_ingot"], ["minecraft:raw_gold", "minecraft:gold_ingot"]];
const COALS = ["minecraft:coal", "minecraft:charcoal"], [RAW, IRON] = MELTS[0];
const late = () => clock() >= DAY.end - 900;

/** Sein Platz in der Werkstatt: Der Erste steht am `work`, die anderen an den Marken. */
export function standOf(town, me) {
  const shop = workplaceOf(town, me);
  if (!shop) return undefined;
  const p = planOf(shop), i = town.people.filter(x => x.work === me.work).indexOf(me), local = i > 0 && p.marks[i - 1] || p.work || [0, 1, 0], at = spot(shop, local);
  return { shop, at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } };
}

function* toPlace(body) {
  const stand = standOf(body.town, body.me);
  if (!stand) return undefined;
  yield* reach(body, stand.at, { speed: STROLL * 1.3, reach: 0.6, patience: 1200 });
  return stand.shop;
}

// ------------------------------------------------------------------------------------------------ Schmied
/** So viel davon darf er nehmen: Was die Baustelle an Metall braucht, bleibt liegen. */
const available = (town, id) => (material(id)?.[0] === 2 ? Math.min(countItem(town, id), spare(town, 2)) : countItem(town, id));
const ironForTools = town => {
  const n = tooled(town) ? 0 : toolIron(town);
  return n > 0 && spare(town, 2) >= n && countItem(town, RAW) + countItem(town, IRON) >= n ? n : 0;
};
const wanted = town => ironForTools(town) > 0 || COALS.some(id => countItem(town, id)) && MELTS.some(([raw]) => available(town, raw) > 0);
const forgeable = (town, me, glow) => {
  const n = toolIron(town);
  return n > 0 && !tooled(town) && has(me, RAW) + has(me, IRON) >= n || (glow > 0 || COALS.some(id => has(me, id))) && MELTS.some(([raw]) => has(me, raw));
};

function load(town, me, glow) {
  const n = ironForTools(town);
  if (n) {
    const raw = takeItem(town, RAW, n);
    carry(me, RAW, raw);
    carry(me, IRON, takeItem(town, IRON, n - raw));
  }
  let room = LOAD, heat = glow;
  for (const [raw] of MELTS) {
    let some = Math.min(room, available(town, raw));
    if (some <= 0) continue;
    for (const coal of COALS) {
      if (some <= heat) break;
      const lumps = takeItem(town, coal, Math.ceil((some - heat) / PER_COAL));
      carry(me, coal, lumps);
      heat += lumps * PER_COAL;
    }
    some = Math.min(some, heat);
    const got = takeItem(town, raw, some);
    carry(me, raw, got);
    room -= got;
    heat -= got;
  }
}

jobTasks.smith = function* (body) {
  const { me, town, entity } = body, dimension = dimensionOf(town);
  if (!workplaceOf(town, me)) return yield* jobless(body);
  body.idle = undefined;
  body.glow ??= 0;
  let again = 0;
  for (;;) {
    // erst arbeitet er auf, was er bei sich hat – dann bringt er es weg und holt das Nächste
    if (system.currentTick >= again) {
      again = system.currentTick + 200;
      if (late() ? bagCount(me) : !forgeable(town, me, body.glow) && (bagCount(me) || wanted(town))) {
        const chest = nearestChest(town, entity.location);
        if (chest) {
          hold(body, undefined);
          yield* toChest(body, chest);
          const left = storeAll(town, Object.entries(me.bag ?? {}), chest);
          me.bag = Object.fromEntries(left);
          body.idle = left.length ? "full" : undefined;
          if (!left.length) {
            delete me.bag;
            if (!late()) load(town, me, body.glow);
          } else again = system.currentTick + 1200;
          save();
        }
      }
    }
    const shop = yield* toPlace(body);
    if (!shop) return;
    const anvil = spot(shop, planOf(shop).at.anvil ?? [0, 1, -2]), middle = { x: anvil.x + 0.5, y: anvil.y, z: anvil.z + 0.5 };
    face(entity, middle);
    hold(body, JOBS.smith.tool);
    for (let i = 0; i < 8; i++) {
      gesture(entity, "work");
      sound(dimension, "ANVIL_USE", anvil, { volume: 0.35, pitch: 1.1 + Math.random() * 0.2 });
      particle(dimension, "lava", { ...middle, y: anvil.y + 1 }, { count: 2, spread: { x: 0.1, y: 0.05, z: 0.1 } });
      yield ticks(body, SMELT / 8);
    }
    forge(body);
    if (!forgeable(town, me, body.glow)) again = Math.min(again, system.currentTick + 20);
  }
};

function forge(body) {
  const { me, town, entity } = body, iron = toolIron(town), at = entity.location;
  if (!tooled(town) && iron > 0 && has(me, RAW) + has(me, IRON) >= iron) {
    const raw = Math.min(iron, has(me, RAW));
    if (raw) spend(me, RAW, raw);
    if (iron > raw) spend(me, IRON, iron - raw);
    town.life.toolsDay = today();
    save();
    sound(entity.dimension, "SMITHING_TABLE_USE", at, { volume: 0.8 });
    particle(entity.dimension, "happy_villager", { ...at, y: at.y + 1.4 }, { count: 6, spread: { x: 0.4, y: 0.3, z: 0.4 } });
    return;
  }
  const melt = MELTS.find(([raw]) => has(me, raw)), coal = COALS.find(id => has(me, id));
  if (!melt || body.glow <= 0 && !coal) return;
  if (body.glow <= 0) {
    spend(me, coal);
    body.glow = PER_COAL;
  }
  body.glow--;
  spend(me, melt[0]);
  carry(me, melt[1]);
  particle(entity.dimension, "flame", { ...at, y: at.y + 1.1 }, { count: 6, spread: { x: 0.3, y: 0.2, z: 0.3 }, speed: 0.01 });
  sound(entity.dimension, "FIRE_EXTINGUISH", at, { volume: 0.25, pitch: 1.6 });
}

// ------------------------------------------------------------------------------------------------ Wirt, Händler, Kartograf, Glasbläser
function* keep(body) {
  const { me, town, entity } = body, dimension = dimensionOf(town);
  if (!workplaceOf(town, me)) return yield* jobless(body);
  body.idle = undefined;
  for (;;) {
    if (me.job === "innkeeper" && me.cooked !== today() && !late() && pantry(town) > 0) {
      const chest = nearestChest(town, entity.location);
      if (chest) yield* toChest(body, chest);
      me.cooked = today();
      save();
    }
    const shop = yield* toPlace(body);
    if (!shop) return;
    if (me.job === "glassblower") {
      const bench = spot(shop, planOf(shop).at.bench ?? [-2, 1, -1]);
      face(entity, { x: bench.x + 0.5, y: bench.y, z: bench.z + 0.5 });
      hold(body, JOBS.glassblower.tool);
      // die Pfeife drehen und blasen; ab und zu klingt das Glas
      for (let i = 0; i < 3; i++) {
        gesture(entity, "work");
        sound(dimension, "FIRECHARGE_USE", bench, { volume: 0.15, pitch: 1.6 + Math.random() * 0.2 });
        particle(dimension, "small_flame", { x: bench.x + 0.5, y: bench.y + 0.9, z: bench.z + 0.5 }, { count: 3, spread: { x: 0.15, y: 0.05, z: 0.15 } });
        yield 15;
        if (i === 1) sound(dimension, "AMETHYST_BLOCK_CHIME", bench, { volume: 0.4, pitch: 1.3 });
        yield 15;
      }
      continue;
    }
    hold(body, undefined);
    // er sieht sich um; wer ihn anspricht, wird bedient (trade.js)
    const door = spot(shop, planOf(shop).door);
    face(entity, { x: door.x + 0.5 + Math.random() * 6 - 3, y: door.y, z: door.z + 0.5 + Math.random() * 6 - 3 });
    if (Math.random() < 0.15) gesture(entity, "wave");
    yield 100 + Math.floor(Math.random() * 60);
  }
}
for (const job of ["innkeeper", "merchant", "cartographer", "glassblower"]) jobTasks[job] = keep;
