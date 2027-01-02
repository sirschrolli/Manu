// Für Spielleiter (core/admin.js): alle Kochrezepte auf einmal, jede Werkstatt samt Zutaten in die Hand, ein Lager mit Wanderer und ein
// Angelwettbewerb gleich hier – zum Ausprobieren und Aushelfen.
import { CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus, ItemStack } from "@minecraft/server";
import { DISHES } from "../data/recipes_kitchen.js";
import { adminEntry, openAdmin } from "../core/admin.js";
import { choice, command } from "../core/components.js";
import { list } from "../core/menu.js";
import { actionbar, t, tell } from "../core/text.js";
import { soon } from "../core/time.js";
import { contests, endNow, holdNow } from "../fishing/contest.js";
import { give, nameOf } from "./bag.js";
import { camp, spot } from "./campfire.js";
import { curse } from "./curses.js";
import { enchant, MAGIC, magicName, refused, tome } from "./enchant.js";
import { refit } from "./gear.js";
import { learn, pickRecipe, recipeCard } from "./kitchen.js";

const kaw = (names, count = 1) => names.split(" ").map(name => [`kingdomsatwar:${name}`, count]);
const mc = (names, count = 1) => names.split(" ").map(name => [`minecraft:${name}`, count]);
/** Werkstatt -> was man dafür in die Hand bekommt: [Kennung, Anzahl] oder ein fertiger Stapel */
const KITS = {
  kitchen: () => [...kaw("kitchen_stove bake_oven cutting_board"), ...kaw("onion flour salt tomato garlic cabbage cheese rice", 8), ...mc("potato carrot egg sugar bread porkchop chicken bowl", 8), ...mc("milk_bucket"),
    ...["overworld", "nether", "end", "fae"].map(realm => recipeCard(pickRecipe(realm)))],
  brewery: () => [...mc("campfire", 3), ...kaw("brew_kettle fermenting_barrel still smokehouse cheese_wheel"), ...mc("water_bucket"), ...kaw("barley hops grapes", 12), ...mc("wheat apple", 12), ...mc("glass_bottle", 16), ...mc("beef", 8)],
  smithy: () => [...kaw("smithing_anvil rune_forge steel_sword"), ...mc("iron_sword iron_chestplate iron_boots diamond_axe bow"), ...mc("iron_ingot diamond", 8), ...kaw("steel_ingot", 8),
    ...kaw("thurisaz_rune_stone kenaz_rune_stone isa_rune_stone uruz_rune_stone ehwaz_rune_stone"), tome("lifesteal", 2), tome("volley"), tome("windstride", 2), curse(new ItemStack("minecraft:iron_sword"), "blood")],
  tailor: () => [...kaw("tailor_table glass_bench hood tabard cloak"), ...mc("red_dye blue_dye white_dye black_dye yellow_dye", 8), ...mc("glass_pane", 32)],
  angler: () => [...kaw("iron_fishing_rod glut_fishing_rod star_fishing_rod kraken_fishing_rod fish_bag"), ...kaw("bait_worm bait_glow", 32)],
  trapper: () => [...kaw("snare animal_trap", 4), ...mc("sweet_berries carrot", 8)],
};
const ICONS = { kitchen: "recipe_card", brewery: "brew_must_ale", smithy: "kenaz_rune_stone", tailor: "cloak_icon", angler: "kraken_fishing_rod", trapper: "silver_fox_pelt" };

export function hand(player, kit) {
  for (const entry of KITS[kit]()) {
    if (Array.isArray(entry)) give(player, ...entry);
    else give(player, entry);
  }
  if (kit === "smithy") player.addLevels(30);                           // Runen und Bücher kosten Erfahrung
  actionbar(player, "§a", t("kaw.craft.admin.given", t(`kaw.craft.admin.kit.${kit}`)));
}

adminEntry({
  order: 60, text: t("kaw.craft.admin.recipes"), icon: "textures/kaw/item/recipe_card",
  run: player => tell(player, "§a", t("kaw.craft.admin.learned", DISHES.filter(dish => learn(dish.id)).length, DISHES.length)),
});
adminEntry({
  order: 61, text: t("kaw.craft.admin.workshop"), icon: "textures/kaw/item/brew_must_ale",
  run: player => list(player, {
    title: t("kaw.craft.admin.workshop"), body: t("kaw.craft.admin.workshop.body"),
    entries: [...Object.keys(KITS).map(kit => ({ text: t(`kaw.craft.admin.kit.${kit}`), icon: `textures/kaw/item/${ICONS[kit]}`, run: () => hand(player, kit) })), { text: t("kaw.admin.back"), run: openAdmin }],
  }),
});
// ------------------------------------------------------------------------------------------- Verzaubern (in Java: /enchant)
const inHand = player => player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), BOOK = "textures/kaw/item/enchanted_tome";
/** Legt sie auf das Stück in seiner Hand, in genau dieser Stufe. Passt sie nicht darauf, bekommt er ein Buch. Nennt, was geschah: „piece“, „book“, „exclusive“. */
export function bestow(player, id, level) {
  const slot = inHand(player), stack = slot.hasItem() ? slot.getItem() : undefined, why = stack ? refused(stack, id, MAGIC[id].max) : "kind";
  if (why === "exclusive") {
    actionbar(player, "§c", t("kaw.tome.exclusive"));
    return why;
  }
  if (why === "kind") give(player, tome(id, level));
  else slot.setItem(enchant(stack, id, level));
  refit(player);
  player.playSound("block.enchanting_table.use");
  actionbar(player, "§d", why === "kind" ? t("kaw.craft.admin.magic.book", magicName(id, level)) : magicName(id, level));
  return why === "kind" ? "book" : "piece";
}
/** Alles, was auf das Stück in seiner Hand passt und sich verträgt, in der höchsten Stufe (Flüche nicht). */
export function bestowAll(player) {
  const slot = inHand(player), done = [];
  if (!slot.hasItem()) return done;
  const stack = slot.getItem();
  for (const [id, { max, curse: cursed }] of Object.entries(MAGIC)) {
    if (cursed || refused(stack, id, max)) continue;
    enchant(stack, id, max);
    done.push(id);
  }
  slot.setItem(stack);
  refit(player);
  return done;
}
const levels = (player, id) => list(player, {
  title: t(`enchantment.kingdomsatwar.${id}`), body: t(`enchantment.kingdomsatwar.${id}.desc`),
  entries: [...Array.from({ length: MAGIC[id].max }, (_, i) => ({ text: magicName(id, i + 1), icon: BOOK, run: () => (bestow(player, id, i + 1), magicMenu(player)) })), { text: t("kaw.admin.back"), run: () => magicMenu(player) }],
});
function magicMenu(player) {
  const slot = inHand(player), stack = slot.hasItem() ? slot.getItem() : undefined, fits = id => !!stack && refused(stack, id, MAGIC[id].max) !== "kind";
  const names = Object.keys(MAGIC), able = names.filter(fits);
  return list(player, {
    title: t("kaw.craft.admin.magic"), body: t("kaw.craft.admin.magic.body"),
    entries: [
      able.length && { text: t("kaw.craft.admin.magic.all"), info: nameOf(stack.typeId), icon: "textures/kaw/gui/hero/badge", run: () => (bestowAll(player), magicMenu(player)) },
      ...[...able, ...names.filter(id => !able.includes(id))].map(id => ({
        text: magicName(id, MAGIC[id].max), info: t(able.includes(id) ? "kaw.craft.admin.magic.fits" : "kaw.craft.admin.magic.tome"), icon: BOOK,
        run: () => (MAGIC[id].max > 1 ? levels(player, id) : (bestow(player, id, 1), magicMenu(player))),
      })),
      { text: t("kaw.admin.back"), run: openAdmin }].filter(Boolean),
  });
}
adminEntry({ order: 61.5, text: t("kaw.craft.admin.magic"), icon: BOOK, run: magicMenu });
// Der Befehl schlägt die Namen beim Tippen vor: /kingdomsatwar:verzaubern dragonslayer 3
const CHOICE = "kingdomsatwar:verzauberung";
choice(CHOICE, Object.keys(MAGIC));
command({
  name: "kingdomsatwar:verzaubern", description: "Verzaubert das Stück in der Hand (Kingdoms at War) / Enchants the item in your hand", permissionLevel: CommandPermissionLevel.GameDirectors, cheatsRequired: false,
  mandatoryParameters: [{ name: CHOICE, type: CustomCommandParamType.Enum }], optionalParameters: [{ name: "stufe", type: CustomCommandParamType.Integer }, { name: "spieler", type: CustomCommandParamType.PlayerSelector }],
}, ({ sourceEntity }, id, level, players) => {
  const targets = players?.length ? players : sourceEntity?.typeId === "minecraft:player" ? [sourceEntity] : [];
  if (!MAGIC[id] || !targets.length || level < 1 || level > MAGIC[id].max) return { status: CustomCommandStatus.Failure };
  soon(() => targets.forEach(player => player.isValid && bestow(player, id, level ?? MAGIC[id].max)), "Verzaubern");
  return { status: CustomCommandStatus.Success };
});
adminEntry({
  order: 62, text: t("kaw.craft.admin.wanderer"), icon: "textures/kaw/item/chronicle", show: player => player.dimension.id === "minecraft:overworld",
  run(player) {
    const fire = spot(player.dimension, player.location);
    if (!fire) return tell(player, "§c", t("kaw.craft.admin.no_place"));
    camp(player.dimension, fire, 6000);                                 // auch am Tag: fünf Minuten bleibt er sitzen
    return tell(player, "§6", t("message.kingdomsatwar.campfire.far"));
  },
});
adminEntry({
  order: 63, text: () => t(contests().length ? "kaw.craft.admin.contest.end" : "kaw.craft.admin.contest"), icon: "textures/kaw/item/fish_bag", show: player => player.dimension.id === "minecraft:overworld",
  run: player => (contests().length ? endNow() : tell(player, ...(holdNow(player) ? ["§b", t("kaw.craft.admin.contest.open")] : ["§c", t("kaw.craft.admin.contest.late")]))),
});
