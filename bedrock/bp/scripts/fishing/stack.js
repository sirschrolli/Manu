// Ein Fisch als Gegenstand: Der Gegenstand ist nur die Gestalt, Name, Seltenheit und Größe der Art schreibt das Script daran. So stapeln Fische einer Art.
// Dazu wie in Java ihre Heimat, wozu die Küche sie nimmt und was sie bewirkt, wenn man sie isst.
import { ItemStack } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { german, join, t } from "../core/text.js";
import { effectText } from "../craft/names.js";
import { find, isFish, RARITIES, speciesOf, waterOf } from "./kinds.js";
import { speciesName } from "./names.js";

const COLORS = ["§f", "§a", "§b", "§d", "§6"];
export const fishName = id => t(`fish.kingdomsatwar.${id}`);
export const rarityColor = rarity => COLORS[rarity];
export const biomeName = biome => t(biome.startsWith("kingdomsatwar:") ? `biome.kingdomsatwar.${biome.slice(14)}` : `kaw.biome.${biome.replace("minecraft:", "")}`);
/** Was gegessen schadet, steht rot da, alles andere blau. */
export const HARM = new Set(["blindness", "darkness", "hunger", "levitation", "mining_fatigue", "nausea", "poison", "slowness", "weakness", "wither"]);
export function loreOf(fish) {
  const water = waterOf(fish), odd = fish.special === "none" ? [] : [join(" §d", t(`fishing.kingdomsatwar.special.${fish.special}`))];
  const eaten = [...odd, ...fish.effects.map(effect => join(HARM.has(effect[0]) ? " §c" : " §9", effectText(effect)))];
  return [
    join(COLORS[fish.rarity], fishName(fish.id)), join("§8", t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), "§7 · ", t("fishing.kingdomsatwar.size", fish.low, fish.high)),
    ...(fish.biome ? [join("§3", t("item.kingdomsatwar.fish.home", biomeName(fish.biome)))] : []),
    ...(water ? [join("§8", t("kitchen.kingdomsatwar.fish_tooltip", t(`kitchen.kingdomsatwar.fish.${water}`)))] : []),
    ...(eaten.length ? [join("§5", t("fishing.kingdomsatwar.eaten")), ...eaten] : []),
  ];
}
/** Wie in Java heißt der Gegenstand nach der Art und nicht nach der Gestalt, in der Farbe der Seltenheit, eine Legende in Gold. [auf Deutsch, auf Englisch] – leer, wenn die Namen fehlen (names.js). */
const TITLE = ["§f", "§e", "§b", "§d", "§6"];
const titles = fish => [true, false].map(german => speciesName(fish.id, german)).filter(name => name).map(name => `§r${TITLE[fish.rarity]}${name}`);
/** Dann steht der Name nicht noch einmal darunter. Welche Art es ist, bleibt trotzdem daran, nur unsichtbar: Der Text der Größe benutzt zwei seiner drei Angaben (kinds.js, speciesOf liest die dritte). */
const about = fish => [join(COLORS[fish.rarity], t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), "§7 · ", t("fishing.kingdomsatwar.size", fish.low, fish.high, fishName(fish.id))), ...loreOf(fish).slice(2)];
/** Schreibt an (Stapel oder Fach), was an einem Fisch dieser Art steht. Seinen Namen kann das Spiel nicht übersetzen: Er steht in der Sprache von `player`, sonst in der des Ersten, der da ist. */
function label(stack, fish, player) {
  const [de, en] = titles(fish);
  if (de) stack.nameTag = german(player ?? everyone()[0]) ? de : en;
  stack.setLore(de ? about(fish) : loreOf(fish));
  return stack;
}

export function fishStack(id, count = 1, player = undefined) {
  const fish = find(id), stack = new ItemStack(fish.item, count);
  return fish.item.startsWith("minecraft:") ? stack : label(stack, fish, player);
}
/** Fische aus früheren Fassungen heißen nach ihrer Gestalt: Damit neue derselben Art sich dazustapeln, sehen sie danach aus wie die heutigen. Wer einen am Amboss benannt hat, behält ihn so. */
export function refresh(container) {
  for (let i = 0; i < container.size; i++) {
    const slot = container.getSlot(i);
    if (!slot.hasItem() || slot.typeId.startsWith("minecraft:") || !isFish(slot.typeId)) continue;
    const stack = slot.getItem(), fish = speciesOf(stack), names = titles(fish), known = names.includes(stack.nameTag);
    if (stack.nameTag && !known || stack.getRawLore().length === (names.length ? about : loreOf)(fish).length && known === !!names.length) continue;
    label(slot, fish);
  }
}
