// Münzen wechseln, wie es an ihnen steht: Benutzen macht aus neun Münzen eine größere, geduckt aus einer neun kleinere – genau wie an der Werkbank
// (Java item/CoinItem). Beute aus einem Dungeon bleibt dabei Beute: Was in der Beschreibung steht, geht auf die neuen Münzen über.
import { ItemStack } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { COINS, hand } from "../core/coins.js";
import { sound } from "../core/fx.js";
import { onUse } from "../core/press.js";
import { soundId } from "../core/sounds.js";
import { actionbar, t } from "../core/text.js";
import { guard } from "../core/time.js";

const RATIO = 9;

/** Wechselt die Münzen in der Hand; gibt zurück, ob etwas gewechselt wurde. */
export function change(player, smaller = player.isSneaking) {
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), stack = slot.getItem();
  const at = COINS.findIndex(coin => coin.item === stack?.typeId), other = at < 0 ? undefined : COINS[at + (smaller ? -1 : 1)];
  if (!other) return false;
  const cost = smaller ? 1 : RATIO, made = new ItemStack(other.item, smaller ? RATIO : 1), lore = stack.getRawLore();
  if (stack.amount < cost) {
    actionbar(player, "§7", t("message.kingdomsatwar.coin.need_nine"));
    return false;
  }
  if (lore.length) made.setLore(lore);
  if (stack.amount > cost) slot.amount = stack.amount - cost;
  else slot.setItem(undefined);
  hand(player, made);
  for (const [name, volume, pitch] of [["CHAIN_HIT", 0.7, 1.6], ["AMETHYST_BLOCK_CHIME", 0.5, 1.4]]) sound(player.dimension, soundId(name), player.location, { volume, pitch: pitch * (smaller ? 1.25 : 0.9) });
  return true;
}
onUse(guard("Münzen wechseln", ({ source, itemStack }) => void (COINS.some(coin => coin.item === itemStack?.typeId) && change(source) && wave(source))));
