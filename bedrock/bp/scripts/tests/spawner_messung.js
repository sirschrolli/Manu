// Nur zum Messen: Bis zu welchem Licht ruft ein gewöhnlicher Spawner in Bedrock, und welche Arten ruft er auch im Hellen? Sechs Kammern, in jeder einer; ein
// Ei stellt ihn ein. Frisch gesetzt ruft er nach einer Sekunde: Darum wird er immer wieder neu gesetzt.
import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG Spawner: ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

/** Sechs geschlossene Kammern, innen neun mal sieben; `lamps(raum)` setzt ihr Licht. Ruft `rounds`-mal; `seen(raum, wesen)` erfährt, wer erschien. */
async function chambers({ player, dimension, at, wait }, kinds, lamps, rounds, seen) {
  const y = Math.floor(at.y), x0 = Math.floor(at.x), z0 = Math.floor(at.z);
  const { me, act } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  const fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  const rooms = kinds.map((kind, i) => ({ kind, x: x0 - 11 + (i % 3) * 11, y, z: z0 - 5 + Math.floor(i / 3) * 10 }));
  const mobs = () => dimension.getEntities({ location: at, maxDistance: 40, excludeTypes: ["minecraft:player", "minecraft:item"] });
  const listener = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid) return;
    const room = rooms.find(r => entity.typeId === r.kind && Math.abs(entity.location.x - r.x - 0.5) <= 5 && Math.abs(entity.location.z - r.z - 0.5) <= 5);
    if (room) seen(room, entity);
  });
  try {
    for (const { x, z } of rooms) {
      fill([x - 5, y, z - 4], [x + 5, y + 4, z + 4], "stone");
      fill([x - 4, y, z - 3], [x + 4, y + 3, z + 3], "air");
    }
    for (const room of rooms) lamps(room, (dx, dy, dz, light) => fill([room.x + dx, y + dy, room.z + dz], [room.x + dx, y + dy, room.z + dz], `light_block_${light}`));
    await wait(10);
    for (let round = 0; round < rounds; round++) {
      for (const { kind, x, z } of rooms) {
        dimension.setBlockType({ x, y, z }, "minecraft:mob_spawner");
        me.teleport({ x: x + 2.5, y, z: z + 0.5 });
        await wait(1);
        me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(`${kind}_spawn_egg`, 8));
        await act("useOnBlock", 0, { x, y, z }, "East");
      }
      await wait(45);
      for (const { x, z } of rooms) dimension.setBlockType({ x, y, z }, "minecraft:air");
      mobs().forEach(e => e.remove());
      await wait(2);
    }
  } finally {
    world.afterEvents.entitySpawn.unsubscribe(listener);
    mobs().forEach(e => e.remove());
    fill([x0 - 17, y, z0 - 10], [x0 + 17, y + 5, z0 + 10], "air");
  }
  return rooms;
}

probe("Spawner: bis zu welchem Licht", async tools => {
  const levels = new Map();
  await chambers(tools, Array(6).fill("minecraft:zombie"), (room, lamp) => lamp(-4, 0, 0, 5), 14, (room, { dimension, location }) => {
    const spot = { x: Math.floor(location.x), y: Math.floor(location.y + 0.01), z: Math.floor(location.z) }, light = dimension.getLightLevel(spot);
    levels.set(light, (levels.get(light) ?? 0) + 1);
  });
  say("Zombies erschienen bei Licht (Licht: Anzahl)", Object.fromEntries([...levels].sort((a, b) => a[0] - b[0])));
  tools.ok(levels.size > 0, "niemand kam – die Messung taugt nichts");
}, { seconds: 140 });

probe("Spawner: wer kommt im Hellen", async tools => {
  const kinds = ["minecraft:skeleton", "minecraft:cave_spider", "minecraft:blaze", "minecraft:magma_cube", "minecraft:silverfish", "kingdomsatwar:crystal_crawler"], came = Object.fromEntries(kinds.map(kind => [kind, 0]));
  let bright;
  await chambers(tools, kinds, (room, lamp) => {
    for (const [dx, dz] of [[-4, -3], [4, -3], [-4, 3], [4, 3], [0, 3], [0, -3]]) lamp(dx, 3, dz, 15);
    bright ??= { ...room };
  }, 6, room => came[room.kind]++);
  say("im Hellen erschienen", came);
  tools.ok(true, "gemessen");
}, { seconds: 100 });

probe("Tauen: was kostet die Frage nach dem Himmel", async ({ ok, dimension, at }) => {
  const from = { x: Math.floor(at.x) + 3, y: Math.floor(at.y) + 1, z: Math.floor(at.z) + 3 }, all = { includePassableBlocks: true, includeLiquidBlocks: true };
  const leaves = ["oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak"].map(n => `minecraft:${n}_leaves`);
  const time = (n, options) => {
    const start = Date.now();
    for (let i = 0; i < n; i++) dimension.getBlockAbove(from, options);
    return Number(((Date.now() - start) / n * 1000).toFixed(1));
  };
  say("getBlockAbove bis zum Himmel, Mikrosekunden: schlicht, mit einer Art, mit neun Laubarten", [time(2000, all), time(2000, { ...all, excludeTypes: ["minecraft:snow_layer"] }), time(2000, { ...all, excludeTypes: leaves })]);
  ok(true, "gemessen");
});
