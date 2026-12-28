// Beschreibungszeilen an Einzelstücken (Waffen, Rüstungen, Werkzeuge). Bedrock kennt keine berechneten Beschreibungen: Was ein Stück Besonderes
// kann, muss als Zeile daranstehen. Damit sich die Themen nicht gegenseitig überschreiben, melden sie ihre Zeilen hier an:
//
//   loreLines("schmiede", 20, stack => stack.getDynamicProperty("kaw:forge") ? [t("…")] : [])     kleine Zahl steht oben
//   relore(stack)                                  schreibt alle Zeilen neu (nach jeder Änderung am Stück; danach zurück ins Inventar legen)
//   reloreAt(slot)                                 dasselbe für das Stück, das auf diesem Platz liegt
//   keepLore("kingdomsatwar:wanted_poster")        bei diesem Ding stimmen sie von selbst: Kommt eines ins Gepäck oder in die Hand, werden sie neu geschrieben, wenn sich etwas
//                                                  geändert hat – auch an Stücken, die er schon besaß, und an denen aus einer Truhe
//
// Zeilen, die jemand anderes daran geschrieben hat (Beute, Befehle), bleiben unten stehen. Nur für Stücke, die nicht stapeln: Alle anderen
// können sich nichts merken – dort gehört, was sie unterscheidet, als Übersetzungsschlüssel in die Beschreibung (craft/marks.js).
import { world } from "@minecraft/server";
import { raw } from "./text.js";
import { guard, report, soon } from "./time.js";

const COUNT = "kaw:lore";
const sources = [], kept = new Set();

export function loreLines(name, order, fn) {
  sources.push({ name, order, fn });
  sources.sort((a, b) => a.order - b.order);
}
export const keepLore = (...ids) => ids.forEach(id => kept.add(id));

/** Kann sich dieses Stück etwas merken? */
export const single = stack => !!stack && stack.maxAmount === 1;

export function relore(stack) {
  if (!single(stack)) return stack;
  const lines = [];
  for (const { name, fn } of sources) {
    try {
      lines.push(...(fn(stack) ?? []).map(raw));
    } catch (error) {
      report(`Beschreibung ${name}`, error);
    }
  }
  const foreign = stack.getRawLore().slice(stack.getDynamicProperty(COUNT) ?? 0);
  if (!lines.length && !foreign.length && !stack.getRawLore().length) return stack;
  stack.setLore([...lines, ...foreign].slice(0, 100));
  stack.setDynamicProperty(COUNT, lines.length || undefined);
  return stack;
}

const told = stack => JSON.stringify(stack.getRawLore());
/** Schreibt die Zeilen des Stücks auf diesem Platz neu, wenn sie nicht mehr stimmen. Es bleibt dabei liegen (nähme man es heraus, zuckte die Hand). */
export function reloreAt(slot) {
  const stack = slot?.getItem(), before = stack && told(stack);
  if (!stack || told(relore(stack)) === before) return;
  slot.setLore(stack.getRawLore());
  slot.setDynamicProperty(COUNT, stack.getDynamicProperty(COUNT));
}
function freshen(player, slot, found) {
  if (!found || !kept.has(found.typeId)) return;
  soon(() => {
    const bag = player.isValid && player.getComponent("minecraft:inventory")?.container;
    if (bag && bag.getItem(slot)?.typeId === found.typeId) reloreAt(bag.getSlot(slot));
  }, "Beschreibung");
}
world.afterEvents.playerInventoryItemChange.subscribe(guard("Beschreibung", ({ player, slot, itemStack, beforeItemStack }) => {
  if (itemStack && itemStack.typeId !== beforeItemStack?.typeId) freshen(player, slot, itemStack);
}));
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("Beschreibung", ({ player, newSlotSelected, itemStack }) => freshen(player, newSlotSelected, itemStack)));
