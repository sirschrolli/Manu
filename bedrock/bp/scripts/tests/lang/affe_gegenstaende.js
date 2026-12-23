// Der Affe und die Gegenstände: Er nimmt jeden Gegenstand der Mod in die Hand, benutzt ihn in der Luft, am Boden und an einem Tier, schlägt damit zu, nimmt
// ihn in die zweite Hand und zieht ihn an. Geprüft wird das Protokoll: Dort darf keine Fehlerzeile stehen („[KAW] AFFE …“ davor nennt, was er gerade tat).
import { EquipmentSlot, ItemStack, ItemTypes } from "@minecraft/server";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";

const WEAR = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet];

async function work({ player, dimension, at, wait }, ids, x) {
  const spot = { x: at.x + x + 0.5, y: at.y, z: at.z + 0.5 }, ground = { x: at.x + x, y: at.y - 1, z: at.z + 2 };
  const { me, act } = await player({ at: spot });
  const paws = monkey(me, new Map(), { deep: 6 });
  let cow, done = 0;
  for (const id of ids) {
    paws.rest();
    console.warn(`[KAW] AFFE nimmt ${id}`);
    if (!cow?.isValid) cow = dimension.spawnEntity("minecraft:cow", { x: spot.x, y: spot.y, z: spot.z + 3 });
    try {
      const inventory = me.getComponent("minecraft:inventory").container, equipment = me.getComponent("minecraft:equippable");
      inventory.setItem(0, new ItemStack(id));
      me.selectedSlotIndex = 0;
      await wait(1);
      await act("use", 0);
      await wait(2);
      await act("stopUse");
      await act("useOnBlock", 0, ground, "Up");
      if (cow.isValid) {
        await act("attack", cow.id);
        if (cow.isValid) await act("interactEntity", cow.id);
      }
      const held = inventory.getItem(0);
      inventory.setItem(0);
      if (held) {
        equipment.setEquipment(EquipmentSlot.Offhand, held);
        await wait(2);
        equipment.setEquipment(EquipmentSlot.Offhand);
        for (const slot of WEAR) {
          try {
            if (equipment.setEquipment(slot, held)) await wait(3);
          } catch {
            // passt dort nicht hin
          }
          equipment.setEquipment(slot);
        }
      }
      done++;
    } catch (error) {
      console.error(`[KAW] AFFE ${id}: ${error}\n${error?.stack ?? ""}`);
    }
    // aufräumen: zurück an den Platz, alles Herbeigerufene fort, gesund
    if (!me.isValid) break;
    me.getComponent("minecraft:inventory").container.clearAll();
    me.teleport(spot, { dimension });
    me.getComponent("minecraft:health")?.resetToMaxValue();
    for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
    for (const e of dimension.getEntities({ location: spot, maxDistance: 7, excludeTypes: ["minecraft:player", "minecraft:cow"] })) if (e.isValid) e.remove();
    for (let i = -3; i <= 3; i++) for (let k = -3; k <= 5; k++) for (let j = 0; j < 4; j++) {
      const block = dimension.getBlock({ x: at.x + x + i, y: at.y + j, z: at.z + k });
      if (block && !block.isAir) block.setType("minecraft:air");
    }
    dimension.runCommand(`fill ${at.x + x - 3} ${at.y - 1} ${at.z - 3} ${at.x + x + 3} ${at.y - 1} ${at.z + 5} stone`);
  }
  return done;
}

probe("Affe: Gegenstände", async context => {
  const ids = ItemTypes.getAll().map(t => t.id).filter(id => id.startsWith("kingdomsatwar:") && !/_spawn_egg$/.test(id)).sort();
  const parts = [-11, 0, 11].map((x, n) => work(context, ids.filter((_, i) => i % 3 === n), x));
  const done = (await Promise.all(parts)).reduce((a, b) => a + b, 0);
  context.equal(done, ids.length, "jeden benutzt");
}, { seconds: 1000 });
