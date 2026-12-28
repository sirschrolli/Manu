// Essen gibt es nur noch an den Kochstellen: Weder Crafter (er nimmt dieselben Rezepte wie die Werkbank) noch Ofen, Räucherofen und Lagerfeuer machen welches. Umpacken geht weiter (Seetangblock,
// Honigblock, Käselaib), Eisen schmilzt, und Küchenherd und Backofen baut man aus dem, was der erste Tag hergibt. Abgeschaltet werden die Rezepte in tools/kaw/homecooking.py.
import { ItemStack } from "@minecraft/server";
import { HOME } from "../data/recipes_home.js";
import { probe } from "./lib/probe.js";

const w = "wheat", _ = undefined, G = "gold_ingot", N = "gold_nugget";
/** Minecrafts Rezepte so, wie man sie bis 1.0.12 ins Gitter legte */
const OLD = {
  bread: [w, w, w], cookie: [w, "cocoa_beans", w], cake: ["milk_bucket", "milk_bucket", "milk_bucket", "sugar", "egg", "sugar", w, w, w], golden_apple: [G, G, G, G, "apple", G, G, G, G],
  golden_carrot: [N, N, N, N, "carrot", N, N, N, N], mushroom_stew: ["red_mushroom", "brown_mushroom", "bowl"], pumpkin_pie: ["pumpkin", "sugar", "egg"],
  beetroot_soup: ["beetroot", "beetroot", "beetroot", "beetroot", "beetroot", "beetroot", "bowl"], rabbit_red: ["cooked_rabbit", "carrot", "baked_potato", "red_mushroom", "bowl"],
  rabbit_brown: ["cooked_rabbit", "carrot", "baked_potato", "brown_mushroom", "bowl"], rabbit_shelf: ["cooked_rabbit", "carrot", "baked_potato", "shelf_mushroom", "bowl"],
  ...Object.fromEntries(["allium", "azure_bluet", "blue_orchid", "closed_eyeblossom", "cornflower", "dandelion", "golden_dandelion", "lily_of_the_valley", "open_eyeblossom", "oxeye_daisy", "poppy", "torchflower",
    "orange_tulip", "pink_tulip", "red_tulip", "white_tulip", "wither_rose"].map(flower => [`stew_${flower}`, ["red_mushroom", "brown_mushroom", "bowl", flower]])),
};
/** Was weiter geht: Gitter -> was herauskommt */
const STAYS = [
  [["dried_kelp_block"], "minecraft:dried_kelp×9"], [["honey_block", "glass_bottle", "glass_bottle", "glass_bottle", "glass_bottle"], "minecraft:honey_bottle×4"], [["sugar_cane"], "minecraft:sugar×1"],
  [["kingdomsatwar:cheese_wheel"], /^kingdomsatwar:cheese×/], [["iron_ingot", _, "iron_ingot", _, "iron_ingot"], "minecraft:bucket×1"],
  [["cobblestone", "cobblestone", "cobblestone", "cobblestone", "furnace", "cobblestone", "oak_log", "oak_log", "oak_log"], "kingdomsatwar:kitchen_stove×1"],
  [["cobblestone", "cobbled_deepslate", "blackstone", "cobblestone", "furnace", "cobblestone", "birch_log", "oak_log", "oak_log"], "kingdomsatwar:kitchen_stove×1"],
  [["cobblestone", "cobblestone", "cobblestone", "cobblestone", "campfire", "cobblestone", "cobblestone", "cobblestone", "cobblestone"], "kingdomsatwar:bake_oven×1"],
  [["iron_ingot", "stick", _, "oak_slab", "oak_slab"], "kingdomsatwar:cutting_board×1"],
];
const full = id => (id.includes(":") ? id : `minecraft:${id}`);

probe("Essen nur an den Kochstellen", async ({ ok, equal, player, dimension, at, wait }) => {
  // unsere eigenen, wie sie in der Werkbank lagen: formlos, was hineinpasst
  const ours = HOME.filter(d => d.id.startsWith("kingdomsatwar:") && !d.xp && !d.needs.some(need => need.fish)).map(d => [d.id, d.needs.flatMap(need => Array(need.count).fill(need.items[0]))]).filter(([, grid]) => grid.length <= 9);
  const rows = [...Object.entries(OLD), ...ours, ...STAYS.map(([grid], i) => [`bleibt ${i}`, grid])], made = new Map();
  const fill = (p, slot, id) => dimension.runCommand(`replaceitem block ${p.x} ${p.y} ${p.z} slot.container ${slot} ${id}`);
  ok(ours.length >= 40, `${ours.length} eigene Rezepte`);
  // je Reihe acht Crafter mit einer Truhe davor; ein Block Rotsteinblock dahinter lässt sie einmal arbeiten
  for (let from = 0; from < rows.length; from += 40) {
    const part = rows.slice(from, from + 40), spot = i => ({ x: at.x - 14 + (i % 8) * 4, y: at.y, z: at.z - 12 + Math.floor(i / 8) * 5 });
    for (const [i, [, grid]] of part.entries()) {
      const p = spot(i);
      dimension.getBlock({ ...p, z: p.z - 1 }).setType("minecraft:chest");
      dimension.runCommand(`setblock ${p.x} ${p.y} ${p.z} minecraft:crafter ["orientation"="north_up"]`);
      grid.forEach((id, slot) => id && fill(p, slot, full(id)));                          // (seine Fächer kennt ein Script nicht, der Befehl schon)
    }
    await wait(6);
    for (const i of part.keys()) dimension.getBlock({ ...spot(i), z: spot(i).z + 1 }).setType("minecraft:redstone_block");
    await wait(20);
    for (const [i, [name]] of part.entries()) {
      const chest = dimension.getBlock({ ...spot(i), z: spot(i).z - 1 }).getComponent("minecraft:inventory").container;
      made.set(name, Array.from({ length: chest.size }, (_1, slot) => chest.getItem(slot)).filter(Boolean).map(stack => `${stack.typeId}×${stack.amount}`));
      chest.clearAll();
      for (let slot = 0; slot < 9; slot++) fill(spot(i), slot, "air");
    }
    dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 1} ${at.z + 16} air`);
    await wait(2);
    for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();
  }
  // (aus dem Weizen einer Semmel darf an der Werkbank Mehl werden – Essen nicht)
  const food = new Set(HOME.map(d => d.item));
  equal([...made].filter(([name, out]) => !name.startsWith("bleibt") && out.some(what => food.has(what.split("×")[0]))), [], `${rows.length - STAYS.length} Essensrezepte an der Werkbank`);
  STAYS.forEach(([grid, want], i) => {
    const out = made.get(`bleibt ${i}`)[0] ?? "nichts";
    ok(want instanceof RegExp ? want.test(out) : out === want, `${grid.filter(Boolean)} gibt ${out} statt ${want}`);
  });

  // Ofen und Räucherofen: Rohes bleibt roh, Eisen schmilzt
  const raws = [...new Set(HOME.filter(d => d.xp && !d.needs[0].fish).map(d => d.needs[0].items[0]))], ovens = [];
  for (const [k, type] of ["furnace", "smoker"].entries()) for (const [i, id] of [...raws, ...(k ? [] : ["minecraft:raw_iron"])].entries()) {
    const p = { x: at.x - 15 + (i % 15) * 2, y: at.y, z: at.z - 8 + k * 6 + Math.floor(i / 15) * 2 }, block = dimension.getBlock(p);
    block.setType(`minecraft:${type}`);
    const box = block.getComponent("minecraft:inventory").container;
    box.setItem(0, new ItemStack(id));
    box.setItem(1, new ItemStack("minecraft:coal"));
    ovens.push([type, id, p]);
  }
  // Lagerfeuer: nur eine Hand legt etwas darauf
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 10.5 });
  for (const [k, type] of ["campfire", "soul_campfire"].entries()) dimension.getBlock({ x: at.x + k * 2, y: at.y, z: at.z + 12 }).setType(`minecraft:${type}`);
  raws.slice(0, 9).forEach((id, i) => bag.setItem(i, new ItemStack(id, 4)));
  for (const k of [0, 1]) for (const slot of [0, 2, 4, 6]) {
    await act("useOnBlock", slot, { x: at.x + k * 2, y: at.y, z: at.z + 12 }, "Up");
    await wait(6);
  }
  equal(raws.slice(0, 9).map((_1, i) => bag.getItem(i)?.amount ?? 0), raws.slice(0, 9).map(() => 4), "das Lagerfeuer nimmt nichts Rohes");
  await wait(210);
  const out = ovens.map(([type, id, p]) => [type, id, dimension.getBlock(p).getComponent("minecraft:inventory").container.getItem(2)?.typeId]);
  equal(out.filter(([, id, result]) => result && id !== "minecraft:raw_iron"), [], `${ovens.length - 1} Öfen voll Rohem`);
  equal(out.find(([, id]) => id === "minecraft:raw_iron")[2], "minecraft:iron_ingot", "der Ofen schmilzt weiter Eisen");
}, { seconds: 110 });
