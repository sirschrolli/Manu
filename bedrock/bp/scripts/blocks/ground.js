// Nachbarn, fester Halt und das Abfallen von Blöcken – das Handwerkszeug aller Blockregeln.
//
//   next(block, "North")        der Nachbar auf dieser Seite (undefined: nicht geladen oder außerhalb der Welt)
//   firm(block, "Up")           ist diese Seite des Blocks eine volle, feste Fläche? (isFaceSturdy in Java; nicht geladen gilt als fest)
//   drop(block)                 der Block bricht ab und lässt fallen, was er hergibt; Wasser bleibt
import { FIRM } from "../data/block_rules.js";
import { look, near } from "./careful.js";

export const STEP = {
  Up: { x: 0, y: 1, z: 0 }, Down: { x: 0, y: -1, z: 0 }, North: { x: 0, y: 0, z: -1 }, South: { x: 0, y: 0, z: 1 }, West: { x: -1, y: 0, z: 0 }, East: { x: 1, y: 0, z: 0 },
};
export const OPPOSITE = { Up: "Down", Down: "Up", North: "South", South: "North", West: "East", East: "West" };
export const SIDES = ["North", "South", "West", "East"];
export const FACES = ["Up", "Down", ...SIDES];
const ROUND = ["North", "East", "South", "West"];
/** Eine Vierteldrehung im Uhrzeigersinn (von oben gesehen) und zurück. */
export const right = side => ROUND[(ROUND.indexOf(side) + 1) % 4];
export const left = side => ROUND[(ROUND.indexOf(side) + 3) % 4];
/** „north“ (Blockzustand) <-> „North“ (Richtung) */
export const upper = side => side[0].toUpperCase() + side.slice(1);
export const lower = side => side.toLowerCase();

/** Wohin jemand waagerecht schaut. */
export function heading(player) {
  const yaw = ((player.getRotation().y % 360) + 360) % 360;
  return yaw < 45 || yaw >= 315 ? "South" : yaw < 135 ? "West" : yaw < 225 ? "North" : "East";
}

export const next = (block, side) => near(block, STEP[side].x, STEP[side].y, STEP[side].z);

export const short = id => id.slice(id.indexOf(":") + 1);
const BIT = { Up: 1, Down: 2, North: 4, South: 8, West: 16, East: 32 };
/** Was in Minecraft keine volle Fläche hat, ohne dass sein Name auf Stufe oder Treppe endet. */
const SOFT = new RegExp([
  "(sapling|propagule|tulip|orchid|daisy|bluet|allium|poppy|dandelion|cornflower|lily_of_the_valley|wither_rose|torchflower|eyeblossom|petals|wildflowers|peony|lilac|rose_bush|sunflower)$",
  "(grass|fern|bush|shrub|vines?|roots|sprouts|fungus|(red|brown)_mushroom|leaf_litter|litter|torch|carpet|rail|button|pressure_plate|sign|banner|lantern|chain|candle|cake|_bed|^bed|straw_bed)$",
  "(door|fence|_wall|pane|_bars|ladder|lever|web|_coral|_coral_fan|coral_wall_fan|kelp|seagrass|waterlily|_head|_skull|flower_pot|cactus|cactus_flower|bamboo|chorus_plant|chorus_flower|azalea|dripleaf.*)$",
  "(pointed_dripstone|sulfur_spike|_bud|amethyst_cluster|end_rod|chest|hopper|cauldron|campfire|brewing_stand|enchanting_table|bell|grindstone|stonecutter_block|lectern|snow_layer|fire|portal|wire|repeater|comparator)$",
  "(tripwire_hook|trip_wire|egg|frame|wheat|carrots|potatoes|beetroot|_stem|nether_wart|cocoa|scaffolding|conduit|farmland|grass_path|leaves|_leaves_flowered|_crop|lichen|vein|sea_pickle|decorated_pot|heavy_core)$",
  "^(reeds|tallgrass|deadbush|light_block.*|structure_void|moving_block|bubble_column|spore_blossom|honey_block|slime|mud_brick_wall|mangrove_roots|barrier|border_block)$",
].join("|"));
/** … und was nur so klingt: volle Blöcke */
const WHOLE = /^(sea_lantern|dirt_with_roots|muddy_mangrove_roots)$/;

export function firm(block, face) {
  if (!block) return true;
  if (block.isAir || block.isLiquid) return false;
  const { typeId, permutation } = block, name = short(typeId);
  if (/double_(cut_copper_)?slab/.test(name)) return true;
  if (name.endsWith("_slab")) {
    if (permutation.getState("kaw:double")) return true;
    return face === (permutation.getState("minecraft:vertical_half") === "top" ? "Up" : "Down");
  }
  if (name.endsWith("_stairs") || name === "secret_step") {
    const high = permutation.getState("minecraft:vertical_half") === "top" || permutation.getState("upside_down_bit") === true;
    if (face === "Up" || face === "Down") return high === (face === "Up");
    return lower(face) === permutation.getState("minecraft:cardinal_direction");
  }
  if (typeId.startsWith("kingdomsatwar:")) return ((FIRM[name] ?? 63) & BIT[face]) !== 0;
  return WHOLE.test(name) || !SOFT.test(name);
}

/** Trägt die Mitte dieser Seite etwas Schmales (Kette, Kronleuchter, Krone)? Dann genügt auch ein Zaun oder eine Mauer. */
export const carries = (block, face) => firm(block, face) || /(fence|_wall|_pane|_bars|chain|lightning_rod|end_rod|scaffolding|hopper|leaves|_table)$/.test(block.typeId);

/** Hat der Block überhaupt einen Körper, auf dem etwas stehen kann? */
export const bodied = block => !block || !(block.isAir || block.isLiquid) && (firm(block, "Up") || !/(sapling|flower|grass|fern|bush|vines?|roots|sprouts|torch|carpet|rail|button|sign|banner|web|seagrass|kelp|fire|portal|wire)$/.test(block.typeId));

const LEAVES = /leaves/;
export const isLeaves = id => LEAVES.test(id);

export function drop(block) {
  const { x, y, z } = block.location, wet = block.isWaterlogged, { dimension, typeId } = block;
  dimension.runCommand(`setblock ${x} ${y} ${z} air destroy`);
  const now = look(dimension, { x, y, z });
  if (now?.typeId === typeId) now.setType("minecraft:air");
  if (wet && now?.isAir) now.setType("minecraft:water");
}

/** Setzt Zustände, wenn sich dadurch etwas ändert. */
export function set(block, states) {
  let next_ = block.permutation, changed = false;
  for (const [name, value] of Object.entries(states)) {
    if (next_.getState(name) === value) continue;
    next_ = next_.withState(name, value);
    changed = true;
  }
  if (changed) block.setPermutation(next_);
  return changed;
}

/** Pflanzen und Schichten, die etwas anderes verdrängen darf. */
export const yields = block => !!block && (block.isAir || block.isLiquid
  || /^minecraft:(short_grass|tall_grass|fern|large_fern|deadbush|bush|vine|snow_layer|leaf_litter|seagrass|short_dry_grass|tall_dry_grass|glow_lichen|crimson_roots|warped_roots|nether_sprouts|firefly_bush|red_shrub|light_block.*|structure_void|fire|soul_fire)$/.test(block.typeId)
  || /^kingdomsatwar:(shadow_sprouts|pale_grass|fae_sprouts|ender_fern|ash_layer|ash_snow|reeds|soul_reeds|moon_fern|bramble|glow_algae|fresh_ash|\w+_petals|dragon_thorn)$/.test(block.typeId));
