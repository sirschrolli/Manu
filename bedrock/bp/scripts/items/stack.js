// Einen Gegenstand als Text merken und wieder herstellen: für alles, was unterwegs etwas anderes ist (geworfene Waffen im Flug, Schwingen als
// Elytren). Erhalten bleiben Name, Beschreibungszeilen, Haltbarkeit, Verzauberungen, Farbe und die Eigenschaften, die Themen daran hängen.
import { EnchantmentType, ItemStack } from "@minecraft/server";

/** Eine schlichte Zeile bleibt eine schlichte Zeile (sonst käme sie als zusammengesetzte Nachricht zurück). */
function line(raw) {
  const only = raw.rawtext?.length === 1 ? raw.rawtext[0] : raw;
  return typeof only.text === "string" && Object.keys(only).length === 1 ? only.text : raw;
}

export function pack(stack) {
  const note = { id: stack.typeId };
  if (stack.nameTag) note.name = stack.nameTag;
  const lore = stack.getRawLore().map(line);
  if (lore.length) note.lore = lore;
  const wear = stack.getComponent("minecraft:durability");
  if (wear?.damage) note.damage = wear.damage;
  if (wear?.unbreakable) note.unbreakable = true;
  const magic = stack.getComponent("minecraft:enchantable")?.getEnchantments() ?? [];
  if (magic.length) note.magic = magic.map(({ type, level }) => [type.id, level]);
  const color = stack.getComponent("minecraft:dyeable")?.color;
  if (color) note.color = color;
  const own = Object.fromEntries(stack.getDynamicPropertyIds().map(key => [key, stack.getDynamicProperty(key)]));
  if (Object.keys(own).length) note.own = own;
  if (stack.keepOnDeath) note.keep = true;
  return note;
}

export function unpack(note, as = note.id) {
  const stack = new ItemStack(as, 1);
  if (note.name) stack.nameTag = note.name;
  if (note.lore) stack.setLore(note.lore);
  const wear = stack.getComponent("minecraft:durability");
  if (wear && note.damage) wear.damage = Math.min(wear.maxDurability - 1, note.damage);
  if (wear && note.unbreakable) wear.unbreakable = true;
  const magic = stack.getComponent("minecraft:enchantable");
  for (const [id, level] of magic ? note.magic ?? [] : []) {
    try {
      magic.addEnchantment({ type: new EnchantmentType(id), level });
    } catch {
      // passt nicht auf dieses Stück (Elytren kennen keine Schärfe)
    }
  }
  const dye = stack.getComponent("minecraft:dyeable");
  if (dye && note.color) dye.color = note.color;
  if (note.own) stack.setDynamicProperties(note.own);
  if (note.keep) stack.keepOnDeath = true;
  return stack;
}
