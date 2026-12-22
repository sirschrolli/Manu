// Ein sicherer Platz zum Ankommen: im Nether eine Höhle mit festem Grund, in der Leere das nächste Bruchstück, sonst die Oberfläche; findet sich
// nichts, wird eine kleine Plattform gelegt.
import { system, world } from "@minecraft/server";

const DEADLY = /lava|fire|magma|cactus|campfire|powder_snow/;
const open = block => !!block && (block.isAir || (!block.isSolid && !block.isLiquid && !DEADLY.test(block.typeId)));

function stand(dimension, x, z) {
  const { min, max } = dimension.heightRange;
  if (dimension.id === "minecraft:nether") {
    for (let y = 100; y > min + 8; y--) {
      const ground = dimension.getBlock({ x, y, z });
      if (ground?.isSolid && !DEADLY.test(ground.typeId) && open(ground.above(1)) && open(ground.above(2))) return { x: x + 0.5, y: y + 1, z: z + 0.5 };
    }
    return undefined;
  }
  const top = dimension.getTopmostBlock({ x, z }, min);
  if (!top || DEADLY.test(top.typeId) || top.location.y > max - 4) return undefined;
  return { x: x + 0.5, y: top.location.y + 1, z: z + 0.5 };
}

export async function landing(dimension, at, player) {
  const scale = dimension.id === "minecraft:nether" && player.dimension.id !== "minecraft:nether" ? 1 / 8 : player.dimension.id === "minecraft:nether" && dimension.id === "minecraft:overworld" ? 8 : 1;
  const x = Math.floor(at.x * scale), z = Math.floor(at.z * scale), name = `kaw_ankunft_${player.name.replace(/\W/g, "")}`.slice(0, 40);
  try {
    world.tickingAreaManager ? await world.tickingAreaManager.createTickingArea(name, { dimension, from: { x: x - 40, y: 0, z: z - 40 }, to: { x: x + 40, y: 0, z: z + 40 } }) : dimension.runCommand(`tickingarea add circle ${x} 0 ${z} 3 ${name} true`);
  } catch {
    // schon da oder keine frei
  }
  try {
    for (let i = 0; i < 60 && !dimension.isChunkLoaded({ x, y: 64, z }); i++) await system.waitTicks(5);
    for (let ring = 0; ring <= 40; ring += 4) {
      for (let i = 0; i < Math.max(1, ring * 2); i++) {
        const a = (i / Math.max(1, ring * 2)) * Math.PI * 2;
        const spot = stand(dimension, Math.floor(x + Math.cos(a) * ring), Math.floor(z + Math.sin(a) * ring));
        if (spot) return spot;
      }
      await system.waitTicks(1);
    }
    const y = dimension.id === "minecraft:nether" ? 70 : 90;
    for (let i = -2; i <= 2; i++) {
      for (let k = -2; k <= 2; k++) {
        dimension.setBlockType({ x: x + i, y: y - 1, z: z + k }, "minecraft:obsidian");
        for (let j = 0; j < 3; j++) dimension.setBlockType({ x: x + i, y: y + j, z: z + k }, "minecraft:air");
      }
    }
    return { x: x + 0.5, y, z: z + 0.5 };
  } finally {
    system.runTimeout(() => {
      try {
        world.tickingAreaManager ? world.tickingAreaManager.removeTickingArea(name) : dimension.runCommand(`tickingarea remove ${name}`);
      } catch {
        // schon fort
      }
    }, 200);
  }
}
