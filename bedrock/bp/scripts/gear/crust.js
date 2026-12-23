// Die Stiefel der Glutwandler: Lava erstarrt unter jedem Schritt zu einer Kruste, die trägt – und schmilzt wieder, sobald niemand mit solchen Stiefeln
// mehr auf ihr steht (EmberwalkerArmor, LavaCrustBlock). Jede Kruste steht im Buch der Welt, damit nach einem Neustart keine liegen bleibt.
import { BlockPermutation, system, world } from "@minecraft/server";
import { book } from "../core/store.js";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { worn } from "./armor.js";
import { fx, roll, snd } from "./lib.js";

const CRUST = "kingdomsatwar:lava_crust", AGE = "kaw:age";
const list = book("kaw:crusts", () => []);           // [Dimension, x, y, z, Alter]
/** „Dimension|x,y,z“ -> Tick, an dem sie das nächste Mal altert */
const next = new Map();
const key = ([d, x, y, z]) => `${d}|${x},${y},${z}`;

export function walkOnLava(player) {
  if (!player.isOnGround || worn(player).feet !== "emberwalker_boots") return 0;
  const { dimension } = player, { x, z } = player.location, y = Math.floor(player.location.y + 0.01) - 1;
  let made = 0;
  for (let bx = Math.floor(x) - 3; bx <= Math.floor(x) + 3; bx++) {
    for (let bz = Math.floor(z) - 3; bz <= Math.floor(z) + 3; bz++) {
      if ((bx + 0.5 - x) ** 2 + (bz + 0.5 - z) ** 2 > 12.25) continue;
      let block;
      try {
        block = dimension.getBlock({ x: bx, y, z: bz });
      } catch {
        continue;
      }
      if (block?.typeId !== "minecraft:lava" || block.permutation.getState("liquid_depth") !== 0 || !block.above()?.isAir) continue;
      block.setPermutation(BlockPermutation.resolve(CRUST));
      const entry = [dimension.id, bx, y, bz, 0];
      list.data.push(entry);
      next.set(key(entry), system.currentTick + 40 + Math.random() * 30);
      made++;
      if (Math.random() < 0.25) fx(dimension, "LARGE_SMOKE", { x: bx + 0.5, y: y + 1.05, z: bz + 0.5 }, 1, { x: 0.2, y: 0, z: 0.2 }, 0.01);
    }
  }
  if (made) {
    list.touch();
    if (system.currentTick % 4 === 0) snd(dimension, "LAVA_EXTINGUISH", player.location, 0.18, roll(1.5, 0.3));
  }
  return made;
}

every(5, () => {
  if (!list.data.length) return;
  const now = system.currentTick, walkers = everyone().filter(player => worn(player).feet === "emberwalker_boots");
  const left = [];
  let changed = false;
  for (const entry of list.data) {
    const [id, x, y, z, age] = entry, name = key(entry);
    if ((next.get(name) ?? 0) > now) {
      left.push(entry);
      continue;
    }
    let block;
    try {
      block = world.getDimension(id).getBlock({ x, y, z });
    } catch {
      // Gebiet nicht geladen: Dort wartet sie
    }
    if (!block) {
      left.push(entry);
      continue;
    }
    changed = true;
    if (block.typeId !== CRUST) {
      next.delete(name);
      if (block.isAir) block.setType("minecraft:lava");          // abgebaut: Darunter kommt die Lava wieder hervor
      continue;
    }
    const carried = walkers.some(({ dimension, location: l }) => dimension.id === id && l.x > x - 0.6 && l.x < x + 1.6 && l.z > z - 0.6 && l.z < z + 1.6 && l.y > y + 0.4 && l.y < y + 2.5);
    if (carried) {
      if (age > 0 && Math.random() < 0.33) block.setPermutation(BlockPermutation.resolve(CRUST, { [AGE]: (entry[4] = age - 1) }));
      next.set(name, now + 20 + Math.random() * 20);
    } else if (age < 3) {
      block.setPermutation(BlockPermutation.resolve(CRUST, { [AGE]: (entry[4] = age + 1) }));
      next.set(name, now + 20 + Math.random() * 15);
    } else {
      block.setType("minecraft:lava");
      next.delete(name);
      if (Math.random() < 0.4) snd(block.dimension, "LAVA_POP", block.location, 0.5, roll(0.8, 0.4));
      continue;
    }
    left.push(entry);
  }
  if (changed) {
    list.data.splice(0, list.data.length, ...left);
    list.touch();
  }
}, "Lavakruste");
