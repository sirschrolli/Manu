// Ein sicherer Platz zum Ankommen: im Nether eine Höhle mit festem Grund, in der Leere das nächste Bruchstück, sonst die Oberfläche; findet sich
// nichts, wird eine kleine Plattform gelegt.
import { system } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { dismount, offShoulders } from "../core/riding.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";

const DEADLY = /lava|fire|magma|cactus|campfire|powder_snow/;
const open = block => !!block && !block.isLiquid && !isFirm(block) && !DEADLY.test(block.typeId);
const RADIUS = 40;

export function stand(dimension, x, z) {
  const { min, max } = dimension.heightRange;
  try {
    if (dimension.id === "minecraft:nether") {
      for (let y = 100; y > min + 8; y--) {
        const ground = dimension.getBlock({ x, y, z });
        if (isFirm(ground) && !DEADLY.test(ground.typeId) && open(ground.above(1)) && open(ground.above(2))) return { x: x + 0.5, y: y + 1, z: z + 0.5 };
      }
      return undefined;
    }
    const top = dimension.getTopmostBlock({ x, z });
    // (die Suche von oben sieht durch Wasser, Lava und Laub hindurch: nachsehen, was über dem Boden steht)
    if (!top || DEADLY.test(top.typeId) || top.location.y > max - 4 || !open(top.above(1)) || !open(top.above(2))) return undefined;
    return { x: x + 0.5, y: top.location.y + 1, z: z + 0.5 };
  } catch {
    return undefined;       // am Rand des geladenen Gebiets
  }
}

function platform(dimension, x, z) {
  const y = dimension.id === "minecraft:nether" ? 70 : 90;
  for (let i = -2; i <= 2; i++) {
    for (let k = -2; k <= 2; k++) {
      dimension.setBlockType({ x: x + i, y: y - 1, z: z + k }, "minecraft:obsidian");
      for (let j = 0; j < 3; j++) dimension.setBlockType({ x: x + i, y: y + j, z: z + k }, "minecraft:air");
    }
  }
  return { x: x + 0.5, y, z: z + 0.5 };
}

async function arrive(player, dimension, spot) {
  if (player.isValid) await offShoulders(player);
  if (!player.isValid) return;
  dismount(player);
  player.teleport(spot, { dimension });
  await system.waitTicks(40);
}

/**
 * Bringt `player` sicher nach `dimension`, möglichst nah an `at` (Ort in der Welt, in der er gerade ist; zwischen Oberwelt und Nether gilt das
 * Achtfache). Das Gebiet bleibt geladen, bis er dort steht.
 */
export function bring(player, dimension, at = player.location) {
  // in den eigenen Welten entsteht das Land erst, wenn jemand kommt: Das übernehmen sie selbst (worlds/arrive.js)
  const own = ask("travel", { player, to: dimension.id, at });
  if (own) return own;
  const from = player.dimension.id, to = dimension.id;
  const scale = to === "minecraft:nether" && from !== to ? 1 / 8 : from === "minecraft:nether" && to === "minecraft:overworld" ? 8 : 1;
  const x = Math.floor(at.x * scale), z = Math.floor(at.z * scale);
  return withLoaded(dimension, { x0: x - RADIUS, z0: z - RADIUS, x1: x + RADIUS, z1: z + RADIUS }, async () => {
    for (let ring = 0; ring <= RADIUS - 4; ring += 4) {
      const count = Math.max(1, ring * 2);
      for (let i = 0; i < count; i++) {
        const a = (i / count) * Math.PI * 2;
        const spot = stand(dimension, Math.floor(x + Math.cos(a) * ring), Math.floor(z + Math.sin(a) * ring));
        if (spot) return arrive(player, dimension, spot);
      }
      await system.waitTicks(1);
    }
    return arrive(player, dimension, platform(dimension, x, z));
  }, "ankunft");
}
