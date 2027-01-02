// Jedes Rezept des Handwerks einmal: Küche, Brauerei, Räucherkammer, Schmiede, Glas, Runen, Zauberbücher – alle Zutaten und Ergebnisse gibt es, und mit
// genau diesen Zutaten im Inventar gelingt es. (Die Rezepte von Werkbank, Öfen und Schmiedetisch und ob man an alles herankommt, prüft
// tools/pruefe_rezepte.py am gebauten Paket.) Dazu die wilden Feldfrüchte der eigenen Welten und die Samen im Gras.
import { BlockVolume, ItemStack, ItemTypes } from "@minecraft/server";
import { BREWS, SMOKED } from "../data/recipes_brewery.js";
import { GRADES, MATERIALS } from "../data/recipes_forge.js";
import { PATTERNS } from "../data/recipes_glass.js";
import { DISHES } from "../data/recipes_kitchen.js";
import { RUNES } from "../data/recipes_rune.js";
import { consume, countOf } from "../craft/bag.js";
import { distill, evaluate, ferments, mustStack } from "../craft/brewery.js";
import { dishStack } from "../craft/dishes.js";
import { MAGIC, refused, tome } from "../craft/enchant.js";
import { windowStack } from "../craft/glass.js";
import { planDish } from "../craft/kitchen.js";
import { isMaterial, materialId } from "../craft/pieces.js";
import { fits } from "../craft/runes.js";
import { forgeable } from "../craft/smith.js";
import { sow, WILD } from "../craft/wild.js";
import { COUNT, fits as fish, species } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { N, NONE, SIDE } from "../worlds/piece.js";
import { probe } from "./lib/probe.js";

const known = id => !!ItemTypes.get(id);
/** Für eine Fischgruppe der Küche die erste Art, die dazugehört. */
const caught = new Map();
function catchOf(group) {
  for (let i = 0; i < COUNT && !caught.has(group); i++) if (fish(species(i), group)) caught.set(group, species(i));
  return caught.get(group);
}

probe("Handwerk: jedes Rezept", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, bad = [];
  for (const [n, dish] of DISHES.entries()) {
    bag.clearAll();
    for (const need of dish.needs) {
      const kind = need.fish && catchOf(need.fish);
      if (need.fish && !kind) bad.push(`${dish.id}: es gibt keinen Fisch der Gruppe ${need.fish}`);
      else if (!need.fish && !need.items.every(known)) bad.push(`${dish.id}: ${need.items.filter(id => !known(id))}`);
      else for (let left = need.count; left > 0; left--) bag.addItem(kind ? fishStack(kind.id) : new ItemStack(need.items[0]));
    }
    const takes = planDish(me, dish);
    if (!takes) bad.push(`${dish.id}: reicht nicht`);
    else {
      consume(me, takes);
      if (countOf(me, stack => dish.needs.some(need => need.items?.includes(stack.typeId)))) bad.push(`${dish.id}: Zutaten übrig`);
    }
    if (dishStack(dish.id, 3, dish.portions)?.amount !== dish.portions) bad.push(`${dish.id}: kein Gericht`);
    if (n % 6 === 5) await wait(1);
  }
  equal(bad, [], `${DISHES.length} Gerichte`);
  bag.clearAll();

  const brewed = BREWS.filter(brew => {
    const { kind, stars } = evaluate({ ing: brew.needs, cook: brew.ticks, stars: -1 }), must = mustStack(kind, stars), drink = ferments(must).finish();
    return Object.keys(brew.needs).every(known) && stars === 5 && drink.typeId === brew.drink && known(brew.spirit);
  });
  equal([brewed.length, distill({ in: [5, 5], out: [], progress: 0 }, 600), ferments(mustStack(undefined, 0)).finish().typeId], [BREWS.length, 1, "kingdomsatwar:vinegar"], "jeder Sud, jeder Brand, Essig");
  equal(Object.entries(SMOKED).flat().filter(id => !known(id)), [], "Räucherkammer");

  const forge = Object.entries(MATERIALS).filter(([id, need]) => {
    if (!known(id) || !known(materialId(need)) || need.some(n => typeof n === "string" && !known(n))) return true;
    return !forgeable(new ItemStack(id)) || !isMaterial(new ItemStack(materialId(need)), need);
  });
  equal([forge.map(([id]) => id), GRADES.length], [[], 5], `${Object.keys(MATERIALS).length} Stücke lassen sich schmieden`);
  equal(PATTERNS.filter(p => windowStack(p.id, p.ground, p.figure, 4).amount !== 4 || !known(`minecraft:${p.ground}_dye`) || !known(`minecraft:${p.figure}_dye`)), [], `${PATTERNS.length} Fenster`);
  const sword = new ItemStack("minecraft:iron_sword"), plate = new ItemStack("minecraft:iron_chestplate");
  equal(Object.keys(RUNES).filter(id => !known(`kingdomsatwar:${id}_rune_stone`) || !(fits(sword, id) || fits(plate, id))), [], "Runen");
  const pieces = ["iron_sword", "iron_axe", "bow", "crossbow", "trident", "fishing_rod", "iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots", "iron_pickaxe"].map(id => new ItemStack(`minecraft:${id}`));
  equal(Object.keys(MAGIC).filter(id => !tome(id, MAGIC[id].max) || !pieces.some(piece => !refused(piece, id, MAGIC[id].max))), [], "jede Verzauberung passt auf etwas");

  // Wilde Feldfrüchte: ein Stück Schattenland und ein Becken des Urmeers auf der Platte
  const land = (name, top) => ({ realm: { name, id: "minecraft:overworld", lands: WILD[name][0][6] }, piece: { X: -16, Z: -16, land: new Uint8Array(N * N), layers: [{ top: Int16Array.from({ length: SIDE * SIDE }, (_, i) => (i >> 6 < 32 && (i & 63) < 32 ? top : NONE)) }] } });
  const grown = async ({ realm, piece }) => {
    for (const _ of sow(realm, piece, undefined, 99)) await wait(1);
    const found = {};
    for (const [name] of WILD[realm.name]) {
      const all = [...dimension.getBlocks(new BlockVolume({ x: -16, y: 118, z: -16 }, { x: 16, y: 121, z: 16 }), { includeTypes: [`kingdomsatwar:${name}`] }, true).getBlockLocationIterator()];
      found[name] = all.length;
      const one = all.length && dimension.getBlock(all[0]), young = WILD[realm.name].find(w => w[0] === name)[4];
      if (one && (one.permutation.getState("kaw:age") < young || realm.name === "urmeer" && !one.isWaterlogged && !name.endsWith("bush"))) found[name] = `falsch ${JSON.stringify(one.permutation.getAllStates())}`;
    }
    return found;
  };
  dimension.runCommand("fill -16 119 -16 16 119 16 kingdomsatwar:shadow_grass");
  const shadow = await grown(land("shadow", 119));
  // vier Grüppchen; in Java trifft auf ebenem Grund ein Drittel der Versuche den Boden
  const most = name => 4 * WILD.shadow.find(w => w[0] === name)[2] / 3;
  console.warn(`[KAW] Wilde Feldfrüchte: ${JSON.stringify(shadow)}, höchstens ${JSON.stringify(Object.keys(shadow).map(name => Math.round(most(name))))}`);
  ok(Object.entries(shadow).every(([name, n]) => n > 2 && n <= most(name) * 1.7), `im Schattenwald: ${JSON.stringify(shadow)}`);
  dimension.runCommand("fill -16 120 -16 16 121 16 air");
  dimension.runCommand('fill -16 126 -16 16 126 16 oak_leaves ["persistent_bit"=true]');
  const shade = await grown(land("shadow", 119));
  equal(Object.values(shade).reduce((a, b) => a + b, 0), 0, "unter einem Laubdach wächst nichts");
  dimension.runCommand("fill -16 126 -16 16 126 16 air");
  dimension.runCommand("fill -16 119 -16 16 119 16 stone");
  dimension.runCommand("fill -15 118 -15 15 118 15 clay");                  // Sand fiele: Unter der Platte ist nichts
  dimension.runCommand("fill -15 119 -15 15 119 15 water");
  const sea = await grown(land("urmeer", 118));
  ok(sea.sea_grape_plant > 5 && sea.sea_lettuce_plant > 5, `am Meeresgrund: ${JSON.stringify(sea)}`);
  dimension.runCommand("fill -16 118 -16 16 119 16 stone");

  // Samen im Gras
  const blade = dimension.getBlock({ x: at.x + 1, y: at.y, z: at.z });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  let tries = 0, seeds = [];
  for (; tries < 120 && !seeds.length; tries++) {
    blade.below().setType("minecraft:grass_block");
    blade.setType("minecraft:short_grass");
    await act("breakBlock", blade.location, "Up");
    // (was herausfällt, hebt er oft sofort auf)
    const bag = me.getComponent("minecraft:inventory").container, own = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)?.typeId ?? "");
    seeds = [...own, ...dimension.getEntities({ type: "minecraft:item" }).map(e => e.getComponent("minecraft:item").itemStack.typeId)]
      .filter(id => /^kingdomsatwar:(tomato_seeds|cabbage_seeds|barley_seeds|onion|hops|grapes|garlic)$/.test(id));
  }
  ok(seeds.length, `nach ${tries}-mal Gras: ${seeds}`);
}, { seconds: 90 });
