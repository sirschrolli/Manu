// Der Fang: Fisch, Kram und Truhe, Erfahrung, Abnutzung der Rute, Eintrag im Fischbuch, die Karte in der Bildmitte.
import { world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { emit } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { actionbar, join, t, title } from "../core/text.js";
import { later, report } from "../core/time.js";
import { creative } from "../craft/bag.js";
import { asPicture } from "../craft/play.js";
import { hand } from "../core/coins.js";
import { fished } from "../craft/enchant.js";
import { vanilla } from "../craft/pieces.js";
import { deposit, rustle } from "./bag.js";
import { record, treasure } from "./log.js";
import { RARITIES } from "./kinds.js";
import { rollSize } from "./pick.js";
import { fishName, fishStack, rarityColor, refresh } from "./stack.js";

const TREASURE = { W: "gameplay/fishing/treasure", L: "gameplay/fishing/treasure_lava", V: "gameplay/fishing/treasure_void" };
/** Würfelt eine Beutetabelle aus. */
export function loot(path, tool) {
  try {
    const tables = world.getLootTableManager(), table = tables.getLootTable(path);
    if (table) return tables.generateLootFromTable(table, tool) ?? [];
    report("Angeln", `Beutetabelle ${path} fehlt`);
  } catch (error) {
    report(`Beute ${path}`, error);
  }
  return [];
}

/** Aus dem Wasser fliegt der Fang im Bogen heran, aus Lava, Leere und Tiefe landet er gleich beim Angler. */
function deliver(cast, stack) {
  const { player, at } = cast;
  if (cast.medium !== "W" || cast.deep) return hand(player, stack);
  const item = cast.dimension.spawnItem(stack, { x: at.x, y: at.y + 0.3, z: at.z }), to = player.location;
  const d = { x: to.x - at.x, y: to.y - at.y, z: to.z - at.z }, far = Math.hypot(d.x, d.y, d.z);
  item.clearVelocity();
  item.applyImpulse({ x: d.x * 0.1, y: d.y * 0.1 + Math.sqrt(far) * 0.08, z: d.z * 0.1 });
  later(50, () => item.isValid && player.isValid && item.teleport(player.location), "Fang");      // was unterwegs hängen blieb
  return undefined;
}

/** Die Rute nutzt sich um `points` ab: ein Fang kostet einen, ein Wesen am Haken fünf, ein Gegenstand drei (Haltbarkeit schützt wie gewohnt, jeden Punkt für sich). */
export function wearRod(cast, points = 1) {
  const { player } = cast;
  if (creative(player)) return;
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot(cast.hand);
  if (!slot.hasItem() || slot.typeId !== cast.rod) return;
  const stack = slot.getItem(), state = stack.getComponent("minecraft:durability"), firm = 1 / (1 + vanilla(stack, "unbreaking"));
  const worn = Array.from({ length: points }, Math.random).filter(roll => roll <= firm).length;
  if (!state || !worn) return;
  if (state.damage + worn >= state.maxDurability) {
    slot.setItem(undefined);
    sound(player.dimension, "random.break", player.location);
    return;
  }
  state.damage += worn;
  slot.setItem(stack);
}

export function land({ cast, fish, junk, perfect, chest, luck }) {
  const { player } = cast, rod = player.getComponent("minecraft:equippable").getEquipment(cast.hand);
  wearRod(cast);
  player.addExperience(1 + Math.floor(Math.random() * 6));
  if (junk) {
    for (const stack of loot("gameplay/fishing/junk", rod)) deliver(cast, stack);
    sound(cast.dimension, "entity.generic.splash", cast.at, { volume: 0.4 });
    emit("fish_junk", { player });
    return undefined;
  }
  const cm = rollSize(fish, perfect), news = record(player, fish.id, cm);
  const put = deposit(player, fish.id);
  if (!put) {
    refresh(player.getComponent("minecraft:inventory").container);
    deliver(cast, fishStack(fish.id));
  }
  if (put === 0) actionbar(player, "§6", t("message.kingdomsatwar.fish_bag.full"));
  else if (put) {
    if (!asPicture(player)) actionbar(player, "§7", t("kaw.fish.bagged", fishName(fish.id)));
    rustle(player, "insert", 0.7);
  }
  const items = chest ? loot(TREASURE[cast.medium], rod).flatMap(stack => fished(stack)) : [];
  for (const stack of items) deliver(cast, stack);
  if (chest) treasure(player);
  // (als Bild steht das alles auf dem Band über der Säule, cast.js)
  if (!asPicture(player)) {
    title(player, join(rarityColor(fish.rarity), fishName(fish.id)), join("§f", `${cm} cm`, "§7 · ", t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), ...(news ? ["§6 · ", t(news === 2 ? "kaw.fish.new" : "kaw.fish.record")] : []), perfect ? ` ${G.star}` : "", chest ? ` ${G.chest_open}` : ""),
      { fadeIn: 4, stay: 50, fadeOut: 14 });
  }
  const caught = { player, id: fish.id, rarity: fish.rarity, length: cm, first: news === 2, perfect: !!perfect, chest: !!chest, record: news === 1, bagged: !!put, at: cast.at, dimension: cast.dimension, luck };
  emit("fish_caught", caught);
  return caught;
}
