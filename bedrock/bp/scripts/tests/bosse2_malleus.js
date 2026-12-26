// Malleus auf dem Prüfstand, danach schlafend (schmiedend), geweckt und im freien Kampf.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";

probe("malleus", async t => {
  await trial(t, "kingdomsatwar:glutschmied", { x: 400, maybe: ["call"], spots: { thrust: 4, slam: 6, sparks: 6, globs: 10, chain: 12, molten: 7, grate: 5, stoke: 4 } });
}, { seconds: 110 });

probe("malleus_frei", async t => {
  const { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:glutschmied", { x: 700, awaken: false, away: 14 });
  await t.wait(60);
  t.equal(boss.state, "sleep", "schmiedet nicht");
  me.teleport({ x: at.x + 4, y: at.y, z: at.z });
  for (let i = 0; i < 30 && !boss.fighting; i++) await t.wait(5);
  t.ok(boss.fighting, `erwacht nicht (${boss.state})`);
  await brawl(t, boss, me, act, body, { seconds: 22 });
  // vom Dach gestürzt: kehrt zurück
  boss.place({ x: at.x + 24, y: at.y, z: at.z });
  await t.wait(24);
  t.ok(Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) < 12, "kehrt nicht zurück");
  // niemand mehr da: nach dreißig Sekunden heim an den Amboss
  me.teleport({ x: at.x + 60, y: at.y + 40, z: at.z });
  me.addEffect("slow_falling", 2000);
  for (let i = 0; i < 170 && boss.state !== "sleep"; i++) await t.wait(5);
  t.equal(boss.state, "sleep", "schmiedet nicht wieder");
  t.equal(boss.minions.size, 0, "Gesellen bleiben");
  boss.leave();
  place.clean();
}, { seconds: 125 });
