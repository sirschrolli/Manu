// Noctua auf dem Prüfstand, danach ein freier Kampf.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";

probe("noctua", async t => {
  const seen = {};
  await trial(t, "kingdomsatwar:moth_queen", {
    x: 400, maybe: ["swarm", "stunned", "lullaby"], spots: { gust: 8, scales: 4, beam: 6, dive: 10, lullaby: 10, eclipse: 8, cocoon: 9, spiral: 6 },
    prepare(boss, me, name) {
      if (name === "lullaby") for (const i of [30, 50]) boss.after(i, () => (seen.dark ??= me.getEffect("darkness")?.duration));
      if (name === "swarm") boss.after(60, () => (seen.moths = boss.minionCount()));
    },
  });
  t.ok(seen.dark > 0, `das Schlaflied wirkt nicht (${seen.dark})`);
  t.ok(seen.moths > 0, `keine Mondfalter (${seen.moths})`);
}, { seconds: 120 });

probe("noctua_frei", async t => {
  const { boss, me, act, body, place } = await field(t, "kingdomsatwar:moth_queen", { x: 700 });
  await brawl(t, boss, me, act, body, { seconds: 25 });
  t.ok(boss.pos.y - place.at.y > 2 || boss.attack, `schwebt nicht (${boss.pos.y - place.at.y})`);
  const moths = t.dimension.getEntities({ type: "kingdomsatwar:moon_moth", location: place.at, maxDistance: 60 }).length;
  boss.leave();
  await t.wait(5);
  t.equal(t.dimension.getEntities({ type: "kingdomsatwar:moon_moth", location: place.at, maxDistance: 60 }).length, 0, `Falter bleiben zurück (vorher ${moths})`);
  place.clean();
}, { seconds: 60 });
