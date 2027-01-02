// Der Server hält an, während die Karawane gerade zum Kartentisch heimkommt – so ist es auf einem Realm, wenn der Letzte geht (hält den Server einmal an: „NEUSTART“; allein laufen lassen).
// Danach liegt der Erlös genau einmal in der Kasse, und vom Führer und seinen Lamas bleibt keiner stehen: Sie sind unverwundbar und gehörten sonst für immer zur Landschaft. Der Tisch steht in Land,
// das ein Ladebereich hält, wie die Siedlung eines Herrn: Dort sind die Wesen beim Start der Welt schon da, ehe ein Script etwas davon erfährt.
import { world } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { check, tableAt } from "../../town/maptable.js";
import { probe } from "../lib/probe.js";

const NOTE = "kaw_probe:siedlung", PACK = "kaw_caravan_pack";

probe("siedlung_neustart", async ({ ok, equal, player, dimension, at, wait }) => {
  // (neben der Platte, die jede Probe neu legt: Der Tisch steht nach dem Neustart noch da)
  const again = world.getDynamicProperty(NOTE), { me } = await player({ name: "Anna", at: { x: at.x + 13.5, y: at.y, z: at.z + 2.5 } }), spot = { x: at.x + 22, y: at.y, z: at.z };
  const pack = () => dimension.getEntities({ tags: [PACK] }), table = tableAt(dimension, spot, me);
  if (!again) {
    dimension.runCommand(`fill ${at.x + 17} ${at.y - 1} ${at.z - 3} ${at.x + 26} ${at.y - 1} ${at.z + 3} stone`);
    dimension.setBlockType(spot, "kingdomsatwar:map_table");
    Object.assign(table, { scouted: true, till: 7, trip: { to: "Weidenbach", x: at.x - 900, z: at.z, start: gameTime() - 5000, back: gameTime(), escort: false, pay: 120, robbed: false, load: [] } });
    check(`${dimension.id}|${spot.x},${spot.y},${spot.z}`, table);
    await wait(60);
    ok(table.by > gameTime() && table.trip && pack().length === 3, `Sie kommt nicht heim: ${JSON.stringify(table)}, ${pack().map(e => e.typeId)}`);
    world.setDynamicProperty(NOTE, true);
    console.warn("[KAW] NEUSTART");
    await wait(2000);
    return;
  }
  world.setDynamicProperty(NOTE, undefined);
  console.warn(`[KAW] nach dem Neustart: ${pack().map(e => e.typeId)}, ${JSON.stringify(table)}`);
  await wait(100);
  equal(pack().map(e => e.typeId), [], "Von der Karawane steht nach dem Neustart noch da");
  // (kam sie vor dem Halt noch an, liegt der Erlös schon da; sonst kommt er, sobald ihre Zeit um ist)
  if (table.by) table.by = gameTime() + 20;
  for (let k = 0; k < 40 && table.trip; k++) await wait(5);
  equal([table.till, table.trips, !!table.trip], [127, 1, false], "Kasse, Fahrten, noch unterwegs");
  for (const one of pack()) one.remove();
  dimension.setBlockType(spot, "minecraft:air");
  dimension.runCommand(`fill ${at.x + 17} ${at.y - 1} ${at.z - 3} ${at.x + 26} ${at.y - 1} ${at.z + 3} air`);
}, { seconds: 120 });
