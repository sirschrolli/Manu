// Verdantis und Terragon zugleich auf dem Prüfstand (tests/lib/boss.js).
import { dragon } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

probe("drachen2", t => Promise.all([
  dragon(t, "nature", { x: 300, floor: "minecraft:grass_block", maybe: ["seed_rain", "roar", "vine_servants", "blossom_heal", "spore_cloud"], spots: { bite: 9, breath: 14, tail_sweep: 6, air_breath: 22, vine_pillars: 14, thorn_wave: 12, solar_beam: 16, vine_lash: 10 } }),
  dragon(t, "earth", { x: 700, maybe: ["roar", "crystal_armor"], spots: { bite: 9, breath: 14, tail_sweep: 6, boulder_throw: 14, stalagmite_row: 14, burrow: 14, rolling_boulders: 14, earthsplitter: 14, stone_fists: 10, quake: 8 } }),
]), { seconds: 160 });
