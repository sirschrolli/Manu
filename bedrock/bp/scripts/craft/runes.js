// Runenschmiede: setzt einen Runenstein in eine Nahkampfwaffe oder ein Rüstungsteil. Eine Rune je Stück, eine neue ersetzt die alte; auf
// Verfluchtem hält keine. Was die Runen bewirken, steht in gear.js. Regeln: Java rune/*.
import { COST, MIN_COST, RUNES } from "../data/recipes_rune.js";
import { RUNES as SIGNS } from "../data/craft_glyphs.js";
import { pictured } from "../core/board.js";
import { emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { loreLines, relore } from "../core/lore.js";
import { list } from "../core/menu.js";
import { stat } from "../core/stats.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { rand } from "../core/vec.js";
import { creative, nameOf, slots } from "./bag.js";
import { refit } from "./gear.js";
import { isArmor, isCursed, isWeapon, pictureOf, runeOf, WORN } from "./pieces.js";
import { showRunes } from "./rune_board.js";
import { spotOn, station, watched } from "./station.js";

/** Die Farbe einer Rune als nächstes Farbzeichen. */
export const TINT = { thurisaz: "§f", kenaz: "§6", isa: "§b", ansuz: "§d", berkano: "§a", uruz: "§c", ehwaz: "§e", laguz: "§9" };
export const runeTitle = id => join(TINT[id], SIGNS[id], " ", t(`rune.kingdomsatwar.${id}`), " – ", t(`rune.kingdomsatwar.${id}.meaning`));

loreLines("Rune", 20, stack => {
  const id = runeOf(stack);
  return RUNES[id] ? [runeTitle(id), join("§9  ", t(`rune.kingdomsatwar.${id}.effect`))] : [];
});

/** So viele Stufen kostet es (Runenkunde macht es billiger). */
export const runeCost = player => Math.max(MIN_COST, COST - Math.round(stat(player, "rune_lore")));
export const fits = (stack, id) => (RUNES[id].kind === "weapon" ? isWeapon(stack) : isArmor(stack));

export function inscribe(stack, id) {
  stack.setDynamicProperty("kaw:rune", id);
  return relore(stack);
}

/** Alles, was sich beschriften lässt: Inventar, zweite Hand und was er trägt. */
export function pieces(player, test) {
  const worn = player.getComponent("minecraft:equippable");
  return [...Object.values(WORN).map(name => worn.getEquipmentSlot(name)), ...slots(player)].filter(slot => slot.hasItem() && test(slot.getItem()));
}

/** Die Rune eines Runensteins – oder `undefined`, wenn es keiner ist. */
export function runeOfStone(stack) {
  const id = /^kingdomsatwar:(\w+)_rune_stone$/.exec(stack?.typeId ?? "")?.[1];
  return RUNES[id] ? id : undefined;
}

/** Setzt den Stein aus dem einen Fach in das Stück aus dem anderen; wahr, wenn es gelang. */
export function setRune(player, block, slot, stone) {
  const stack = slot.getItem(), id = runeOfStone(stone.getItem()), cost = runeCost(player);
  if (!id || !stack || !fits(stack, id)) return false;
  if (!creative(player) && player.level < cost) return void actionbar(player, "§c", t("gui.kingdomsatwar.rune_forge.cost", cost));
  slot.setItem(inscribe(stack, id));
  if (!creative(player)) {
    player.addLevels(-cost);
    if (stone.amount > 1) stone.amount -= 1;
    else stone.setItem(undefined);
  }
  refit(player);
  const at = block.bottomCenter(), dimension = block.dimension, above = high => ({ x: at.x, y: at.y + high, z: at.z });
  sound(dimension, "random.anvil_use", at, { volume: 0.6, pitch: 1.3 });
  sound(dimension, "AMETHYST_BLOCK_RESONATE", at, { volume: 1.2, pitch: 0.8 });
  sound(dimension, "block.enchanting_table.use", at, { volume: 0.8, pitch: 1.1 });
  particle(dimension, "enchant", above(1.3), { count: 30, spread: { x: 0.4, y: 0.3, z: 0.4 }, speed: 0.6 });
  particle(dimension, "dust", above(1), { color: RUNES[id].color, size: 1.1, count: 16, spread: { x: 0.3, y: 0.15, z: 0.3 } });
  particle(dimension, "electric_spark", above(0.95), { count: 10, spread: { x: 0.25, y: 0.05, z: 0.25 }, speed: 0.1 });
  actionbar(player, runeTitle(id));
  emit("rune_set", { player, rune: id, id: stack.typeId });
  return true;
}

/** Mit Maus oder Controller das Fenster aus Java, sonst Listen: erst der Stein, dann das Stück. */
function open(player, block) {
  if (pictured(player)) return showRunes(player, block);
  const stones = pieces(player, runeOfStone);
  return list(player, {
    title: t("container.kingdomsatwar.rune_forge"),
    body: lines(t(stones.length ? "kaw.rune.which" : "kaw.rune.none"), "", join("§7", t("gui.kingdomsatwar.rune_forge.cost", runeCost(player)))),
    entries: stones.map(stone => {
      const id = runeOfStone(stone.getItem());
      return { text: join(t(`rune.kingdomsatwar.${id}`), " – ", t(`rune.kingdomsatwar.${id}.meaning`)), info: t(`rune.kingdomsatwar.${id}.effect`), icon: `textures/kaw/item/${id}_rune_stone`, run: () => choose(player, block, stone, id) };
    }),
  });
}

function choose(player, block, stone, id) {
  const found = pieces(player, stack => fits(stack, id));
  return list(player, {
    title: t(`rune.kingdomsatwar.${id}`), picture: `textures/kaw/item/${id}_rune_stone`,
    body: lines(t(`rune.kingdomsatwar.${id}.effect`), join("§7", t(`rune.kingdomsatwar.for_${RUNES[id].kind === "weapon" ? "weapons" : "armor"}`)), "", t(found.length ? "kaw.rune.piece" : "kaw.rune.no_piece")),
    entries: [
      ...found.map(slot => {
        const stack = slot.getItem(), old = runeOf(stack);
        const problem = isCursed(stack) ? "cursed" : old === id ? "same" : undefined;
        const info = problem ? join("§c", t(`gui.kingdomsatwar.rune_forge.${problem}`)) : old ? t("gui.kingdomsatwar.rune_forge.replaces", t(`rune.kingdomsatwar.${old}`)) : undefined;
        return { text: nameOf(stack.typeId), icon: pictureOf(stack.typeId), info, run: () => (problem ? actionbar(player, "§c", t(`gui.kingdomsatwar.rune_forge.${problem}`)) : setRune(player, block, slot, stone)) };
      }),
      { text: t("kaw.menu.back"), run: () => open(player, block) },
    ],
  });
}

station("rune_forge", {
  use: ({ player, block }) => soon(() => open(player, block), "Runenschmiede"),
  /** Runenzeichen sinken aus der Luft in den Ring, dann und wann züngelt darin eine Flamme. */
  tick({ block }) {
    if (!watched(block)) return;
    const a = rand(0, Math.PI * 2), at = spotOn(block, 8, 14.4, 8);
    for (let i = 0; i < 2; i++) particle(block.dimension, "enchant", at, { motion: { x: Math.cos(a + i * 2.4) * 0.9, y: rand(0.5, 1), z: Math.sin(a + i * 2.4) * 0.9 } });
    if (Math.random() < 0.35) particle(block.dimension, "small_flame", { x: at.x + rand(-0.2, 0.2), y: at.y, z: at.z + rand(-0.2, 0.2) }, { motion: { x: 0, y: 0.01, z: 0 } });
  },
});
