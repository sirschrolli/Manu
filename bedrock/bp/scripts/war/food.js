// Was als Essen zählt und wie viel es nährt – wie im Lager der Siedlung (TownFood): Verdorbenes, Giftiges und Kostbares isst niemand mit, rohe Fische aus dem Angelbuch auch nicht.
import { ItemStack } from "@minecraft/server";
import { FOOD } from "../data/town_goods.js";
import { isFish } from "../fishing/kinds.js";

const UNFIT = new Set("rotten_flesh spider_eye poisonous_potato pufferfish suspicious_stew chorus_fruit golden_apple enchanted_golden_apple golden_carrot".split(" ").map(n => `minecraft:${n}`));
const known = new Map();
export function nutrition(id) {
  let value = known.get(id);
  if (value === undefined) {
    value = FOOD?.[id] ?? 0;
    if (!value && !UNFIT.has(id) && !isFish(id)) {
      try {
        const stack = new ItemStack(id);                                  // (festgehalten: Sonst ist er weg, ehe das Bauteil antwortet)
        value = Math.max(0, stack.getComponent("minecraft:food")?.nutrition ?? 0);
      } catch {
        value = 0;
      }
    }
    known.set(id, value);
  }
  return value;
}
