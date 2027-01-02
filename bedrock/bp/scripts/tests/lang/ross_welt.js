// Was macht `teleport` mit Wesen, die in eine andere Welt sollen – allein, mit Reiter, eben abgesessen? (Messung zu war/march.js: place und companions)
import { system, world } from "@minecraft/server";
import { withLoaded } from "../../world/load.js";
import { stage } from "../lib/boss.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] ROSS ${text}`), where = e => (e?.isValid ? `${e.dimension.id.split(":")[1]} ${Object.values(e.location).map(v => v.toFixed(1)).join(" ")}` : "ungültig");
const go = (e, at, dimension) => {
  try {
    e.teleport(at, { dimension });
    return "ohne Fehler";
  } catch (error) {
    return String(error).slice(0, 160);
  }
};
probe("Wesen in eine andere Welt", async ({ ok, dimension, at, wait }) => {
  const nether = world.getDimension("minecraft:nether");
  await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
    const there = (await stage(nether, { x: 400, y: 60, z: 400, size: 12 })).at;
    const pig = dimension.spawnEntity("minecraft:pig", { x: at.x + 3, y: at.y, z: at.z + 3 }), horse = dimension.spawnEntity("kingdomsatwar:warhorse", { x: at.x - 3, y: at.y, z: at.z + 3 });
    const rider = dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x - 3, y: at.y, z: at.z });
    await wait(10);
    say(`Schwein allein: ${go(pig, there, nether)}`);
    for (const t of [1, 5]) await system.waitTicks(t), say(`  nach ${t}: ${where(pig)}`);
    const seat = horse.getComponent("minecraft:rideable");
    try {
      say(`Reiter sitzt auf: ${seat?.addRider(rider)}`);
    } catch (error) {
      say(`Reiter sitzt nicht auf: ${error}`);
    }
    await wait(5);
    say(`Ross mit Reiter: ${go(horse, there, nether)}`);
    for (const t of [1, 5]) await system.waitTicks(t), say(`  nach ${t}: Ross ${where(horse)}, Reiter ${where(rider)}`);
    if (horse.isValid && horse.dimension.id !== nether.id) {
      seat.ejectRider(rider);
      say(`eben abgesessen, im selben Tick: Ross ${go(horse, there, nether)}, Reiter ${go(rider, there, nether)}`);
      for (const t of [1, 5]) await system.waitTicks(t), say(`  nach ${t}: Ross ${where(horse)}, Reiter ${where(rider)}`);
      if (horse.isValid && horse.dimension.id !== nether.id) say(`einen Tick später noch einmal: Ross ${go(horse, there, nether)}, Reiter ${go(rider, there, nether)}`);
      for (const t of [1, 5]) await system.waitTicks(t), say(`  nach ${t}: Ross ${where(horse)}, Reiter ${where(rider)}`);
    }
    say(`drüben: ${nether.getEntities({ location: there, maxDistance: 30 }).map(e => e.typeId.split(":")[1]).join(" ")}`);
    ok(true, "gemessen");
    for (const d of [nether, dimension]) for (const type of ["kingdomsatwar:warhorse", "minecraft:pig", "kingdomsatwar:bandit"]) for (const e of d.getEntities({ type, location: d === nether ? there : at, maxDistance: 40 })) e.remove();
  }, "probe");
}, { seconds: 90 });
