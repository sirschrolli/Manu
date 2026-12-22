// Die Bosse dieses Themas auf dem Prüfstand (tests/lib/boss.js).
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";

probe("pyrrhon", async t => {
  await trial(t, "kingdomsatwar:fire_dragon_boss", {
    x: 300, maybe: ["meteor_rain", "roar"], spots: { bite: 9, magma_fissures: 14, flame_crescents: 14, breath: 14, tail_sweep: 6, air_breath: 22 },
    after({ at, loot }) {
      t.equal(t.dimension.getBlock(at)?.typeId, "kingdomsatwar:fire_dragon_egg", "Drachenei auf dem Nest");
      t.ok(loot.some(s => s.startsWith("fire_seal_shard")), "Siegelsplitter fehlt");
    },
  });
}, { seconds: 150 });
