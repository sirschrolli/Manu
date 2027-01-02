// Nyxar: auf dem Prüfstand jeder Angriff, alle Phasen, das Herz der Schatten – und zugleich sein Thronhof, wie ein Spieler ihn betritt.
import { BlockPermutation } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { allBosses } from "../boss/core/index.js";
import { allLairs } from "../boss/lairs.js";
import { seal } from "../story/state.js";
import { OVERHEAD, stage, trial } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

/** Der Thron: warnt von weitem, weckt ihn erst im Hof (und erst, wenn das Siegel gebrochen ist); geht der Spieler fort, zerfließt er wieder. */
async function throne({ ok, equal, player, dimension, wait }, x) {
  const place = await stage(dimension, { x, y: 120 }), { at } = place, core = { x, y: 116, z: -25 };
  const { me } = await player({ at: { x: at.x, y: 120, z: at.z + 36 } });
  dimension.setBlockPermutation(core, BlockPermutation.resolve("kingdomsatwar:shadow_throne_core"));
  const own = () => allLairs().find(l => l.id.endsWith(`|${core.x},${core.y},${core.z}`));
  for (let i = 0; i < 40 && !own(); i++) await wait(5);
  const lair = own();
  if (!ok(lair, "der Thronkern meldet sich nicht")) return;
  equal([lair.e, lair.center], ["shadow", { x, y: 120, z: 0 }], "Mitte des Thronhofs");
  const boss = () => allBosses().find(b => b.lair?.nest === lair.id);
  await wait(30);
  ok(!boss(), "Nyxar erwacht schon vor dem Hof");
  me.teleport({ x: at.x, y: 120, z: at.z + 22 });
  if (ask("may_fight", { player: me, id: "kingdomsatwar:shadow_dragon_boss", quiet: true }) === false) {
    await wait(30);
    ok(!boss(), "Nyxar erwacht, bevor das Siegel gebrochen ist");
    seal.data.broken = true;
  }
  for (let i = 0; i < 20 && !boss(); i++) await wait(5);
  const nyxar = boss();
  if (!ok(nyxar, "Nyxar erwacht nicht im Hof")) return;
  ok(Math.hypot(nyxar.pos.x - at.x, nyxar.pos.z - at.z) < 1, "erscheint in der Mitte des Hofs");
  for (let i = 0; i < 60 && !nyxar.fighting; i++) await wait(5);
  ok(nyxar.fighting && Math.abs(nyxar.pos.y - 120) < 1.5, `der Kampf beginnt nicht auf dem Boden (${nyxar.state}, ${nyxar.pos.y})`);
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  for (let i = 0; i < 160 && nyxar.valid; i++) await wait(5);
  ok(!nyxar.valid, `zerfließt nicht wieder (${nyxar.state})`);
  equal(own().phase, 0, "der Thron ruht wieder");
  ok(own().until - gameTime() > 1000, `die Ruhe dauert eine Minute (${own().until - gameTime()})`);
  dimension.setBlockPermutation(core, BlockPermutation.resolve("minecraft:air"));
  place.clean();
}

probe("nyxar", async t => {
  const before = seal.data.broken;
  await Promise.all([
    trial(t, "kingdomsatwar:shadow_dragon_boss", {
      x: 300, maybe: ["shadow_rain", ...OVERHEAD], spots: { bite: 14,breath: 14, tail_sweep: 6, air_breath: 22, shadow_shriek: 12, shadow_step: 14, shadow_claws: 12, soul_drain: 12, soul_chains: 14, eclipse: 14 },
      after: ({ loot }) => t.ok(loot.some(s => s.startsWith("shadow_heart")), "das Herz der Schatten fehlt"),
    }),
    throne(t, 900),
  ]);
  seal.data.broken = before;
}, { seconds: 150 });
