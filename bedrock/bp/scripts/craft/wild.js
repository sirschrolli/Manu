// Die Feldfrüchte der eigenen Welten wachsen dort auch wild: Schattenknollen im Schattenwald, Sternfrüchte auf dem Leerenmoos, Chaosbohnen auf den
// Splittern des Abgrunds, Meertrauben am Grund des Urmeers, Feenbeeren auf den Wiesen des Feenreichs … Wer eine Pflanze findet, hat ihr Saatgut. (In der
// Oberwelt, im Nether und im End wachsen sie über die Weltgenerierung des Spiels.) Dazu die Samen im Gras. Regeln: Java worldgen/WildCrops,
// loot_modifiers/seeds_from_*_grass.
import { world } from "@minecraft/server";
import { SOILS } from "../data/craft_nature.js";
import { guard } from "../core/time.js";
import { loot } from "../fishing/catch.js";
import { creative } from "./bag.js";
import { footing } from "../world/ground.js";
import { Dice } from "../world/random.js";
import { block, nearest, NONE, SIDE } from "../worlds/piece.js";
import { adorn } from "../worlds/settle.js";

const F = "fae_", U = "urmeer_", V = "void_", A = "abyss_";
/** Welt -> [Pflanze, in jedem wievielten Chunk ein Grüppchen, Versuche, Umkreis, Alter von, bis, Gegenden]; `wet`: am Grund unter Wasser */
export const WILD = {
  shadow: [["shadow_tubers", 5, 18, 4, 5, 7, ["shadow_forest", "glimmer_meadows", "soul_marsh"]], ["moon_squash_vine", 5, 10, 4, 2, 3, ["glimmer_meadows", "shadow_forest"]],
    ["shadow_plum_bush", 5, 12, 4, 2, 3, ["shadow_forest", "soul_marsh"]]],
  void: [["starfruit_bush", 5, 12, 4, 2, 3, [`${V}crystal_forest`, `${V}stardust_fields`, `${V}expanse`, `${V}ruins`]], ["star_anise_bush", 5, 12, 4, 2, 3, [`${V}stardust_fields`, `${V}crystal_forest`, `${V}expanse`]]],
  abyss: [["chaos_bean_bush", 4, 12, 4, 2, 3, [`${A}fractured_lands`, `${A}ember_falls`, `${A}star_wreck`, `${A}shadow_chasm`, `${A}seam`]],
    ["tangleroot_bush", 4, 12, 4, 2, 3, [`${A}fractured_lands`, `${A}shadow_chasm`, `${A}seam`]], ["glow_pear_bush", 4, 12, 4, 2, 3, [`${A}ember_falls`, `${A}star_wreck`, `${A}fractured_lands`]]],
  fae: [["fae_berry_bush", 5, 14, 4, 2, 3, [`${F}meadows`, "glimmerwood", "thornwild"]], ["fae_almond_bush", 5, 12, 4, 2, 3, ["glimmerwood", `${F}meadows`]],
    ["sugar_cap_patch", 5, 14, 4, 2, 3, ["thornwild", "glimmerwood", `${F}mushroom_grove`]]],
  urmeer: [["sea_grape_plant", 2, 24, 6, 1, 3, [`${U}reef`, `${U}kelp_forest`, `${U}coral_garden`, `${U}pearl_grounds`, `${U}isles`, `${U}deep`], "wet"],
    ["sea_lettuce_plant", 2, 20, 6, 1, 3, [`${U}reef`, `${U}kelp_forest`, `${U}coral_garden`, `${U}isles`], "wet"], ["sea_asparagus_bush", 3, 16, 5, 2, 3, [`${U}isles`]]],
};
const AIR = /^minecraft:air$/, WATER = /^minecraft:(flowing_)?water$/;
/** Trägt dieser Boden die Pflanze? (Dieselbe Regel wie beim Setzen von Hand, aus dem Block selbst: tools/kaw/craft.py) */
const holds = (ground, { ids, tags }) => !!ground && (ids.includes(ground.typeId) || tags.some(tag => ground.hasTag(tag)));

/** Steht über diesem Boden etwas Festes oder Laub? */
function covered(dimension, x, z, ground) {
  return (footing(dimension, { x, y: ground + 48, z })?.y ?? ground) > ground;
}
/** Bepflanzt eine Scholle; gibt nach jedem Grüppchen ab. `only`: nur in diesen Chunks (settle.js: `adorn`); `often`: so viel mal so oft (für Proben). */
export function* sow(realm, piece, only, often = 1) {
  const dimension = world.getDimension(realm.id), dice = new Dice(0x3a7e, piece.X, piece.Z);
  for (const [name, rare, tries, spread, young, old, lands, wet] of WILD[realm.name] ?? []) {
    const plant = block(`kingdomsatwar:${name}`), soil = SOILS[name];
    for (let chunk = 0; chunk < 16; chunk++) {
      if (dice.next() * rare >= often) continue;
      const x0 = (chunk >> 2) * 16 + dice.int(16), z0 = (chunk & 3) * 16 + dice.int(16), at0 = x0 * SIDE + z0;
      const k = piece.layers.findLastIndex(layer => layer.top[at0] !== NONE);                      // die oberste Insel, wie der Blick vom Himmel
      if (k < 0 || !lands.includes(realm.lands[piece.above !== undefined && k > 0 ? piece.above : piece.land[nearest(at0)]])) continue;
      const { top } = piece.layers[k];
      // Java misst von oben: Unter Bäumen läge das Grüppchen auf ihrem Laub, und dort wächst nichts (am Meeresgrund zählt nur der Boden)
      if (!wet && covered(dimension, piece.X + x0, piece.Z + z0, top[at0])) continue;
      for (let n = 0; n < tries; n++) {
        const x = x0 + dice.int(spread + 1) - dice.int(spread + 1), z = z0 + dice.int(spread + 1) - dice.int(spread + 1), i = x * SIDE + z, rise = dice.int(3) + dice.int(3) - 2;
        // (auch die Höhe wird gewürfelt, zwei hinauf bis zwei hinab: Nur was genau den Boden trifft, wächst)
        if (x < 0 || z < 0 || x >= SIDE || z >= SIDE || top[i] === NONE || piece.taken?.[i] || top[i] - top[at0] !== rise) continue;
        if (only && !only.has(`${(piece.X + x) >> 4},${(piece.Z + z) >> 4}`)) continue;
        const spot = dimension.getBlock({ x: piece.X + x, y: top[i] + 1, z: piece.Z + z });
        if (!spot || !(wet ? WATER : AIR).test(spot.typeId) || !holds(spot.below(), soil)) continue;
        spot.setPermutation(plant.withState("kaw:age", dice.range(young, old)));
        if (wet) spot.setWaterlogged(true);
      }
      yield;
    }
  }
}
adorn("Wilde Feldfrüchte", sow);

// ------------------------------------------------------------------------------------------- Samen im Gras
const BLADES = new Set(["minecraft:short_grass", "minecraft:tall_grass"]);
/** Wer Gras ausreißt, findet manchmal Samen und Knollen: Tomaten, Kohl, Gerste, Zwiebeln, Hopfen, Trauben, Knoblauch (mit der Schere bleibt es Gras). */
world.afterEvents.playerBreakBlock.subscribe(guard("Samen im Gras", ({ player, block, brokenBlockPermutation, itemStackBeforeBreak: tool }) => {
  if (!BLADES.has(brokenBlockPermutation.type.id) || creative(player) || tool?.typeId === "minecraft:shears") return;
  const { x, y, z } = block.location;
  for (const stack of loot("gameplay/grass_seeds")) block.dimension.spawnItem(stack, { x: x + 0.5, y: y + 0.3, z: z + 0.5 });
}));
