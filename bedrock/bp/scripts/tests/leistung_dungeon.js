// Was kosten die Skripte in einem Dungeon: still in der Ankunft, wenn ringsum gebaut ist, und mit fünf Flüchen und einem Raum voller Gegner?
import { system } from "@minecraft/server";
import { torches } from "../dungeon/curses/senses.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { travel, sendHome } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { cost, waiting } from "../dungeon/work.js";
import { isFirm } from "../world/ground.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";
import { scene } from "./lib/scene.js";

probe("Leistung im Dungeon", async ({ ok, player, dimension, wait }) => {
  const { me } = await player(), dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.CAT_EYES], stage: 0 });
  Object.assign(cost, { step: 0, name: "", tick: 0, ticks: 0, sum: 0 });
  await travel(me, dungeon, { d: dimension.id, ...me.location, yaw: 0 });
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  ok(await scene("Dungeon entsteht", 15, wait) > 19, "Dungeon entsteht: unter 19 Ticks je Sekunde");
  await until(() => !waiting(), 600);
  console.warn(`[KAW] Bau: längster Schritt ${cost.step} ms (${cost.name}), längster Tick ${cost.tick} ms, im Mittel ${(cost.sum / Math.max(1, cost.ticks)).toFixed(1)} ms in ${cost.ticks} Ticks`);
  ok(cost.step <= 12, `ein Bauschritt dauert ${cost.step} ms (${cost.name})`);
  ok(await scene("Dungeon, still", 15, wait) > 19, "Dungeon, still: unter 19 Ticks je Sekunde");
  dungeon.own = ["DYING_TORCHES", "SHADOW_STALKERS", "WHISPERING_WALLS", "CAVE_IN", "WILL_O_WISP"].map(name => DungeonBane[name]).filter(bane => bane);
  // (eine Fackel neben ihm, die er nach dem ersten Blick schon eine Minute kennt)
  const torch = { x: Math.floor(me.location.x) + 1, y: Math.floor(me.location.y), z: Math.floor(me.location.z) }, key = `${torch.x} ${torch.y} ${torch.z}`;
  // (ohne Boden darunter fiele sie gleich wieder ab)
  if (!isFirm(dungeon.dimension.getBlock({ ...torch, y: torch.y - 1 }))) dungeon.dimension.setBlockType({ ...torch, y: torch.y - 1 }, "minecraft:stone");
  dungeon.dimension.setBlockType(torch, "minecraft:torch");
  ok(await scene("Dungeon, fünf Flüche", 15, wait) > 19, "Dungeon, fünf Flüche: unter 19 Ticks je Sekunde");
  const seen = torches.get(dungeon.index);
  ok(seen?.has(key), `Sterbende Fackeln: Die Fackel fällt ihm nicht auf (dort ${dungeon.dimension.getBlock(torch)?.typeId}, darunter ${dungeon.dimension.getBlock({ ...torch, y: torch.y - 1 })?.typeId}, er ${
    JSON.stringify(me.location)}, sie ${key}, bekannt ${seen?.size})`);
  seen?.set(key, system.currentTick - 1200);
  await wait(70);
  ok(dungeon.dimension.getBlock(torch)?.typeId === "minecraft:air", `Sterbende Fackeln: Dort ist ${dungeon.dimension.getBlock(torch)?.typeId}`);
  dungeon.own = [];
  sendHome(me, dungeon);
  await until(() => me.dimension.id === dimension.id, 200);
  forget(dungeon);
  ok(system.currentTick > 0, "Uhr");
}, { seconds: 120 });
