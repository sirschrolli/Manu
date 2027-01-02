// Was Java in der Beschreibung eines Stapels ausrechnet: was die Münzen zusammen wert sind, wie viele Kristalle er schon aufgenommen hat. An den Dingen selbst kann das in
// Bedrock nicht stehen (gleiche müssten sich dann unterscheiden und stapelten nicht mehr); darum steht es kurz über der Schnellleiste, wenn er sie in die Hand nimmt.
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { COINS, price } from "../core/coins.js";
import { t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { CRYSTAL } from "../data/hero.js";
import { hero } from "./state.js";

const SOURCE = "in_der_hand", TICKS = 50;
const crystal = (kind, color) => player => {
  const count = hero(player).crystals[kind];
  return [count < CRYSTAL.MAX ? color : "§8", t("tooltip.kingdomsatwar.crystal.count", count, CRYSTAL.MAX)];
};
/** Kennung -> (Spieler, Stapel) => was dazu zu sagen ist */
const NOTES = new Map([
  ["kingdomsatwar:heart_crystal", crystal("heart", "§c")], ["kingdomsatwar:mana_crystal", crystal("mana", "§b")],
  ...COINS.map(({ item, value }) => [item, (_, { amount }) => (amount > 1 ? ["§7", t("item.kingdomsatwar.coin.stack_value", price(amount * value))] : undefined)]),
]);

/** Sagt, was es zu dem Stapel in seiner Hand zu sagen gibt (nichts: Die Zeile verschwindet). */
function note(player, stack) {
  const content = stack && NOTES.get(stack.typeId)?.(player, stack);
  emit("hud_line", { player, source: SOURCE, order: 60, content, ticks: TICKS });
}
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("In der Hand", ({ player, itemStack }) => note(player, itemStack)));
// Hat er eben einen Kristall aufgenommen, steht die neue Zahl da
world.afterEvents.itemUse.subscribe(guard("In der Hand", ({ source: player, itemStack }) => {
  if (itemStack && NOTES.has(itemStack.typeId)) soon(() => player.isValid && note(player, player.getComponent("minecraft:inventory").container.getItem(player.selectedSlotIndex)), "In der Hand");
}));
