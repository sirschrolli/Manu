// Was die Geschichte braucht und verloren ging: ein Siegelsplitter, der in Lava fiel, das Herz der Schatten, das mit seinem Träger ins Nichts stürzte …
// In Java wäre die Geschichte dann zu Ende. Hier ruft die Chronik das Stück zurück, wenn es in dieser Welt gerade niemand bei sich hat und es auch
// nirgends herumliegt. (Liegt es in einer Truhe, gibt es danach zwei – das schadet nicht: Jeder Sockel nimmt nur einen Splitter.)
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { gameTime } from "../core/clock.js";
import { hand } from "../core/coins.js";
import { everyone } from "../core/everyone.js";
import { particle, soundTo } from "../core/fx.js";
import { confirm } from "../core/menu.js";
import { join, t, tell } from "../core/text.js";
import { ELEMENTS } from "./chapters.js";
import { minutes, thingName } from "./names.js";
import { DEFEATED, has, lair, seal } from "./state.js";

const OWN = "kingdomsatwar:", REST = 24000;
const WORN = [EquipmentSlot.Head, EquipmentSlot.Offhand];

/** Was gerade gebraucht wird. */
function needed(player) {
  const { broken, inserted, bosses } = seal.data, out = [];
  if (!broken) for (const element of ELEMENTS) if (lair(element).phase === DEFEATED && !inserted.includes(element)) out.push(`${OWN}${element}_seal_shard`);
  if (bosses[`${OWN}shadow_dragon_boss`]) out.push(`${OWN}shadow_heart`);
  if (bosses[`${OWN}world_eater`] && !has(player, "creator_defeated")) out.push(`${OWN}creator_spark`);
  return out;
}
/** Trägt es jemand, oder liegt es irgendwo, wo die Welt geladen ist? */
function around(id) {
  const people = everyone().filter(player => player.isValid);
  for (const player of people) {
    const { container } = player.getComponent("minecraft:inventory"), gear = player.getComponent("minecraft:equippable");
    for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === id) return true;
    if (WORN.some(slot => gear?.getEquipment(slot)?.typeId === id) || player.getComponent("minecraft:cursor_inventory")?.item?.typeId === id) return true;
  }
  return [...new Set(people.map(player => player.dimension.id))].some(name => world.getDimension(name).getEntities({ type: "minecraft:item" }).some(drop => drop.getComponent("minecraft:item")?.itemStack.typeId === id));
}

/** Was fehlt: Kennungen, meist keine. */
export const lost = player => needed(player).filter(id => !around(id));

/** Ein Eintrag für die erste Seite der Chronik – nur, wenn etwas fehlt. */
export const lostEntries = player => lost(player).map(id => ({ text: join("§4", t("kaw.story.lost", thingName(id))), info: t("kaw.story.lost.info"), icon: `textures/kaw/item/${id.slice(OWN.length)}`, run: p => recall(p, id) }));

export async function recall(player, id) {
  const times = (seal.data.recalled ??= {}), wait = (times[id] ?? -Infinity) + REST - gameTime();
  if (wait > 0) return void tell(player, "§7", t("kaw.story.lost.rest", minutes(wait)));
  if (!await confirm(player, { title: thingName(id), body: t("kaw.story.lost.body", thingName(id)), yes: t("kaw.story.lost.yes"), no: t("kaw.story.back"), picture: `textures/kaw/item/${id.slice(OWN.length)}` })) return undefined;
  if (!player.isValid || !lost(player).includes(id)) return undefined;
  times[id] = gameTime();
  seal.touch();
  hand(player, new ItemStack(id));
  const { x, y, z } = player.location;
  particle(player.dimension, "enchant", { x, y: y + 1.2, z }, { count: 30, spread: 0.6, speed: 0.6 });
  soundTo(player, "SoundEvents.AMETHYST_BLOCK_CHIME", { volume: 1, pitch: 0.7 });
  return void tell(player, "§d", t("kaw.story.lost.done", thingName(id)));
}
