// Die Arena der Prüfungen: Die Prüfungsspawner rufen ihre Wesen, die Tresore nehmen ihre Schlüssel.
import { ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";

probe("Arena der Prüfungen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Survival" }), variant = 0, box = SITES.trial_arena.variants[variant].box, place = { dimension, x: 320, y: 130, z: -320 };
  me.addEffect("resistance", 20000, { amplifier: 4 });
  await withLoaded(dimension, { x0: place.x + box[0] - 2, z0: place.z + box[2] - 2, x1: place.x + box[3] + 2, z1: place.z + box[5] + 2 }, async () => {
    await raise("trial_arena", { ...place, variant, level: false });
    const spawners = [], vaults = [];
    for (let x = box[0]; x <= box[3]; x++) for (let y = box[1]; y <= box[4]; y++) for (let z = box[2]; z <= box[5]; z++) {
      const b = dimension.getBlock({ x: place.x + x, y: place.y + y, z: place.z + z });
      if (b?.typeId === "minecraft:trial_spawner") spawners.push(b);
      if (b?.typeId === "minecraft:vault") vaults.push(b);
    }
    equal([spawners.length, vaults.length], [7, 3], "Spawner und Tresore");
    // (die Proben schalten das Erscheinen von Monstern ab; dann warten auch Prüfungsspawner)
    dimension.runCommand("gamerule domobspawning true");
    let small = 0;
    for (const s of spawners) {
      const spot = [[2, 0], [-2, 0], [0, 2], [0, -2]].map(([a, c]) => ({ x: s.x + a, y: s.y, z: s.z + c })).find(p => dimension.getBlock(p)?.isAir) ?? { x: s.x, y: s.y + 1, z: s.z };
      me.teleport({ x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 }, { facingLocation: s.center() });
      const monsters = () => dimension.getEntities({ location: s.center(), maxDistance: 12, families: ["monster"] }), before = new Set(monsters().map(e => e.id)), state = () => dimension.getBlock(s.location).permutation.getState("trial_spawner_state");
      let now = [];
      for (let i = 0; i < 30 && !now.length; i++) {
        await wait(10);
        now = monsters().filter(e => !before.has(e.id));
      }
      ok(now.length && state() >= 2, `Spawner bei ${s.x - place.x} ${s.y - place.y} ${s.z - place.z}: Zustand ${state()}, ruft ${now.map(e => e.typeId.replace("minecraft:", "")).join(" ")}`);
      console.warn(`[KAW] MESS Spawner ${s.x - place.x} ${s.y - place.y} ${s.z - place.z}: Zustand ${state()}, ruft ${now.map(e => e.typeId.replace("minecraft:", "")).join(" ")}`);
      if (now.length && now.every(e => e.typeId === "minecraft:zombie" && e.getComponent("minecraft:is_baby"))) small++;
      for (const e of now) e.remove();
    }
    dimension.runCommand("gamerule domobspawning false");
    equal(small, 1, "Spawner, die kleine Zombies rufen");
    const bag = me.getComponent("minecraft:inventory").container;
    for (const v of vaults) {
      const dark = v.permutation.getState("ominous"), key = dark ? "minecraft:ominous_trial_key" : "minecraft:trial_key", face = v.permutation.getState("minecraft:cardinal_direction");
      const [a, c] = { north: [0, -1], south: [0, 1], west: [-1, 0], east: [1, 0] }[face];
      me.teleport({ x: v.x + a * 1.5 + 0.5, y: v.y, z: v.z + c * 1.5 + 0.5 }, { facingLocation: v.center() });
      bag.setItem(0, new ItemStack(key, 1));
      await wait(30);
      await act("useOnBlock", 0, { ...v.location }, face[0].toUpperCase() + face.slice(1));
      await wait(5);
      const states = [];
      for (let i = 0; i < 12; i++) {
        states.push(dimension.getBlock(v.location).permutation.getState("vault_state"));
        await wait(10);
      }
      ok(bag.getItem(0)?.typeId !== key && states.includes("unlocking") && states.includes("ejecting"), `Tresor${dark ? " (unheilvoll)" : ""}: Schlüssel ${bag.getItem(0)?.typeId}, Zustände ${[...new Set(states)]}`);
    }
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(5);
  }, "probe");
}, { seconds: 240 });
