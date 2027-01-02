// Ein Bau, von dem nur ein Teil geladen ist: Das Haus der Siedlung steht halb in Land, in dem gerade niemand ist, und die Herberge eines Dorfs beginnt zu wachsen, während der Spieler schon
// wieder fortreitet. Keins von beiden darf als fertig gelten, solange die Hälfte fehlt; kommt jemand zurück, steht es ganz da.
import { BlockVolume, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { spawnCitizen } from "../town/citizens.js";
import { bounds, designs, planOf, spot } from "../town/plans.js";
import { startSite } from "../town/sites.js";
import { today } from "../town/state.js";
import { odds } from "../town/villageinn.js";
import { workOf } from "../town/work.js";
import { withLoaded } from "../world/load.js";
import { CELL, PEOPLED, enter, settle, strike } from "../world/places.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";

const PRIEST = "kingdomsatwar:priest";
/** Wie viele feste Blöcke des Plans fehlen: [so viele, von so vielen]. */
function gaps(dimension, b) {
  const p = planOf(b);
  let lost = 0, all = 0;
  for (let i = 0; i < p.n; i++) {
    const piece = p.piece(i);
    if (piece.air || piece.plant) continue;
    all++;
    if (dimension.getBlock(spot(b, [p.x[i], p.y[i], p.z[i]]))?.isAir !== false) lost++;
  }
  return [lost, all];
}

probe("siedlung_rand_haus", async ({ ok, player, dimension, wait }) => {
  world.setTimeOfDay(1500);
  const { me } = await player({ mode: "Creative" }), X = 4800, Y = 150, Z = -3200, all = { x0: X - 32, z0: Z - 16, x1: X + 47, z1: Z + 47 }, d = designs("house")[0], { box } = planOf({ type: "house", d });
  const b = { type: "house", d, r: 0, at: [X + 15 - Math.floor((box[0] + box[3]) / 2), Y, Z + 18] };
  let town, site;
  for (const [cx, cz] of [[X, Z], [X, Z + 47], [X + 47, Z], [X - 32, Z]].map(([x, z]) => [Math.floor(x / CELL), Math.floor(z / CELL)])) settle("overworld", cx, cz);
  await withLoaded(dimension, all, async () => {
    dimension.fillBlocks(new BlockVolume({ x: X - 16, y: Y - 1, z: Z - 6 }, { x: X + 40, y: Y - 1, z: Z + 40 }), "minecraft:grass_block");
    town = newTown(me, dimension, { x: X - 8, y: Y, z: Z + 8 }, "Randstadt");
    storage(town, dimension, { x: X - 6, y: Y, z: Z + 8 }, [...Array(10).fill(["oak_planks", 64]), ...Array(8).fill(["cobblestone", 64]), ["iron_ingot", 64], ["bread", 64]]);
    site = startSite(town, b);
    site.fast = true;
    // Alles steht schon da, bis auf die Scheibe gleich hinter der Grenze: Nur um die geht es
    const work = workOf(town, site);
    await work.weighing;
    for (let i = 0; i < work.total; i++) {
      if (work.at(i).x !== X + 16) work.apply(i, false);
      if (i % 200 === 199) await wait(1);
    }
    for (const who of ["builder", "builder"].map(job => spawnCitizen(town, job))) who.fed = today() + 5, who.mat = [200, 200, 60];
  }, "probe");
  const start = workOf(town, site).fraction;
  // Nur die westliche Hälfte: bis zur Grenze des Chunks mitten durch das Haus
  let early = 0;
  await withLoaded(dimension, { ...all, x1: X + 15 }, async () => {
    for (; early < 600 && !town.buildings.length; early += 10) await wait(10);
    console.warn(`[KAW] RAND Haus: halb geladen, nach ${early} Ticks ${town.buildings.length ? "gilt es als fertig" : `${Math.round(workOf(town, site).fraction * 100)} %`} (vorher ${Math.round(start * 100)} %)`);
  }, "probe");
  ok(!town.buildings.length, `Das Haus gilt nach ${early} Ticks als fertig, obwohl die Hälfte seines Landes nicht geladen war`);
  await withLoaded(dimension, all, async () => {
    for (let k = 0; k < 1200 && !town.buildings.length; k += 10) await wait(10);
    const [lost, many] = gaps(dimension, b);
    ok(town.buildings.length === 1 && lost < 4, `Das Haus: ${town.buildings.length ? "fertig" : `nicht fertig (${site.n} von ${workOf(town, site).total})`}, es fehlen ${lost} von ${many} Blöcken`);
    endTown(town);
    for (let y = Y - 12; y < Y + 20; y += 8) dimension.fillBlocks(new BlockVolume({ x: X - 16, y, z: Z - 6 }, { x: X + 40, y: y + 7, z: Z + 40 }), "minecraft:air");
  }, "probe");
}, { seconds: 120 });

// Betritt jemand ein Dorf am anderen Ende, ist der Boden der Kapelle schon geladen, der Priester darauf aber noch nicht: Er fehlt nicht, also kommt auch kein zweiter
probe("siedlung_rand_priester", async ({ ok, equal, player, dimension, wait }) => {
  const X = 13600, Y = 200, Z = 1600, at = { x: X + 48.5, y: Y + 1, z: Z + 8.5 }, { me } = await player({ mode: "Creative" }), all = { x0: X - 16, z0: Z - 16, x1: X + 79, z1: Z + 31 };
  const here = () => dimension.getEntities({ type: PRIEST, location: at, maxDistance: 30 }), site = { id: "overworld/probe", kind: "village_timber", entry: { s: PEOPLED }, data: {}, turn: 0, dimension, save() {}, people: () => [{ id: PRIEST, ...at, details: {} }] };
  await withLoaded(dimension, all, async () => {
    dimension.runCommand(`fill ${X - 2} ${Y} ${Z + 4} ${X + 54} ${Y} ${Z + 12} stone`);
    dimension.spawnEntity(PRIEST, at, { initialPersistence: true });
    await wait(40);
  }, "probe");
  await wait(60);
  await withLoaded(dimension, { x0: X, z0: Z, x1: X + 15, z1: Z + 15 }, async () => {
    me.teleport({ x: X + 6.5, y: Y + 1, z: Z + 8.5 });
    await wait(60);
  }, "probe");
  const ground = dimension.isChunkLoaded(at), seen = here().length;
  console.warn(`[KAW] RAND Priester: Der Boden ist ${ground ? "" : "nicht "}geladen, zu sehen ${seen}`);
  emit("place_entered", { player: me, id: "probe", first: false, place: site });
  await wait(190);
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  await wait(20);
  await withLoaded(dimension, all, async () => {
    await wait(60);
    equal(here().length, 1, `Priester im Dorf (als jemand es betrat, war sein Boden ${ground ? "" : "nicht "}geladen und ${seen} zu sehen)`);
    for (const one of here()) one.remove();
    // Fehlt er wirklich, kommt einer – sobald jemand nah genug ist, um ihn zu vermissen
    me.teleport({ x: X + 2.5, y: Y + 1, z: Z + 8.5 });
    emit("place_entered", { player: me, id: "probe", first: false, place: site });
    await wait(200);
    const early = here().length;
    me.teleport({ x: X + 40.5, y: Y + 1, z: Z + 8.5 });
    for (let k = 0; k < 30 && !here().length; k++) await wait(10);
    ok(!early && here().length === 1, `Der verlorene Priester: aus der Ferne ${early}, aus der Nähe ${here().length}`);
    for (const one of here()) one.remove();
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
    dimension.runCommand(`fill ${X - 2} ${Y} ${Z + 4} ${X + 54} ${Y} ${Z + 12} air`);
  }, "probe");
}, { seconds: 90 });

probe("siedlung_rand_herberge", async ({ ok, equal, player, dimension, wait }) => {
  const cx = -24, cz = 20, x = cx * CELL + 128, z = cz * CELL + 128, y = 150, before = odds.inn, { me } = await player({ mode: "Creative" });
  for (let i = -1; i <= 1; i++) for (let k = -1; k <= 1; k++) settle("overworld", cx + i, cz + k);
  odds.inn = 1;
  const place = enter("overworld", cx, cz, { k: "village_timber", v: 0, p: [x, y, z], s: PEOPLED, d: { inn: 0, first: true } }), { box } = place, rim = 34;
  const land = { x0: box.x0 - rim, z0: box.z0 - rim, x1: box.x1 + rim, z1: box.z1 + rim }, ground = new BlockVolume({ x: land.x0, y: y - 1, z: land.z0 }, { x: land.x1, y: y - 1, z: land.z1 });
  /** Was dort anderes liegt als Gras. */
  const begun = () => {
    let n = 0;
    for (let x0 = land.x0; x0 <= land.x1; x0 += 128) for (let z0 = land.z0; z0 <= land.z1; z0 += 128) {
      n += dimension.getBlocks(new BlockVolume({ x: x0, y: y - 1, z: z0 }, { x: Math.min(land.x1, x0 + 127), y: y - 1, z: Math.min(land.z1, z0 + 127) }), { excludeTypes: ["minecraft:grass_block"] }, true).getCapacity();
    }
    return n;
  };
  const lay = (volume, id) => {
    const { from, to } = volume;
    for (let x0 = from.x; x0 <= to.x; x0 += 64) for (let z0 = from.z; z0 <= to.z; z0 += 64) dimension.fillBlocks(new BlockVolume({ ...from, x: x0, z: z0 }, { x: Math.min(to.x, x0 + 63), y: to.y, z: Math.min(to.z, z0 + 63) }), id, { ignoreChunkBoundErrors: true });
  };
  let start, stood;
  try {
    // (der Spieler steht weit genug weg, dass sie wachsen darf, und nah genug, dass das Dorf an ihn denkt)
    await withLoaded(dimension, { x0: x - 8, z0: box.z1 + 90, x1: x + 8, z1: box.z1 + 106 }, async () => {
      dimension.runCommand(`fill ${x - 2} ${y - 1} ${box.z1 + 96} ${x + 2} ${y - 1} ${box.z1 + 100} glass`);
      me.teleport({ x: x + 0.5, y, z: box.z1 + 98.5 });
      await wait(20);
    }, "probe2");
    await withLoaded(dimension, land, async () => {
      lay(ground, "minecraft:grass_block");
      await wait(20);
      start = system.currentTick;
      place.data.inn = undefined;
      for (let k = 0; k < 900 && begun() < 6; k++) await wait(1);
      stood = begun();
    }, "probe");
    console.warn(`[KAW] RAND Herberge: begonnen nach ${system.currentTick - start} Ticks, ${stood} Blöcke am Boden, als das Land entladen wird`);
    if (!ok(stood >= 6, "Sie beginnt nicht")) return;
    await wait(200);
    await withLoaded(dimension, land, async () => {
      for (let k = 0; k < 500 && !(place.data.inn && k > 100); k += 5) await wait(5);
      const [bx, by, bz, r, d] = place.data.inn || [], b = { type: "inn", d, r, at: [bx, by, bz] };
      if (!ok(place.data.inn, `Es steht keine: ${JSON.stringify(place.data)}`)) return;
      let [lost, many] = gaps(dimension, b);
      const { x0, x1, y1, z0, z1 } = bounds(b), was = place.data.inn;
      ok(lost < 6, `Die Herberge bei ${was}: Es fehlen ${lost} von ${many} Blöcken`);
      // Hielt der Server an, als sie halb stand, geht es danach am selben Platz weiter
      lay(new BlockVolume({ x: x0, y: by + 2, z: z0 }, { x: x1, y: y1, z: z1 }), "minecraft:air");
      delete place.data.inn;
      place.data.site = was;
      for (let k = 0; k < 600 && place.data.inn === undefined; k += 5) await wait(5);
      [lost, many] = gaps(dimension, b);
      equal([place.data.inn, lost < 6], [was, true], `Nach einem Halt des Servers mitten im Bau (Platz, vollständig – es fehlen ${lost} von ${many})`);
      // und es ist nur eine: Außerhalb ihres Kastens (und des Wegs vor der Tür) hat niemand angefangen
      const stray = [...dimension.getBlocks(new BlockVolume({ x: Math.max(land.x0, bx - 60), y: y - 1, z: Math.max(land.z0, bz - 60) }, { x: Math.min(land.x1, bx + 60), y: y - 1, z: Math.min(land.z1, bz + 60) }), { excludeTypes: ["minecraft:grass_block", "minecraft:grass_path"] }, true)
        .getBlockLocationIterator()].filter(p => p.x < x0 - 1 || p.x > x1 + 1 || p.z < z0 - 1 || p.z > z1 + 1);
      ok(!stray.length, `Daneben steht noch etwas: ${stray.length} Blöcke, der erste bei ${JSON.stringify(stray[0])}`);
      for (let h = y - 14; h < y + 26; h += 6) lay(new BlockVolume({ x: x0 - 8, y: h, z: z0 - 8 }, { x: x1 + 8, y: h + 5, z: z1 + 8 }), "minecraft:air");
      lay(ground, "minecraft:air");
    }, "probe");
  } finally {
    odds.inn = before;
    strike("overworld", cx, cz);
    dimension.runCommand(`fill ${x - 2} ${y - 1} ${box.z1 + 96} ${x + 2} ${y - 1} ${box.z1 + 100} air`);
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
  }
}, { seconds: 150 });
