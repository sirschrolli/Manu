// Vorrat: Räucherkammer über dem Lagerfeuer, Käselaib und Festmahl auf dem Tisch. Regeln: Java brewing/Smokehouse*, block/CheeseWheelBlock, FeastBlock.
import { ItemStack } from "@minecraft/server";
import { SMOKED } from "../data/recipes_brewery.js";
import { gameTime } from "../core/clock.js";
import { particle, sound } from "../core/fx.js";
import { rand } from "../core/vec.js";
import { feed } from "./dishes.js";
import { campfire, onCampfire } from "./heat.js";
import { front, memory, setState, station } from "./station.js";

/** So lange (Ticks) räuchert ein Stapel. */
export const smokeTicks = count => 500 + 80 * count;

/** Räuchert jeden Haken `ticks` weiter; gibt zurück, ob etwas fertig wurde und ob noch etwas räuchert. */
export function smoke(block, ticks) {
  const bag = block.getComponent("minecraft:inventory").container, store = memory(block), old = store.get("smoke", {}), next = {};
  let done = false;
  for (let i = 0; i < bag.size; i++) {
    const stack = bag.getItem(i), out = stack && SMOKED[stack.typeId];
    if (!out) continue;
    const [id, before] = old[i] ?? [], progress = (id === stack.typeId ? before : 0) + ticks;
    if (progress >= smokeTicks(stack.amount)) {
      bag.setItem(i, new ItemStack(out, stack.amount));
      done = true;
    } else next[i] = [stack.typeId, progress];
  }
  const smoking = Object.keys(next).length > 0;
  store.set("smoke", smoking ? next : undefined);
  return { done, smoking };
}

station("smokehouse", {
  place: ({ block }) => setState(block, "kaw:low", onCampfire(block)),
  tick({ block }) {
    setState(block, "kaw:low", onCampfire(block));
    const store = memory(block), now = gameTime(), last = store.get("last", now);
    store.set("last", now);
    if (!campfire(block)) return setState(block, "kaw:smoking", false);
    const { done, smoking } = smoke(block, now - last), at = block.bottomCenter(), f = front(block);
    setState(block, "kaw:smoking", smoking);
    if (done) sound(block.dimension, "block.campfire.crackle", at, { volume: 0.8, pitch: 0.8 });
    if (!smoking) return;
    for (let i = 0; i < 3; i++) particle(block.dimension, "minecraft:basic_smoke_particle", { x: at.x + rand(-0.06, 0.06), y: at.y + 1.45 + i * 0.12, z: at.z + rand(-0.06, 0.06) });
    particle(block.dimension, "minecraft:basic_smoke_particle", { x: at.x + f.x * 0.52 + rand(-0.3, 0.3) * Math.abs(f.z), y: at.y + rand(0.3, 0.9), z: at.z + f.z * 0.52 + rand(-0.3, 0.3) * Math.abs(f.x) });
  },
});

// ------------------------------------------------------------------------------------------- Stück für Stück vom Block essen
const SERVINGS = 4;
for (const [name, nutrition, saturation] of [["cheese_wheel", 3, 0.6], ["feast", 6, 0.8]]) {
  station(name, {
    use({ player, block }) {
      const hunger = player.getComponent("minecraft:player.hunger");
      if (hunger.currentValue >= hunger.effectiveMax) return;
      feed(player, nutrition, nutrition * saturation * 2);
      sound(block.dimension, "random.eat", player.location, { pitch: rand(0.9, 1.1) });
      const eaten = block.permutation.getState("kaw:servings_eaten");
      if (eaten < SERVINGS - 1) setState(block, "kaw:servings_eaten", eaten + 1);
      else block.setType("minecraft:air");
    },
  });
}
