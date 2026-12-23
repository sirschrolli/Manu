// Einen einzelnen Gegenstand (Schmuck, Kleidung, Rucksack) als Text aufheben und genauso wiederherstellen: Name, Beschreibung, Farbe, Abnutzung und
// alles, was Themen daran geschrieben haben. Für ganze Behälter ist das nichts – was Bedrock den Scripts nicht verrät (Bannermuster, Inhalte), ginge
// verloren; der Rucksack sichert seinen Inhalt darum anders (backpack.js).
import { ItemStack } from "@minecraft/server";

export function freeze(stack) {
  const out = { id: stack.typeId };
  if (stack.nameTag) out.name = stack.nameTag;
  const lore = stack.getRawLore();
  if (lore.length) out.lore = lore;
  const color = stack.getComponent("minecraft:dyeable")?.color;
  if (color) out.color = color;
  const damage = stack.getComponent("minecraft:durability")?.damage;
  if (damage) out.damage = damage;
  const own = stack.getDynamicPropertyIds();
  if (own.length) out.own = Object.fromEntries(own.map(id => [id, stack.getDynamicProperty(id)]));
  return out;
}

export function thaw(data) {
  const stack = new ItemStack(data.id);
  if (data.name) stack.nameTag = data.name;
  if (data.lore) stack.setLore(data.lore);
  if (data.color) {
    const cloth = stack.getComponent("minecraft:dyeable");
    if (cloth) cloth.color = data.color;
  }
  if (data.damage) {
    const life = stack.getComponent("minecraft:durability");
    if (life) life.damage = Math.min(data.damage, life.maxDurability - 1);
  }
  for (const [id, value] of Object.entries(data.own ?? {})) stack.setDynamicProperty(id, value);
  return stack;
}
