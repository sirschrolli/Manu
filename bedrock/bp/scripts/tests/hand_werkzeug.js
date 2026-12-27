// Nutzt sich ein Werkzeug beim Abbauen ab? In Java kostet jeder Block einen Punkt, Gras und Blumen nichts. Bedrock zieht das nur Minecrafts eigenen Werkzeugen ab (und allen Schwertern): Unsere
// Spitzhacken, Äxte und Schaufeln hielten ewig, der Bergmannshammer verlor für neun Blöcke acht Punkte.
import { ItemStack } from "@minecraft/server";
import { bag } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const idOf = name => (name.includes(":") ? name : `kingdomsatwar:${name}`);

probe("Hand: Werkzeuge nutzen sich ab", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.selectedSlotIndex = 0;
  const spot = { x: at.x, y: at.y + 1, z: at.z + 2 }, wear = {}, wanted = {};
  const mine = async (name, block, times = 3) => {
    bag(me).setItem(0, new ItemStack(idOf(name)));
    await wait(4);
    let broken = 0;
    for (let i = 0; i < times; i++) {
      dimension.setBlockType({ ...spot, y: spot.y - 1 }, "minecraft:grass_block");
      dimension.setBlockType(spot, block);
      await act("lookAt", { x: spot.x + 0.5, y: spot.y + 0.5, z: spot.z + 0.5 });
      await wait(3);
      await act("breakBlock", spot, "North");
      for (let n = 0; n < 80 && dimension.getBlock(spot).typeId === idOf(block); n++) await wait(1);
      if (dimension.getBlock(spot).isAir) broken++;
      await act("stopBreak");
      await wait(8);
    }
    // (den Stapel festhalten: Mit ihm verschwände auch sein Baustein)
    const key = `${name} an ${block.replace(/^.*:/, "")}`, stack = bag(me).getItem(0), state = stack?.getComponent("minecraft:durability");
    wear[key] = [broken, state ? state.damage : -1];
    return key;
  };
  for (const [name, block, cost] of [
    ["minecraft:iron_pickaxe", "minecraft:stone", 1], ["steel_pickaxe", "minecraft:stone", 1], ["steel_axe", "minecraft:oak_log", 1], ["steel_shovel", "minecraft:dirt", 1], ["steel_hoe", "minecraft:hay_block", 1],
    ["vein_breaker", "minecraft:stone", 1], ["steel_pickaxe", "minecraft:poppy", 0], ["steel_sword", "minecraft:web", 1],
  ]) wanted[await mine(name, block)] = [3, 3 * cost];
  console.warn(`[KAW] MESSUNG Abnutzung [Blöcke, Punkte]: ${JSON.stringify(wear)}`);
  equal(wear, wanted, "je Block ein Punkt, Blumen nichts");
  // Der letzte Punkt: Es zerbricht in der Hand
  const old = new ItemStack(idOf("steel_pickaxe")), life = old.getComponent("minecraft:durability");
  life.damage = life.maxDurability - 1;
  bag(me).setItem(0, old);
  await wait(4);
  dimension.setBlockType(spot, "minecraft:stone");
  await act("breakBlock", spot, "North");
  await wait(40);
  equal(bag(me).getItem(0)?.typeId ?? null, null, "mit dem letzten Punkt zerbricht sie");
  for (const y of [0, 1]) dimension.setBlockType({ ...spot, y: at.y + y }, "minecraft:air");
}, { seconds: 90 });
