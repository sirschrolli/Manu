// Der Holzfäller: sucht natürliche Bäume rund um seine Hütte (nie das Holz eines Hauses), fällt sie von oben, pflanzt nach und zieht in der Not
// selbst Setzlinge hoch.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { particle, sound } from "../../core/fx.js";
import { face, go, stroll } from "../../core/mind.js";
import { STROLL, changed, standNear } from "../../core/walk.js";
import { boughs } from "../../world/boughs.js";
import { work } from "../../world/pace.js";
import { Slate } from "../../world/slate.js";
import { gesture, hold, jobTasks } from "../citizens.js";
import { bounds, inside } from "../plans.js";
import { P, dimensionOf, houseAt, workplaceOf } from "../state.js";
import { material } from "../storage.js";
import { broke, struck } from "../strokes.js";
import { JOBS } from "../types.js";
import { lack } from "../work.js";
import { bagCount, carry, closing, deliver, haul, jobless, ticks } from "./goods.js";

const RANGE = 24, LOAD = 32, MOST = 96, NURSERY = 5;
const WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak"], OWN = ["abysswood", "coralwood", "enderwood", "glimmerwood", "kelpwood", "pearlwood", "shadow", "wisteria"];
const LOGS = [...WOODS.map(w => `minecraft:${w}_log`), ...OWN.map(w => `kingdomsatwar:${w}_log`)];
const saplingOf = log => (log === "minecraft:mangrove_log" ? "minecraft:mangrove_propagule" : log.replace(/_log$/, "_sapling"));
const SAPLINGS = LOGS.map(saplingOf);
const EARTH = new Set(["minecraft:dirt", "minecraft:grass_block", "minecraft:coarse_dirt", "minecraft:podzol", "minecraft:mycelium", "minecraft:dirt_with_roots", "minecraft:moss_block", "minecraft:mud"]);
const COLD = /taiga|frozen|cold|snow|ice|grove|_peaks/;
const id3 = p => `${p.x},${p.y},${p.z}`;

const free = (town, hut, p) => !houseAt(town, p, 1) || inside(bounds(hut), p, 1);

/** Alle Stämme rund um die Hütte (in Scheiben gesucht, damit es kein Ruckeln gibt): Map „x,y,z“ -> Ort */
function* logsAround(town, hut) {
  const dimension = dimensionOf(town), [cx, cy, cz] = hut.at, found = new Map();
  for (let z = cz - RANGE; z <= cz + RANGE; z += 7) {
    try {
      const volume = new BlockVolume({ x: cx - RANGE, y: cy - 10, z }, { x: cx + RANGE, y: cy + 26, z: Math.min(z + 6, cz + RANGE) });
      for (const p of dimension.getBlocks(volume, { includeTypes: LOGS }, true).getBlockLocationIterator()) if (free(town, hut, p)) found.set(id3(p), { x: p.x, y: p.y, z: p.z });
    } catch {
      // ein Stück ist nicht geladen
    }
    yield 1;
  }
  return found;
}

/** Der nächste richtige Baum: { base, logs (von unten nach oben), log } */
export function* findTree(town, hut) {
  const dimension = dimensionOf(town), all = yield* logsAround(town, hut), [cx, , cz] = hut.at;
  const feet = [...all.values()].filter(p => !all.has(id3({ ...p, y: p.y - 1 }))).sort((a, b) => (a.x - cx) ** 2 + (a.z - cz) ** 2 - (b.x - cx) ** 2 - (b.z - cz) ** 2);
  let tried = 0;
  for (let base of feet) {
    if (!EARTH.has(dimension.getBlock({ ...base, y: base.y - 1 })?.typeId)) continue;
    if (++tried > 40) break;                                              // (erst hier gezählt: Die Hütte hat selbst Balken und Holzstapel, im zweiten Entwurf vierzig – dahinter kam er nie zu einem Baum)
    // Wurzeln und dicke Stämme stecken einen Block tief im Boden: Das Stück dort wird zu Erde, der Baum beginnt darüber (sonst bliebe ein Loch)
    const above = all.get(id3({ ...base, y: base.y + 1 }));
    if (above && [[1, 0], [-1, 0], [0, 1], [0, -1]].every(([x, z]) => /dirt|grass_block|podzol|mycelium|moss_block|mud|stone|_log$/.test(dimension.getBlock({ x: base.x + x, y: base.y, z: base.z + z })?.typeId ?? ""))) {
      dimension.getBlock(base).setType("minecraft:dirt");
      all.delete(id3(base));
      base = above;
    }
    const seen = new Set([id3(base)]), open = [base], logs = [];
    while (open.length && logs.length < MOST) {
      const cur = open.shift();
      logs.push(cur);
      for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy <= 1; dy++) for (let dz = -1; dz <= 1; dz++) {
        const next = all.get(id3({ x: cur.x + dx, y: cur.y + dy, z: cur.z + dz }));
        if (!next || seen.has(id3(next)) || Math.abs(next.x - base.x) > 7 || Math.abs(next.z - base.z) > 7) continue;
        seen.add(id3(next));
        open.push(next);
      }
    }
    // ein Baum hat Laub; ein Pfahl oder Balken nicht
    const leafy = logs.some(p => p.y >= base.y + 2 && [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, 0, 1], [0, 0, -1]].some(([dx, dy, dz]) => /_leaves/.test(dimension.getBlock({ x: p.x + dx, y: p.y + dy, z: p.z + dz })?.typeId ?? "")));
    if (leafy) return { base, logs: logs.sort((a, b) => a.y - b.y), log: dimension.getBlock(base).typeId };
    yield 1;
  }
  return undefined;
}

/** Welches Holz bei der Hütte wächst (fürs Nachholen): das des nächsten Baums – sonst, was zum Land passt. */
export function* woodAround(town, hut) {
  const dimension = dimensionOf(town), all = yield* logsAround(town, hut), [cx, , cz] = hut.at;
  const [near] = [...all.values()].sort((a, b) => (a.x - cx) ** 2 + (a.z - cz) ** 2 - (b.x - cx) ** 2 - (b.z - cz) ** 2);
  return near && dimension.getBlock(near)?.typeId || (COLD.test(dimension.getBiome(P(hut.at))?.id) ? "minecraft:spruce_log" : "minecraft:oak_log");
}

const woodNeeded = town => (town.sites.length ? Math.min(16, lack(town, town.sites[0])[0]) : 0);
const woodIn = id => (material(id)?.[0] === 0 ? material(id)[1] : 0);

jobTasks.lumberjack = function* (body) {
  const { me, town, entity } = body, hut = workplaceOf(town, me), dimension = dimensionOf(town);
  if (!hut) return yield* jobless(body);
  body.idle = undefined;
  let tree;
  for (;;) {
    if (!tree && (yield* haul(body, woodNeeded, woodIn))) continue;
    if (bagCount(me) >= LOAD || !tree && bagCount(me) && closing(me)) {
      yield* deliver(body);
      yield 10;
      continue;
    }
    if (!tree) {
      tree = closing(me, 300) ? undefined : yield* findTree(town, hut);
      if (!tree) {
        yield* nurse(body, hut);
        continue;
      }
      body.idle = undefined;
      tree.high = tree.logs.at(-1).y;
    }
    const top = tree.logs.at(-1);
    if (!top) {
      work(shed(dimension, tree), "Laub");
      replant(dimension, tree);
      body.sapling = saplingOf(tree.log);
      gesture(entity, "work");
      tree = undefined;
      yield 10;
      continue;
    }
    // (Ein Block lebt mit der Welt: `block.typeId` nach einem yield ist, was dann dort steht. Fällte derweil ein anderer den Stamm, trüge er Luft nach Hause.)
    const block = dimension.getBlock(top), kind = block?.typeId;
    if (!block || !LOGS.includes(kind)) {
      tree.logs.pop();
      continue;
    }
    hold(body, JOBS.lumberjack.tool);
    const { base } = tree;
    if (Math.hypot(entity.location.x - base.x - 0.5, entity.location.z - base.z - 0.5) > 2.6) {
      const stand = standNear(dimension, base, { from: 1, to: 2, up: 1, down: 2 });
      yield* go(body, stand ?? { x: base.x + 0.5, y: base.y, z: base.z + 0.5 }, { reach: stand ? 1.5 : 2.6, up: 3, wait: 60, patience: 700 });
    }
    face(entity, { x: base.x + 0.5, y: base.y, z: base.z + 0.5 });
    for (let i = 0; i < 3; i++) {
      gesture(entity, "work");
      struck(dimension, top, kind);
      yield ticks(body, 6);
    }
    if (dimension.getBlock(top)?.typeId !== kind) continue;
    carry(me, kind);
    broke(dimension, top, kind);
    block.setType("minecraft:air");
    changed(dimension, top);
    tree.logs.pop();
  }
};

let leaves;
/** Mit dem letzten Stamm fällt auch das Laub, alles auf einmal: Sonst verginge es über Minuten Blatt für Blatt, und jedes Blatt lässt seinen 16er-Würfel auf den
 *  Geräten der Spieler neu zeichnen. Was an einem anderen Baum hängt oder von Hand gesetzt ist, bleibt. */
function* shed(dimension, { base, high }) {
  leaves ??= LOGS.map(log => log.replace(/_log$/, "_leaves")).concat("minecraft:azalea_leaves", "minecraft:azalea_leaves_flowered").filter(id => BlockTypes.get(id));
  const slate = new Slate(dimension);
  yield* boughs(slate, [base.x, base.y, base.z, base.x, Math.min(high + 6, dimension.heightRange.max - 1), base.z], LOGS.filter(id => BlockTypes.get(id)), leaves);
  yield* slate.carve();
}

function replant(dimension, { base, log }) {
  const block = dimension.getBlock(base);
  if (!block?.isAir || !EARTH.has(block.below(1)?.typeId)) return;
  block.setType(saplingOf(log));
  sound(dimension, "GRASS_PLACE", base, { volume: 0.8 });
}

/** Kein Baum in der Nähe: Er zieht selbst welche hoch (bis zu fünf Setzlinge) und pflegt sie. */
function* nurse(body, hut) {
  const { town, entity } = body, dimension = dimensionOf(town), [cx, cy, cz] = hut.at;
  body.idle = "no_tree";
  hold(body, undefined);
  let young = [];
  try {
    young = [...dimension.getBlocks(new BlockVolume({ x: cx - RANGE, y: cy - 8, z: cz - RANGE }, { x: cx + RANGE, y: cy + 8, z: cz + RANGE }), { includeTypes: SAPLINGS }, true).getBlockLocationIterator()]
      .filter(p => free(town, hut, p));
  } catch {
    // nicht ganz geladen
  }
  yield 1;
  const place = young.length < NURSERY && Math.random() < 0.5 ? clearing(town, hut) : undefined, at = place ?? young[Math.floor(Math.random() * young.length)];
  if (!at) return yield* stroll(body, { x: cx, y: cy, z: cz }, 8, { pauses: [80, 160] });
  yield* go(body, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { speed: STROLL, reach: 3, wait: 60, patience: 500 });      // (eine Fichte hat ihre Zweige bis zum Boden)
  face(entity, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  for (let i = 0; i < 4; i++) {
    gesture(entity, "hoe");
    yield ticks(body, 60);
    const block = dimension.getBlock(at);
    if (!block) return;
    if (block.isAir && EARTH.has(block.below(1)?.typeId)) {
      block.setType(body.sapling ?? (COLD.test(dimension.getBiome(at)?.id) ? "minecraft:spruce_sapling" : "minecraft:oak_sapling"));
      sound(dimension, "GRASS_PLACE", at, { volume: 0.8 });
      return;
    }
    if (!SAPLINGS.includes(block.typeId)) return;                          // vielleicht ist er gerade zum Baum geworden
    particle(dimension, "happy_villager", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { count: 3, spread: 0.25 });
    if (Math.random() > 1 / 7) continue;
    // gepflegte Setzlinge wachsen schneller: erst kräftiger, dann zum Baum
    if (block.permutation.getState("age_bit") === false) block.setPermutation(block.permutation.withState("age_bit", true));
    else return grow(dimension, at, block.typeId);
  }
}

function clearing(town, hut) {
  const dimension = dimensionOf(town), [cx, cy, cz] = hut.at;
  for (let i = 0; i < 24; i++) {
    const a = Math.random() * Math.PI * 2, r = 6 + Math.random() * 10, x = Math.round(cx + Math.cos(a) * r), z = Math.round(cz + Math.sin(a) * r);
    let top;
    try {
      // (Gleich nach dem Laden der Welt nennt das Spiel mitunter einen Block, nach dessen Art man noch nicht fragen darf)
      top = dimension.getTopmostBlock({ x, z });
      if (!top || !EARTH.has(top.typeId)) continue;
    } catch {
      continue;
    }
    if (Math.abs(top.y + 1 - cy) > 8) continue;
    const p = { x, y: top.y + 1, z };
    if (!free(town, hut, p) || inside(bounds(hut), p, 1) || town.up && Math.hypot(x - town.banner[0], z - town.banner[2]) < 10) continue;
    // Abstand zu anderen Setzlingen, Mauern und Zäunen
    let room = true;
    for (let dx = -2; dx <= 2 && room; dx++) for (let dz = -2; dz <= 2 && room; dz++) room = !!dimension.getBlock({ x: x + dx, y: p.y, z: z + dz })?.isAir || /grass|fern|flower/.test(dimension.getBlock({ x: x + dx, y: p.y, z: z + dz })?.typeId ?? "");
    if (room) return p;
  }
  return undefined;
}

/** Aus einem Setzling wird ein kleiner Baum. */
export function grow(dimension, at, sapling) {
  const wood = sapling.replace(/_sapling$|_propagule$/, ""), log = `${wood}_log`, leaves = `${wood}_leaves`, cone = /spruce/.test(wood), height = cone ? 6 : 4 + Math.floor(Math.random() * 3);
  for (let y = 1; y <= height + 2; y++) if (!dimension.getBlock({ x: at.x, y: at.y + y, z: at.z })?.isAir) return false;
  const set = (x, y, z, id) => {
    const block = dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z });
    if (block && (block.isAir || y === 0 && !x && !z)) block.setType(id);
  };
  for (let y = 0; y < height; y++) {
    const block = dimension.getBlock({ x: at.x, y: at.y + y, z: at.z });
    block.setType(log);
    changed(dimension, block.location);
  }
  const layers = cone ? [[2, 2], [3, 1], [4, 2], [5, 1], [6, 1], [7, 0]] : [[height - 3, 2], [height - 2, 2], [height - 1, 1], [height, 1]];
  for (const [y, r] of layers) for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) if (Math.abs(x) + Math.abs(z) < 2 * r || r === 0 || r === 2 && Math.random() < 0.4) set(x, y, z, leaves);
  sound(dimension, "dig.grass", at, { pitch: 0.8 });
  return true;
}
export { P };
