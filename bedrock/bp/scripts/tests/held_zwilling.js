// Der Zwilling, den das Talent „Hirte“ einem Jungen dazugibt, gehört dem Herrn seiner Eltern: beim Wolf (den zähmt das Spiel) und bei einem Tier der Mod.
import { ItemStack } from "@minecraft/server";
import { bond, ownerId } from "../companions/bond.js";
import { hold, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

probe("Hirte: Zwillinge zahmer Eltern", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  teach(me, { herd_blessing: 1 });
  for (const [id, food] of [["minecraft:wolf", "minecraft:beef"], ["kingdomsatwar:snow_leopard", "minecraft:mutton"]]) {
    const pair = [0.5, 2.1].map(z => dimension.spawnEntity(id, { x: at.x + 2.5, y: at.y, z: at.z + z })), all = () => dimension.getEntities({ type: id, location: at, maxDistance: 20 });
    await wait(5);
    for (const pet of pair) {
      if (pet.getComponent("minecraft:is_baby")) pet.triggerEvent("minecraft:ageable_grow_up");
      pet.getComponent("minecraft:tameable")?.tame(me);
      if (ownerId(pet) !== me.id) bond(pet, me);
    }
    await wait(10);
    hold(me, new ItemStack(food, 8));
    for (let round = 0; round < 3 && all().length < 4; round++) {
      for (const pet of pair) {
        await act("interactEntity", pet.id);
        await wait(5);
      }
      for (let i = 0; i < 30 && all().length < 4; i++) await wait(10);
    }
    const young = all().filter(e => !pair.some(p => p.id === e.id));
    await wait(20);
    if (ok(young.length >= 2, `${id}: ${young.length} Junge`)) equal(young.map(e => ownerId(e) === me.id), young.map(() => true), `${id}: Sie gehören ihm alle`);
    for (const e of all()) e.remove();
  }
}, { seconds: 90 });
