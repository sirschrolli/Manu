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
  await t.wait(44);
  boss.idle = 1e6;
  body.take();
  const crabs = t.dimension.getEntities({ type: "kingdomsatwar:giant_crab", location: boss.pos, maxDistance: 20 });
  t.ok(crabs.length === 3, `${crabs.length} Krabben`);
  // (ein Ziel verrät Bedrock nicht: Es zählt, dass sie auf ihn losgehen)
  const far = () => crabs.map(c => (c.isValid ? +Math.hypot(c.location.x - me.location.x, c.location.z - me.location.z).toFixed(1) : 0)), before = far();
  await t.wait(60);
  const now = far();
  t.ok(now.filter((d, i) => d < 4 || d < before[i] - 1.5).length >= 2, `die Brut geht nicht auf ihn los: ${before} -> ${now}`);
  let bites = 0;
  for (let i = 0; i < 24 && !bites; i++) {
    await t.wait(5);
    bites = body.take().filter(v => v > 3).length;        // (2: Ertrinken)
  }
  t.ok(bites, `die Brut greift nicht an (Abstand ${crabs.map(c => c.isValid && Math.hypot(c.location.x - me.location.x, c.location.z - me.location.z).toFixed(1))})`);
  await brawl(t, boss, me, act, body, { seconds: 25 });
  for (let i = 0; i < 20 && Math.abs(boss.pos.y - place.at.y) >= 1.5; i++) await t.wait(3);        // (er springt, oder er steht gerade auf einer Koralle)
  t.ok(Math.abs(boss.pos.y - place.at.y) < 1.5 || boss.attack?.name === "burrow", `steht nicht auf dem Grund (${boss.pos.y - place.at.y})`);
  boss.leave();
  await t.wait(5);
  t.equal(t.dimension.getEntities({ type: "kingdomsatwar:giant_crab", location: place.at, maxDistance: 60 }).length, 0, "Krabben bleiben zurück");
  place.clean();
}, { seconds: 80 });
