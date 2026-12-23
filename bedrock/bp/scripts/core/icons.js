// Bild und Name eines Gegenstands für Fenster: `{ text: nameOf(id), icon: iconOf(id) }`. Blöcke haben nur ein Bild, wenn ein Händler sie führt
// (tools/kaw/icons.py), Dinge von Minecraft, wenn sie in den Waren stehen (data/town_goods.js) – sonst gibt es `undefined`, und der Knopf bleibt ohne.
import { ItemStack } from "@minecraft/server";
import { ICONS } from "../data/icons.js";
import { ICONS as VANILLA } from "../data/town_goods.js";
import { t } from "./text.js";

const MOD = "kingdomsatwar:";

export function iconOf(id) {
  if (!id.startsWith(MOD)) {
    const found = VANILLA[id.slice(id.indexOf(":") + 1)];
    return found && `textures/${found}`;
  }
  const name = id.slice(MOD.length), other = ICONS[name];
  return other === undefined ? `textures/kaw/item/${name}` : other[0] === "/" ? other.slice(1) : `textures/kaw/item/${other}`;
}

const names = new Map();
/** Der Name eines Gegenstands, übersetzt beim Spieler. */
export function nameOf(id) {
  if (id.startsWith(MOD)) return t(`item.${id}`);
  let key = names.get(id);
  if (key === undefined) {
    try {
      key = new ItemStack(id).localizationKey;
    } catch {
      key = id;
    }
    names.set(id, key);
  }
  return t(key);
}
