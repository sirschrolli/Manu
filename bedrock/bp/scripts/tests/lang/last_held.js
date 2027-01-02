// Was bekommt ein Gerät zu tun, wenn jemand so dasteht, wie man nach ein paar Abenden herumläuft: Rüstung, Schmuck, Rucksack, Stab, Kompass, alle Talente
// und Begleiter? (stille.js misst jemanden, der nichts hat.) Erst mit dem Stab in der Hand, dann mit der Spitzhacke im Dunkeln, dann im Laufen.
//   TESTS=last_held … 420
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { petOf, tame } from "../../companions/pets.js";
import { equip } from "../../hero/worn.js";
import { NODES } from "../../data/hero.js";
import { skipStart } from "../../story/start.js";
import { bag, teach } from "../lib/hero.js";
import { probe } from "../lib/probe.js";
import { listen } from "../lib/zaehler.js";

const OWN = id => new ItemStack(id.includes(":") ? id : `kingdomsatwar:${id}`);
const WORN = ["backpack", "ember_amulet", "coral_ring", "dusk_ring", "comet_bracelet", "chain_belt", "cloak", "hood", "tabard"];
const ARMOR = { Head: "fire_dragon_scale_helmet", Chest: "fire_dragon_scale_chestplate", Legs: "fire_dragon_scale_leggings", Feet: "fire_dragon_scale_boots", Offhand: "dragon_shield" };
const POCKETS = ["dragon_compass", "depth_compass", "chronicle", "dungeon_chart", "aetherit_lantern", "minecraft:torch", "minecraft:arrow", "minecraft:bread"];

probe("last_held", async ({ ok, player, dimension, wait }) => {
  dimension.runCommand("gamerule dodaylightcycle true");
  world.setTimeOfDay(3000);
  const x = 300.5, z = 300.5;
  dimension.runCommand(`tickingarea add circle ${x} 64 ${z} 4 last_held true`);
  for (let i = 0; i < 200; i++) {
    await wait(5);
    try {
      if (dimension.getTopmostBlock({ x, z })) break;
    } catch {
      // noch nicht
    }
  }
  const y = dimension.getTopmostBlock({ x, z }).y + 1, { me } = await player({ name: "Held", at: { x, y, z } });
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  await wait(60);
  teach(me, Object.fromEntries(Object.keys(NODES ?? {}).map(node => [node, 1])));
  for (const id of WORN) {
    bag(me).setItem(8, OWN(id));
    ok(equip(me, 8), `${id} angelegt`);
    bag(me).setItem(8, undefined);
  }
  for (const [slot, id] of Object.entries(ARMOR)) me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot[slot], OWN(id));
  POCKETS.forEach((id, i) => bag(me).setItem(9 + i, OWN(id)));
  bag(me).setItem(0, OWN("aetherit_staff_aetherlord_fire"));
  bag(me).setItem(1, OWN("minecraft:diamond_pickaxe"));
  me.selectedSlotIndex = 0;
  for (const id of ["minecraft:wolf", "kingdomsatwar:raven", "kingdomsatwar:owl"]) {
    try {
      tame(petOf(dimension.spawnEntity(id, me.location)), me);
    } catch (error) {
      console.warn(`[KAW] ${id} nicht gezähmt: ${error}`);
    }
  }
  await wait(200);
  let slow = await listen(wait, "MITSTAB", 60);
  me.selectedSlotIndex = 1;
  world.setTimeOfDay(14000);
  await wait(100);
  slow += await listen(wait, "NACHTS", 60);
  let at = { x, z };
  slow += await listen(wait, "HELDLÄUFT", 60, () => {
    at = { x: at.x + 4.3, z: at.z + 1.5 };
    try {
      const top = dimension.getTopmostBlock(at);
      if (top) me.teleport({ x: at.x, y: top.y + 1, z: at.z });
    } catch {
      // noch nicht geladen
    }
  });
  ok(slow < 4, `${slow} Sekunden zu lang`);
}, { seconds: 400 });
