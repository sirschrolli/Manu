import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
probe("Hand", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:netherite_sword"));
  me.selectedSlotIndex = 0;
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource: d }) => console.warn(`[KAW] weh ${hurtEntity.typeId} ${damage} ${d.cause} ${d.damagingEntity?.typeId}`));
  world.afterEvents.entityHitEntity.subscribe(({ hitEntity, damagingEntity }) => console.warn(`[KAW] hieb ${damagingEntity.typeId} -> ${hitEntity.typeId}`));
  const seen = {};
  for (let i = 0; i < 26; i++) {
    const e = dimension.spawnEntity("kingdomsatwar:rift_hound", { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
    await wait(4);
    e.getComponent("minecraft:health").setCurrentValue(1);
    for (let n = 0; n < 5 && e.isValid; n++) {
      await act("lookAtEntity", e.id);
      await act("attack", e.id);
      await wait(6);
    }
    await wait(20);
    for (const x of dimension.getEntities({ location: at, maxDistance: 14, excludeTypes: ["minecraft:player"] })) {
      const id = x.typeId === "minecraft:item" ? x.getComponent("minecraft:item").itemStack.typeId : x.typeId;
      seen[id] = (seen[id] ?? 0) + 1;
      x.remove();
    }
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  }
  console.warn(`[KAW] Hand: ${JSON.stringify(seen)}`);
  ok(true, "");
}, { seconds: 170 });
