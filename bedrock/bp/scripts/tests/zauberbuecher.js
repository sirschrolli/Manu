// Die neunzehn Verzauberungen der Mod: Im Kreativ-Inventar liegt für jede und jede Stufe ein Buch (tools/kaw/tomes.py), und im Gepäck steckt darin genau, was daransteht.
import { ItemStack, ItemTypes } from "@minecraft/server";
import { MAGIC, TOME } from "../craft/enchant.js";
import { magicOf } from "../craft/pieces.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";
/** Alle Bücher: [Kennung, Verzauberung, Stufe] */
const SHELF = Object.entries(MAGIC).flatMap(([id, { max }]) => Array.from({ length: max }, (_, i) => [`${MOD}book_${id}_${i + 1}`, id, i + 1]));

probe("zauberbuecher_kreativ", async ({ equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), bag = me.getComponent("minecraft:inventory").container;
  equal([Object.keys(MAGIC).length, SHELF.length, SHELF.filter(([item]) => !ItemTypes.get(item)).map(([item]) => item)], [19, 44, []], "neunzehn Verzauberungen, vierundvierzig Bücher");
  const wrong = [], unread = [];
  for (let i = 0; i < SHELF.length; i += 20) {
    const some = SHELF.slice(i, i + 20);
    bag.clearAll();
    for (const [slot, [item]] of some.entries()) bag.setItem(slot + 9, new ItemStack(item));
    await wait(6);
    for (const [slot, [item, id, level]] of some.entries()) {
      const stack = bag.getItem(slot + 9);
      if (stack?.typeId !== TOME || JSON.stringify(magicOf(stack)) !== JSON.stringify({ [id]: level })) wrong.push(`${item}: ${stack?.typeId} ${JSON.stringify(magicOf(stack))}`);
      if (!JSON.stringify(stack?.getRawLore() ?? []).includes(`enchantment.kingdomsatwar.${id}"`)) unread.push(item);
    }
  }
  equal(wrong, [], "aus jedem wird im Gepäck das richtige Zauberbuch");
  equal(unread, [], "und es steht darauf, was darin steckt");
}, { seconds: 30 });
