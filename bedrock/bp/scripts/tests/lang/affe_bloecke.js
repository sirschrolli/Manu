// Der Affe und die Blöcke: Er setzt jeden Block der Mod, tippt ihn von allen Seiten an (leere Hand, Stock, Knochenmehl), lässt ihn einen Augenblick stehen und
// baut ihn ab. Geprüft wird das Protokoll: keine Fehlerzeile.
import { BlockTypes, ItemStack } from "@minecraft/server";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";

async function work({ player, dimension, at, wait }, ids, x) {
  const spot = { x: at.x + x + 0.5, y: at.y, z: at.z + 0.5 }, place = { x: at.x + x, y: at.y, z: at.z + 2 };
  const { me, act } = await player({ at: spot, mode: "Creative" });
  const paws = monkey(me, new Map(), { deep: 6 });
  let done = 0;
  for (const id of ids) {
    paws.rest();
    console.warn(`[KAW] AFFE setzt ${id}`);
    try {
      dimension.getBlock(place).setType(id);
      await wait(2);
      const inventory = me.getComponent("minecraft:inventory").container;
      me.selectedSlotIndex = 0;
      for (const tool of [undefined, "minecraft:stick", "minecraft:bone_meal", "minecraft:water_bucket"]) {
        inventory.setItem(0, tool && new ItemStack(tool));
        await act(tool ? "useOnBlock" : "interactBlock", ...(tool ? [0, place, "Up"] : [place, "North"]));
      }
      inventory.setItem(0);
      if (dimension.getBlock(place)?.typeId === id) {
        await act("breakBlock", place, "Up");
        await wait(2);
      }
      done++;
    } catch (error) {
      console.error(`[KAW] AFFE ${id}: ${error}\n${error?.stack ?? ""}`);
    }
    if (!me.isValid) break;
    me.teleport(spot, { dimension });
    dimension.runCommand(`fill ${at.x + x - 3} ${at.y} ${at.z - 3} ${at.x + x + 3} ${at.y + 6} ${at.z + 6} air`);
    dimension.runCommand(`fill ${at.x + x - 3} ${at.y - 1} ${at.z - 3} ${at.x + x + 3} ${at.y - 1} ${at.z + 6} grass_block`);
    for (const e of dimension.getEntities({ location: spot, maxDistance: 7, excludeTypes: ["minecraft:player"] })) if (e.isValid) e.remove();
  }
  return done;
}

probe("Affe: Blöcke", async context => {
  context.dimension.runCommand("gamerule randomtickspeed 200");
  const ids = BlockTypes.getAll().map(t => t.id).filter(id => id.startsWith("kingdomsatwar:")).sort();
  const parts = [-11, 0, 11].map((x, n) => work(context, ids.filter((_, i) => i % 3 === n), x));
  const done = (await Promise.all(parts)).reduce((a, b) => a + b, 0);
  context.dimension.runCommand("gamerule randomtickspeed 1");
  context.equal(done, ids.length, "jeden gesetzt");
}, { seconds: 1000 });
