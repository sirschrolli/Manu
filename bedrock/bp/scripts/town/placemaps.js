// Karten zu einem Ort: Der Kartograf, der Archäologe und Reisende verkaufen sie. Ein Script kann auf eine Landkarte kein Kreuz malen – darum zeigt
// diese Karte in der Hand über der Schnellleiste, wohin es geht und wie weit es noch ist. Wo die Orte liegen, wissen die Bauwerke („locate“).
import { ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every } from "../core/time.js";
import { direction } from "./life.js";

export const PLACE_MAP = "kingdomsatwar:place_map";
const DRAGONS = ["fire", "ice", "lightning", "nature", "earth", "water"], M = "item.kingdomsatwar.map.";
/** Besonderes Angebot -> { Orte, Name der Karte, so weit weg muss es mindestens sein } */
const WHERE = {
  seal_map: { ids: ["seal_circle"], name: `${M}seal_circle` },
  nest_map: { ids: DRAGONS.map(d => `${d}_dragon_lair`), name: `${M}nest` },
  realm_map: { ids: ["realm_castle"], name: `${M}realm` },
  village_map: { ids: ["village_timber", "village_clay", "village_nordic", "village_stilt"], name: `${M}village`, far: 200 },
  tower_map: { ids: DRAGONS.map(d => `${d}_mage_tower`), name: `${M}mage_tower` },
  dig_map: { ids: ["dig_site"], name: `${M}dig_site`, far: 100 },
  dungeon_map: { ids: ["dungeon", "deep_dungeon", "ember_dungeon"], name: `${M}dungeon` },
};
export const isMapOffer = special => special in WHERE;

const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
/** Der nächste Ort einer Sorte: { id, x, z } – `far`: der, an dem man gerade steht, zählt nicht. */
export function nearest(ids, from, dimension, far = 0) {
  let best;
  const look = at => {
    for (const id of ids) {
      const found = ask("locate", { id, from: at, dimension: dimension.id });
      if (!found || (found.dimension ?? dimension.id) !== dimension.id || flat(found, from) < far) continue;
      if (!best || flat(found, from) < flat(best, from)) best = { id, x: Math.round(found.x), z: Math.round(found.z) };
    }
  };
  look(from);
  if (!best && far) for (let i = 0; i < 8; i++) look({ x: from.x + Math.cos(i * Math.PI / 4) * 700, y: from.y, z: from.z + Math.sin(i * Math.PI / 4) * 700 });
  return best;
}

export function placeMap(target, name) {
  const stack = new ItemStack(PLACE_MAP);
  stack.setDynamicProperty("kaw:map", JSON.stringify(target));
  stack.setLore([join("§r§6", name), join("§7", t("kaw.town.map.how"))]);
  return stack;
}
/** Die Karte eines Angebots – oder undefined, wenn es so einen Ort nicht gibt. */
export function mapFor(special, from, dimension) {
  const { ids, name, far } = WHERE[special], found = dimension.id === "minecraft:overworld" && nearest(ids, from, dimension, far);
  return found ? placeMap({ x: found.x, z: found.z, dim: dimension.id, name }, t(name)) : undefined;
}

const ARROWS = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"];
const rough = n => (n > 200 ? Math.round(n / 50) * 50 : Math.round(n / 10) * 10);
every(10, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
    if (!slot?.hasItem() || slot.typeId !== PLACE_MAP) continue;
    const target = JSON.parse(slot.getDynamicProperty("kaw:map") ?? "null");
    if (!target) continue;
    if (target.dim !== player.dimension.id) actionbar(player, "§7", t("kaw.town.map.other_world"));
    else {
      const p = player.location, away = flat(p, target), yaw = Math.atan2(p.x - target.x, target.z - p.z) * 180 / Math.PI, turn = ((yaw - player.getRotation().y) % 360 + 360) % 360;
      if (away < 24) actionbar(player, "§a", t("kaw.town.map.here"));
      else actionbar(player, "§6", ARROWS[Math.round(turn / 45) % 8], " §f", t("kaw.town.map.far", rough(away), direction(p, target)));
    }
  }
}, "Karten");
world.afterEvents.itemUse.subscribe(({ source: player, itemStack }) => {
  if (itemStack.typeId !== PLACE_MAP) return;
  const target = JSON.parse(itemStack.getDynamicProperty("kaw:map") ?? "null");
  if (target && target.dim === player.dimension.id) tell(player, "§6", target.name ? t(target.name) : "", "§7 – ", t("kaw.town.map.far", rough(flat(player.location, target)), direction(player.location, target)));
});
