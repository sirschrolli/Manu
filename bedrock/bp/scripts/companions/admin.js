// Für Spielleiter (core/admin.js): ein zahmer Drache jeder Art und jedes Alters, dazu Begleiter und Reittiere zum Ausprobieren.
import { EntityTypes, ItemStack } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { hand } from "../core/coins.js";
import { creatureIcon } from "../core/icons.js";
import { list } from "../core/menu.js";
import { entityName, t } from "../core/text.js";
import { later } from "../core/time.js";
import { besides, bond } from "./bond.js";
import { hatch, setStage } from "./dragon/index.js";
import { STAGES, TYPES } from "./dragon/data.js";
import { isPet, petOf, tame } from "./pets.js";

const back = { text: t("kaw.admin.back"), run: openAdmin };
const PETS = ["raven", "owl", "carrier_pigeon", "bloodhound", "fox", "truffle_pig", "snow_leopard", "ember_salamander", "mushroomling", "mimic"];
/** Reittier → was dazugehört (es liegt im Rucksack: Satteln tut man selbst). */
const MOUNTS = { griffin: ["saddle"], mammoth: ["saddle", "chest"], primeval_elk: ["saddle"], giant_turtle: ["saddle"], donkey: ["saddle", "chest"], mule: ["saddle", "chest"], horse: ["saddle", "kingdomsatwar:steel_barding"], camel: ["saddle"], strider: ["saddle", "warped_fungus_on_a_stick"] };
/** Unsere Art, sonst die von Minecraft (Esel, Maultier und Fuchs tragen beide Namen). */
const idOf = name => [`kingdomsatwar:${name}`, `minecraft:${name}`].find(id => EntityTypes.get(id));

const before = (player, distance) => {
  const a = player.getRotation().y * Math.PI / 180;
  return besides(player.dimension, { x: player.location.x - Math.sin(a) * distance, y: player.location.y, z: player.location.z + Math.cos(a) * distance }, 1);
};
/** Ein zahmer Drache dieser Stufe, ein Stück vor dem Spieler. */
export function giveDragon(player, element, stage) {
  const state = hatch(element, player.dimension, before(player, 4 + stage * 2), player);
  if (stage > 1) setStage(state, stage);
  return state.dragon;
}
/** Ein zahmes Tier; was man zum Reiten braucht, bekommt der Spieler dazu. */
export function giveBeast(player, name) {
  const beast = player.dimension.spawnEntity(idOf(name), before(player, 4));
  later(2, () => {
    if (!beast.isValid) return;
    // Manches kommt als Junges: erst groß werden, dann zähmen – was dazu gehört, ist einen Augenblick später da
    if (beast.hasComponent("minecraft:is_baby")) beast.triggerEvent("minecraft:ageable_grow_up");
    later(2, () => {
      if (!beast.isValid || !player.isValid) return;
      if (isPet(beast)) return void tame(petOf(beast), player);
      beast.getComponent("minecraft:tamemount")?.tameToPlayer(true, player);
      bond(beast, player);
    }, "Tier vom Spielleiter");
  }, "Tier vom Spielleiter");
  for (const id of MOUNTS[name] ?? []) hand(player, new ItemStack(id.includes(":") ? id : `minecraft:${id}`));      // (mit vollen Taschen: vor die Füße)
  return beast;
}

adminEntry({ order: 50, text: t("kaw.begleiter.admin.dragon"), icon: "textures/kaw/item/fire_dragon_egg_icon", run: player => list(player, {
  title: t("kaw.begleiter.admin.dragon"),
  entries: [...Object.keys(TYPES).map(element => ({ text: entityName(`kingdomsatwar:${element}_dragon`), icon: creatureIcon(`${element}_dragon`), run: () => list(player, {
    title: entityName(`kingdomsatwar:${element}_dragon`),
    entries: [...STAGES.slice(1).map((_, i) => ({ text: t(`dragon.kingdomsatwar.stage.${i + 1}`), run: () => void giveDragon(player, element, i + 1) })).reverse(), back],
  }) })), back],
}) });
adminEntry({ order: 51, text: t("kaw.begleiter.admin.beasts"), icon: "textures/kaw/item/dragon_food", run: player => list(player, {
  title: t("kaw.begleiter.admin.beasts"),
  entries: [{ header: t("kaw.begleiter.admin.mounts") }, ...Object.keys(MOUNTS).map(name => ({ text: entityName(idOf(name)), icon: creatureIcon(name), run: () => void giveBeast(player, name) })),
    { header: t("kaw.begleiter.admin.pets") }, ...PETS.map(name => ({ text: entityName(idOf(name)), icon: creatureIcon(name), run: () => void giveBeast(player, name) })), back],
}) });
