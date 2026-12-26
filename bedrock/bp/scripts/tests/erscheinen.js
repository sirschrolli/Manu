// Proben fürs Erscheinen: eigene Welten (Listen, Obergrenzen, Licht), bewohnte und stille Orte, Nachprüfung und Gestalt.
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { LANDS, NEEDS } from "../data/spawns.js";
import { fits } from "../mobs/arrival.js";
import { comeDown, haunt } from "../mobs/haunts.js";
import { MOST, populate } from "../mobs/realms.js";
import { enter, strike } from "../world/places.js";
import { probe } from "./lib/probe.js";

let land;
answer("land", ({ dimension }) => (land && dimension?.startsWith("kingdomsatwar:") ? land : undefined));
const short = id => id.split(":")[1];

probe("Erscheinen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Heger", mode: "Creative" });
  const time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  const spawn = (id, x, z) => dimension.spawnEntity(id, { x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 });

  // Gestalt nach der Gegend, Nachprüfung
  const bear = spawn("kingdomsatwar:bear", 4, 0), cat = spawn("kingdomsatwar:wildcat", 6, 0), first = spawn("kingdomsatwar:cave_troll", 8, 4);
  await wait(3);
  ok(fits(first), "ein einzelner Höhlentroll bleibt");
  const second = spawn("kingdomsatwar:cave_troll", 8, -4);
  await wait(2);
  ok(!fits(second), "ein zweiter Höhlentroll in der Nähe geht wieder");
  const biome = dimension.getBiome(at).id;
  console.warn(`[KAW] ERSCHEINEN ${biome}: Bär ${bear.getProperty("kingdomsatwar:look")}, Wildkatze ${cat.getProperty("kingdomsatwar:look")}`);
  const wyrm = spawn("kingdomsatwar:ember_wyrm", -8, 0);
  await wait(2);
  ok(!fits(wyrm), "ein Glutwurm ohne Lavasee geht wieder");
  for (const e of [bear, cat, first, second, wyrm]) e.remove();

  // Ein Piratenschiff (nur im Verzeichnis): nachts kommen Piraten, nie mehr als vier, nie neben einem Spieler
  // (weiter weg verschwänden sie gleich wieder: Monster bleiben auf dem Server nur bis gut vierzig Blöcke vom nächsten Spieler)
  me.teleport({ x: at.x - 18, y: at.y + 1, z: at.z });
  const ship = enter("overworld", 0, 0, { k: "pirate_ship", v: 0, p: [at.x + 6, at.y, at.z], s: 3 });
  let pirates = [];
  for (let round = 0; round < 6 && !pirates.length; round++) {
    world.setTimeOfDay(18000);
    await wait(10);
    for (let i = 0; i < 200; i++) haunt(ship);
    await wait(2);
    pirates = dimension.getEntities({ type: "kingdomsatwar:pirate" });
  }
  ok(pirates.length > 0 && pirates.length <= 4, `Piraten am Schiff: ${pirates.length} (Uhr ${world.getTimeOfDay()}, Spieler ${world.getAllPlayers().map(p => Math.round(Math.hypot(p.location.x - at.x - 6, p.location.z - at.z))).join(" ")})`);
  const { box } = ship;
  ok(pirates.every(({ location: p }) => p.x >= box.x0 - 4 && p.x <= box.x1 + 5 && p.z >= box.z0 - 4 && p.z <= box.z1 + 5), "Piraten bleiben am Schiff");
  pirates.forEach(e => e.remove());
  strike("overworld", 0, 0);

  // In einer Burg erscheint von selbst niemand – wer neben einem Spieler auftaucht, wurde gerufen
  enter("overworld", 0, 0, { k: "realm_castle", v: 0, p: [at.x + 10, at.y, at.z], s: 3 });
  const intruder = spawn("minecraft:zombie", 10, 0);
  await wait(4);
  ok(!intruder.isValid, "in der Burg erscheint kein Wiedergänger");
  me.teleport({ x: at.x, y: at.y, z: at.z });
  await wait(2);
  const called = spawn("minecraft:zombie", 10, 0);
  await wait(4);
  ok(called.isValid, "ein herbeigerufener bleibt");
  if (called.isValid) called.remove();
  strike("overworld", 0, 0);

  // Im Schneesturm steigt ein Yeti herab – nur auf Schnee, Eis oder Fels
  dimension.runCommand(`fill ${at.x + 24} ${at.y - 1} ${at.z - 16} ${at.x + 40} ${at.y - 1} ${at.z + 16} snow`);
  let yeti;
  for (let i = 0; i < 40 && !yeti; i++) yeti = comeDown(me);
  ok(!!yeti && !comeDown(me), "ein Yeti kommt herab, ein zweiter nicht");
  yeti?.remove();
  dimension.runCommand(`fill ${at.x + 17} ${at.y - 1} ${at.z - 16} ${at.x + 40} ${at.y - 1} ${at.z + 16} air`);

  // Schattenwelt: Jede Gegend bekommt ihre Arten, die Obergrenzen halten, wo es hell ist, kommt kein Pirscher
  const shadow = world.getDimension("kingdomsatwar:shadow_world"), spot = { x: 1008, y: 100, z: 1008 };
  let ready = false;
  world.tickingAreaManager.createTickingArea("erscheinen", { dimension: shadow, from: { x: 960, y: 0, z: 960 }, to: { x: 1056, y: 0, z: 1056 } }).then(() => (ready = true));
  for (let i = 0; i < 80 && !ready; i++) await wait(5);
  shadow.runCommand("fill 960 99 960 1056 99 1056 kingdomsatwar:shadow_grass");
  me.teleport({ ...spot, y: 100 }, { dimension: shadow });
  await wait(20);
  land = "soul_marsh";
  const seen = new Set();
  for (let i = 0; i < 240; i++) {
    for (const e of populate(me)) seen.add(e.typeId);
    if (i % 6 === 0) await wait(1);
  }
  const allowed = Object.values(LANDS.soul_marsh).flat().map(row => row[0]);
  ok([...seen].every(id => allowed.includes(id)) && seen.size >= 3, `Seelenmoor: ${[...seen].map(short).join(", ")}`);
  const now = {};
  for (const e of shadow.getEntities({ location: spot, maxDistance: 120 })) if (NEEDS[e.typeId]) now[e.typeId] = (now[e.typeId] ?? 0) + 1;
  ok(Object.entries(now).every(([id, n]) => n <= (NEEDS[id]?.limit ?? 0) + 1), `Obergrenzen: ${JSON.stringify(now)}`);
  ok(Object.values(now).reduce((a, b) => a + b, 0) <= MOST.monster + MOST.animal + MOST.ambient + 6, "insgesamt nicht zu viele");
  land = undefined;
  equal(populate(me).length, 0, "ohne Gegend kommt niemand");
  for (const e of shadow.getEntities({ excludeTypes: ["minecraft:player"] })) e.remove();
  shadow.runCommand("fill 960 99 960 1056 99 1056 air");
  me.teleport({ x: at.x, y: at.y, z: at.z }, { dimension });
  world.tickingAreaManager.removeTickingArea("erscheinen");
  world.setTimeOfDay(time);
  await wait(10);
}, { seconds: 60 });
