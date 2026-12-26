// Der Affe und die Wesen: Er ruft jedes Wesen der Mod (und jedes von Minecraft, das wir ändern), tippt es an, füttert und schlägt es, lässt es zwei Sekunden leben und
// sterben. Geprüft wird das Protokoll: keine Fehlerzeile.
import { EntityTypes, ItemStack } from "@minecraft/server";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";

const SKIP = /:(player|agent|item|xp_orb|npc|tripod_camera|.*_minecart|minecart|.*boat|fishing_hook|lightning_bolt|falling_block|moving_block|tnt|painting|leash_knot|wither|ender_dragon|eye_of_ender_signal|fireworks_rocket|shield|chalkboard|ender_crystal|evocation_fang|area_effect_cloud)$/;

probe("Affe: Wesen", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const paws = monkey(me, new Map(), { deep: 6 });
  const ids = EntityTypes.getAll().map(t => t.id).filter(id => !SKIP.test(id)).sort();
  let done = 0;
  for (const id of ids) {
    paws.rest();
    console.warn(`[KAW] AFFE ruft ${id}`);
    try {
      const guest = dimension.spawnEntity(id, { x: at.x + 0.5, y: at.y, z: at.z + 4.5 });
      await wait(12);
      const inventory = me.getComponent("minecraft:inventory").container;
      me.selectedSlotIndex = 0;
      for (const tool of [undefined, "minecraft:wheat", "minecraft:beef", "minecraft:lead"]) {
        inventory.setItem(0, tool && new ItemStack(tool));
        if (guest.isValid) await act("interactEntity", guest.id);
      }
      inventory.setItem(0);
      if (guest.isValid) await act("attack", guest.id);
      await wait(20);
      if (guest.isValid) guest.kill();
      await wait(4);
      done++;
    } catch (error) {
      if (!/not a valid entity type|cannot be spawned|not summonable/i.test(`${error}`)) console.error(`[KAW] AFFE ${id}: ${error}\n${error?.stack ?? ""}`);
      done++;
    }
    if (!me.isValid) break;
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    me.getComponent("minecraft:health")?.resetToMaxValue();
    for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
    for (const e of dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] })) if (e.isValid) e.remove();
  }
  equal(done, ids.length, "jedes gerufen");
}, { seconds: 1200 });
