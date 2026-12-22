// Die Bosse dieses Themas auf dem Prüfstand (tests/lib/boss.js), mehrere zugleich auf eigenen Plätzen.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";

/** Nach dem Sieg liegt das Ei auf dem Nest, darüber der Siegelsplitter. */
const nest = (t, element) => ({ at, loot }) => {
  t.equal(t.dimension.getBlock(at)?.typeId, `kingdomsatwar:${element}_dragon_egg`, `${element}: Drachenei auf dem Nest`);
  t.ok(loot.some(s => s.startsWith(`${element}_seal_shard`)), `${element}: Siegelsplitter fehlt`);
};
const dragon = (t, element, more) => trial(t, `kingdomsatwar:${element}_dragon_boss`, { after: nest(t, element), ...more });

probe("drachen1", t => Promise.all([
  dragon(t, "fire", { x: 300, maybe: ["meteor_rain", "roar"], spots: { bite: 9, magma_fissures: 14, flame_crescents: 14, breath: 14, tail_sweep: 6, air_breath: 22 } }),
  dragon(t, "ice", { x: 700, maybe: ["icicle_rain", "roar"], spots: { bite: 9, breath: 14, frost_beam: 14, frost_spin: 11, tail_sweep: 6, air_breath: 22, shard_nova: 12 } }),
  dragon(t, "lightning", { x: 1100, maybe: ["thunderstorm", "thunder_roar"], spots: { bite: 9, breath: 14, tail_sweep: 6, air_breath: 22, dive_charge: 18, ball_lightning: 10 } }),
]), { seconds: 160 });

probe("drachen2", t => Promise.all([
  dragon(t, "nature", { x: 300, floor: "minecraft:grass_block", maybe: ["seed_rain", "roar", "vine_servants", "blossom_heal", "spore_cloud"], spots: { bite: 9, breath: 14, tail_sweep: 6, air_breath: 22, vine_pillars: 14, thorn_wave: 12, solar_beam: 16, vine_lash: 10 } }),
]), { seconds: 160 });
