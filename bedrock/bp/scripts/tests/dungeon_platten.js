// Der Boden bricht unter jemandem weg, und er ist fort, ehe die Platten wiederkommen (er stirbt in der Grube, oder er flieht mit der Schriftrolle): Beim nächsten Besuch liegen sie wieder da.
import { system } from "@minecraft/server";
import { gameTime } from "../core/clock.js";
import { prepareRoom } from "../dungeon/construction.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../dungeon/generated/plan.js";
import { escape, sendHome, travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { spotIn } from "../dungeon/spots.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { crumble } from "../dungeon/traps.js";
import { middle, until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

/** Nach so vielen Ticks kommen sie wieder: beim Fluch „Bröckelnder Boden“, bei den Fallen, und eine Gruppe später (falls das Land einmal langsamer entlädt) */
const BACK = [140, 160, 400];

probe("Dungeon: Bröckelplatten nach der Flucht", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ name: "Platten" }), home = { d: me.dimension.id, ...me.location, yaw: 0 };
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 195, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension, plan } = dungeon, entry = plan.entry(0);
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  // ein gerader Gang weit genug vom Eingang
  const room = plan.rooms().find(one => one.floor === 0 && one.kind === Kind.PASSAGE && `${one.form}` === "CORRIDOR" && Math.max(Math.abs(one.i0 - entry.i0), Math.abs(one.j0 - entry.j0)) > 6);
  if (!ok(room, "kein passender Gang in diesem Grundriss")) return forget(dungeon);
  const at = middle(dungeon, room), x = Math.floor(at.x), y = DungeonRealm.floorY(0) - 1, z = Math.floor(at.z);
  // je Frist drei Platten in der Mitte des Gangs
  const groups = BACK.map((_, g) => [-1, 0, 1].map(k => ({ x: x + k, y, z: z + g - 1 }))), kind = cell => dimension.getBlock(cell)?.typeId ?? "nicht geladen";
  const inside = () => prepareRoom(dungeon, room, () => me.teleport(spotIn(dungeon, room)));
  await travel(me, dungeon, home);
  await inside();
  await wait(330);                                                     // (so lange hält der Dungeon die Gegend selbst; danach nur noch, wer dort steht)
  const before = groups.map(cells => cells.map(kind)), now = gameTime(), begin = system.currentTick;
  ok(before.flat().every(id => id !== "minecraft:air" && id !== "nicht geladen"), `Dort liegt kein Boden: ${[...new Set(before.flat())]}`);
  groups.forEach((cells, g) => cells.forEach(cell => crumble(dungeon, cell, now + 14, now + 14 + BACK[g])));
  ok(await until(() => groups.flat().every(cell => kind(cell) === "minecraft:air"), 60), "Der Boden bricht nicht weg");
  escape(me);
  ok(await until(() => !dimension.isChunkLoaded(at), 380), "Der Gang bleibt geladen – dann prüft diese Probe nichts");
  console.warn(`[KAW] MESS Bröckelplatten: ${system.currentTick - begin} Ticks nach dem ersten Knirschen ist der Gang entladen`);
  await wait(Math.max(0, 460 - (system.currentTick - begin)));
  await travel(me, dungeon, home);
  await inside();
  await until(() => groups.every((cells, g) => cells.every((cell, i) => kind(cell) === before[g][i])), 200);
  equal(groups.map(cells => cells.filter(cell => kind(cell) === "minecraft:air").length), [0, 0, 0], `Löcher im Boden nach der Rückkehr (Platten, die nach ${BACK.join(", ")} Ticks wiederkommen)`);
  if (dungeon.contains(me)) sendHome(me, dungeon);
  forget(dungeon);
}, { seconds: 120 });
