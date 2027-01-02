// Türen am Hang: Hängt die Haustür zwei, drei Blöcke über dem Boden oder liegt sie hinter einer Böschung, legt das Dorf Stufen an – danach kommt man zu Fuß
// hinein. Der Dachüberstand stört nicht, und Gebautes bleibt stehen.
import { BlockPermutation } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { job } from "../core/time.js";
import { lead } from "../core/mind.js";
import { walkTo } from "../core/walk.js";
import { doorsteps, laid } from "../town/doorsteps.js";

probe("town_steps", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  const set = (x, y, z, id, states) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }).setPermutation(BlockPermutation.resolve(id, states));
  const fill = (x0, y0, z0, x1, y1, z1, id) => dimension.runCommand(`fill ${at.x + x0} ${at.y + y0} ${at.z + z0} ${at.x + x1} ${at.y + y1} ${at.z + z1} ${id}`);
  /** Eine Hütte, deren Boden `up` Blöcke über dem Platz liegt; die Tür nach Norden, das Dach steht ringsum einen Block über. */
  const hut = (x, up) => {
    if (up) fill(x - 2, 0, -2, x + 2, up - 1, 2, "cobblestone");
    fill(x - 2, up, -2, x + 2, up + 1, 2, "oak_planks"), fill(x - 1, up, -1, x + 1, up + 1, 1, "air");
    fill(x - 3, up + 2, -3, x + 3, up + 2, 3, "spruce_planks");
    for (const upper of [false, true]) set(x, up + upper, -2, "minecraft:spruce_door", { "minecraft:cardinal_direction": "east", upper_block_bit: upper });
    return { x: at.x + x + 0.5, y: at.y + up, z: at.z + 0.5 };
  };
  const high = hut(-9, 3), low = hut(9, 0), plain = hut(0, 0);
  set(-9, 2, -3, "minecraft:stone_stairs", { weirdo_direction: 2 });
  for (let k = 0; k < 6; k++) fill(5, 0, -3 - k, 13, Math.min(3, 1 + k), -3 - k, "dirt");      // die Böschung vor der rechten Hütte steigt an …
  fill(4, 0, -14, 14, 3, -9, "dirt"), fill(14, 0, -14, 15, 2, -3, "dirt"), fill(5, 3, -14, 13, 3, -9, "grass_block");
  // vor der linken Hütte steht ein Baum, dessen Laub tief über den künftigen Stufen hängt
  fill(-11, 3, -7, -7, 5, -4, 'oak_leaves ["persistent_bit"=true]'), fill(-9, 0, -5, -9, 4, -5, "oak_log");
  await wait(105);                                                        // (was eben noch dort stand, weiß die Wegsuche fünf Sekunden lang)
  const folk = [[high, -9], [low, 9], [plain, 0]].map(([goal, x]) => ({ goal, x, start: { x: at.x + x + 0.5, y: at.y + (x === 9 ? 4 : 0), z: at.z - 11.5 } }));
  for (const one of folk) one.entity = dimension.spawnEntity("kingdomsatwar:citizen", one.start), lead(one.entity);
  await wait(10);
  const go = async (one, ticks) => {
    for (let i = 0; i < ticks; i += 4) {
      const state = walkTo(one.entity, one.goal, { reach: 0.8, jump: false, strict: true });
      if (state !== "going") return state;
      await wait(4);
    }
    return "going";
  };
  const lay = goal => new Promise(done => job((function* () {
    done(yield* doorsteps(dimension, goal));
  })(), "Probe"));
  const before = [];
  for (const one of folk) before.push(await go(one, 300));
  ok(before[0] === "lost" && before[2] === "there", `Vorher: ${before}`);
  laid.length = 0;
  ok(await lay(high), "Vor die hohe Tür kommen keine Stufen");
  ok(!(await lay(plain)), "Vor einer Tür zu ebener Erde wird gebaut");
  const dug = before[1] === "there" || await lay(low);
  ok(dug, "Durch die Böschung führt kein Weg");
  await wait(5);
  console.warn(`[KAW] Stufen: ${laid.join(", ")}; vorher ${before}`);
  for (const one of folk.slice(0, 2)) {
    const result = await go(one, 500), p = one.entity.location;
    ok(result === "there", `Hütte ${one.x}: danach ${result}, steht bei ${(p.x - at.x).toFixed(1)} ${(p.y - at.y).toFixed(1)} ${(p.z - at.z).toFixed(1)}`);
  }
  ok(dimension.getBlock({ x: at.x - 9, y: at.y + 5, z: at.z - 3 }).typeId === "minecraft:spruce_planks", "Der Dachüberstand ist fort");
  ok(![1, 2, 3, 4].some(y => dimension.getBlock({ x: at.x - 9, y: at.y + y, z: at.z - 5 }).typeId === "minecraft:oak_log"), "Der Stamm hängt noch in der Luft");
  for (const one of folk) one.entity.remove();
  for (let y = 0; y < 12; y += 6) fill(-16, y, -16, 16, y + 5, 16, "air");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 70 });
