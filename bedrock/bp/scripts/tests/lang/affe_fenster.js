// Der Affe und die Fenster: Er geht das Hauptmenü und die Werkzeuge der Spielleiter hinauf und hinunter und drückt jeden Knopf, den er findet. Geprüft wird das
// Protokoll: keine Fehlerzeile.
import { ItemStack, world } from "@minecraft/server";
import { openAdmin } from "../../core/admin.js";
import { openHub } from "../../core/hub.js";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";

const ROUNDS = 420;

async function wander({ dimension, at, wait, player }, { mode, open, name, x }) {
  const spot = { x: at.x + x + 0.5, y: at.y, z: at.z + 0.5 };
  let { me, act } = await player({ name, at: spot, mode });
  const seen = new Map();
  let paws = monkey(me, seen);
  for (let i = 0; i < ROUNDS; i++) {
    if (!me.isValid || !(me.getComponent("minecraft:health")?.currentValue > 0)) {
      await act("respawn");
      await wait(20);
      if (!me.isValid) {
        ({ me, act } = await player({ name, at: spot, mode }));
        paws = monkey(me, seen);
      }
    }
    try {
      paws.rest();
      // ein Beutel Münzen und Zeug, damit auch Käufe gelingen
      if (i % 12 === 0) {
        const bag = me.getComponent("minecraft:inventory").container;
        bag.setItem(9, new ItemStack("kingdomsatwar:gold_coin", 64));
        bag.setItem(10, new ItemStack("kingdomsatwar:silver_coin", 64));
        bag.setItem(11, new ItemStack("minecraft:oak_log", 64));
        bag.setItem(12, new ItemStack("minecraft:cobblestone", 64));
      }
      await Promise.race([open(me), wait(120)]);
    } catch (error) {
      console.error(`[KAW] AFFE ${error}\n${error?.stack ?? ""}`);
    }
    await wait(3);
    if (me.isValid && i % 5 === 4) {
      me.getComponent("minecraft:health")?.resetToMaxValue();
      me.teleport(spot, { dimension });
      me.setGameMode(mode);
      for (const e of dimension.getEntities({ location: spot, maxDistance: 40, excludeTypes: ["minecraft:player"] })) if (e.isValid) e.remove();
    }
  }
  return seen.size;
}

probe("Affe: Fenster", async context => {
  const found = await Promise.all([
    wander(context, { mode: "Survival", open: openHub, name: "AffeA", x: -30 }),
    wander(context, { mode: "Creative", open: openAdmin, name: "AffeB", x: 30 }),
  ]);
  console.warn(`[KAW] AFFE kennt ${found[0]} Knöpfe im Hauptmenü, ${found[1]} bei den Spielleitern`);
  context.ok(found[0] > 40 && found[1] > 40, `zu wenig gefunden: ${found}`);
  for (const p of world.getAllPlayers()) p.setGameMode("Survival");
}, { seconds: 1100 });
