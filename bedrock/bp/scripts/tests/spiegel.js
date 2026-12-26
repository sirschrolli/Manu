// Das Spiegelreich: durch den alten Spiegel, drei Kammern, das Tor, der Schatz, zurück – und der Spiegel hat einen Sprung.
import { BlockPermutation, ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { watchBuilding } from "../world/load.js";
import { halls } from "../worlds/mirror.js";

const OWN = "kingdomsatwar:", REALM = `${OWN}mirror_realm`;
probe("Spiegelreich", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Survival" });
  me.addEffect("resistance", 20000, { amplifier: 4 });
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, new ItemStack("minecraft:diamond_sword"));
  bag.setItem(1, new ItemStack("minecraft:bow"));
  bag.setItem(2, new ItemStack("minecraft:iron_axe"));
  const glass = { x: at.x + 4, y: at.y, z: at.z - 4 };
  for (const part of [0, 1]) dimension.setBlockPermutation({ ...glass, y: glass.y + part }, BlockPermutation.resolve(`${OWN}ancient_mirror`, { "minecraft:multi_block_part": part, "minecraft:cardinal_direction": "south", "kaw:cracked": false }));
  me.teleport({ x: glass.x + 0.5, y: at.y, z: glass.z + 2.5 }, { rotation: { x: 0, y: 180 } });
  await wait(5);
  const from = Date.now();
  watchBuilding(text => /spiegel|mirror|ankunft|noch einmal|Ladebereich/.test(text) && console.warn(`[KAW] ${Date.now() - from} ms: ${text}`));
  await act("useOnBlock", 0, glass, "South");
  for (let i = 0; i < 240 && me.dimension.id !== REALM; i++) await wait(5);
  if (!ok(me.dimension.id === REALM, `durch den Spiegel: ${me.dimension.id}, ${dimension.getBlock(glass)?.typeId}, Inseln ${JSON.stringify(halls())}`)) return;
  console.warn(`[KAW] Spiegelinsel nach ${Date.now() - from} ms`);
  await wait(30);
  const hall = halls()[0], x = p => hall.i * 512 + p + 0.5;
  const below = me.dimension.getBlock({ x: me.location.x, y: me.location.y - 0.5, z: me.location.z });
  ok(below && !below.isAir, `steht auf ${below?.typeId} (${me.location.x.toFixed(1)} ${me.location.y.toFixed(1)} ${me.location.z.toFixed(1)})`);
  me.dimension.runCommand(`tickingarea add ${x(-60)} 0 -60 ${x(60)} 0 60 kaw_probe_spiegel true`);
  await wait(40);
  const images = () => me.dimension.getEntities({ type: `${OWN}mirror_image` });
  const gate = () => me.dimension.getBlock({ x: x(0), y: 101, z: 5 })?.typeId;
  let seen = 0;
  for (const [a, c, count] of [[-46, -2, 1], [0, -46, 1], [46, -2, 2]]) {
    me.teleport({ x: x(a), y: 100, z: c + 0.5 });
    for (let i = 0; i < 40 && images().length < count; i++) await wait(5);
    await wait(10);
    const here = images();
    equal(here.length, count, `Spiegelbilder in der Kammer ${a}/${c}`);
    seen += here.length;
    for (const image of here) image.kill();
    await wait(30);
  }
  equal(seen, 4, "alle Spiegelbilder");
  me.teleport({ x: x(0), y: 100, z: 8.5 });
  await wait(30);
  equal([hall.open, gate()], [true, "minecraft:air"], "das Tor ist zersprungen");
  me.teleport({ x: x(0), y: 100, z: 2.5 }, { rotation: { x: 0, y: 180 } });
  await wait(10);
  ok(/chest/.test(me.dimension.getBlock({ x: x(0), y: 101, z: 0 })?.typeId), `Schatztruhe: ${me.dimension.getBlock({ x: x(0), y: 101, z: 0 })?.typeId}`);
  await act("useOnBlock", 0, { x: hall.i * 512, y: 101, z: 0 }, "South");
  await wait(10);
  equal(hall.looted, true, "Schatz gehoben");
  // ins Nichts
  me.teleport({ x: x(0), y: 50, z: 100 });
  await wait(20);
  ok(me.location.y > 95, `das Glas fängt ihn auf (${me.location.y.toFixed(1)})`);
  // heim
  me.teleport({ x: x(0), y: 100, z: 50.5 }, { rotation: { x: 0, y: 0 } });
  await wait(10);
  equal(me.dimension.getBlock({ x: x(0), y: 100, z: 53 })?.typeId, `${OWN}return_mirror`, "Rückspiegel");
  await act("useOnBlock", 0, { x: hall.i * 512, y: 100, z: 53 }, "North");
  for (let i = 0; i < 80 && me.dimension.id !== "minecraft:overworld"; i++) await wait(5);
  equal(me.dimension.id, "minecraft:overworld", "wieder daheim");
  await wait(20);
  ok(Math.hypot(me.location.x - glass.x - 0.5, me.location.z - glass.z - 2.5) < 1.5, `vor dem Spiegel (${me.location.x.toFixed(1)} ${me.location.z.toFixed(1)})`);
  equal(dimension.getBlock(glass)?.permutation.getState("kaw:cracked"), true, "der Spiegel hat einen Sprung");
}, { seconds: 240 });
