// Bleibt jemand an Kanten hängen? Zwölf Leute laufen kreuz und quer über holpriges Land (tests/lib/kanten.js). Und: Kommen sie im Schnee unter Ästen zurecht?
import { system } from "@minecraft/server";
import { lead } from "../core/mind.js";
import { WALK, changed, course, stopWalk, walkTo, walking } from "../core/walk.js";
import { probe } from "./lib/probe.js";
import { crowd, rough } from "./lib/kanten.js";

const CITIZEN = "kingdomsatwar:citizen";

probe("walk_kanten", async tools => {
  const { ok } = tools, land = await rough(tools), { done, stuck, moves, hops, jumps, lost } = await crowd(tools, land.spot);
  console.warn(`[KAW] Kanten: ${done} Wege in 700 Ticks, ${stuck.length}-mal hängen geblieben, ${hops} Hüpfer, ${jumps} versetzt, ${lost} ohne Weg`);
  for (const line of [...stuck, ...moves].slice(0, 12)) console.warn(`[KAW] ${line}`);
  ok(done >= 24, `Nur ${done} Wege geschafft`);
  ok(!stuck.length, `${stuck.length}-mal blieb jemand an einer Kante hängen`);
  ok(hops + jumps <= 2, `${hops + jumps}-mal musste jemand versetzt werden`);
  land.clear();
}, { seconds: 80 });

// Auf Schnee steht man ein wenig höher: Unter Ästen, die zwei Blöcke über dem Boden hängen, passt dann keiner mehr hindurch. Sechs Leute müssen darum herum gehen.
probe("walk_schnee", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  for (let x = -10; x <= 10; x++) {
    for (let z = -10; z <= 10; z++) {
      dimension.runCommand(`setblock ${at.x + x} ${at.y} ${at.z + z} snow_layer ["height"=${(x * x + z) & 1}]`);
      if (Math.abs(x) < 2 && z < 7) dimension.runCommand(`setblock ${at.x + x} ${at.y + 2} ${at.z + z} spruce_leaves ["persistent_bit"=true]`);
    }
  }
  for (let x = -10; x <= 10; x++) for (let z = -10; z <= 10; z++) for (let y = -1; y < 4; y++) changed(dimension, { x: at.x + x, y: at.y + y, z: at.z + z });
  await wait(110);
  const runs = [-8, -5, -2, 1, 4, 6].map(z => ({ entity: dimension.spawnEntity(CITIZEN, { x: at.x - 7.5, y: at.y + 0.3, z: at.z + z + 0.5 }), to: { x: at.x + 7, y: at.y, z: at.z + z }, still: 0, stuck: 0, there: false }));
  for (const { entity } of runs) lead(entity);
  const begun = system.currentTick;
  while (system.currentTick - begun < 500 && runs.some(run => !run.there)) {
    for (const run of runs) {
      if (run.there) continue;
      const result = walkTo(run.entity, run.to, { speed: WALK, reach: 1.2, jump: false }), p = run.entity.location;
      if (result === "there") run.there = true;
      else if (!run.at || !walking(run.entity) || course(run.entity)?.pending || Math.hypot(p.x - run.at.x, p.z - run.at.z) > 0.2) [run.at, run.still] = [p, 0];
      else if (++run.still === 20) run.stuck++;
    }
    await wait(2);
  }
  equal(runs.filter(run => run.there).length, 6, "Kommen auf Schnee um die Äste herum an");
  equal(runs.reduce((n, run) => n + run.stuck, 0), 0, "Bleiben unter den Ästen hängen");
  ok(system.currentTick - begun < 400, `Der Umweg dauerte ${system.currentTick - begun} Ticks`);
  for (const { entity } of runs) {
    stopWalk(entity);
    entity.remove();
  }
}, { seconds: 45 });
