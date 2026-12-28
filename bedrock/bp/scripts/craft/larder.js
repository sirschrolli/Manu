// Vorrat: Räucherkammer über dem Lagerfeuer, Käselaib und Festmahl auf dem Tisch. Regeln: Java brewing/Smokehouse*, block/CheeseWheelBlock, FeastBlock.
import { ItemStack } from "@minecraft/server";
import { SMOKED } from "../data/recipes_brewery.js";
import { gameTime } from "../core/clock.js";
import { particle, sound } from "../core/fx.js";
import { rand } from "../core/vec.js";
import { feed } from "./dishes.js";
import { campfire, onCampfire } from "./heat.js";
import { hoppers } from "./hoppers.js";
import { front, lid, memory, setState, station } from "./station.js";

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

/** Was an den Haken zu sehen ist, Reihenfolge wie GOODS in tools/kaw/craft.py: Fleisch, Schwein, Fisch, Lachs, Wurst – erst roh, dann geräuchert. */
const RAW = [["minecraft:beef", "minecraft:mutton", "minecraft:chicken", "minecraft:rabbit", "kingdomsatwar:venison"], ["minecraft:porkchop"], ["minecraft:cod"], ["minecraft:salmon"], ["kingdomsatwar:raw_sausage"]];
const GOODS = new Map([...RAW.flatMap((ids, i) => ids.map(id => [id, i])), ...["meat", "ham", "fish", "salmon", "sausage"].map((name, i) => [`kingdomsatwar:smoked_${name}`, RAW.length + i])]);
/** [Stufe, Ware]: wie viele Haken belegt sind (0 keiner, 1 einer, 2 bis drei, 3 bis sechs, 4 mehr) und was an den meisten hängt. */
export function hanging(ids) {
  const counts = new Map();
  for (const id of ids) if (GOODS.has(id)) counts.set(GOODS.get(id), (counts.get(GOODS.get(id)) ?? 0) + 1);
  const all = [...counts.values()].reduce((a, b) => a + b, 0), most = [...counts].sort((a, b) => b[1] - a[1])[0];
  return [all === 0 ? 0 : all === 1 ? 1 : all <= 3 ? 2 : all <= 6 ? 3 : 4, most?.[0] ?? 0];
}
function display(block) {
  const bag = block.getComponent("minecraft:inventory").container, [hang, goods] = hanging(Array.from({ length: bag.size }, (_, i) => bag.getItem(i)?.typeId));
  setState(block, "kaw:hang", hang);
  if (hang) setState(block, "kaw:goods", goods);
}

lid("smokehouse", { open: ["block.wooden_trapdoor.open", 0.6, 0.8] });
station("smokehouse", {
  place: ({ block }) => setState(block, "kaw:low", onCampfire(block)),
  tick({ block }) {
    setState(block, "kaw:low", onCampfire(block));
    const store = memory(block), now = gameTime(), last = store.get("last", now);
    store.set("last", now);
    hoppers(block, stack => SMOKED[stack.typeId] !== undefined, stack => SMOKED[stack.typeId] === undefined);
    if (!campfire(block)) {
      display(block);
      return setState(block, "kaw:smoking", false);
    }
    const { done, smoking } = smoke(block, now - last), at = block.bottomCenter(), f = front(block);
    display(block);
    setState(block, "kaw:smoking", smoking);
    if (done) sound(block.dimension, "block.campfire.crackle", at, { volume: 0.8, pitch: 0.8 });
    if (!smoking) return;
    for (let i = 0; i < 3; i++) particle(block.dimension, "smoke", { x: at.x + rand(-0.06, 0.06), y: at.y + 1.45 + i * 0.12, z: at.z + rand(-0.06, 0.06) }, { motion: { x: 0, y: 0.03, z: 0 } });
    particle(block.dimension, "smoke", { x: at.x + f.x * 0.52 + rand(-0.3, 0.3) * Math.abs(f.z), y: at.y + rand(0.3, 0.9), z: at.z + f.z * 0.52 + rand(-0.3, 0.3) * Math.abs(f.x) });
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
      if (eaten < SERVINGS - 1) return void setState(block, "kaw:servings_eaten", eaten + 1);
      if (name === "feast") sound(block.dimension, "random.burp", player.location, { volume: 0.6, pitch: rand(0.9, 1.1) });
      block.setType("minecraft:air");
    },
  });
}
