// Probe: Entstehen Erze, Blumen, Feldfrüchte, Kristalle und die eigenen Biome wirklich? Zählt in frisch erzeugten Chunks nach.
import { BlockPermutation, BlockTypes, BlockVolume, system, world } from "@minecraft/server";
import { written } from "../core/lands.js";
import { clearTrees } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { Slate } from "../world/slate.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";
const BIOMES = ["ash_fields", "frost_peaks", "storm_coast", "primeval_forest", "rock_gorges", "coral_coast", "royal_meadows", "mist_moor", "dragon_graveyard", "wisteria_vale"].map(n => MOD + n);
/** Was die Landschaft eines Biomes ausmacht: Mindestens eines davon muss in der gezählten Fläche stehen. */
const SIGNS = {
  ash_fields: ["charred_log", "ash_layer", "ember_vent", "glowing_volcanic_rock"], frost_peaks: ["frost_crystal", "glacier_ice", "frost_flower", "icicle"],
  storm_coast: ["storm_crystal", "fulgurite", "charged_stormstone"], primeval_forest: ["ancient_log", "ancient_leaves", "gnarled_roots", "glowcap"],
  rock_gorges: ["amber_cluster", "amber_crystal", "rubble"], coral_coast: ["nacre_block", "cockle_shells", "scallop_shells", "glow_coral", "minecraft:brain_coral_block", "minecraft:tube_coral_block", "minecraft:jungle_log"],
  royal_meadows: ["lavender", "garden_rose"], mist_moor: ["reeds", "peat", "moonflower", "quagmire"],
  dragon_graveyard: ["dragon_bone_block", "petrified_horn", "withered_log", "rust_dragon_fossil", "dragon_fossil", "dragon_thorn"],
  wisteria_vale: ["violet_wisteria_leaves", "white_wisteria_leaves", "pink_wisteria_leaves", "violet_wisteria_vines", "vale_iris", "rune_ore"],
};
const SIZE = 80; // Kantenlänge der gezählten Fläche: fünf Chunks
const short = id => id.replace("minecraft:", "").replace(MOD, "");
const list = counts => [...counts].sort((a, b) => b[1] - a[1]).map(([k, n]) => `${short(k)} ${n}`).join(", ");

/** Lädt eine Fläche rund um eine Stelle, zählt und gibt sie wieder frei. */
async function area(dimension, name, x, z, run) {
  const from = { x: Math.floor(x / 16) * 16 - 32, y: 0, z: Math.floor(z / 16) * 16 - 32 };
  const to = { x: from.x + SIZE - 1, y: 0, z: from.z + SIZE - 1 };
  await world.tickingAreaManager.createTickingArea(name, { dimension, from, to });
  await system.waitTicks(20);
  try {
    return await run(from, to);
  } finally {
    world.tickingAreaManager.removeTickingArea(name);
  }
}

/** Zählt alle Blöcke der Mod in einer Fläche, Scheibe für Scheibe. */
async function count(dimension, from, low, high, types, by) {
  for (let y = low; y < high; y += 16) {
    for (let x = 0; x < SIZE; x += 16) {
      for (let z = 0; z < SIZE; z += 16) {
        const a = { x: from.x + x, y, z: from.z + z };
        const found = dimension.getBlocks(new BlockVolume(a, { x: a.x + 15, y: Math.min(high, y + 16) - 1, z: a.z + 15 }), { includeTypes: types }, true);
        if (!found.getCapacity()) continue;
        for (const at of found.getBlockLocationIterator()) {
          const id = dimension.getBlock(at)?.typeId;
          if (id) by.set(id, (by.get(id) ?? 0) + 1);
        }
      }
    }
    await system.waitTicks(1);
  }
  return by;
}

/** Das nächste Biom dieser Art, höchstens 2.000 Blöcke weit (eine unbegrenzte Suche rechnet manchmal eine Minute). */
const closest = (dimension, id) => dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, id, { boundingSize: { x: 4096, y: 128, z: 4096 } });

for (const id of BIOMES) {
  probe(`Biom ${short(id)}`, async ({ ok, dimension }) => {
    const at = closest(dimension, id);
    if (!at) return void console.warn(`[KAW] BIOM ${short(id)}: bei diesem Weltsamen nicht in der Nähe`);
    await area(dimension, "kaw_" + short(id), at.x, at.z, async (from, to) => {
      const top = new Map(), biomes = new Map();
      for (let x = from.x; x <= to.x; x += 5) {
        for (let z = from.z; z <= to.z; z += 5) {
          const block = dimension.getTopmostBlock({ x, z });
          if (!block) continue;
          const biome = dimension.getBiome(block.location).id;
          biomes.set(biome, (biomes.get(biome) ?? 0) + 1);
          if (biome === id) top.set(block.typeId, (top.get(block.typeId) ?? 0) + 1);
        }
      }
      console.warn(`[KAW] BIOM ${short(id)} bei ${Math.round(at.x)} ${Math.round(at.z)}: Biome [${list(biomes)}] oben [${list(top)}]`);
      ok(biomes.get(id) > 10, `${id}: kaum Fläche`);
      const grown = await count(dimension, from, 40, 200, SIGNS[short(id)].map(n => (n.includes(":") ? n : MOD + n)), new Map());
      console.warn(`[KAW] LANDSCHAFT ${short(id)}: ${list(grown) || "nichts"}`);
      ok(grown.size > 0, `${id}: nichts gewachsen`);
    });
  }, { seconds: 60 });
}

/** In neuem Land der Oberwelt trägt jedes Biom unseren Namen – sonst setzte Minecraft dort wieder seine Dörfer und Tempel hin (tools/kaw/lands.py). */
probe("Kein Land für Standard-Bauwerke", async ({ ok, dimension }) => {
  const old = new Map();
  let seen = 0;
  for (const [i, [x, z]] of [[700, -300], [-1300, 900], [2600, 1800], [-400, -2900]].entries()) {
    await area(dimension, "kaw_name" + i, x, z, async (from, to) => {
      for (let px = from.x + 8; px <= to.x; px += 16) for (let pz = from.z + 8; pz <= to.z; pz += 16) for (const y of [-48, -8, 32, 68, 110]) {
        const id = written(dimension, { x: px, y, z: pz });
        seen++;
        if (!id?.startsWith(MOD)) old.set(id, (old.get(id) ?? 0) + 1);
        // … und trotzdem heißt es für jedes Script wie in Minecraft
        ok(!dimension.getBiome({ x: px, y, z: pz }).id.startsWith(`${MOD}mc_`), `${id} bleibt unübersetzt`);
      }
    });
  }
  ok(!old.size, `noch unter altem Namen: ${list(old)} von ${seen}`);
  for (const id of ["plains", "forest", "ocean", "deep_dark"]) ok(!!dimension.calculateClosestBiomeFromSeed({ x: 0, y: 0, z: 0 }, `minecraft:${id}`, { boundingSize: { x: 4096, y: 256, z: 4096 } }), `${id} ist nicht zu finden`);
}, { seconds: 120 });

const ORES = ["carbon", "gemstone", "konterit", "aetherit", "draconium", "mithril", "rock_salt", "tin", "titanium", "ruby", "sapphire"].flatMap(n => [`${MOD}${n}_ore`, `${MOD}deepslate_${n}_ore`]);
const PLANTS = ["lavender", "garden_rose", "fire_lily", "frost_flower", "moonflower", "rice", "strawberry_bush", "mint_bush", "heart_crystal_formation", "mana_crystal_formation"].map(n => MOD + n);

/** Die Baum-Features von Minecraft tragen unsere Gestalt (tools/kaw/trees.py) – mit so viel Laub, wie das Spiel seinen eigenen nie gibt. */
probe("Bäume von Minecraft", async ({ ok, dimension, at, wait }) => {
  const box = (low, high) => new BlockVolume({ x: at.x - 14, y: at.y + low, z: at.z - 14 }, { x: at.x + 14, y: at.y + high, z: at.z + 14 });
  for (const [tree, wood, least] of [["oak", "oak", 150], ["fancy_oak", "oak", 200], ["birch", "birch", 100], ["spruce", "spruce", 130], ["savanna", "acacia", 80],
    ["roofed", "dark_oak", 250], ["cherry", "cherry", 330]]) {
    dimension.fillBlocks(box(-1, -1), "minecraft:grass_block");
    const done = dimension.placeFeature(`minecraft:${tree}_tree_feature`, at);
    await wait(2);
    const count = id => { let n = 0; for (const where of dimension.getBlocks(box(0, 20), { includeTypes: [id] }, true).getBlockLocationIterator()) n += where ? 1 : 0; return n; };
    const leaves = count(`minecraft:${wood}_leaves`), logs = count(`minecraft:${wood}_log`);
    ok(done && logs > 6 && leaves >= least, `${tree}: ${logs} Holz, ${leaves} Laub`);
    for (const y of [0, 7, 14]) dimension.fillBlocks(box(y, y + 6), "minecraft:air");
  }
}, { seconds: 60 });

/** Roden (world/ground.js): Steht der Stamm auf dem Bauplatz, geht auch der Ast mit, der darüber hinausragt. Nachbarbaum, Balken und Hecke bleiben. */
probe("Roden ohne schwebende Äste", async ({ equal, dimension, at, wait }) => {
  const put = (x, y, z, id, states) => dimension.setBlockPermutation({ x: at.x + x, y: at.y + y, z: at.z + z }, BlockPermutation.resolve(`minecraft:${id}`, states));
  const lies = { pillar_axis: "x" }, id = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).typeId.replace("minecraft:", "");
  for (let y = 0; y < 6; y++) { put(1, y, 0, "oak_log"); put(10, y, 0, "birch_log"); }
  for (let x = 2; x < 7; x++) put(x, 5, 0, "oak_log", lies);
  for (const x of [5, 6, 7]) for (const z of [-1, 0, 1]) for (const y of [4, 6]) put(x, y, z, "oak_leaves");
  for (const z of [-1, 1]) for (const y of [3, 4]) put(10, y, z, "birch_leaves");
  for (let y = 0; y < 3; y++) put(5, y, 9, "stone_bricks");
  for (let x = 6; x < 10; x++) put(x, 2, 9, "oak_log", lies);
  put(8, 0, -8, "oak_leaves", { persistent_bit: true });
  await new Promise(done => system.runJob((function* () {
    yield* clearTrees(dimension, at.x - 12, at.y - 1, at.z - 12, at.x + 3, at.y + 14, at.z + 12, name => !!BlockTypes.get(name));
    done();
  })()));
  await wait(2);
  equal([id(1, 2, 0), id(6, 5, 0), id(7, 4, 1), id(5, 6, -1)], ["air", "air", "air", "air"], "Stamm, Ast und Laub sind fort");
  equal([id(10, 3, 0), id(10, 4, 1), id(9, 2, 9), id(8, 0, -8)], ["birch_log", "birch_leaves", "oak_log", "oak_leaves"], "Nachbarbaum, Balken und Hecke stehen noch");
});

probe("Erze", async ({ ok, dimension }) => {
  const all = new Map(), open = new Map();
  let chunks = 0;
  for (const [i, [x, z]] of [[600, 600], [-900, 500], [1500, -1200], [-2000, -1500]].entries()) {
    await area(dimension, "kaw_erz" + i, x, z, async from => {
      await count(dimension, from, -64, 112, [...ORES, `${MOD}wyvernit_ore`, `${MOD}echo_crystal_ore`], all);
      await count(dimension, from, -64, 160, PLANTS, all);
      chunks += (SIZE / 16) ** 2;
      // wie viele liegen offen an einer Höhle?
      for (const ore of ["gemstone", "draconium", "mithril", "carbon"]) {
        for (const at of dimension.getBlocks(new BlockVolume({ x: from.x, y: -64, z: from.z }, { x: from.x + 47, y: 15, z: from.z + 47 }), { includeTypes: [`${MOD}${ore}_ore`, `${MOD}deepslate_${ore}_ore`] }, true).getBlockLocationIterator()) {
          const b = dimension.getBlock(at);
          const free = [b.above(), b.below(), b.north(), b.south(), b.west(), b.east()].some(n => n && (n.isAir || n.isLiquid));
          const [n, m] = open.get(ore) ?? [0, 0];
          open.set(ore, [n + 1, m + (free ? 1 : 0)]);
        }
      }
    });
  }
  console.warn(`[KAW] ERZE je Chunk (${chunks} Chunks): ${[...all].sort((a, b) => b[1] - a[1]).map(([k, n]) => `${short(k)} ${(n / chunks).toFixed(2)}`).join(", ")}`);
  console.warn(`[KAW] OFFEN: ${[...open].map(([k, [n, m]]) => `${k} ${m} von ${n}`).join(", ")}`);
  for (const n of ["carbon", "gemstone", "aetherit", "draconium", "mithril", "rock_salt", "tin", "titanium", "ruby", "sapphire"]) ok((all.get(`${MOD}${n}_ore`) ?? 0) + (all.get(`${MOD}deepslate_${n}_ore`) ?? 0) > 0, `kein ${n}`);
}, { seconds: 240 });

/** Eine äußere Insel: Je nach Weltsamen ist an derselben Stelle Land oder Leere. */
async function island() {
  const dimension = world.getDimension("the_end");
  for (const [i, [x, z]] of [[1300, 1300], [1300, -1300], [-1300, 1300], [-1300, -1300], [1900, 0], [0, 1900], [-1900, 0], [0, -1900]].entries()) {
    const land = await area(dimension, "kaw_insel" + i, x, z, from => {
      let n = 0;
      for (let a = 0; a < SIZE; a += 8) for (let b = 0; b < SIZE; b += 8) if (dimension.getTopmostBlock({ x: from.x + a, z: from.z + b })) n++;
      return n;
    });
    if (land > 40) return [x, z];
  }
  return undefined;
}

// Das Nether hört bei 0 und 128 auf: Was dort hinausragt (Fundamente, Dächer), fällt weg, und der Rest des Abschnitts wird trotzdem gesetzt
probe("Tafel am Rand der Welt", async ({ equal }) => {
  const nether = world.getDimension("nether"), x = 4007, z = 4009;
  await withLoaded(nether, { x0: x, z0: z, x1: x + 2, z1: z + 2 }, async () => {
    const slate = new Slate(nether);
    slate.run(x, z, -9, 6, "minecraft:gold_block");
    slate.slab(x + 1, 120, z, x + 2, 140, z + 1, "minecraft:gold_block");
    slate.pluck(x, 131, z + 1, "minecraft:air");
    await work(slate.carve(), "Setzen");
    equal([[x, 0, z], [x, 6, z], [x + 1, 121, z], [x + 2, 127, z + 1]].map(([a, y, b]) => nether.getBlock({ x: a, y, z: b })?.typeId), Array(4).fill("minecraft:gold_block"), "bis an den Rand gesetzt");
  });
});

probe("Unterwelt und Ende", async ({ ok }) => {
  const land = await island();
  if (!ok(land, "keine äußere Insel gefunden")) return;
  for (const [world_, x, z, low, high, types] of [
    ["nether", 200, 200, 0, 128, ["fire_opal_ore", "blackstone_fire_opal_ore", "ember_peppers", "fire_fig_bush", "ash_leek_bush"]],
    ["the_end", ...land, 0, 112, ["phasit_ore", "float_berry_bush", "pearl_onion_bush"]],
    ["the_end", 0, 0, 0, 112, ["phasit_ore", "float_berry_bush", "pearl_onion_bush"]]]) {
    const dimension = world.getDimension(world_), found = new Map(), biomes = new Map();
    await area(dimension, `kaw_${world_}_${x}`, x, z, async (from, to) => {
      await count(dimension, from, low, high, types.map(n => MOD + n), found);
      for (let a = from.x; a <= to.x; a += 8) for (let b = from.z; b <= to.z; b += 8) {
        const id = dimension.getBiome({ x: a, y: 64, z: b }).id;
        biomes.set(id, (biomes.get(id) ?? 0) + 1);
      }
    });
    console.warn(`[KAW] ${world_} bei ${x} ${z} (25 Chunks): ${list(found) || "nichts"} – Biome ${list(biomes)}`);
    if (world_ === "nether") ok(found.size > 0, "nichts im Nether");
    else ok(x === 0 ? !found.size : (found.get(MOD + "phasit_ore") ?? 0) > 0, x === 0 ? "Phasit auf der Hauptinsel" : "kein Phasit auf den äußeren Inseln");
  }
}, { seconds: 200 });

const REALMS = ["ender_moss", "enderwood_log", "chorus_moss", "star_quartz", "ender_mycelium", "ender_mushroom_stem", "ender_fern", "ender_bell"].map(n => MOD + n);

/** Wo welche Gegend liegt, ist in jeder Welt gleich (das Rauschen kennt den Weltsamen nicht) – ob dort gerade eine Insel ist, nicht. */
const LANDS = [["Enderwald", "ender_moss", 1300, 1300], ["Sternquarz", "star_quartz", 200, -1700], ["Pilzwald", "ender_mycelium", 3300, 2100], ["Chorusdickicht", "chorus_moss", -3600, 200]];

probe("Gegenden im Ende", async ({ ok }) => {
  const dimension = world.getDimension("the_end");
  let seen = 0;
  for (const [name, sign, x, z] of LANDS) {
    const found = new Map();
    const land = await area(dimension, "kaw_" + sign, x, z, async from => {
      let n = 0;
      for (let a = 0; a < SIZE; a += 8) for (let b = 0; b < SIZE; b += 8) if (dimension.getTopmostBlock({ x: from.x + a, z: from.z + b })) n++;
      if (n > 40) await count(dimension, from, 0, 112, REALMS, found);
      return n > 40;
    });
    console.warn(`[KAW] ENDE ${name} bei ${x} ${z}: ${land ? list(found) || "nichts" : "hier ist keine Insel"}`);
    if (!land) continue;
    seen++;
    ok(found.has(MOD + sign), `${name}: kein ${sign}`);
  }
  ok(seen > 0, "nirgends eine Insel");
}, { seconds: 200 });
