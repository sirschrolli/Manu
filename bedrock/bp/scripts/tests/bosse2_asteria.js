// Asteria auf dem Prüfstand, danach ein freier Kampf und die Supernova hinter einer Mauer.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";

probe("asteria", async t => {
  await trial(t, "kingdomsatwar:asteria", { x: 400, spots: { tjost: 10, starfall: 8, constellation: 8, comet: 14, wingbeat: 4, black_hole: 9, crescent: 10, supernova: 8 },
    prepare: (boss, me, name) => name === "wingbeat" && boss.place({ ...boss.pos, y: boss.pos.y - 7 }) });
}, { seconds: 130 });

probe("asteria_frei", async t => {
  const { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:asteria", { x: 700 });
  await brawl(t, boss, me, act, body, { seconds: 22 });
  // hinter einer Mauer trifft die Supernova nicht
  for (let y = 0; y < 5; y++) t.dimension.runCommand(`fill ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) - 4} ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) + 4} stone`);
  me.teleport({ x: at.x + 9.6, y: at.y, z: at.z });
  if (boss.attack) boss.endAttack();
  boss.jobs = [];
  boss.fury.hold(1e6);
  // (nach dem freien Kampf schwebt sie manchmal genau über ihm: Von oben hilft keine Mauer)
  boss.place({ x: at.x - 2, y: at.y + 3, z: at.z });
  boss.force("supernova", me);
  await t.wait(12);
  body.heal();
  body.take();
  await t.wait(70);
  const wounds = body.take();
  t.ok(boss.data.nova && !wounds.length, `die Mauer schützt nicht vor der Supernova (${boss.data.nova}, ${wounds}, Boss ${JSON.stringify(boss.pos)}, Spieler ${JSON.stringify(me.location)}, ${boss.attack?.name} ${boss.t})`);
  for (let y = 0; y < 5; y++) t.dimension.runCommand(`fill ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) - 4} ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) + 4} air`);
  boss.leave();
  place.clean();
}, { seconds: 90 });
