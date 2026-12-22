// Karkinos auf dem Prüfstand, danach ein freier Kampf in einer Lagune.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";

probe("karkinos", async t => {
  await trial(t, "kingdomsatwar:reef_colossus", { x: 400, maybe: ["summon"], spots: { slam: 5, grab: 6, roll: 9, jet: 8, maelstrom: 8, bubbles: 9, tide: 5, lance: 8, burrow: 9 } });
}, { seconds: 110 });

probe("karkinos_lagune", async t => {
  const { boss, me, act, body, place } = await field(t, "kingdomsatwar:reef_colossus", { x: 700, water: 5 });
  t.ok(boss?.fighting, "erwacht unter Wasser nicht");
  boss.force("summon", me);
  for (let i = 0; i < 6; i++) {
    await t.wait(10);
    console.warn(`[KAW] Brut ${i}: ${boss.attack?.name} ${boss.t}, Diener ${boss.minions.size}/${boss.minionCount()}, Krabben ${t.dimension.getEntities({ type: "kingdomsatwar:giant_crab" }).map(c => JSON.stringify(c.location))}`);
  }
  const crabs = t.dimension.getEntities({ type: "kingdomsatwar:giant_crab", location: boss.pos, maxDistance: 20 });
  t.ok(crabs.length === 3, `${crabs.length} Krabben`);
  t.ok(crabs.some(c => c.target?.id === me.id), `die Brut greift nicht an (${crabs.map(c => c.target?.typeId)})`);
  await brawl(t, boss, me, act, body, { seconds: 25 });
  t.ok(Math.abs(boss.pos.y - place.at.y) < 1.5 || boss.attack?.name === "burrow", `steht nicht auf dem Grund (${boss.pos.y - place.at.y})`);
  boss.leave();
  await t.wait(5);
  t.equal(t.dimension.getEntities({ type: "kingdomsatwar:giant_crab", location: place.at, maxDistance: 60 }).length, 0, "Krabben bleiben zurück");
  place.clean();
}, { seconds: 80 });
