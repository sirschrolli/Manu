// Das Ehrenwort: ein Pergament mit Rang und Namen dessen, der sich ergab. Beim Gesandten seines Reichs tauscht man es gegen eigene Gefangene oder Lösegeld.
import { ItemStack } from "@minecraft/server";
import { hand } from "../../core/coins.js";
import { keepLore, loreLines, relore } from "../../core/lore.js";
import { join, t } from "../../core/text.js";
import { randomName } from "../army/names.js";
import { fullName, realmOf } from "./realms.js";

const PAROLE = "kingdomsatwar:parole", KEY = "kaw:parole";
loreLines("Ehrenwort", 20, stack => {
  const word = stack.typeId === PAROLE && stack.getDynamicProperty(KEY);
  if (!word) return [];
  const [realm, role, name] = word.split("|"), found = realmOf(realm);
  return [join("§6", t(`diplomacy.kingdomsatwar.rank.${role}`), ` ${name}`), found && join(found.color, fullName(found))].filter(Boolean);
});
keepLore(PAROLE);
/** Gibt es dem Sieger; antwortet mit dem Namen dessen, der sich ergab. */
export function giveParole(player, realm, role) {
  const name = randomName(false), stack = new ItemStack(PAROLE);
  stack.setDynamicProperty(KEY, `${realm.id}|${role}|${name}`);
  hand(player, relore(stack));
  return name;
}
const bag = player => player.getComponent("minecraft:inventory").container;
/** Alle Ehrenworte dieses Reichs im Gepäck: [{ role, n, slot }] */
export function parolesOf(player, realm) {
  const out = [], items = bag(player);
  for (let i = 0; i < items.size; i++) {
    const stack = items.getItem(i), word = stack?.typeId === PAROLE && stack.getDynamicProperty(KEY);
    if (word && word.startsWith(`${realm.id}|`)) out.push({ role: word.split("|")[1], n: stack.amount, slot: i });
  }
  return out;
}
/** Nimmt höchstens `n` davon; gibt die Ränge zurück. */
export function takeParoles(player, realm, n = Infinity) {
  const out = [];
  for (const { role, slot } of parolesOf(player, realm)) {
    if (out.length >= n) break;
    bag(player).setItem(slot, undefined);
    out.push(role);
  }
  return out;
}
